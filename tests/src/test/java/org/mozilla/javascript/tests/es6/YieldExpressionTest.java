/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/. */

package org.mozilla.javascript.tests.es6;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;
import org.mozilla.javascript.Context;
import org.mozilla.javascript.testutils.Utils;

/**
 * Since ES6 a yield expression is an AssignmentExpression; no parentheses are required. All tests
 * run in all modes (both interpreters and the class compiler).
 */
public class YieldExpressionTest {

    // --- yield as argument of a call

    @Test
    public void yieldAsArgument() {
        String code =
                "function f(a, b) { return a + '-' + b; }\n"
                        + "function* g() { return f(yield 1, 2); }\n"
                        + "var it = g(); it.next();\n"
                        + "it.next('x').value;";
        Utils.assertWithAllModes_ES6("x-2", code);
    }

    @Test
    public void yieldAsSecondArgument() {
        String code =
                "function f(a, b) { return a + '-' + b; }\n"
                        + "function* g() { return f(1, yield 2); }\n"
                        + "var it = g(); it.next();\n"
                        + "it.next('x').value;";
        Utils.assertWithAllModes_ES6("1-x", code);
    }

    @Test
    public void yieldAsOnlyArgument() {
        String code =
                "function f(a) { return 'got ' + a; }\n"
                        + "function* g() { return f(yield 1); }\n"
                        + "var it = g(); it.next();\n"
                        + "it.next('x').value;";
        Utils.assertWithAllModes_ES6("got x", code);
    }

    @Test
    public void parenthesizedYieldAsArgument() {
        // was already valid syntax, but failed in compiled mode
        String code =
                "function f(a, b) { return a + '-' + b; }\n"
                        + "function* g() { return f((yield 1), 2); }\n"
                        + "var it = g(); it.next();\n"
                        + "it.next('x').value;";
        Utils.assertWithAllModes_ES6("x-2", code);
    }

    @Test
    public void yieldsAsAllArgumentsOfTopLevelFunction() {
        // a call of a top-level function is optimized (direct call) in compiled mode
        String code =
                "function f(a, b, c, d) { return [a, b, c, d].join(); }\n"
                        + "function* g() { return f(1, yield 'a', 3, yield 'b'); }\n"
                        + "var it = g(); it.next(); it.next(2);\n"
                        + "it.next(4).value;";
        Utils.assertWithAllModes_ES6("1,2,3,4", code);
    }

    @Test
    public void yieldAsArgumentWithNumberArguments() {
        String code =
                "function add(a, b) { return a + b; }\n"
                        + "function* g() { var i = 1; return add(i + 1, yield i); }\n"
                        + "var it = g(); it.next();\n"
                        + "'' + it.next(40).value;";
        Utils.assertWithAllModes_ES6("42", code);
    }

    @Test
    public void yieldAsMethodArguments() {
        String code =
                "function* g() {\n"
                        + "  var o = { m: function(a, b) { return a + b; } };\n"
                        + "  return o.m(yield 1, yield 2);\n"
                        + "}\n"
                        + "var it = g(); it.next(); it.next(3);\n"
                        + "'' + it.next(4).value;";
        Utils.assertWithAllModes_ES6("7", code);
    }

    @Test
    public void yieldAsBuiltInMethodArgument() {
        String code =
                "function* g() { return 'abc'.indexOf(yield 1); }\n"
                        + "var it = g(); it.next();\n"
                        + "'' + it.next('c').value;";
        Utils.assertWithAllModes_ES6("2", code);
    }

    @Test
    public void yieldAsOptionalCallArgument() {
        String code =
                "function* g() {\n"
                        + "  var o = { m: function(a) { return 'm' + a; } };\n"
                        + "  return o?.m(yield 1) + o.m?.(yield 2);\n"
                        + "}\n"
                        + "var it = g(); it.next(); it.next('x');\n"
                        + "it.next('y').value;";
        Utils.assertWithAllModes_ES6("mxmy", code);
    }

    @Test
    public void yieldAsEvalArgument() {
        String code =
                "function* g() { var a = 5; return eval(yield 1); }\n"
                        + "var it = g(); it.next();\n"
                        + "'' + it.next('a * 2').value;";
        Utils.assertWithAllModes_ES6("10", code);
    }

    @Test
    public void yieldAsArgumentInsideWith() {
        String code =
                "function* g() {\n"
                        + "  var o = { m: function(x) { return 'w' + x; } };\n"
                        + "  with (o) { return m(yield 1); }\n"
                        + "}\n"
                        + "var it = g(); it.next();\n"
                        + "it.next('q').value;";
        Utils.assertWithAllModes_ES6("wq", code);
    }

    @Test
    public void yieldAsArgumentOfNestedCalls() {
        String code =
                "function f(a, b) { return '(' + a + ',' + b + ')'; }\n"
                        + "function* g() { return f(f(yield 1, 2), yield 3); }\n"
                        + "var it = g(); it.next(); it.next('a');\n"
                        + "it.next('b').value;";
        Utils.assertWithAllModes_ES6("((a,2),b)", code);
    }

    @Test
    public void yieldNestedInArgument() {
        String code =
                "function f(a) { return a.join('+'); }\n"
                        + "function* g() { return f([1, yield 2, 3]); }\n"
                        + "var it = g(); it.next();\n"
                        + "it.next(5).value;";
        Utils.assertWithAllModes_ES6("1+5+3", code);
    }

    @Test
    public void yieldAsArgumentInLoop() {
        String code =
                "function* g() {\n"
                        + "  var r = [];\n"
                        + "  for (var i = 0; i < 3; i++) r.push(yield i);\n"
                        + "  return r.join();\n"
                        + "}\n"
                        + "var it = g(); it.next(); it.next('a'); it.next('b');\n"
                        + "it.next('c').value;";
        Utils.assertWithAllModes_ES6("a,b,c", code);
    }

    @Test
    public void yieldAsCallee() {
        String code =
                "function* g() { return (yield 1)(yield 2); }\n"
                        + "var it = g(); it.next();\n"
                        + "it.next(function (a) { return 'called ' + a; });\n"
                        + "it.next('z').value;";
        Utils.assertWithAllModes_ES6("called z", code);
    }

    @Test
    public void yieldOperandIsCallWithYieldArgument() {
        String code =
                "function f(a) { return 'f' + a; }\n"
                        + "function* g() { var x = yield f(yield 1); return x; }\n"
                        + "var it = g();\n"
                        + "var res = '' + it.next().value;\n"
                        + "res += ' ' + it.next('a').value;\n"
                        + "res += ' ' + it.next('b').value;\n"
                        + "res;";
        Utils.assertWithAllModes_ES6("1 fa b", code);
    }

    @Test
    public void yieldStarAsArgument() {
        String code =
                "function* inner() { yield 1; return 'r'; }\n"
                        + "function f(a) { return a; }\n"
                        + "function* g() { return f(yield* inner()); }\n"
                        + "var it = g();\n"
                        + "var res = '' + it.next().value;\n"
                        + "res += ' ' + it.next().value;\n"
                        + "res;";
        Utils.assertWithAllModes_ES6("1 r", code);
    }

    @Test
    public void calleeAndPreviousArgumentsAreEvaluatedBeforeYield() {
        String code =
                "var log = [];\n"
                        + "var o = { get m() {\n"
                        + "  log.push('get'); return function (a, b) { return a + b; };\n"
                        + "} };\n"
                        + "function a1() { log.push('a1'); return 1; }\n"
                        + "function* g() { return o.m(a1(), yield 2); }\n"
                        + "var it = g(); it.next(); log.push('resume');\n"
                        + "it.next(5).value + ' ' + log.join();";
        Utils.assertWithAllModes_ES6("6 get,a1,resume", code);
    }

    @Test
    public void throwIntoYieldAsArgument() {
        String code =
                "function f(a) { return a; }\n"
                        + "function* g() {\n"
                        + "  try { return f(yield 1); } catch (e) { return 'caught ' + e; }\n"
                        + "}\n"
                        + "var it = g(); it.next();\n"
                        + "it.throw('E').value;";
        Utils.assertWithAllModes_ES6("caught E", code);
    }

    @Test
    public void returnAtYieldAsArgument() {
        String code =
                "var calls = 0;\n"
                        + "function f(a) { calls++; return a; }\n"
                        + "function* g() { return f(yield 1); }\n"
                        + "var it = g(); it.next();\n"
                        + "var r = it.return('R');\n"
                        + "r.value + ' ' + r.done + ' ' + calls;";
        Utils.assertWithAllModes_ES6("R true 0", code);
    }

    // --- yield as argument of new

    @Test
    public void yieldAsConstructorArgument() {
        String code =
                "function* g() { return new Array(yield 1, 9); }\n"
                        + "var it = g(); it.next();\n"
                        + "'' + it.next(5).value;";
        Utils.assertWithAllModes_ES6("5,9", code);
    }

    @Test
    public void parenthesizedYieldAsConstructorArgument() {
        // was already valid syntax, but failed in compiled mode
        String code =
                "function* g() { return new Array((yield 1), 9); }\n"
                        + "var it = g(); it.next();\n"
                        + "'' + it.next(5).value;";
        Utils.assertWithAllModes_ES6("5,9", code);
    }

    @Test
    public void yieldAsTopLevelConstructorArgument() {
        String code =
                "function C(a, b) { this.v = a + b; }\n"
                        + "function* g() { return new C(1, yield 1).v; }\n"
                        + "var it = g(); it.next();\n"
                        + "'' + it.next(2).value;";
        Utils.assertWithAllModes_ES6("3", code);
    }

    @Test
    public void yieldAsMemberConstructorArgument() {
        String code =
                "function* g() {\n"
                        + "  var o = { C: function (a) { this.v = a; } };\n"
                        + "  return new o.C(yield 1).v;\n"
                        + "}\n"
                        + "var it = g(); it.next();\n"
                        + "it.next('y').value;";
        Utils.assertWithAllModes_ES6("y", code);
    }

    // --- yield in literals

    @Test
    public void yieldInArrayLiteral() {
        String code =
                "function* g() { return [yield 1, yield 2]; }\n"
                        + "var it = g();\n"
                        + "var res = '' + it.next().value;\n"
                        + "res += ' ' + it.next('a').value;\n"
                        + "res += ' ' + it.next('b').value;\n"
                        + "res;";
        Utils.assertWithAllModes_ES6("1 2 a,b", code);
    }

    @Test
    public void yieldInArraySpread() {
        String code =
                "function* g() { return [0, ...yield 1, 9]; }\n"
                        + "var it = g(); it.next();\n"
                        + "'' + it.next([1, 2]).value;";
        Utils.assertWithAllModes_ES6("0,1,2,9", code);
    }

    @Test
    public void yieldInArrayLiteralWithSpread() {
        String code =
                "function* g() { var x = [1]; return [...x, yield 1, 3]; }\n"
                        + "var it = g(); it.next();\n"
                        + "'' + it.next(2).value;";
        Utils.assertWithAllModes_ES6("1,2,3", code);
    }

    @Test
    public void yieldInArraySpreadWithHoles() {
        String code =
                "function* g() { return [, ...(yield 1), , 4]; }\n"
                        + "var it = g(); it.next();\n"
                        + "var a = it.next([2]).value;\n"
                        + "a.length + ':' + a + ':' + (0 in a);";
        Utils.assertWithAllModes_ES6("4:,2,,4:false", code);
    }

    @Test
    public void yieldInObjectLiteralValue() {
        String code =
                "function* g() { return { a: yield 1, b: 2 }; }\n"
                        + "var it = g(); it.next();\n"
                        + "JSON.stringify(it.next('x').value);";
        Utils.assertWithAllModes_ES6("{\"a\":\"x\",\"b\":2}", code);
    }

    @Test
    public void yieldWithoutOperandInObjectLiteral() {
        String code =
                "function* g() { return { x: yield, y: 1 }; }\n"
                        + "var it = g(); it.next();\n"
                        + "JSON.stringify(it.next(4).value);";
        Utils.assertWithAllModes_ES6("{\"x\":4,\"y\":1}", code);
    }

    @Test
    public void yieldInObjectSpread() {
        String code =
                "function* g() { return { ...yield 1, y: 1 }; }\n"
                        + "var it = g(); it.next();\n"
                        + "JSON.stringify(it.next({ x: 42 }).value);";
        Utils.assertWithAllModes_ES6("{\"x\":42,\"y\":1}", code);
    }

    @Test
    public void yieldInObjectSpreadAfterProperty() {
        String code =
                "function* g() { return { a: 0, ...(yield 1) }; }\n"
                        + "var it = g(); it.next();\n"
                        + "JSON.stringify(it.next({ x: 42 }).value);";
        Utils.assertWithAllModes_ES6("{\"a\":0,\"x\":42}", code);
    }

    @Test
    public void yieldWithoutOperandInObjectSpread() {
        // same as test262 language/statements/generators/yield-spread-obj.js
        String code =
                "function* g() { yield { ...yield, y: 1, ...yield yield }; }\n"
                        + "var it = g();\n"
                        + "it.next(); it.next({ x: 42 }); it.next({ x: 'lol' });\n"
                        + "JSON.stringify(it.next({ y: 39 }).value);";
        Utils.assertWithAllModes_ES6("{\"x\":42,\"y\":39}", code);
    }

    @Test
    public void yieldStarInObjectSpread() {
        String code =
                "function* inner() { yield 1; return { r: 2 }; }\n"
                        + "function* g() { return { ...(yield* inner()) }; }\n"
                        + "var it = g(); it.next();\n"
                        + "JSON.stringify(it.next().value);";
        Utils.assertWithAllModes_ES6("{\"r\":2}", code);
    }

    @Test
    public void yieldInComputedKeyValueAndSpread() {
        String code =
                "function* g() { return { [yield 'k']: yield 'v', ...(yield 's') }; }\n"
                        + "var it = g(); it.next(); it.next('key'); it.next('val');\n"
                        + "JSON.stringify(it.next({ z: 1 }).value);";
        Utils.assertWithAllModes_ES6("{\"key\":\"val\",\"z\":1}", code);
    }

    @Test
    public void yieldInObjectSpreadAsArgument() {
        String code =
                "function f(o) { return JSON.stringify(o); }\n"
                        + "function* g() { return f({ ...(yield 1) }); }\n"
                        + "var it = g(); it.next();\n"
                        + "it.next({ q: 1 }).value;";
        Utils.assertWithAllModes_ES6("{\"q\":1}", code);
    }

    // --- computed keys are not children of the object literal node

    @Test
    public void yieldInComputedKeyAsArgument() {
        String code =
                "function f(o) { return JSON.stringify(o); }\n"
                        + "function* g() { return f({ [yield 1]: 2 }); }\n"
                        + "var it = g(); it.next();\n"
                        + "it.next('k').value;";
        Utils.assertWithAllModes_ES6("{\"k\":2}", code);
    }

    @Test
    public void yieldInComputedKeyAsSecondArgumentOfTopLevelFunction() {
        String code =
                "function f(a, o) { return a + JSON.stringify(o); }\n"
                        + "function* g() { return f(1, { [yield 1]: 2 }); }\n"
                        + "var it = g(); it.next();\n"
                        + "it.next('k').value;";
        Utils.assertWithAllModes_ES6("1{\"k\":2}", code);
    }

    @Test
    public void yieldInComputedKeyAsMethodArgument() {
        String code =
                "function* g() {\n"
                        + "  var o = { m: function (x) { return JSON.stringify(x); } };\n"
                        + "  return o.m({ [yield 1]: 2 });\n"
                        + "}\n"
                        + "var it = g(); it.next();\n"
                        + "it.next('k').value;";
        Utils.assertWithAllModes_ES6("{\"k\":2}", code);
    }

    @Test
    public void yieldInComputedKeyAsConstructorArgument() {
        String code =
                "function C(o) { this.s = JSON.stringify(o); }\n"
                        + "function* g() { return new C({ [yield 1]: 2 }).s; }\n"
                        + "var it = g(); it.next();\n"
                        + "it.next('k').value;";
        Utils.assertWithAllModes_ES6("{\"k\":2}", code);
    }

    @Test
    public void callWithYieldArgumentInComputedKey() {
        String code =
                "function f(a) { return 'p' + a; }\n"
                        + "function* g() { return JSON.stringify({ [f(yield 1)]: 2 }); }\n"
                        + "var it = g(); it.next();\n"
                        + "it.next('k').value;";
        Utils.assertWithAllModes_ES6("{\"pk\":2}", code);
    }

    // --- evaluation order with nested yields

    @Test
    public void nestedYieldInOperandKeepsEvaluationOrder() {
        String code =
                "var log = [];\n"
                        + "function a() { log.push('a'); return 1; }\n"
                        + "function f(x, y) { return x + y; }\n"
                        + "function* g() { yield f(a(), yield 'inner'); }\n"
                        + "var it = g();\n"
                        + "var r = it.next().value;\n"
                        + "log.push('resume');\n"
                        + "r + ' ' + it.next(5).value + ' ' + log.join();";
        Utils.assertWithAllModes_ES6("inner 6 a,resume", code);
    }

    @Test
    public void nestedYieldInArrayOperandKeepsEvaluationOrder() {
        String code =
                "var log = [];\n"
                        + "function a() { log.push('a'); return 1; }\n"
                        + "function* g() { yield [a(), yield 'inner']; }\n"
                        + "var it = g();\n"
                        + "var r = it.next().value;\n"
                        + "log.push('resume');\n"
                        + "r + ' ' + it.next(5).value + ' ' + log.join();";
        Utils.assertWithAllModes_ES6("inner 1,5 a,resume", code);
    }

    @Test
    public void nestedYieldDoesNotDefineVariables() {
        // the class compiler used to store the result of a nested yield in a variable
        String code =
                "function* g() {\n"
                        + "  var r = yield [yield 1];\n"
                        + "  return eval('typeof __nested__yield__0');\n"
                        + "}\n"
                        + "var it = g(); it.next(); it.next('a');\n"
                        + "it.next('b').value;";
        Utils.assertWithAllModes_ES6("undefined", code);
    }

    @Test
    public void nestedYieldsInDeepOperand() {
        String code =
                "function f(a, b, c) { return JSON.stringify([a, b, c]); }\n"
                        + "function* g() {\n"
                        + "  return f(yield 'a', [1, { c: yield 'b' }], `t${yield 'c'}`);\n"
                        + "}\n"
                        + "var it = g(); it.next(); it.next(1); it.next(2);\n"
                        + "it.next(3).value;";
        Utils.assertWithAllModes_ES6("[1,[1,{\"c\":2}],\"t3\"]", code);
    }

    // --- destructuring with a yield

    @Test
    public void varObjectDestructuringFromYield() {
        String code =
                "function* g() { var { a, b } = yield 1; return a + b; }\n"
                        + "var it = g(); it.next();\n"
                        + "'' + it.next({ a: 1, b: 2 }).value;";
        Utils.assertWithAllModes_ES6("3", code);
    }

    @Test
    public void varArrayDestructuringFromYield() {
        String code =
                "function* g() { var [a, b] = yield 1; return a + b; }\n"
                        + "var it = g(); it.next();\n"
                        + "'' + it.next([1, 2]).value;";
        Utils.assertWithAllModes_ES6("3", code);
    }

    @Test
    public void letObjectDestructuringFromYield() {
        String code =
                "function* g() { let { a, b } = yield 1; return a + b; }\n"
                        + "var it = g(); it.next();\n"
                        + "'' + it.next({ a: 1, b: 2 }).value;";
        Utils.assertWithAllModes_ES6("3", code);
    }

    @Test
    public void constArrayDestructuringFromYield() {
        String code =
                "function* g() { const [a, b] = yield 1; return a + b; }\n"
                        + "var it = g(); it.next();\n"
                        + "'' + it.next([1, 2]).value;";
        Utils.assertWithAllModes_ES6("3", code);
    }

    @Test
    public void objectRestDestructuringFromYield() {
        String code =
                "function* g() { var { a, ...r } = yield 1; return a + JSON.stringify(r); }\n"
                        + "var it = g(); it.next();\n"
                        + "it.next({ a: 1, b: 2 }).value;";
        Utils.assertWithAllModes_ES6("1{\"b\":2}", code);
    }

    @Test
    public void objectRestDestructuringWithYieldInComputedKey() {
        String code =
                "function* g() {\n"
                        + "  var { [yield 1]: a, ...r } = { k: 1, z: 2 };\n"
                        + "  return a + JSON.stringify(r);\n"
                        + "}\n"
                        + "var it = g(); it.next();\n"
                        + "it.next('k').value;";
        Utils.assertWithAllModes_ES6("1{\"z\":2}", code);
    }

    @Test
    public void destructuringAssignmentFromYield() {
        String code =
                "function* g() { var a, b; ({ a, b } = yield 1); return a + b; }\n"
                        + "var it = g(); it.next();\n"
                        + "'' + it.next({ a: 1, b: 2 }).value;";
        Utils.assertWithAllModes_ES6("3", code);
    }

    @Test
    public void destructuringDefaultAndInitializerYield() {
        String code =
                "function* g() { var { a = yield 'd', b } = yield 1; return a + b; }\n"
                        + "var it = g(); it.next(); it.next({ b: 2 });\n"
                        + "'' + it.next(1).value;";
        Utils.assertWithAllModes_ES6("3", code);
    }

    @Test
    public void destructuringFromYieldInLoop() {
        String code =
                "function* g() {\n"
                        + "  var s = 0;\n"
                        + "  for (var i = 0; i < 2; i++) { var [x] = yield i; s += x; }\n"
                        + "  return s;\n"
                        + "}\n"
                        + "var it = g(); it.next(); it.next([10]);\n"
                        + "'' + it.next([20]).value;";
        Utils.assertWithAllModes_ES6("30", code);
    }

    @Test
    public void destructuringFromYieldThrow() {
        String code =
                "function* g() {\n"
                        + "  try { var { a } = yield 1; return a; } catch (e) { return 'c' + e; }\n"
                        + "}\n"
                        + "var it = g(); it.next();\n"
                        + "it.throw('D').value;";
        Utils.assertWithAllModes_ES6("cD", code);
    }

    // --- yield operand and comma expressions

    @Test
    public void yieldOperandIsAssignmentExpression() {
        String code =
                "function* g() { var x = (yield 1, 7); return x; }\n"
                        + "var it = g();\n"
                        + "var res = '' + it.next().value;\n"
                        + "res += ' ' + it.next('a').value;\n"
                        + "res;";
        Utils.assertWithAllModes_ES6("1 7", code);
    }

    @Test
    public void yieldOperandIsConditionalExpression() {
        String code = "function* g() { yield false ? 'a' : 'b'; }\n" + "g().next().value;";
        Utils.assertWithAllModes_ES6("b", code);
    }

    @Test
    public void yieldInCommaExpression() {
        String code =
                "function* g() { var x = (0, yield 1); return x; }\n"
                        + "var it = g();\n"
                        + "var res = '' + it.next().value;\n"
                        + "res += ' ' + it.next('a').value;\n"
                        + "res;";
        Utils.assertWithAllModes_ES6("1 a", code);
    }

    @Test
    public void yieldWithoutOperandBeforeComma() {
        String code =
                "function* g() { var x = yield, y = 2; return x + '-' + y; }\n"
                        + "var it = g();\n"
                        + "var res = '' + it.next().value;\n"
                        + "res += ' ' + it.next('a').value;\n"
                        + "res;";
        Utils.assertWithAllModes_ES6("undefined a-2", code);
    }

    @Test
    public void yieldStatementCommaExpression() {
        String code =
                "function* g() { yield 1, yield 2; }\n"
                        + "var it = g();\n"
                        + "var res = '' + it.next().value;\n"
                        + "res += ' ' + it.next().value;\n"
                        + "res += ' ' + it.next().done;\n"
                        + "res;";
        Utils.assertWithAllModes_ES6("1 2 true", code);
    }

    @Test
    public void yieldStatementWithoutOperandBeforeComma() {
        String code =
                "function* g() { yield, yield; }\n"
                        + "var it = g();\n"
                        + "var res = '' + it.next().done;\n"
                        + "res += ' ' + it.next().done;\n"
                        + "res += ' ' + it.next().done;\n"
                        + "res;";
        Utils.assertWithAllModes_ES6("false false true", code);
    }

    @Test
    public void yieldWithoutOperandInConditional() {
        String code =
                "function* g() { return true ? yield : 0; }\n"
                        + "var it = g();\n"
                        + "var res = '' + it.next().value;\n"
                        + "res += ' ' + it.next('a').value;\n"
                        + "res;";
        Utils.assertWithAllModes_ES6("undefined a", code);
    }

    @Test
    public void yieldWithOperandInConditional() {
        String code =
                "function* g() { return false ? 0 : yield 3; }\n"
                        + "var it = g();\n"
                        + "var res = '' + it.next().value;\n"
                        + "res += ' ' + it.next('a').value;\n"
                        + "res;";
        Utils.assertWithAllModes_ES6("3 a", code);
    }

    @Test
    public void yieldWithoutOperandBeforeNewline() {
        String code =
                "function* g() { var x = yield\n1; return x; }\n"
                        + "var it = g();\n"
                        + "var res = '' + it.next().value;\n"
                        + "res += ' ' + it.next('a').value;\n"
                        + "res;";
        Utils.assertWithAllModes_ES6("undefined a", code);
    }

    @Test
    public void yieldYield() {
        String code =
                "function* g() { return yield yield 1; }\n"
                        + "var it = g();\n"
                        + "var res = '' + it.next().value;\n"
                        + "res += ' ' + it.next('a').value;\n"
                        + "res += ' ' + it.next('b').value;\n"
                        + "res;";
        Utils.assertWithAllModes_ES6("1 a b", code);
    }

    // --- yield*

    @Test
    public void yieldStarOperandOnNextLine() {
        // 'yield [no LineTerminator here] *', but the operand may start on the next line
        String code =
                "function* inner() { yield 'i1'; yield 'i2'; }\n"
                        + "function* g() {\n"
                        + "  yield*\n"
                        + "  inner();\n"
                        + "}\n"
                        + "var r = [];\n"
                        + "for (var v of g()) r.push(v);\n"
                        + "r.join();";
        Utils.assertWithAllModes_ES6("i1,i2", code);
    }

    @Test
    public void yieldStarRequiresOperand() {
        Utils.assertEvaluatorExceptionES6("syntax error", "function* g() { yield*; }");
    }

    @Test
    public void yieldStarRequiresOperandBeforeComma() {
        Utils.assertEvaluatorExceptionES6("syntax error", "function* g() { yield*, 1; }");
    }

    @Test
    public void yieldStarRequiresOperandBeforeParen() {
        Utils.assertEvaluatorExceptionES6("syntax error", "function* g() { f(yield*); }");
    }

    @Test
    public void yieldStarRequiresOperandBeforeBrace() {
        Utils.assertEvaluatorExceptionES6("syntax error", "function* g() { yield* }");
    }

    @Test
    public void starOnNextLineIsNotYieldStar() {
        // 'yield' without operand, followed by '* 1'
        Utils.assertEvaluatorExceptionES6("syntax error", "function* g() { yield\n* 1; }");
    }

    @Test
    public void yieldAsReferenceCallArgument() {
        String code =
                "function f() { return 1; }\n"
                        + "function* g() { try { f(yield 1) = 2; } catch (e) { yield e.name; } }\n"
                        + "var it = g();\n"
                        + "it.next();\n"
                        + "it.next('x').value;";
        Utils.assertWithAllModes_ES6("ReferenceError", code);
    }

    @Test
    public void yieldAsNewEvalArgument() {
        String code =
                "function* g() { try { new eval(yield 1); } catch (e) { yield e.name; } }\n"
                        + "var it = g();\n"
                        + "it.next();\n"
                        + "it.next('x').value;";
        Utils.assertWithAllModes_ES6("TypeError", code);
    }

    @Test
    public void yieldAsOptionalEvalArgument() {
        String code =
                "function* g() { return eval?.(yield 1); }\n"
                        + "var it = g();\n"
                        + "it.next();\n"
                        + "String(it.next('1 + 1').value);";
        Utils.assertWithAllModes_ES6("2", code);
    }

    @Test
    public void yieldInArraySpreadKeepsHoles() {
        String code =
                "function* g() { return [1, , ...(yield 1), , 2, ...(yield 2), , ]; }\n"
                        + "var it = g();\n"
                        + "it.next();\n"
                        + "it.next('ab');\n"
                        + "var r = it.next(['c']).value;\n"
                        + "var s = r.length + ':';\n"
                        + "for (var i = 0; i < r.length; i++) s += (i in r) ? r[i] : '-';\n"
                        + "s;";
        Utils.assertWithAllModes_ES6("8:1-ab-2c-", code);
    }

    // --- language versions before ES6 are not changed

    @Test
    public void yieldAsArgumentLegacy() {
        Utils.assertEvaluatorException_1_8(
                "yield expression must be parenthesized", "function g() { f(yield 1, 2); }");
    }

    @Test
    public void yieldInCommaExpressionLegacy() {
        Utils.assertEvaluatorException_1_8(
                "yield expression must be parenthesized", "function g() { yield 1, yield 2; }");
    }

    @Test
    public void yieldOperandIsExpressionLegacy() {
        String code =
                "function g() { var x = (yield 1, 2); yield x; }\n"
                        + "var it = g(); it.next();\n"
                        + "it.send('a');";
        Utils.assertWithAllModes_1_8("a", code);
    }

    @Test
    public void parenthesizedYieldAsArgumentLegacy() {
        // failed in compiled mode
        String code =
                "function f(a, b) { return a + '-' + b; }\n"
                        + "function g() { var r = f((yield 1), 2); yield r; }\n"
                        + "var it = g(); it.next();\n"
                        + "it.send('x');";
        Utils.assertWithAllModes_1_8("x-2", code);
    }

    @Test
    public void parenthesizedYieldAsConstructorArgumentLegacy() {
        // failed in compiled mode
        String code =
                "function g() { var a = new Array((yield 1), 9); yield String(a); }\n"
                        + "var it = g(); it.next();\n"
                        + "it.send(5);";
        Utils.assertWithAllModes_1_8("5,9", code);
    }

    @Test
    public void yieldWhileClosingLegacy() {
        // legacy generators must not yield during close(); not detected by the class compiler
        String code =
                "function g() { try { yield 1; } finally { yield 2; } }\n"
                        + "var it = g();\n"
                        + "it.next();\n"
                        + "var r = 'no error';\n"
                        + "try { it.close(); } catch (e) { r = e.name; }\n"
                        + "r;";
        for (Context.EvaluationMethod mode :
                new Context.EvaluationMethod[] {
                    Context.EvaluationMethod.Interpreter, Context.EvaluationMethod.InterpreterV2
                }) {
            Utils.runWithMode(
                    cx -> {
                        cx.setLanguageVersion(Context.VERSION_1_8);
                        Object result =
                                cx.evaluateString(
                                        cx.initStandardObjects(), code, "test", 1, null);
                        assertEquals("TypeError", Context.toString(result));
                        return null;
                    },
                    mode);
        }
    }
}
