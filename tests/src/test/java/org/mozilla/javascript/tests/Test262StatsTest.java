/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/. */

package org.mozilla.javascript.tests;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

public class Test262StatsTest {

    private static void touch(Path dir, String... files) throws Exception {
        for (String f : files) {
            Path p = dir.resolve(f);
            Files.createDirectories(p.getParent());
            Files.writeString(p, "");
        }
    }

    @Test
    public void countsPassingAndFailingPerTopLevelGroup(@TempDir Path dir) throws Exception {
        touch(dir, "a/x/1.js", "a/x/2.js", "a/x/sub/3.js", "a/4.js", "a/helper_FIXTURE.js");
        touch(dir, "b/1.js", "b/2.js", "c/1.js", "c/d/2.js");

        Test262Properties config =
                Test262Properties.parse(
                        "{\"tests\": {"
                                + "\"a\": {\"tests\": {"
                                + "  \"4.js\": {}, \"x/1.js\": {\"fails\": \"strict\"},"
                                + "  \"x\": {\"all\": true}, \"gone.js\": {}}},"
                                + "\"b\": {\"excluded\": true},"
                                + "\"c\": {},"
                                + "}}");

        assertEquals(
                "| Group | Total | Passing | Failing | Passing % |\n"
                        + "|---|---:|---:|---:|---:|\n"
                        + "| a | 4 | 1 | 3 | 25.0% |\n"
                        + "| b | 2 | 0 | 2 | 0.0% |\n"
                        + "| c | 2 | 2 | 0 | 100.0% |\n"
                        + "| **Total** | 8 | 3 | 5 | 37.5% |\n",
                Test262Stats.table(config, dir));
    }
}
