/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/. */

package org.mozilla.javascript.tests.es6;

import org.junit.jupiter.api.Test;
import org.mozilla.javascript.testutils.Utils;

/** Computed keys in object literals are converted with ToPropertyKey. */
public class ComputedPropertyKeyTest {

    @Test
    public void symbolWrapperKey() {
        String script =
                "var s = Symbol('s');\n"
                        + "var o = { [Object(s)]: 1 };\n"
                        + "'' + o[s] + ' ' + Object.getOwnPropertySymbols(o).length"
                        + " + ' ' + Object.keys(o).length";
        Utils.assertWithAllModes_ES6("1 1 0", script);
    }

    @Test
    public void toPrimitiveReturningSymbol() {
        String script =
                "var s = Symbol('s');\n"
                        + "var k = { [Symbol.toPrimitive]() { return s; } };\n"
                        + "var o = { [k]: 2 };\n"
                        + "'' + o[s] + ' ' + Object.keys(o).length";
        Utils.assertWithAllModes_ES6("2 0", script);
    }

    @Test
    public void symbolWrapperKeyWithSpread() {
        String script =
                "var s = Symbol('s');\n"
                        + "var c = { ...{ [Object(s)]: 1, a: 2 } };\n"
                        + "'' + c[s] + ' ' + c.a + ' ' + Object.keys(c)";
        Utils.assertWithAllModes_ES6("1 2 a", script);
    }

    @Test
    public void symbolWrapperKeyIgnoredByForInAndJson() {
        String script =
                "var s = Symbol('s');\n"
                        + "var o = { [Object(s)]: 1, b: 2 };\n"
                        + "var k = [];\n"
                        + "for (var x in o) k.push(x);\n"
                        + "k.join() + ' ' + JSON.stringify(o)";
        Utils.assertWithAllModes_ES6("b {\"b\":2}", script);
    }

    @Test
    public void primitiveKeys() {
        String script =
                "var o = { [1.5]: 1, [2]: 2, [true]: 3, [null]: 4, [undefined]: 5, ['x']: 6 };\n"
                        + "Object.keys(o).join()";
        Utils.assertWithAllModes_ES6("2,1.5,true,null,undefined,x", script);
    }

    @Test
    public void toStringCalledOnce() {
        String script =
                "var n = 0;\n"
                        + "var k = { toString() { n++; return 'k'; } };\n"
                        + "var o = { [k]: 1 };\n"
                        + "'' + o.k + ' ' + n";
        Utils.assertWithAllModes_ES6("1 1", script);
    }
}
