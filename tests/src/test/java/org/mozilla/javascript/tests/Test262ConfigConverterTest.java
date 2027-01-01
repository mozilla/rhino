/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/. */

package org.mozilla.javascript.tests;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.mozilla.javascript.testutils.TestSource;

public class Test262ConfigConverterTest {

    private static final String OLD =
            "# header\n"
                    + "\n"
                    + "annexB/built-ins 3/10 (30.0%)\n"
                    + "    Array/from/x.js {unsupported: [IsHTMLDDA]}\n"
                    + "    Date/y.js non-strict Not throwing properly\n"
                    + "    String/z.js {interpreted-strict,compiled} why\n"
                    + "    RegExp/legacy 4/4 (100.0%)\n"
                    + "    Function/w.js {unsupported: [class, async]}\n"
                    + "\n"
                    + "~built-ins/Temporal 4588/4588 (100.0%) not yet\n"
                    + "built-ins/Boolean\n";

    @Test
    public void parsesOldFormat() {
        var folders = Test262ConfigConverter.parseProperties(OLD).folders();
        assertEquals(3, folders.size());

        var annexB = folders.get("annexB/built-ins");
        assertEquals(5, annexB.tests().size());
        assertEquals(
                java.util.List.of("IsHTMLDDA"),
                annexB.tests().get("Array/from/x.js").unsupported());
        var date = annexB.tests().get("Date/y.js");
        assertEquals("non-strict", date.fails());
        assertEquals("Not throwing properly", date.comment());
        var string = annexB.tests().get("String/z.js");
        assertEquals("interpreted-strict,compiled", string.fails());
        assertEquals("why", string.comment());
        var rollup = annexB.tests().get("RegExp/legacy");
        assertTrue(rollup.all());
        assertNull(rollup.comment());
        assertEquals(
                java.util.List.of("class", "async"),
                annexB.tests().get("Function/w.js").unsupported());

        var temporal = folders.get("built-ins/Temporal");
        assertTrue(temporal.excluded());
        assertEquals("not yet", temporal.comment());
        assertTrue(folders.get("built-ins/Boolean").tests().isEmpty());
    }

    @Test
    public void convertsBackAndForth() {
        String json = Test262ConfigConverter.propertiesToJson(OLD);
        String properties = Test262ConfigConverter.jsonToProperties(json);
        assertEquals(json, Test262ConfigConverter.propertiesToJson(properties));
        assertTrue(properties.contains("~built-ins/Temporal not yet\n"));
        assertTrue(properties.contains("    String/z.js {interpreted-strict,compiled} why\n"));
        assertTrue(properties.contains("    Function/w.js {unsupported: [class, async]}\n"));
        assertTrue(properties.contains("    RegExp/legacy\n"));
    }

    @Test
    public void checkedInConfigRoundTripsExactly() throws Exception {
        String json =
                Files.readString(
                        Path.of(TestSource.resolve("testsrc/test262.json")),
                        StandardCharsets.UTF_8);
        // The file may be checked out with CRLF line endings on Windows, while
        // the generated JSON always uses LF.
        json = json.replace("\r\n", "\n").replace('\r', '\n');
        String properties = Test262ConfigConverter.jsonToProperties(json);
        assertEquals(json, Test262ConfigConverter.propertiesToJson(properties));
    }
}
