/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/. */

package org.mozilla.javascript.tests;

import org.junit.jupiter.api.Test;
import org.mozilla.javascript.testutils.Utils;

/** Members of wrapped Java objects cannot be deleted, but deleting a missing one succeeds. */
public class NativeJavaObjectDeleteTest {

    @Test
    public void deleteMissingMember() {
        Utils.assertWithAllModes_ES6(
                "true true",
                "var d = new java.util.Date();\n"
                        + "[delete d.nonExistent, delete d[7]].join(' ')");
    }

    @Test
    public void deleteMissingMemberStrict() {
        Utils.assertWithAllModes_ES6(
                "true true",
                "'use strict';\n"
                        + "var d = new java.util.Date();\n"
                        + "[delete d.nonExistent, delete d[7]].join(' ')");
    }

    @Test
    public void deleteExistingMember() {
        Utils.assertWithAllModes_ES6(
                "false function",
                "var d = new java.util.Date();\n"
                        + "[delete d.getTime, typeof d.getTime].join(' ')");
    }

    @Test
    public void deleteExistingMemberStrictThrows() {
        Utils.assertWithAllModes_ES6(
                "TypeError",
                "'use strict';\n"
                        + "var d = new java.util.Date();\n"
                        + "try { delete d.getTime; 'no error'; } catch (e) { e.name }");
    }
}
