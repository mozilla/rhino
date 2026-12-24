/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/. */

package org.mozilla.javascript.tests.es6;

import org.junit.jupiter.api.Test;
import org.mozilla.javascript.testutils.Utils;

/**
 * Exceptions and generator.throw()/return() at yield expressions inside of call arguments, literals
 * and destructuring. All tests run in all modes (both interpreters and the class compiler); the
 * class compiler saves and restores the operand stack at each yield.
 */
public class YieldExpressionErrorHandlingTest {

    // --- generator.throw() at a yield in an argument

    @Test
    public void throwCaughtThenContinue() {
        String code =
                "function f(a) { return a; }\n"
                        + "function* g() {\n"
                        + "  var r;\n"
                        + "  try { r = f(yield 1); } catch (e) { r = 'c' + e; }\n"
                        + "  yield r;\n"
                        + "  return 'end';\n"
                        + "}\n"
                        + "var it = g(); it.next();\n"
                        + "var a = it.throw('E').value;\n"
                        + "a + ' ' + it.next().value + ' ' + it.next().done;";
        Utils.assertWithAllModes_ES6("cE end true", code);
    }

    @Test
    public void throwUncaughtPropagatesAndClosesGenerator() {
        String code =
                "function f(a) { return a; }\n"
                        + "function* g() { return f(yield 1); }\n"
                        + "var it = g(); it.next();\n"
                        + "var r;\n"
                        + "try { it.throw(new TypeError('T')); }\n"
                        + "catch (e) { r = e.name + ':' + e.message; }\n"
                        + "var n = it.next();\n"
                        + "r + ' ' + n.done + ' ' + n.value;";
        Utils.assertWithAllModes_ES6("TypeError:T true undefined", code);
    }

    @Test
    public void throwIntoNestedCallArgument() {
        String code =
                "function* g() {\n"
                        + "  var o = { m: function (a) { return a; } };\n"
                        + "  try { return o?.m(o.m(yield 1)); } catch (e) { return 'c ' + e; }\n"
                        + "}\n"
                        + "var it = g(); it.next();\n"
                        + "it.throw('T').value;";
        Utils.assertWithAllModes_ES6("c T", code);
    }

    @Test
    public void throwIntoConstructorArgument() {
        String code =
                "function C(a) { this.a = a; }\n"
                        + "function* g() {\n"
                        + "  try { return new C(yield 1).a; } catch (e) { return 'c' + e; }\n"
                        + "}\n"
                        + "var it = g(); it.next();\n"
                        + "it.throw('N').value;";
        Utils.assertWithAllModes_ES6("cN", code);
    }

    @Test
    public void throwIntoComputedKeyInArgument() {
        String code =
                "function f(o) { return JSON.stringify(o); }\n"
                        + "function* g() {\n"
                        + "  try { return f({ [yield 1]: 2 }); } catch (e) { return 'c' + e; }\n"
                        + "}\n"
                        + "var it = g(); it.next();\n"
                        + "it.throw('K').value;";
        Utils.assertWithAllModes_ES6("cK", code);
    }

    @Test
    public void throwIntoArraySpread() {
        String code =
                "function* g() {\n"
                        + "  try { return [0, ...(yield 1)]; } catch (e) { return 'c' + e; }\n"
                        + "}\n"
                        + "var it = g(); it.next();\n"
                        + "it.throw('S').value;";
        Utils.assertWithAllModes_ES6("cS", code);
    }

    @Test
    public void throwInEveryOtherLoopIteration() {
        String code =
                "function f(a, b) { return a + b; }\n"
                        + "function* g() {\n"
                        + "  var r = [];\n"
                        + "  for (var i = 0; i < 3; i++) {\n"
                        + "    try { r.push(f(i, yield i)); } catch (e) { r.push('c' + e); }\n"
                        + "  }\n"
                        + "  return r.join();\n"
                        + "}\n"
                        + "var it = g(); it.next(); it.next(10); it.throw('X');\n"
                        + "it.next(30).value;";
        Utils.assertWithAllModes_ES6("10,cX,32", code);
    }

    @Test
    public void catchYieldsAgain() {
        String code =
                "function f(a) { return a; }\n"
                        + "function h(a) { if (a === 'boom') throw 'B'; return a; }\n"
                        + "function* g() {\n"
                        + "  try { return f(h(yield 1)); }\n"
                        + "  catch (e) { var x = yield 'c' + e; return 'after ' + x; }\n"
                        + "}\n"
                        + "var it = g(); it.next();\n"
                        + "var a = it.next('boom').value;\n"
                        + "a + ' ' + it.next('z').value;";
        Utils.assertWithAllModes_ES6("cB after z", code);
    }

    @Test
    public void finallyRunsOnThrowAtArgument() {
        String code =
                "var log = [];\n"
                        + "function f(a) { return a; }\n"
                        + "function* g() {\n"
                        + "  try { f(yield 1); } finally { log.push('fin'); }\n"
                        + "}\n"
                        + "var it = g(); it.next();\n"
                        + "try { it.throw('E'); } catch (e) { log.push('caught ' + e); }\n"
                        + "log.join();";
        Utils.assertWithAllModes_ES6("fin,caught E", code);
    }

    @Test
    public void thrownObjectIsPreserved() {
        String code =
                "var obj = { x: 1 };\n"
                        + "function f(a) { return a; }\n"
                        + "function* g() {\n"
                        + "  try { f(yield 1); } catch (e) { return e === obj; }\n"
                        + "}\n"
                        + "var it = g(); it.next();\n"
                        + "String(it.throw(obj).value);";
        Utils.assertWithAllModes_ES6("true", code);
    }

    @Test
    public void throwBeforeStart() {
        String code =
                "var log = [];\n"
                        + "function f(a) { return a; }\n"
                        + "function* g() { log.push('started'); return f(yield 1); }\n"
                        + "var it = g();\n"
                        + "var r;\n"
                        + "try { it.throw('early'); } catch (e) { r = 'thrown ' + e; }\n"
                        + "r + ' ' + log.length + ' ' + it.next().done;";
        Utils.assertWithAllModes_ES6("thrown early 0 true", code);
    }

    @Test
    public void throwAfterDone() {
        String code =
                "function f(a) { return a; }\n"
                        + "function* g() { return f(yield 1); }\n"
                        + "var it = g(); it.next(); it.next('a');\n"
                        + "var r;\n"
                        + "try { it.throw('late'); } catch (e) { r = 'thrown ' + e; }\n"
                        + "r;";
        Utils.assertWithAllModes_ES6("thrown late", code);
    }

    // --- generator.return() at a yield in an argument

    @Test
    public void returnRunsFinally() {
        String code =
                "var log = [];\n"
                        + "function f(a) { log.push('f'); return a; }\n"
                        + "function* g() {\n"
                        + "  try { f(yield 1); } finally { log.push('fin'); }\n"
                        + "}\n"
                        + "var it = g(); it.next();\n"
                        + "var r = it.return('R');\n"
                        + "r.value + ' ' + r.done + ' ' + log.join();";
        Utils.assertWithAllModes_ES6("R true fin", code);
    }

    @Test
    public void returnSkipsCatch() {
        String code =
                "var log = [];\n"
                        + "function f(a) { return a; }\n"
                        + "function* g() {\n"
                        + "  try { f(f(yield 1)); }\n"
                        + "  catch (e) { log.push('catch'); }\n"
                        + "  finally { log.push('fin'); }\n"
                        + "}\n"
                        + "var it = g(); it.next();\n"
                        + "it.return('R').value + ' ' + log.join();";
        Utils.assertWithAllModes_ES6("R fin", code);
    }

    @Test
    public void returnDoesNotCallTheFunction() {
        String code =
                "var calls = 0;\n"
                        + "function f(a) { calls++; return a; }\n"
                        + "function* g() { return f(yield 1); }\n"
                        + "var it = g(); it.next();\n"
                        + "var r = it.return('R');\n"
                        + "r.value + ' ' + r.done + ' ' + calls;";
        Utils.assertWithAllModes_ES6("R true 0", code);
    }

    @Test
    public void returnBeforeStart() {
        String code =
                "function f(a) { return a; }\n"
                        + "function* g() { return f(yield 1); }\n"
                        + "var it = g();\n"
                        + "var r = it.return('R');\n"
                        + "r.value + ' ' + r.done + ' ' + it.next().done;";
        Utils.assertWithAllModes_ES6("R true true", code);
    }

    // --- exceptions thrown while evaluating the expression

    @Test
    public void functionThrowsAfterResume() {
        String code =
                "function f(a) { throw new RangeError('in f ' + a); }\n"
                        + "function* g() { return f(yield 1); }\n"
                        + "var it = g(); it.next();\n"
                        + "var r;\n"
                        + "try { it.next('x'); } catch (e) { r = e.name + ':' + e.message; }\n"
                        + "r + ' ' + it.next().done;";
        Utils.assertWithAllModes_ES6("RangeError:in f x true", code);
    }

    @Test
    public void laterArgumentThrowsAfterResume() {
        String code =
                "function f(a, b) { return a + b; }\n"
                        + "function bad() { throw new Error('bad'); }\n"
                        + "function* g() {\n"
                        + "  try { return f(yield 1, bad()); }\n"
                        + "  catch (e) { return 'c ' + e.message; }\n"
                        + "}\n"
                        + "var it = g(); it.next();\n"
                        + "it.next(1).value;";
        Utils.assertWithAllModes_ES6("c bad", code);
    }

    @Test
    public void calleeGetterThrowsBeforeYield() {
        String code =
                "var o = { get m() { throw new Error('getter'); } };\n"
                        + "function* g() { return o.m(yield 1); }\n"
                        + "var it = g();\n"
                        + "var r;\n"
                        + "try { it.next(); } catch (e) { r = e.message; }\n"
                        + "r + ' ' + it.next().done;";
        Utils.assertWithAllModes_ES6("getter true", code);
    }

    @Test
    public void notAFunctionAfterResume() {
        String code =
                "function* g() { var o = {}; return o.m(yield 1); }\n"
                        + "var it = g(); it.next();\n"
                        + "var r;\n"
                        + "try { it.next('x'); } catch (e) { r = e.name; }\n"
                        + "r;";
        Utils.assertWithAllModes_ES6("TypeError", code);
    }

    @Test
    public void notAFunctionVariableAfterResume() {
        String code =
                "function* g() { var nf = 1; return nf(yield 1); }\n"
                        + "var it = g(); it.next();\n"
                        + "var r;\n"
                        + "try { it.next('x'); } catch (e) { r = e.name; }\n"
                        + "r;";
        Utils.assertWithAllModes_ES6("TypeError", code);
    }

    @Test
    public void notAConstructorAfterResume() {
        String code =
                "function* g() { var o = { C: 1 }; return new o.C(yield 1); }\n"
                        + "var it = g(); it.next();\n"
                        + "var r;\n"
                        + "try { it.next('x'); } catch (e) { r = e.name; }\n"
                        + "r;";
        Utils.assertWithAllModes_ES6("TypeError", code);
    }

    @Test
    public void generatorRunningErrorFromArgument() {
        String code =
                "var it;\n"
                        + "function f(a, b) { return a; }\n"
                        + "function* g() { return f(yield 1, it.next()); }\n"
                        + "it = g(); it.next();\n"
                        + "var r;\n"
                        + "try { it.next('x'); } catch (e) { r = e.name; }\n"
                        + "r;";
        Utils.assertWithAllModes_ES6("TypeError", code);
    }

    @Test
    public void spreadSourceThrowsAfterResume() {
        String code =
                "function bad() { throw new Error('spread'); }\n"
                        + "function* g() { return { ...(yield 1), ...bad() }; }\n"
                        + "var it = g(); it.next();\n"
                        + "var r;\n"
                        + "try { it.next({ a: 1 }); } catch (e) { r = e.message; }\n"
                        + "r;";
        Utils.assertWithAllModes_ES6("spread", code);
    }

    @Test
    public void computedKeyValueThrowsAfterResume() {
        String code =
                "function bad() { throw new Error('key'); }\n"
                        + "function* g() { return { [yield 1]: bad() }; }\n"
                        + "var it = g(); it.next();\n"
                        + "var r;\n"
                        + "try { it.next('k'); } catch (e) { r = e.message; }\n"
                        + "r;";
        Utils.assertWithAllModes_ES6("key", code);
    }

    // --- yield* as argument

    @Test
    public void delegatedGeneratorThrows() {
        String code =
                "function* inner() { yield 'i'; throw new Error('inner'); }\n"
                        + "function f(a) { return a; }\n"
                        + "function* g() {\n"
                        + "  try { return f(yield* inner()); }\n"
                        + "  catch (e) { return 'c ' + e.message; }\n"
                        + "}\n"
                        + "var it = g(); it.next();\n"
                        + "it.next().value;";
        Utils.assertWithAllModes_ES6("c inner", code);
    }

    @Test
    public void throwIntoDelegatedGenerator() {
        String code =
                "function* inner() {\n"
                        + "  try { yield 'i'; } catch (e) { return 'inner caught ' + e; }\n"
                        + "}\n"
                        + "function f(a) { return 'f(' + a + ')'; }\n"
                        + "function* g() { return f(yield* inner()); }\n"
                        + "var it = g(); it.next();\n"
                        + "it.throw('T').value;";
        Utils.assertWithAllModes_ES6("f(inner caught T)", code);
    }

    // --- several generators

    @Test
    public void interleavedGenerators() {
        String code =
                "function f(a, b) { return a + b; }\n"
                        + "function* g(p) { return f(p, yield p); }\n"
                        + "var a = g('a'), b = g('b');\n"
                        + "a.next(); b.next();\n"
                        + "a.next('1').value + ' ' + b.next('2').value;";
        Utils.assertWithAllModes_ES6("a1 b2", code);
    }
}
