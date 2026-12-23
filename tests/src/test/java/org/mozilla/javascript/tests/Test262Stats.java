/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/. */

package org.mozilla.javascript.tests;

import java.io.File;
import java.io.IOException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.TreeSet;
import org.mozilla.javascript.drivers.TestUtils;
import org.mozilla.javascript.testutils.TestSource;

/**
 * Prints a markdown table of how many test262 tests pass and fail in each top-level group of a
 * test262 configuration, with totals at the bottom.
 *
 * <p>Usage: {@code Test262Stats [<config.jsonc> [<test262 test directory>]]}. The defaults are the
 * checked-in configuration and the test262 submodule. Tests that are excluded or skipped because
 * they need an unsupported feature count as failing.
 */
public final class Test262Stats {

    private Test262Stats() {}

    public static void main(String[] args) throws IOException {
        Path config =
                Path.of(args.length > 0 ? args[0] : TestSource.resolve("testsrc/test262.jsonc"));
        Path testDir =
                args.length > 1
                        ? Path.of(args[1])
                        : Path.of(TestSource.resolveDirectory("test262/harness/assert.js"))
                                .getParent()
                                .resolve("test");
        System.out.print(table(Test262Properties.read(config), testDir));
    }

    static String table(Test262Properties config, Path testDir) {
        StringBuilder sb = new StringBuilder();
        sb.append("| Group | Total | Passing | Failing | Passing % |\n");
        sb.append("|---|---:|---:|---:|---:|\n");
        long totalTests = 0;
        long totalFailing = 0;
        for (var folder : config.folders().entrySet()) {
            Set<String> files = listTests(testDir.resolve(folder.getKey()));
            long failing = countFailing(folder.getValue(), files);
            totalTests += files.size();
            totalFailing += failing;
            appendRow(sb, folder.getKey(), files.size(), failing);
        }
        appendRow(sb, "**Total**", totalTests, totalFailing);
        return sb.toString();
    }

    private static long countFailing(Test262Properties.Entry folder, Set<String> files) {
        if (folder.excluded()) {
            return files.size();
        }
        Set<String> failing = new TreeSet<>();
        for (var test : folder.tests().entrySet()) {
            String path = test.getKey();
            if (path.endsWith(".js")) {
                if (files.contains(path)) {
                    failing.add(path);
                }
            } else {
                String prefix = path.endsWith("/") ? path : path + "/";
                for (String file : files) {
                    if (file.startsWith(prefix) && file.indexOf('/', prefix.length()) < 0) {
                        failing.add(file);
                    }
                }
            }
        }
        return failing.size();
    }

    private static Set<String> listTests(Path dir) {
        List<File> found = new ArrayList<>();
        if (dir.toFile().isDirectory()) {
            TestUtils.recursiveListFilesHelper(dir.toFile(), TestUtils.JS_FILE_FILTER, found);
        }
        Set<String> relative = new TreeSet<>();
        for (File f : found) {
            relative.add(dir.relativize(f.toPath()).toString().replace('\\', '/'));
        }
        return relative;
    }

    private static void appendRow(StringBuilder sb, String name, long total, long failing) {
        long passing = total - failing;
        double percent = total == 0 ? 0 : passing * 100d / total;
        sb.append(
                String.format(
                        Locale.ROOT,
                        "| %s | %d | %d | %d | %.1f%% |%n",
                        name,
                        total,
                        passing,
                        failing,
                        percent));
    }
}
