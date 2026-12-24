/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/. */

package org.mozilla.javascript.tests.es6;

import org.junit.jupiter.api.Test;
import org.mozilla.javascript.testutils.Utils;

/**
 * Functions that are close to (or beyond) the limits of a class file. The class compiler splits the
 * code or falls back to the interpreter, this must not be visible from the outside.
 */
public class LargeGeneratorTest {

    @Test
    public void yieldInComputedKeys() {
        // the class is generated a second time after exceeding the limits
        String code =
                "function* g() {\n"
                        + "  var r;\n"
                        + "  r = {['k' + (yield 1)]: 1};\n".repeat(400)
                        + "  return Object.keys(r).join();\n"
                        + "}\n"
                        + "var it = g();\n"
                        + "var count = -1;\n"
                        + "var r;\n"
                        + "do { r = it.next('Z'); count++; } while (!r.done);\n"
                        + "count + ' ' + r.value;";
        Utils.assertWithAllModes_ES6("400 kZ", code);
    }

    @Test
    public void yieldInNestedComputedKeys() {
        String code =
                "function* g() {\n"
                        + "  var r;\n"
                        + "  r = {a: {['k' + (yield 1)]: 1}, ...{['s' + (yield 2)]: 1}};\n"
                                .repeat(200)
                        + "  return JSON.stringify(r);\n"
                        + "}\n"
                        + "var it = g();\n"
                        + "var r;\n"
                        + "do { r = it.next('Z'); } while (!r.done);\n"
                        + "r.value;";
        Utils.assertWithAllModes_ES6("{\"a\":{\"kZ\":1},\"sZ\":1}", code);
    }

    @Test
    public void jumpBackToYieldAtBegin() {
        // resuming the generator jumps from the end of the code to the yield
        String code =
                "function* g() {\n"
                        + "  var x = 0;\n"
                        + "  { let a = 1; yield a; }\n"
                        + "  x = x + 1;\n".repeat(1500)
                        + "  return x;\n"
                        + "}\n"
                        + "var it = g();\n"
                        + "it.next().value + ' ' + it.next().value;";
        Utils.assertWithAllModes_ES6("1 1500", code);
    }

    @Test
    public void manyYields() {
        String code =
                "function* g() {\n"
                        + "  var x = 0;\n"
                        + "  x = x + (yield x);\n".repeat(1500)
                        + "  return x;\n"
                        + "}\n"
                        + "var it = g();\n"
                        + "it.next();\n"
                        + "var r;\n"
                        + "do { r = it.next(1); } while (!r.done);\n"
                        + "String(r.value);";
        Utils.assertWithAllModes_ES6("1500", code);
    }

    @Test
    public void manyTryFinallyBlocks() {
        String code =
                "function* g() {\n"
                        + "  var x = 0;\n"
                        + "  try { yield 1; } finally { x++; }\n".repeat(500)
                        + "  return x;\n"
                        + "}\n"
                        + "var r;\n"
                        + "var it = g();\n"
                        + "do { r = it.next(); } while (!r.done);\n"
                        + "String(r.value);";
        Utils.assertWithAllModes_ES6("500", code);
    }

    @Test
    public void manyObjectLiterals() {
        // every literal occupied a register, 'Program too complex (out of locals)'
        String code =
                "function f() {\n"
                        + "  var r = 0;\n"
                        + "  r = {a: 1, b: r}.a;\n".repeat(1200)
                        + "  return r;\n"
                        + "}\n"
                        + "String(f());";
        Utils.assertWithAllModes_ES6("1", code);
    }

    @Test
    public void manyObjectLiteralsInGenerator() {
        String code =
                "function* g() {\n"
                        + "  var r = 0;\n"
                        + "  r = {a: 1, b: r}.a;\n".repeat(1200)
                        + "  yield r;\n"
                        + "}\n"
                        + "String(g().next().value);";
        Utils.assertWithAllModes_ES6("1", code);
    }

    @Test
    public void jumpForwardOverLargeBlock() {
        String code =
                "function* g(b) {\n"
                        + "  var x = 0;\n"
                        + "  if (b) {\n"
                        + "    x = x + 1;\n".repeat(1500)
                        + "  }\n"
                        + "  yield x;\n"
                        + "}\n"
                        + "g(true).next().value + ' ' + g(false).next().value;";
        Utils.assertWithAllModes_ES6("1500 0", code);
    }
}
