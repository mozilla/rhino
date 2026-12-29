/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/. */

package org.mozilla.javascript.tests;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.mozilla.javascript.json.JsonCoreParser;
import org.mozilla.javascript.json.JsonParser.ParseException;

/**
 * The contents of a test262 configuration file (see tests/README.md): the top-level test262 folders
 * to run or exclude, and the tests within them that are expected to fail.
 *
 * <p>The file is JSON with trailing commas allowed. The top-level object has a {@code "tests"}
 * member mapping top-level folders to {@link Entry entries}. The entry of a top-level folder may
 * itself have a {@code "tests"} member mapping paths relative to that folder to entries.
 */
final class Test262Properties {

    private static final String KEY_TESTS = "tests";
    private static final String KEY_EXCLUDED = "excluded";
    private static final String KEY_ALL = "all";
    private static final String KEY_FAILS = "fails";
    private static final String KEY_UNSUPPORTED = "unsupported";
    private static final String KEY_COMMENT = "comment";

    /** One entry of the configuration; all of its members are optional. */
    static final class Entry {
        private final boolean excluded;
        private final boolean all;
        private final String fails;
        private final List<String> unsupported;
        private final String comment;
        private final Map<String, Entry> tests;

        Entry(
                boolean excluded,
                boolean all,
                String fails,
                List<String> unsupported,
                String comment,
                Map<String, Entry> tests) {
            this.excluded = excluded;
            this.all = all;
            this.fails = fails;
            this.unsupported = unsupported == null ? List.of() : unsupported;
            this.comment = comment;
            this.tests = tests == null ? Map.of() : tests;
        }

        /** The whole top-level folder is excluded from the run. */
        boolean excluded() {
            return excluded;
        }

        /** Every test directly within the folder is expected to fail. */
        boolean all() {
            return all;
        }

        /**
         * The modes in which the test fails, e.g. {@code "strict"}; null or empty means that it
         * fails in every mode.
         */
        String fails() {
            return fails;
        }

        /** The unsupported features that make the test be skipped. */
        List<String> unsupported() {
            return unsupported;
        }

        String comment() {
            return comment;
        }

        /** The entries below a top-level folder, keyed by path relative to that folder. */
        Map<String, Entry> tests() {
            return tests;
        }

        /** Renders the members of this entry, other than {@code "tests"}, as a one-line object. */
        String toInlineJson() {
            return "{" + String.join(", ", memberJson()) + "}";
        }

        /** Renders each member of this entry, other than {@code "tests"}, as JSON. */
        List<String> memberJson() {
            List<String> members = new ArrayList<>();
            if (excluded) {
                members.add(quote(KEY_EXCLUDED) + ": true");
            }
            if (all) {
                members.add(quote(KEY_ALL) + ": true");
            }
            if (fails != null && !fails.isEmpty()) {
                members.add(quote(KEY_FAILS) + ": " + quote(fails));
            }
            if (!unsupported.isEmpty()) {
                List<String> features = new ArrayList<>();
                for (String feature : unsupported) {
                    features.add(quote(feature));
                }
                members.add(quote(KEY_UNSUPPORTED) + ": [" + String.join(", ", features) + "]");
            }
            if (comment != null && !comment.isEmpty()) {
                members.add(quote(KEY_COMMENT) + ": " + quote(comment));
            }
            return members;
        }
    }

    private final Map<String, Entry> folders;

    Test262Properties(Map<String, Entry> folders) {
        this.folders = Collections.unmodifiableMap(folders);
    }

    /** The top-level folders in the order they are listed in the file. */
    Map<String, Entry> folders() {
        return folders;
    }

    /** Renders the configuration in the layout that the test262 regeneration writes. */
    String toJson() {
        String indent = "    ";
        StringBuilder sb = new StringBuilder("{\n").append(indent).append("\"tests\": {\n");
        for (var folder : folders.entrySet()) {
            Entry entry = folder.getValue();
            String key = indent + indent + quote(folder.getKey()) + ": ";
            if (entry.tests().isEmpty()) {
                sb.append(key).append(entry.toInlineJson()).append(",\n");
                continue;
            }
            sb.append(key).append("{\n");
            for (String member : entry.memberJson()) {
                sb.append(indent.repeat(3)).append(member).append(",\n");
            }
            sb.append(indent.repeat(3)).append("\"tests\": {\n");
            for (var test : entry.tests().entrySet()) {
                sb.append(indent.repeat(4))
                        .append(quote(test.getKey()))
                        .append(": ")
                        .append(test.getValue().toInlineJson())
                        .append(",\n");
            }
            sb.append(indent.repeat(3)).append("},\n");
            sb.append(indent).append(indent).append("},\n");
        }
        return sb.append(indent).append("},\n}\n").toString();
    }

    static Test262Properties read(Path file) throws IOException {
        try {
            return parse(Files.readString(file, StandardCharsets.UTF_8));
        } catch (IllegalArgumentException e) {
            throw new IllegalArgumentException(file + ": " + e.getMessage(), e);
        }
    }

    /**
     * @throws IllegalArgumentException if the text is not valid JSON or has an unexpected shape
     */
    static Test262Properties parse(String json) {
        Object root;
        try {
            root = new JsonCoreParser(new JavaValueFactory(), true).parseValue(json);
        } catch (ParseException e) {
            throw new IllegalArgumentException("Invalid JSON: " + e.getMessage(), e);
        }

        Map<String, Object> rootMap = asObject(root, "$");
        checkKeys(rootMap, "$", KEY_TESTS);
        Map<String, Entry> folders = new LinkedHashMap<>();
        for (var folder : asObjectOrEmpty(rootMap.get(KEY_TESTS), "$.tests").entrySet()) {
            String path = "$.tests[\"" + folder.getKey() + "\"]";
            folders.put(folder.getKey(), toEntry(folder.getValue(), path, true));
        }
        return new Test262Properties(folders);
    }

    private static Entry toEntry(Object value, String path, boolean topLevel) {
        Map<String, Object> map = asObject(value, path);
        if (topLevel) {
            checkKeys(map, path, KEY_EXCLUDED, KEY_COMMENT, KEY_TESTS);
        } else {
            checkKeys(map, path, KEY_ALL, KEY_FAILS, KEY_UNSUPPORTED, KEY_COMMENT);
        }

        Map<String, Entry> tests = new LinkedHashMap<>();
        for (var test : asObjectOrEmpty(map.get(KEY_TESTS), path + ".tests").entrySet()) {
            String testPath = path + ".tests[\"" + test.getKey() + "\"]";
            tests.put(test.getKey(), toEntry(test.getValue(), testPath, false));
        }

        List<String> unsupported = new ArrayList<>();
        Object features = map.get(KEY_UNSUPPORTED);
        if (features != null) {
            if (!(features instanceof List)) {
                throw new IllegalArgumentException(path + ".unsupported must be an array");
            }
            for (Object feature : (List<?>) features) {
                unsupported.add(asString(feature, path + ".unsupported"));
            }
        }

        return new Entry(
                asBoolean(map.get(KEY_EXCLUDED), path + ".excluded"),
                asBoolean(map.get(KEY_ALL), path + ".all"),
                asNullableString(map.get(KEY_FAILS), path + ".fails"),
                unsupported,
                asNullableString(map.get(KEY_COMMENT), path + ".comment"),
                tests);
    }

    @SuppressWarnings("unchecked")
    private static Map<String, Object> asObject(Object value, String path) {
        if (!(value instanceof Map)) {
            throw new IllegalArgumentException(path + " must be an object");
        }
        return (Map<String, Object>) value;
    }

    private static Map<String, Object> asObjectOrEmpty(Object value, String path) {
        return value == null ? Map.of() : asObject(value, path);
    }

    private static void checkKeys(Map<String, Object> map, String path, String... allowed) {
        outer:
        for (String key : map.keySet()) {
            for (String a : allowed) {
                if (a.equals(key)) {
                    continue outer;
                }
            }
            throw new IllegalArgumentException("Unexpected member '" + key + "' in " + path);
        }
    }

    private static boolean asBoolean(Object value, String path) {
        if (value == null) {
            return false;
        }
        if (!(value instanceof Boolean)) {
            throw new IllegalArgumentException(path + " must be a boolean");
        }
        return (Boolean) value;
    }

    private static String asString(Object value, String path) {
        if (!(value instanceof String)) {
            throw new IllegalArgumentException(path + " must contain only strings");
        }
        return (String) value;
    }

    private static String asNullableString(Object value, String path) {
        if (value != null && !(value instanceof String)) {
            throw new IllegalArgumentException(path + " must be a string");
        }
        return (String) value;
    }

    static String quote(String s) {
        StringBuilder sb = new StringBuilder(s.length() + 2);
        sb.append('"');
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            switch (c) {
                case '"':
                    sb.append("\\\"");
                    break;
                case '\\':
                    sb.append("\\\\");
                    break;
                case '\n':
                    sb.append("\\n");
                    break;
                case '\r':
                    sb.append("\\r");
                    break;
                case '\t':
                    sb.append("\\t");
                    break;
                default:
                    if (c < 0x20) {
                        sb.append(String.format("\\u%04x", (int) c));
                    } else {
                        sb.append(c);
                    }
            }
        }
        return sb.append('"').toString();
    }

    private static final class JavaValueFactory implements JsonCoreParser.ValueFactory {
        @Override
        public Object newObject() {
            return new LinkedHashMap<String, Object>();
        }

        @SuppressWarnings("unchecked")
        @Override
        public void put(Object object, String key, Object value) {
            ((Map<String, Object>) object).put(key, value);
        }

        @Override
        public Object newArray(List<Object> elements) {
            return elements;
        }
    }
}
