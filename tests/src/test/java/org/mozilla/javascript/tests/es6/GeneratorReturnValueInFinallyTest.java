/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/. */

package org.mozilla.javascript.tests.es6;

import org.junit.jupiter.api.Test;
import org.mozilla.javascript.testutils.Utils;

/**
 * The return value of a generator is evaluated before the finally blocks run and has to survive
 * everything the finally blocks are doing (nested try statements, loops, other return statements,
 * yields).
 */
public class GeneratorReturnValueInFinallyTest {

    @Test
    public void tryCatchInFinally() {
        String code =
                "function* g() {\n"
                        + "  try { return 5; } finally { try { nope(); } catch (e) { } }\n"
                        + "}\n"
                        + "String(g().next().value);";
        Utils.assertWithAllModes_ES6("5", code);
    }

    @Test
    public void forInInFinally() {
        String code =
                "function* g() {\n"
                        + "  try { return 5; } finally { for (var k in {a: 1}) { } }\n"
                        + "}\n"
                        + "String(g().next().value);";
        Utils.assertWithAllModes_ES6("5", code);
    }

    @Test
    public void forOfInFinally() {
        String code =
                "function* g() {\n"
                        + "  try { return 5; } finally { for (var k of [1, 2]) { } }\n"
                        + "}\n"
                        + "String(g().next().value);";
        Utils.assertWithAllModes_ES6("5", code);
    }

    @Test
    public void switchWithTryInFinally() {
        String code =
                "function* g() {\n"
                        + "  try {\n"
                        + "    return 'v';\n"
                        + "  } finally {\n"
                        + "    switch (2) { case 2: try { throw 1; } catch (e) { } }\n"
                        + "  }\n"
                        + "}\n"
                        + "String(g().next().value);";
        Utils.assertWithAllModes_ES6("v", code);
    }

    @Test
    public void tryFinallyInFinally() {
        String code =
                "var log = [];\n"
                        + "function* g() {\n"
                        + "  try {\n"
                        + "    return 'v';\n"
                        + "  } finally {\n"
                        + "    try { log.push(1); } finally { log.push(2); }\n"
                        + "  }\n"
                        + "}\n"
                        + "g().next().value + ' ' + log.join();";
        Utils.assertWithAllModes_ES6("v 1,2", code);
    }

    @Test
    public void returnNumberTryFinallyInFinally() {
        String code =
                "function* g() {\n"
                        + "  try {\n"
                        + "    return 1.5;\n"
                        + "  } finally {\n"
                        + "    try { yield 2; } finally { yield 4; }\n"
                        + "  }\n"
                        + "}\n"
                        + "var it = g();\n"
                        + "it.next();\n"
                        + "it.next();\n"
                        + "String(it.next().value);";
        Utils.assertWithAllModes_ES6("1.5", code);
    }

    @Test
    public void returnYieldTryCatchFinallyInFinally() {
        String code =
                "function* g() {\n"
                        + "  try {\n"
                        + "    return yield 1;\n"
                        + "  } finally {\n"
                        + "    try { yield 2; } catch (e) { yield 3; } finally { yield 4; }\n"
                        + "  }\n"
                        + "}\n"
                        + "var it = g();\n"
                        + "it.next();\n"
                        + "it.next('r');\n"
                        + "it.next();\n"
                        + "String(it.next().value);";
        Utils.assertWithAllModes_ES6("r", code);
    }

    @Test
    public void returnUndefinedTryCatchInFinally() {
        String code =
                "function* g() {\n"
                        + "  try {\n"
                        + "    return undefined;\n"
                        + "  } finally {\n"
                        + "    try { nope(); } catch (e) { }\n"
                        + "  }\n"
                        + "}\n"
                        + "var r = g().next();\n"
                        + "r.value + ' ' + r.done;";
        Utils.assertWithAllModes_ES6("undefined true", code);
    }

    @Test
    public void returnWithoutValueTryCatchInFinally() {
        String code =
                "function* g() {\n"
                        + "  try { return; } finally { try { nope(); } catch (e) { } }\n"
                        + "}\n"
                        + "var r = g().next();\n"
                        + "r.value + ' ' + r.done;";
        Utils.assertWithAllModes_ES6("undefined true", code);
    }

    @Test
    public void innerReturnCancelledByBreak() {
        String code =
                "function* g() {\n"
                        + "  try {\n"
                        + "    return 1;\n"
                        + "  } finally {\n"
                        + "    L: { try { return 2; } finally { break L; } }\n"
                        + "  }\n"
                        + "}\n"
                        + "String(g().next().value);";
        Utils.assertWithAllModes_ES6("1", code);
    }

    @Test
    public void innerReturnCancelledByBreakWithOuterFinally() {
        String code =
                "function* g() {\n"
                        + "  try {\n"
                        + "    try {\n"
                        + "      return 1;\n"
                        + "    } finally {\n"
                        + "      L: { try { return 2; } finally { break L; } }\n"
                        + "    }\n"
                        + "  } finally {\n"
                        + "    yield 9;\n"
                        + "  }\n"
                        + "}\n"
                        + "var it = g();\n"
                        + "it.next();\n"
                        + "String(it.next().value);";
        Utils.assertWithAllModes_ES6("1", code);
    }

    @Test
    public void returnCancelledByContinue() {
        String code =
                "function* g() {\n"
                        + "  for (var i = 0; i < 2; i++) {\n"
                        + "    try { return i; } finally { if (i == 0) continue; }\n"
                        + "  }\n"
                        + "}\n"
                        + "String(g().next().value);";
        Utils.assertWithAllModes_ES6("1", code);
    }

    @Test
    public void returnCancelledByBreak() {
        String code =
                "function* g() { L: { try { return 1; } finally { break L; } } }\n"
                        + "var r = g().next();\n"
                        + "r.value + ' ' + r.done;";
        Utils.assertWithAllModes_ES6("undefined true", code);
    }

    @Test
    public void innerReturnOverridesReturn() {
        String code =
                "function* g() {\n"
                        + "  try {\n"
                        + "    return 1;\n"
                        + "  } finally {\n"
                        + "    try { return 2; } finally { try { nope(); } catch (e) { } }\n"
                        + "  }\n"
                        + "}\n"
                        + "String(g().next().value);";
        Utils.assertWithAllModes_ES6("2", code);
    }

    @Test
    public void severalReturnsInOneTry() {
        String code =
                "function* g(x) {\n"
                        + "  try {\n"
                        + "    if (x == 1) return 'a';\n"
                        + "    if (x == 2) return 'b';\n"
                        + "    return 'c';\n"
                        + "  } finally {\n"
                        + "    try { yield x; } catch (e) { }\n"
                        + "  }\n"
                        + "}\n"
                        + "var log = [];\n"
                        + "for (var i = 1; i < 4; i++) {\n"
                        + "  var it = g(i);\n"
                        + "  it.next();\n"
                        + "  log.push(it.next().value);\n"
                        + "}\n"
                        + "log.join();";
        Utils.assertWithAllModes_ES6("a,b,c", code);
    }

    @Test
    public void returnInTryAndCatch() {
        String code =
                "function* g(x) {\n"
                        + "  try {\n"
                        + "    if (x) throw 'E';\n"
                        + "    return 'try';\n"
                        + "  } catch (e) {\n"
                        + "    return 'catch' + e;\n"
                        + "  } finally {\n"
                        + "    for (var k of [1]) yield k;\n"
                        + "  }\n"
                        + "}\n"
                        + "var log = [];\n"
                        + "for (var i = 0; i < 2; i++) {\n"
                        + "  var it = g(i);\n"
                        + "  it.next();\n"
                        + "  log.push(it.next().value);\n"
                        + "}\n"
                        + "log.join();";
        Utils.assertWithAllModes_ES6("try,catchE", code);
    }

    @Test
    public void returnThroughThreeFinallyBlocks() {
        String code =
                "function* g() {\n"
                        + "  try {\n"
                        + "    try {\n"
                        + "      try { return yield 'a'; } finally { yield 'b'; }\n"
                        + "    } finally {\n"
                        + "      try { yield 'c'; } catch (e) { }\n"
                        + "    }\n"
                        + "  } finally {\n"
                        + "    for (var k of ['d']) yield k;\n"
                        + "  }\n"
                        + "}\n"
                        + "var it = g();\n"
                        + "var log = [\n"
                        + "  it.next().value,\n"
                        + "  it.next('R').value,\n"
                        + "  it.next().value,\n"
                        + "  it.next().value\n"
                        + "];\n"
                        + "log.push(it.next().value);\n"
                        + "log.join();";
        Utils.assertWithAllModes_ES6("a,b,c,d,R", code);
    }

    @Test
    public void returnInsideBlockScopeWithOtherFinally() {
        String code =
                "function* g() {\n"
                        + "  try { yield 1; } finally { yield 2; }\n"
                        + "  { let a = 'A'; return a; }\n"
                        + "}\n"
                        + "var it = g();\n"
                        + "it.next();\n"
                        + "it.next();\n"
                        + "it.next().value;";
        Utils.assertWithAllModes_ES6("A", code);
    }

    @Test
    public void returnInsideWithWithOtherFinally() {
        String code =
                "function* g() {\n"
                        + "  try { } finally { yield 2; }\n"
                        + "  with ({q: 'Q'}) { return q; }\n"
                        + "}\n"
                        + "var it = g();\n"
                        + "it.next();\n"
                        + "it.next().value;";
        Utils.assertWithAllModes_ES6("Q", code);
    }

    @Test
    public void returnValueReadsBlockScope() {
        String code =
                "function* g() {\n"
                        + "  try { let a = 'A'; return a; } finally { let a = 'B'; yield a; }\n"
                        + "}\n"
                        + "var it = g();\n"
                        + "it.next().value + it.next().value;";
        Utils.assertWithAllModes_ES6("BA", code);
    }

    @Test
    public void throwIntoFinallyAfterReturn() {
        String code =
                "function* g() {\n"
                        + "  try {\n"
                        + "    return 5;\n"
                        + "  } finally {\n"
                        + "    try { yield 1; } catch (e) { yield 'c' + e; }\n"
                        + "  }\n"
                        + "}\n"
                        + "var it = g();\n"
                        + "it.next();\n"
                        + "it.throw('T').value + ' ' + it.next().value;";
        Utils.assertWithAllModes_ES6("cT 5", code);
    }

    @Test
    public void returnIntoFinallyAfterReturn() {
        String code =
                "function* g() {\n"
                        + "  try {\n"
                        + "    return 5;\n"
                        + "  } finally {\n"
                        + "    try { yield 1; } finally { yield 2; }\n"
                        + "  }\n"
                        + "}\n"
                        + "var it = g();\n"
                        + "it.next();\n"
                        + "it.return('R').value + ' ' + it.next().value;";
        Utils.assertWithAllModes_ES6("2 R", code);
    }

    @Test
    public void generatorReturnValueIsPassedByYieldStar() {
        String code =
                "function* h() {\n"
                        + "  try { return 'hv'; } finally { try { nope(); } catch (e) { } }\n"
                        + "}\n"
                        + "function* g() { return yield* h(); }\n"
                        + "g().next().value;";
        Utils.assertWithAllModes_ES6("hv", code);
    }
}
