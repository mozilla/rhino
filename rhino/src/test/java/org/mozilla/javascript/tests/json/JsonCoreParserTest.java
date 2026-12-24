/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/. */

package org.mozilla.javascript.tests.json;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.mozilla.javascript.json.JsonCoreParser;
import org.mozilla.javascript.json.JsonParser.ParseException;

public class JsonCoreParserTest {

    @SuppressWarnings("unchecked")
    private static final JsonCoreParser.ValueFactory JAVA =
            new JsonCoreParser.ValueFactory() {
                @Override
                public Object newObject() {
                    return new LinkedHashMap<String, Object>();
                }

                @Override
                public void put(Object object, String key, Object value) {
                    ((Map<String, Object>) object).put(key, value);
                }

                @Override
                public Object newArray(List<Object> elements) {
                    return elements;
                }
            };

    private static Object parse(String json, boolean trailingCommas) throws ParseException {
        return new JsonCoreParser(JAVA, trailingCommas).parseValue(json);
    }

    @Test
    public void buildsValuesThroughFactory() throws Exception {
        Object v = parse("{\"a\": [1, 2.5, \"x\", true, null], \"b\": {}}", false);
        Map<String, Object> expected = new LinkedHashMap<>();
        expected.put("a", java.util.Arrays.asList(1, 2.5, "x", true, null));
        expected.put("b", new LinkedHashMap<String, Object>());
        assertEquals(expected, v);
    }

    @Test
    public void trailingCommasRejectedByDefault() {
        assertThrows(ParseException.class, () -> parse("[1,]", false));
        assertThrows(ParseException.class, () -> parse("{\"a\":1,}", false));
    }

    @Test
    public void trailingCommasAcceptedWhenEnabled() throws Exception {
        assertEquals(List.of(1, 2), parse("[1, 2,]", true));
        assertEquals(Map.of("a", 1), parse("{\"a\": 1,\n}", true));
        Map<String, Object> nested = new LinkedHashMap<>();
        nested.put("a", List.of(Map.of("b", 1)));
        assertEquals(nested, parse("{\"a\": [{\"b\": 1,},],}", true));
    }

    @Test
    public void trailingCommaOptionStillRejectsOtherCommaErrors() {
        for (String json :
                new String[] {"[,]", "{,}", "[1,,]", "{\"a\":1,,}", "[,1]", "{,\"a\":1}"}) {
            assertThrows(ParseException.class, () -> parse(json, true), json);
        }
    }
}
