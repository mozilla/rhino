/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/. */

package org.mozilla.javascript.tests;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Converts a test262 configuration between the old {@code .properties} format and the current
 * {@code .jsonc} one, to help with maintaining forks and backporting changes.
 *
 * <p>Usage: {@code Test262ConfigConverter <input> <output>}. The direction is chosen from the
 * extension of the input, which must be {@code .properties} or {@code .jsonc}.
 *
 * <p>The counts and percentages of the old format are not kept when converting, and are not written
 * when converting back; the old loader treats them as optional.
 */
public final class Test262ConfigConverter {

    private static final String PROPERTIES_HEADER =
            "# This is a configuration file for Test262SuiteTest.java. See ./README.md for more info about this file\n";

    private static final Pattern STATS = Pattern.compile("\\d+/\\d+ \\(\\d+(?:\\.\\d+)?%\\)");
    private static final Pattern MODE =
            Pattern.compile(
                    "(?:strict|non-strict|(?:interpreted|interpretedV2|compiled|debugger|debuggerV2)(?:-strict|-non-strict)?)");
    private static final Pattern BRACED = Pattern.compile("\\{([^}]*)\\}");
    private static final Pattern UNSUPPORTED = Pattern.compile("unsupported:\\s*\\[([^\\]]*)\\]");

    private Test262ConfigConverter() {}

    public static void main(String[] args) throws IOException {
        if (args.length != 2) {
            System.err.println("Usage: Test262ConfigConverter <input> <output>");
            System.exit(2);
        }
        Path in = Path.of(args[0]);
        Path out = Path.of(args[1]);
        String text = Files.readString(in, StandardCharsets.UTF_8);
        String result;
        if (args[0].endsWith(".properties")) {
            result = propertiesToJsonc(text);
        } else if (args[0].endsWith(".jsonc")) {
            result = jsoncToProperties(text);
        } else {
            throw new IllegalArgumentException("Input must end in .properties or .jsonc: " + in);
        }
        Files.writeString(out, result, StandardCharsets.UTF_8);
    }

    static String propertiesToJsonc(String properties) {
        return parseProperties(properties).toJson();
    }

    static String jsoncToProperties(String jsonc) {
        Test262Properties config = Test262Properties.parse(jsonc);
        StringBuilder sb = new StringBuilder(PROPERTIES_HEADER);
        for (var folder : config.folders().entrySet()) {
            Test262Properties.Entry entry = folder.getValue();
            sb.append('\n');
            if (entry.excluded()) {
                sb.append('~');
            }
            sb.append(folder.getKey());
            appendComment(sb, entry.comment());
            sb.append('\n');
            for (var test : entry.tests().entrySet()) {
                Test262Properties.Entry e = test.getValue();
                sb.append("    ").append(test.getKey());
                String result = propertiesResult(e);
                if (!result.isEmpty()) {
                    sb.append(' ').append(result);
                }
                appendComment(sb, e.comment());
                sb.append('\n');
            }
        }
        return sb.toString();
    }

    private static void appendComment(StringBuilder sb, String comment) {
        if (comment != null && !comment.isEmpty()) {
            sb.append(' ').append(comment);
        }
    }

    private static String propertiesResult(Test262Properties.Entry e) {
        List<String> parts = new ArrayList<>();
        if (e.fails() != null && !e.fails().isEmpty()) {
            parts.addAll(Arrays.asList(e.fails().split(",")));
        }
        if (!e.unsupported().isEmpty()) {
            parts.add("unsupported: [" + String.join(", ", e.unsupported()) + "]");
        }
        if (parts.isEmpty()) {
            return "";
        }
        if (parts.size() == 1 && e.unsupported().isEmpty()) {
            return parts.get(0);
        }
        return "{" + String.join(",", parts) + "}";
    }

    static Test262Properties parseProperties(String properties) {
        Map<String, Test262Properties.Entry> folders = new LinkedHashMap<>();
        String folder = null;
        boolean excluded = false;
        String folderComment = null;
        Map<String, Test262Properties.Entry> tests = new LinkedHashMap<>();

        int lineNo = 0;
        for (String line : properties.split("\\R", -1)) {
            lineNo++;
            String trimmed = line.strip();
            if (trimmed.isEmpty() || trimmed.startsWith("#") || trimmed.startsWith("!")) {
                continue;
            }
            boolean indented = Character.isWhitespace(line.charAt(0));
            if (!indented) {
                if (folder != null) {
                    folders.put(
                            folder,
                            new Test262Properties.Entry(
                                    excluded, false, null, null, folderComment, tests));
                }
                excluded = trimmed.startsWith("~");
                String rest = excluded ? trimmed.substring(1) : trimmed;
                String[] pathAndRest = splitFirstToken(rest);
                folder = pathAndRest[0];
                tests = new LinkedHashMap<>();
                folderComment = parseResult(pathAndRest[1]).comment;
                continue;
            }
            if (folder == null) {
                throw new IllegalArgumentException(
                        "Line " + lineNo + ": test listed before any top-level folder");
            }
            String[] pathAndRest = splitFirstToken(trimmed);
            Result r = parseResult(pathAndRest[1]);
            boolean all = !pathAndRest[0].endsWith(".js");
            tests.put(
                    pathAndRest[0],
                    new Test262Properties.Entry(
                            false, all, r.fails, r.unsupported, r.comment, null));
        }
        if (folder != null) {
            folders.put(
                    folder,
                    new Test262Properties.Entry(excluded, false, null, null, folderComment, tests));
        }
        return new Test262Properties(folders);
    }

    private static String[] splitFirstToken(String s) {
        int i = 0;
        while (i < s.length() && !Character.isWhitespace(s.charAt(i))) {
            i++;
        }
        return new String[] {s.substring(0, i), s.substring(i).strip()};
    }

    private static final class Result {
        String fails;
        List<String> unsupported;
        String comment;
    }

    private static Result parseResult(String rest) {
        Result r = new Result();
        Matcher stats = STATS.matcher(rest);
        if (stats.lookingAt()) {
            rest = rest.substring(stats.end()).strip();
        }
        Matcher braced = BRACED.matcher(rest);
        if (braced.lookingAt()) {
            String body = braced.group(1);
            Matcher unsupported = UNSUPPORTED.matcher(body);
            if (unsupported.find()) {
                r.unsupported = new ArrayList<>();
                for (String feature : unsupported.group(1).split(",")) {
                    if (!feature.isBlank()) {
                        r.unsupported.add(feature.strip());
                    }
                }
                body = body.substring(0, unsupported.start()) + body.substring(unsupported.end());
            }
            List<String> modes = new ArrayList<>();
            for (String mode : body.split(",")) {
                if (!mode.isBlank()) {
                    modes.add(mode.strip());
                }
            }
            if (!modes.isEmpty()) {
                r.fails = String.join(",", modes);
            }
            rest = rest.substring(braced.end()).strip();
        } else {
            String[] tokenAndRest = splitFirstToken(rest);
            if (MODE.matcher(tokenAndRest[0]).matches()) {
                r.fails = tokenAndRest[0];
                rest = tokenAndRest[1];
            }
        }
        r.comment = rest.isEmpty() ? null : rest;
        return r;
    }
}
