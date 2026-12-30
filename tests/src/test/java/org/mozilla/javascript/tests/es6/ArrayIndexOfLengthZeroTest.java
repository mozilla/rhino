/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/. */

package org.mozilla.javascript.tests.es6;

import org.junit.jupiter.api.Test;
import org.mozilla.javascript.testutils.Utils;

/** {@code indexOf} and {@code lastIndexOf} return -1 for length 0 before converting fromIndex. */
public class ArrayIndexOfLengthZeroTest {

    private static final String FROM_INDEX =
            "var calls = 0;\n"
                    + "var fromIndex = { valueOf: function () { calls++; return 0; } };\n";

    @Test
    public void indexOf() {
        Utils.assertWithAllModes_ES6(
                "-1 -1 0",
                FROM_INDEX
                        + "[].indexOf(1, fromIndex) + ' '"
                        + " + Array.prototype.indexOf.call({ length: 0 }, 1, fromIndex)"
                        + " + ' ' + calls");
    }

    @Test
    public void lastIndexOf() {
        Utils.assertWithAllModes_ES6(
                "-1 -1 0",
                FROM_INDEX
                        + "[].lastIndexOf(1, fromIndex) + ' '"
                        + " + Array.prototype.lastIndexOf.call({ length: 0 }, 1, fromIndex)"
                        + " + ' ' + calls");
    }
}
