/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/. */

package org.mozilla.javascript.tests.es6;

import org.junit.jupiter.api.Test;
import org.mozilla.javascript.testutils.Utils;

/**
 * {@code join} looks up a hole on the prototype chain, and toString of an element can change the
 * array while the join runs. See https://github.com/mozilla/rhino/issues/2692
 */
public class ArrayJoinHoleTest {

    @Test
    public void holeIsReadFromPrototype() {
        Utils.assertWithAllModes_ES6(
                "foo,bar,baz foo,bar,baz",
                "Array.prototype[1] = 'bar';\n"
                        + "var a = ['foo', , 'baz'];\n"
                        + "var r = a.join() + ' ' + a.toString();\n"
                        + "delete Array.prototype[1];\n"
                        + "r");
    }

    @Test
    public void toStringRedefinesLaterElement() {
        Utils.assertWithAllModes_ES6(
                "x,y",
                "var a = [{\n"
                        + "  toString: function () {\n"
                        + "    Object.defineProperty(a, '1', {\n"
                        + "      value: 'y', writable: true, enumerable: true, configurable: true\n"
                        + "    });\n"
                        + "    return 'x';\n"
                        + "  }\n"
                        + "}, 'b'];\n"
                        + "a.join()");
    }

    @Test
    public void toStringShrinksArray() {
        Utils.assertWithAllModes_ES6(
                "x,,",
                "var a = [{ toString: function () { a.length = 1; return 'x'; } }, 'b', 'c'];\n"
                        + "a.join()");
    }

    @Test
    public void lengthBeyondDenseStorage() {
        Utils.assertWithAllModes_ES6("1,2,,", "var a = [1, 2];\n" + "a.length = 4;\n" + "a.join()");
    }
}
