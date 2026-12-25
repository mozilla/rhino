/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/. */

package org.mozilla.javascript.tests;

import org.junit.jupiter.api.Test;
import org.mozilla.javascript.testutils.Utils;

class IncrementOverflowTest {
    @Test
    void variable() {
        Utils.assertWithAllModes_ES6(
                "2147483649,-2147483650",
                "var a = 2147483647, b = -2147483648;\n"
                        + "a++; ++a; b--; --b;\n"
                        + "[a, b].join()");
    }

    @Test
    void loopAcrossTheLimit() {
        Utils.assertWithAllModes_ES6(
                "2147483646,2147483647,2147483648",
                "var r = [];\n"
                        + "for (var i = 2147483646, n = 0; i < 2147483649 && n < 9; i++, n++) r.push(i);\n"
                        + "r.join()");
    }

    @Test
    void property() {
        Utils.assertWithAllModes_ES6(
                "2147483647,2147483648,-2147483649",
                "var o = { a: 2147483647, b: -2147483648 };\n" + "[o.a++, o.a, --o.b].join()");
    }

    @Test
    void element() {
        Utils.assertWithAllModes_ES6(
                "2147483648,2147483648", "var a = [2147483647];\n" + "[++a[0], a[0]].join()");
    }

    @Test
    void integerResult() {
        Utils.assertWithAllModes_ES6(
                "2147483648,-2147483649",
                "var o = { a: 2147483647 | 0, b: -2147483648 | 0 };\n" + "[++o.a, --o.b].join()");
    }
}
