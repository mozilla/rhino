/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/. */

package org.mozilla.javascript.tests;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import org.junit.jupiter.api.Test;

public class Test262PropertiesTest {

    @Test
    public void readsAllEntryKindsWithTrailingCommas() {
        var props =
                Test262Properties.parse(
                        "{\n"
                                + "  \"tests\": {\n"
                                + "    \"built-ins/Array\": {\n"
                                + "      \"tests\": {\n"
                                + "        \"a/b.js\": {\"fails\": \"non-strict\",},\n"
                                + "        \"c.js\": {\"unsupported\": [\"class\", \"Atomics\",],},\n"
                                + "        \"d.js\": {\"comment\": \"incorrect \\\"length\\\"\"},\n"
                                + "        \"e.js\": {},\n"
                                + "        \"rolled\": {\"all\": true},\n"
                                + "      },\n"
                                + "    },\n"
                                + "    \"built-ins/Atomics\": {\"excluded\": true, \"comment\": \"x\"},\n"
                                + "    \"built-ins/Boolean\": {},\n"
                                + "  },\n"
                                + "}\n");

        assertEquals(
                List.of("built-ins/Array", "built-ins/Atomics", "built-ins/Boolean"),
                List.copyOf(props.folders().keySet()));

        var array = props.folders().get("built-ins/Array");
        assertFalse(array.excluded());
        assertEquals(
                List.of("a/b.js", "c.js", "d.js", "e.js", "rolled"),
                List.copyOf(array.tests().keySet()));
        assertEquals("non-strict", array.tests().get("a/b.js").fails());
        assertEquals(List.of("class", "Atomics"), array.tests().get("c.js").unsupported());
        assertEquals("incorrect \"length\"", array.tests().get("d.js").comment());
        assertNull(array.tests().get("e.js").fails());
        assertTrue(array.tests().get("rolled").all());
        assertFalse(array.tests().get("e.js").all());

        var atomics = props.folders().get("built-ins/Atomics");
        assertTrue(atomics.excluded());
        assertEquals("x", atomics.comment());

        assertTrue(props.folders().get("built-ins/Boolean").tests().isEmpty());
    }

    @Test
    public void emptyObjectHasNoFolders() {
        assertTrue(Test262Properties.parse("{}").folders().isEmpty());
    }

    @Test
    public void rejectsUnknownMembersAndWrongTypes() {
        assertThrows(IllegalArgumentException.class, () -> Test262Properties.parse("{\"x\": 1}"));
        assertThrows(
                IllegalArgumentException.class,
                () -> Test262Properties.parse("{\"tests\": {\"a\": {\"excluded\": 1}}}"));
        assertThrows(
                IllegalArgumentException.class,
                () ->
                        Test262Properties.parse(
                                "{\"tests\": {\"a\": {\"tests\": {\"b.js\": {\"bogus\": true}}}}}"));
        assertThrows(
                IllegalArgumentException.class,
                () ->
                        Test262Properties.parse(
                                "{\"tests\": {\"a\": {\"tests\": {\"b.js\": {\"unsupported\": \"x\"}}}}}"));
        assertThrows(IllegalArgumentException.class, () -> Test262Properties.parse("{\"tests\": "));
    }

    @Test
    public void entriesRenderAsOneLineJsonThatReadsBack() {
        var entry =
                new Test262Properties.Entry(
                        false, false, "strict", List.of("class"), "a \"b\"\\c", null);
        String json = entry.toInlineJson();
        assertEquals(
                "{\"fails\": \"strict\", \"unsupported\": [\"class\"], \"comment\": \"a \\\"b\\\"\\\\c\"}",
                json);

        var props =
                Test262Properties.parse(
                        "{\"tests\": {\"f\": {\"tests\": {\"t.js\": " + json + "}}}}");
        var read = props.folders().get("f").tests().get("t.js");
        assertEquals("strict", read.fails());
        assertEquals(List.of("class"), read.unsupported());
        assertEquals("a \"b\"\\c", read.comment());

        assertEquals(
                "{\"all\": true}",
                new Test262Properties.Entry(false, true, null, null, null, null).toInlineJson());
        assertEquals(
                "{\"excluded\": true}",
                new Test262Properties.Entry(true, false, null, null, null, null).toInlineJson());
        assertEquals(
                "{}",
                new Test262Properties.Entry(false, false, null, null, null, null).toInlineJson());
    }
}
