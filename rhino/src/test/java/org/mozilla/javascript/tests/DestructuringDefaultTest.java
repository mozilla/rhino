/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/. */

package org.mozilla.javascript.tests;

import org.junit.jupiter.api.Test;
import org.mozilla.javascript.testutils.Utils;

class DestructuringDefaultTest {
    @Test
    void assignsVariableThatAlreadyHasAValue() {
        Utils.assertWithAllModes_ES6(
                "3,4,5",
                "let a = 1, b = 2, c = 5;\n"
                        + "({a = 0, x: b = 0} = {a: 3, x: 4});\n"
                        + "[a, b, c].join()");
    }

    @Test
    void assignsDefaultToVariableThatAlreadyHasAValue() {
        Utils.assertWithAllModes_ES6(
                "8,9",
                "let a = 1, b = 2;\n" + "({a = 8} = {});\n" + "[b = 9] = [];\n" + "[a, b].join()");
    }

    @Test
    void declaresNewValueInEachIteration() {
        Utils.assertWithAllModes_ES6(
                "1,2,0,4",
                "function f(list) {\n"
                        + "  var r = [];\n"
                        + "  for (const {a = 0} of list) r.push(a);\n"
                        + "  return r.join();\n"
                        + "}\n"
                        + "f([{a: 1}, {a: 2}, {}, {a: 4}])");
    }

    @Test
    void redeclaredVarIsAssigned() {
        Utils.assertWithAllModes_ES6(
                "2,3",
                "function f(a, b) {\n"
                        + "  var {a = 0} = {a: 2};\n"
                        + "  var [b = 0] = [3];\n"
                        + "  return [a, b].join();\n"
                        + "}\n"
                        + "f(7, 8)");
    }

    @Test
    void readsPropertyOnce() {
        Utils.assertWithAllModes_ES6(
                "1:v,1:w",
                "var n = 0, m = 0;\n"
                        + "var {a = 0} = {get a() { n++; return 'v'; }};\n"
                        + "var {b: [c] = []} = {get b() { m++; return ['w']; }};\n"
                        + "n + ':' + a + ',' + m + ':' + c");
    }

    @Test
    void defaultIsOnlyEvaluatedWhenNeeded() {
        Utils.assertWithAllModes_ES6(
                "0:1:null",
                "var n = 0;\n"
                        + "function d() { n++; return 5; }\n"
                        + "var {a = d(), b = d()} = {a: 1, b: null};\n"
                        + "n + ':' + a + ':' + b");
    }

    @Test
    void compilesPrimitiveSource() {
        Utils.assertWithAllModes_ES6(0, "function f() { let {a = 0} = 0; return a; }\n" + "f()");
    }
}
