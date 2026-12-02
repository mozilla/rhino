/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/. */

package org.mozilla.javascript.tests;

import java.io.File;
import java.io.FileNotFoundException;
import java.io.FileReader;
import java.io.IOException;
import java.io.PrintStream;
import java.io.PrintWriter;
import java.io.Reader;
import java.io.StringWriter;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Scanner;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.mozilla.javascript.Context;
import org.mozilla.javascript.EvaluatorException;
import org.mozilla.javascript.Kit;
import org.mozilla.javascript.RhinoException;
import org.mozilla.javascript.Script;
import org.mozilla.javascript.TopLevel;
import org.mozilla.javascript.drivers.TestUtils;
import org.mozilla.javascript.testutils.TestSource;
import org.mozilla.javascript.tools.shell.ShellContextFactory;
import org.yaml.snakeyaml.error.YAMLException;

/**
 * Runs a single test262 test file, executing it the same way {@link Test262SuiteTest} does, so that
 * individual tests can be diagnosed quickly without running the whole suite.
 *
 * <p>Typical entry points are the {@code run_test262.sh} script ({@code bazel run
 * //tests:run_test262}) and the {@code runTest262} Gradle task.
 */
public class RunTest262 {

    // Same line format as Test262SuiteTest's LINE_SPLITTER, simplified: group 1 is the marker
    // ("~", a comment, or indentation), group 2 is the path, group 3 is the rest of the line.
    private static final Pattern LINE_SPLITTER =
            Pattern.compile("(~|(?:\\s*)(?:!|#)(?:\\s*)|\\s+)?(\\S+)(?:\\s+(.*))?");

    private static final Pattern STATS_PREFIX = Pattern.compile("^\\{[^}]*\\}\\s*");

    public static void main(String[] args) {
        int exitCode;
        try {
            exitCode = run(args);
        } catch (IllegalArgumentException e) {
            System.err.println("error: " + e.getMessage());
            exitCode = 2;
        }
        System.exit(exitCode);
    }

    static int run(String[] args) {
        List<Test262SuiteTest.TestMode> modes = new ArrayList<>();
        boolean strictOnly = false;
        boolean nonStrictOnly = false;
        boolean force = false;
        boolean verbose = false;
        String fileArg = null;

        for (String arg : args) {
            if (arg.equals("-h") || arg.equals("--help")) {
                printUsage(System.out);
                return 0;
            } else if (arg.equals("-v") || arg.equals("--verbose")) {
                verbose = true;
            } else if (arg.equals("--strict")) {
                strictOnly = true;
            } else if (arg.equals("--non-strict")) {
                nonStrictOnly = true;
            } else if (arg.equals("--force")) {
                force = true;
            } else if (arg.startsWith("--mode=")) {
                modes.add(parseMode(arg.substring("--mode=".length())));
            } else if (arg.startsWith("-")) {
                throw new IllegalArgumentException("unknown option: " + arg);
            } else if (fileArg != null) {
                throw new IllegalArgumentException("unexpected extra argument: " + arg);
            } else {
                fileArg = arg;
            }
        }

        if (fileArg == null) {
            printUsage(System.err);
            return 2;
        }
        if (modes.isEmpty()) {
            modes.add(Test262SuiteTest.TestMode.INTERPRETED);
            modes.add(Test262SuiteTest.TestMode.COMPILED);
        }

        File testFile = resolveTestFile(fileArg);

        Test262SuiteTest.Test262Case testCase;
        try {
            testCase = Test262SuiteTest.Test262Case.fromSource(testFile);
        } catch (IOException | YAMLException e) {
            throw new IllegalArgumentException("failed to read " + testFile + ": " + e);
        }

        SuiteStatus status = statusInSuite(testFile);

        System.out.println("Test: " + describePath(testFile));
        System.out.println("  flags:    " + testCase.flags());
        System.out.println("  features: " + testCase.features());
        System.out.println("  includes: " + testCase.harnessFiles());
        if (testCase.isNegative()) {
            System.out.println(
                    "  negative: "
                            + testCase.expectedError()
                            + " ("
                            + (testCase.hasEarlyError() ? "early" : "runtime")
                            + ")");
        }
        System.out.println("  suite:    " + status.description());

        List<String> skipReasons = new ArrayList<>();
        for (String feature : testCase.features()) {
            if (Test262SuiteTest.UNSUPPORTED_FEATURES.contains(feature)) {
                skipReasons.add("unsupported feature: " + feature);
            }
        }
        if (testCase.hasFlag("module")) {
            skipReasons.add("flag: module");
        }
        // The async flag is supported: the runner implements the $DONE protocol (async *syntax*
        // is still gated by UNSUPPORTED_FEATURES).
        if (!skipReasons.isEmpty() && !force) {
            System.out.println("Skipped by the suite: " + String.join("; ", skipReasons));
            System.out.println("(use --force to run it anyway)");
            return 0;
        }

        ShellContextFactory factory =
                new ShellContextFactory() {
                    @Override
                    protected boolean hasFeature(Context cx, int featureIndex) {
                        if (Context.FEATURE_INTL_402 == featureIndex) {
                            return true;
                        }
                        return super.hasFeature(cx, featureIndex);
                    }
                };
        factory.setLanguageVersion(Context.VERSION_ES6);
        TestUtils.setGlobalContextFactory(factory);

        // Which variants the test defines, per Test262SuiteTest.test262SuiteValues
        boolean suiteRunsNonStrict = !testCase.hasFlag("onlyStrict") || testCase.hasFlag("raw");
        boolean suiteRunsStrict = !testCase.hasFlag("noStrict") && !testCase.hasFlag("raw");
        // ...narrowed by the --strict / --non-strict options
        boolean runNonStrict =
                nonStrictOnly ? suiteRunsNonStrict : !strictOnly && suiteRunsNonStrict;
        boolean runStrict = strictOnly ? suiteRunsStrict : !nonStrictOnly && suiteRunsStrict;

        int passed = 0;
        int failed = 0;
        for (Test262SuiteTest.TestMode mode : modes) {
            for (boolean useStrict : new boolean[] {false, true}) {
                if (useStrict && !runStrict) {
                    continue;
                }
                if (!useStrict && !runNonStrict) {
                    continue;
                }
                VariantResult result = runVariant(mode, useStrict, testCase, testFile, verbose);
                System.out.printf(
                        "[%s/%s] %s%n",
                        mode.keyPart(),
                        useStrict ? "strict" : "non-strict",
                        result.ok() ? "PASS" : "FAIL");
                if (result.detail() != null) {
                    for (String line : result.detail().split("\n")) {
                        System.out.println("    " + line);
                    }
                }
                if (result.ok()) {
                    passed++;
                } else {
                    failed++;
                }
            }
        }

        if (passed + failed == 0) {
            System.out.println(
                    "No variants selected for this test (flags: " + testCase.flags() + ")");
            return 0;
        }

        System.out.printf("%n%d variant(s) passed, %d failed%n", passed, failed);
        if (failed == 0 && status.expectedToFail()) {
            System.out.println(
                    "Note: test262.properties marks this test as failing, but it now passes.");
        }
        return failed == 0 ? 0 : 1;
    }

    private static Test262SuiteTest.TestMode parseMode(String name) {
        return switch (name) {
            case "interpreted" -> Test262SuiteTest.TestMode.INTERPRETED;
            case "compiled" -> Test262SuiteTest.TestMode.COMPILED;
            case "debugger" -> Test262SuiteTest.TestMode.DEBUGGER_INTERPRETED;
            default ->
                    throw new IllegalArgumentException(
                            "unknown mode: "
                                    + name
                                    + " (expected interpreted, compiled, or debugger)");
        };
    }

    private static File resolveTestFile(String arg) {
        Path asGiven = Path.of(arg);
        if (Files.isRegularFile(asGiven)) {
            return asGiven.toAbsolutePath().normalize().toFile();
        }
        Path candidate = test262TestDir().resolve(arg);
        if (Files.isRegularFile(candidate)) {
            return candidate.toAbsolutePath().normalize().toFile();
        }
        throw new IllegalArgumentException(
                "cannot find test file '"
                        + arg
                        + "' (tried it as given and under "
                        + test262TestDir()
                        + ")");
    }

    private static String describePath(File testFile) {
        Path path = testFile.toPath();
        try {
            Path rel = test262TestDir().relativize(path);
            if (!rel.getName(0).toString().startsWith("..")) {
                return rel + "  [" + path + "]";
            }
        } catch (IllegalArgumentException e) {
            // not under the test262 test directory
        }
        return path.toString();
    }

    /**
     * The test262 "test" directory, located relative to the well-known harness file. Always
     * absolute, so that it can be relativized against resolved (absolute) test file paths.
     */
    static Path test262TestDir() {
        String harnessDir = TestSource.resolveDirectory("test262/harness/assert.js");
        return Path.of(harnessDir).toAbsolutePath().normalize().getParent().resolve("test");
    }

    /**
     * Determines how Test262SuiteTest would treat this file according to
     * testsrc/test262.properties: whether it runs at all, and whether its failure is expected.
     */
    private static SuiteStatus statusInSuite(File testFile) {
        String propFile = System.getProperty("test262properties");
        String propertiesPath =
                propFile != null && !propFile.isEmpty()
                        ? propFile
                        : TestSource.resolve("testsrc/test262.properties");
        Path rel;
        try {
            rel = test262TestDir().relativize(testFile.toPath());
        } catch (IllegalArgumentException e) {
            return new SuiteStatus("not under the test262 test directory", false);
        }

        // The top-level folders in the properties file may have multiple path segments
        Path topLevel = null;
        boolean covered = false;
        boolean areaExcluded = false;
        boolean listed = false;
        boolean subfolderMarked = false;
        String comment = null;

        try (Scanner scanner = new Scanner(new File(propertiesPath))) {
            while (scanner.hasNextLine()) {
                String line = scanner.nextLine();
                Matcher m = LINE_SPLITTER.matcher(line);
                if (!m.matches()) {
                    continue;
                }
                String marker = m.group(1);
                String path = m.group(2);
                String rest = m.group(3);

                if (marker == null || marker.equals("~")) {
                    Path t = Path.of(path);
                    if (rel.startsWith(t)) {
                        covered = true;
                        topLevel = t;
                        areaExcluded = marker != null;
                        listed = false;
                        subfolderMarked = false;
                        comment = null;
                    } else {
                        topLevel = null;
                    }
                    continue;
                }
                if (marker.trim().length() > 0) {
                    continue;
                }
                if (topLevel == null) {
                    continue;
                }
                Path entry = topLevel.resolve(path);
                if (path.endsWith(".js")) {
                    if (entry.equals(rel)) {
                        listed = true;
                        comment = rest;
                    }
                } else if (rel.getParent() != null && entry.equals(rel.getParent())) {
                    subfolderMarked = true;
                    comment = rest;
                }
            }
        } catch (FileNotFoundException e) {
            throw new IllegalArgumentException("cannot read " + propertiesPath);
        }

        if (!covered) {
            return new SuiteStatus(
                    "not listed in test262.properties (the suite does not run it)", false);
        }
        if (listed || subfolderMarked) {
            String description = "expected to fail in test262.properties";
            if (comment != null) {
                Matcher stats = STATS_PREFIX.matcher(comment);
                if (stats.find()) {
                    comment = comment.substring(stats.end());
                }
                if (!comment.isBlank()) {
                    description += " -- \"" + comment + "\"";
                }
            }
            return new SuiteStatus(description, true);
        }
        if (areaExcluded) {
            return new SuiteStatus(
                    "skipped by the suite (its top-level folder is excluded)", false);
        }
        return new SuiteStatus("expected to pass", false);
    }

    private static VariantResult runVariant(
            Test262SuiteTest.TestMode mode,
            boolean useStrict,
            Test262SuiteTest.Test262Case testCase,
            File testFile,
            boolean verbose) {
        try (Context cx = Context.enter()) {
            // Ensure maximum compatibility, including future strict mode and "const" checks
            cx.setLanguageVersion(Context.VERSION_ECMASCRIPT);
            cx.setGeneratingDebug(true);

            mode.setup(cx);

            boolean failedEarly = false;
            TopLevel scope = null;
            List<String> printed = new ArrayList<>();
            try {
                scope = buildScope(cx, testCase, mode, printed);
                String str = testCase.source();
                int line = 1;
                if (useStrict) {
                    str = "\"use strict\";\n" + str;
                    line--;
                }

                failedEarly = true;
                Script caseScript = cx.compileString(str, testFile.getPath(), line, null);

                failedEarly = false; // not after this line
                caseScript.exec(cx, scope, scope.getGlobalThis());

                if (testCase.hasFlag("async")) {
                    String asyncFailure = Test262SuiteTest.waitForAsyncCompletion(cx, printed);
                    if (asyncFailure != null) {
                        return VariantResult.fail(asyncFailure);
                    }
                }

                if (testCase.isNegative()) {
                    return VariantResult.fail(
                            String.format(
                                    "Failed a negative test. Expected error: %s (at phase '%s')",
                                    testCase.expectedError(),
                                    testCase.hasEarlyError() ? "early" : "runtime"));
                }
                return VariantResult.pass();
            } catch (RhinoException ex) {
                if (!testCase.isNegative()) {
                    return VariantResult.fail(
                            String.format("%s%n%s", ex.getMessage(), ex.getScriptStackTrace()));
                }

                String errorName = extractJSErrorName(ex);

                if (testCase.hasEarlyError() && !failedEarly) {
                    return VariantResult.fail(
                            String.format(
                                    "Expected an early error: %s, got: %s in the runtime",
                                    testCase.expectedError(), errorName));
                }

                if (!testCase.expectedError().equals(errorName)) {
                    return VariantResult.fail(
                            String.format(
                                    "Expected error type '%s', got '%s': %s",
                                    testCase.expectedError(), errorName, ex.details()));
                }
                return VariantResult.pass();
            } catch (RuntimeException | AssertionError ex) {
                return VariantResult.fail(describe(ex, verbose));
            } finally {
                shutdownAgents(scope);
            }
        }
    }

    /** Terminates any agent threads left running by a test case. */
    private static void shutdownAgents(TopLevel scope) {
        if (scope != null && scope.has("$262", scope)) {
            Object d262 = scope.get("$262", scope);
            if (d262 instanceof Test262Support d && d.agent instanceof AsyncAgentHost host) {
                host.shutdown();
            }
        }
    }

    private static TopLevel buildScope(
            Context cx,
            Test262SuiteTest.Test262Case testCase,
            Test262SuiteTest.TestMode mode,
            List<String> printed) {
        TopLevel scope = cx.initSafeStandardObjects(new TopLevel());

        // Host-defined function (INTERPRETING.md): print exposes the test's output to the
        // runner and is the completion channel for async tests.
        Test262SuiteTest.installPrintCapture(scope, printed);

        if (testCase.hasFlag("async")) {
            // Must precede the harness files, which decide on their setTimeout fallback.
            Test262SuiteTest.installSetTimeout(scope);
        }

        // Harness scripts may reference $262 while loading, so install it first. Agent
        // realms get sta.js, since test262 agent scripts may reference its globals.
        AsyncAgentHost host = AsyncAgentHost.install(cx, scope);
        host.addRealmInitializer((c, s) -> execHarnessScript(c, s, mode, "sta.js"));

        for (String harnessFile : testCase.harnessFiles()) {
            execHarnessScript(cx, scope, mode, harnessFile);
        }

        if (testCase.hasFlag("async")) {
            // INTERPRETING.md: for async tests, doneprintHandle.js (which defines $DONE via
            // print) is evaluated after the Test262-defined bindings.
            execHarnessScript(cx, scope, mode, "doneprintHandle.js");
        }

        return scope;
    }

    private static void execHarnessScript(
            Context cx, TopLevel scope, Test262SuiteTest.TestMode mode, String harnessFile) {
        String harnessKey = harnessFile + '-' + mode.keyPart();
        Script harnessScript =
                Test262SuiteTest.HARNESS_SCRIPT_CACHE.computeIfAbsent(
                        harnessKey,
                        k -> {
                            String harnessPath = Test262SuiteTest.resolveHarnessPath(harnessFile);
                            try (Reader reader = new FileReader(harnessPath)) {
                                String script = Kit.readReader(reader);
                                return cx.compileString(script, harnessPath, 1, null);
                            } catch (IOException ioe) {
                                throw new RuntimeException(
                                        "Error reading harness file " + harnessPath, ioe);
                            }
                        });
        harnessScript.exec(cx, scope, scope.getGlobalThis());
    }

    private static String extractJSErrorName(RhinoException ex) {
        if (ex instanceof EvaluatorException) {
            // there's no universal format to EvaluatorException's
            // for now, just assume that it's a SyntaxError
            return "SyntaxError";
        }

        String exceptionName = ex.details();
        if (exceptionName.contains(":")) {
            exceptionName = exceptionName.substring(0, exceptionName.indexOf(':'));
        }
        return exceptionName;
    }

    private static String describe(Throwable ex, boolean verbose) {
        StringBuilder sb = new StringBuilder();
        sb.append(ex.getClass().getName()).append(": ").append(ex.getMessage());
        if (verbose) {
            StringWriter sw = new StringWriter();
            ex.printStackTrace(new PrintWriter(sw));
            sb.append('\n').append(sw);
        }
        return sb.toString();
    }

    private static void printUsage(PrintStream out) {
        out.println("Usage: run_test262 [options] <test-file>");
        out.println();
        out.println("Runs a single test262 test file, the same way Test262SuiteTest executes it.");
        out.println();
        out.println("<test-file>  Path to the test .js file. May be absolute, relative to the");
        out.println(
                "             current directory, or relative to the test262 \"test\" directory");
        out.println("             (e.g. built-ins/Array/from/calling-from-valid-1-noStrict.js).");
        out.println();
        out.println("Options:");
        out.println("  --mode=MODE        Evaluation mode: interpreted, compiled, or debugger.");
        out.println("                     May be repeated. Default: interpreted and compiled.");
        out.println("  --strict           Run only the strict-mode variant.");
        out.println("  --non-strict       Run only the non-strict-mode variant.");
        out.println("  --force            Run even if the suite would skip this test (unsupported");
        out.println("                     feature, module, or async flag).");
        out.println("  -v, --verbose      Print full Java stack traces for unexpected exceptions.");
        out.println("  -h, --help         Show this help.");
        out.println();
        out.println("Exit codes: 0 = all executed variants passed (or the test is skipped by the");
        out.println(
                "            suite), 1 = at least one variant failed, 2 = usage or setup error.");
    }

    private record VariantResult(boolean ok, String detail) {
        static VariantResult pass() {
            return new VariantResult(true, null);
        }

        static VariantResult fail(String detail) {
            return new VariantResult(false, detail);
        }
    }

    private record SuiteStatus(String description, boolean expectedToFail) {}
}
