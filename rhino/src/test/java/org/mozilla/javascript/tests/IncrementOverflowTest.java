/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/. */

package org.mozilla.javascript.tests;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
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

    /** Prefix and postfix ++ and -- with everything they can be applied to. */
    @ParameterizedTest
    @CsvSource(
            delimiter = '|',
            value = {
                "t | var t = START; return [OP, t];",
                "t | let t = START; return [OP, t];",
                "t | var t = START; function f() { return [OP, t]; } return f();",
                "t | var t = START; with ({}) { return [OP, t]; }",
                "t | var o = { t: START }; with (o) { return [OP, t]; }",
                "globalT | globalT = START; return [OP, globalT];",
                "o.t | var o = { t: START }; return [OP, o.t];",
                "o.t | var v = START, o = { get t() { return v; }, set t(x) { v = x; } }; return [OP, v];",
                "o[0] | var o = [START]; return [OP, o[0]];",
                "o[k] | var o = { t: START }, k = 't'; return [OP, o.t];",
                "super.t | var o = { f() { return [OP, this.t]; } }; Object.setPrototypeOf(o, { t: START }); return o.f();",
                "super[k] | var o = { f(k) { return [OP, this.t]; } }; Object.setPrototypeOf(o, { t: START }); return o.f('t');",
            })
    void allTargets(String target, String body) {
        check(body, "2147483647", "++" + target, "2147483648,2147483648");
        check(body, "2147483647", target + "++", "2147483647,2147483648");
        check(body, "-2147483648", "--" + target, "-2147483649,-2147483649");
        check(body, "-2147483648", target + "--", "-2147483648,-2147483649");
    }

    private static void check(String body, String start, String op, String expected) {
        String script =
                "(function() { " + body.replace("START", start).replace("OP", op) + " })().join()";
        Utils.assertWithAllModes_ES6(script, expected, script);
    }

    @Test
    void integerResult() {
        Utils.assertWithAllModes_ES6(
                "2147483648,-2147483649",
                "var o = { a: 2147483647 | 0, b: -2147483648 | 0 };\n" + "[++o.a, --o.b].join()");
    }
}
