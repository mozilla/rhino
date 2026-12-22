/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/. */

package org.mozilla.javascript.tests.es6;

import org.junit.jupiter.api.Test;
import org.mozilla.javascript.testutils.Utils;

/**
 * A return statement inside of a try statement with a finally block in a generator. The return
 * value has to be evaluated before the finally blocks run; a yield inside of the return value has
 * to work in all modes (the finally block ran twice in interpreted mode, the class compiler
 * failed).
 */
public class GeneratorReturnInTryFinallyTest {

    @Test
    public void returnYieldThenNext() {
        String code =
                "var log = [];\n"
                        + "function* g() {\n"
                        + "  try { return yield 2; } finally { log.push('fin'); }\n"
                        + "}\n"
                        + "var it = g();\n"
                        + "it.next();\n"
                        + "var r = it.next('v');\n"
                        + "r.value + ' ' + r.done + ' ' + log.join();";
        Utils.assertWithAllModes_ES6("v true fin", code);
    }

    @Test
    public void returnYieldThenReturn() {
        String code =
                "var log = [];\n"
                        + "function* g() {\n"
                        + "  try { return yield 2; } finally { log.push('fin'); }\n"
                        + "}\n"
                        + "var it = g();\n"
                        + "it.next();\n"
                        + "it.return('R').value + ' ' + log.join();";
        Utils.assertWithAllModes_ES6("R fin", code);
    }

    @Test
    public void returnYieldThenThrow() {
        String code =
                "var log = [];\n"
                        + "function* g() {\n"
                        + "  try { return yield 2; } finally { log.push('fin'); }\n"
                        + "}\n"
                        + "var it = g();\n"
                        + "it.next();\n"
                        + "try { it.throw('E'); } catch (e) { log.push('c' + e); }\n"
                        + "log.join();";
        Utils.assertWithAllModes_ES6("fin,cE", code);
    }

    @Test
    public void returnExpressionWithYieldThenReturn() {
        String code =
                "var log = [];\n"
                        + "function* g() {\n"
                        + "  try { return 1 + (yield 2); } finally { log.push('fin'); }\n"
                        + "}\n"
                        + "var it = g();\n"
                        + "it.next();\n"
                        + "it.return('R').value + ' ' + log.join();";
        Utils.assertWithAllModes_ES6("R fin", code);
    }

    @Test
    public void returnExpressionIsEvaluatedBeforeFinally() {
        String code =
                "var log = [];\n"
                        + "function* g() {\n"
                        + "  try { return (log.push('expr'), 'v'); } finally { log.push('fin'); }\n"
                        + "}\n"
                        + "g().next().value + ' ' + log.join();";
        Utils.assertWithAllModes_ES6("v expr,fin", code);
    }

    @Test
    public void returnValueIsNotChangedByFinally() {
        String code =
                "function* g() {\n"
                        + "  var x = 'outer';\n"
                        + "  try { return x; } finally { x = 'changed'; }\n"
                        + "}\n"
                        + "g().next().value;";
        Utils.assertWithAllModes_ES6("outer", code);
    }

    @Test
    public void returnValueWithYieldIsNotChangedByFinally() {
        String code =
                "function* g() {\n"
                        + "  var x;\n"
                        + "  try { x = 'a'; return x + (yield 1); } finally { x = 'changed'; }\n"
                        + "}\n"
                        + "var it = g();\n"
                        + "it.next();\n"
                        + "it.next('b').value;";
        Utils.assertWithAllModes_ES6("ab", code);
    }

    @Test
    public void finallyYieldsAfterReturn() {
        String code =
                "function* g() {\n"
                        + "  try { return 'v'; } finally { yield 'f'; }\n"
                        + "}\n"
                        + "var it = g();\n"
                        + "var a = it.next();\n"
                        + "var b = it.next();\n"
                        + "a.value + ' ' + a.done + ' ' + b.value + ' ' + b.done;";
        Utils.assertWithAllModes_ES6("f false v true", code);
    }

    @Test
    public void finallyYieldsAfterReturnYield() {
        String code =
                "function* g() {\n"
                        + "  try { return yield 1; } finally { yield 'f'; }\n"
                        + "}\n"
                        + "var it = g();\n"
                        + "it.next();\n"
                        + "var a = it.next('r');\n"
                        + "var b = it.next();\n"
                        + "a.value + ' ' + a.done + ' ' + b.value + ' ' + b.done;";
        Utils.assertWithAllModes_ES6("f false r true", code);
    }

    @Test
    public void nestedFinallyBlocks() {
        String code =
                "var log = [];\n"
                        + "function* g() {\n"
                        + "  try {\n"
                        + "    try { return (log.push('expr'), yield 1); }\n"
                        + "    finally { log.push('inner'); }\n"
                        + "  } finally { log.push('outer'); }\n"
                        + "}\n"
                        + "var it = g();\n"
                        + "it.next();\n"
                        + "log.push('resume');\n"
                        + "it.next('v').value + ' ' + log.join();";
        Utils.assertWithAllModes_ES6("v expr,resume,inner,outer", code);
    }

    @Test
    public void finallyReturnOverridesReturn() {
        String code =
                "function* g() {\n"
                        + "  try { return 'v'; } finally { return 'f'; }\n"
                        + "}\n"
                        + "g().next().value;";
        Utils.assertWithAllModes_ES6("f", code);
    }

    @Test
    public void finallyThrowsAfterReturn() {
        String code =
                "function* g() {\n"
                        + "  try { return 'v'; } finally { throw 'F'; }\n"
                        + "}\n"
                        + "var r;\n"
                        + "try { g().next(); } catch (e) { r = 'c' + e; }\n"
                        + "r;";
        Utils.assertWithAllModes_ES6("cF", code);
    }

    @Test
    public void returnInsideWithInsideTry() {
        String code =
                "function* g() {\n"
                        + "  var o = { a: 'wa' };\n"
                        + "  try {\n"
                        + "    with (o) { return a + (yield 1); }\n"
                        + "  } finally { }\n"
                        + "}\n"
                        + "var it = g();\n"
                        + "it.next();\n"
                        + "it.next('!').value;";
        Utils.assertWithAllModes_ES6("wa!", code);
    }

    @Test
    public void returnInsideIf() {
        String code =
                "var log = [];\n"
                        + "function* g(c) {\n"
                        + "  try { if (c) return 'i' + (yield 1); } finally { log.push('f'); }\n"
                        + "}\n"
                        + "var it = g(true);\n"
                        + "it.next();\n"
                        + "it.next('x').value + ' ' + log.join();";
        Utils.assertWithAllModes_ES6("ix f", code);
    }

    @Test
    public void returnInsideLoop() {
        String code =
                "var log = [];\n"
                        + "function* g() {\n"
                        + "  for (var i = 0; i < 3; i++) {\n"
                        + "    try { if (i == 1) return 'i' + (yield i); }\n"
                        + "    finally { log.push(i); }\n"
                        + "  }\n"
                        + "}\n"
                        + "var it = g();\n"
                        + "it.next();\n"
                        + "it.next('x').value + ' ' + log.join();";
        Utils.assertWithAllModes_ES6("ix 0,1", code);
    }

    @Test
    public void returnNumber() {
        String code =
                "function* g() {\n"
                        + "  try { var a = 2; return a * 21; } finally { }\n"
                        + "}\n"
                        + "String(g().next().value);";
        Utils.assertWithAllModes_ES6("42", code);
    }

    @Test
    public void returnInCatchWithFinally() {
        String code =
                "var log = [];\n"
                        + "function* g() {\n"
                        + "  try { throw 'E'; }\n"
                        + "  catch (e) { return e + (yield 1); }\n"
                        + "  finally { log.push('fin'); }\n"
                        + "}\n"
                        + "var it = g();\n"
                        + "it.next();\n"
                        + "it.next('!').value + ' ' + log.join();";
        Utils.assertWithAllModes_ES6("E! fin", code);
    }

    @Test
    public void returnYieldThenDone() {
        String code =
                "function* g() {\n"
                        + "  try { return yield 1; } finally { }\n"
                        + "}\n"
                        + "var it = g();\n"
                        + "it.next();\n"
                        + "var r = it.next('v');\n"
                        + "var n = it.next();\n"
                        + "r.value + ' ' + r.done + ' ' + n.done;";
        Utils.assertWithAllModes_ES6("v true true", code);
    }
}
