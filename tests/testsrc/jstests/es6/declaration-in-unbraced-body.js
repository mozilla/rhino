/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/. */

// Function, let and const declarations in a loop or if statement without braces (issue #2622).
// They are not allowed as the body itself, but they are inside of a function or catch block in
// this body.
//
// This file only uses standard JavaScript, so it can also run in a browser. Every test is a string,
// because otherwise a single syntax error would stop the whole file. DeclarationInUnbracedBodyTest
// has a selection of these tests as separate methods, for debugging.

load("testsrc/assert.js");

// Returns the result of the code, or the error. This doesn't use eval because Rhino always
// interprets eval code, even in compiled mode.
function run(code) {
  try {
    return new Function(code)();
  } catch (e) {
    return String(e);
  }
}

// Only parses the code and returns "ok" or the name of the error.
function parse(code) {
  try {
    new Function(code);
    return "ok";
  } catch (e) {
    return e.name;
  }
}

// Function as the body of each kind of statement
assertEquals(run("var r = 0; for (var i = 0; i < 2; i++) (function () { function f() { r++; } f(); })(); return r;"), 2, "functionInFunctionInFor");
assertEquals(run("var r = 0; for (var i = 0; i < 2; i++) (function () { let x = 1; r += x; })(); return r;"), 2, "letInFunctionInFor");
assertEquals(run("var r = 0; for (var i = 0; i < 2; i++) (function () { const x = 1; r += x; })(); return r;"), 2, "constInFunctionInFor");
assertEquals(run("var r = 0; for (var k in { a: 1, b: 2 }) (function () { function f() { r++; } f(); })(); return r;"), 2, "functionInFunctionInForIn");
assertEquals(run("var r = 0; for (var k in { a: 1, b: 2 }) (function () { let x = 1; r += x; })(); return r;"), 2, "letInFunctionInForIn");
assertEquals(run("var r = 0; for (var k in { a: 1, b: 2 }) (function () { const x = 1; r += x; })(); return r;"), 2, "constInFunctionInForIn");
assertEquals(run("var r = 0; for (var v of [1, 2]) (function () { function f() { r++; } f(); })(); return r;"), 2, "functionInFunctionInForOf");
assertEquals(run("var r = 0; for (var v of [1, 2]) (function () { let x = 1; r += x; })(); return r;"), 2, "letInFunctionInForOf");
assertEquals(run("var r = 0; for (var v of [1, 2]) (function () { const x = 1; r += x; })(); return r;"), 2, "constInFunctionInForOf");
assertEquals(run("var r = 0; while (r < 2) (function () { function f() { r++; } f(); })(); return r;"), 2, "functionInFunctionInWhile");
assertEquals(run("var r = 0; while (r < 2) (function () { let x = 1; r += x; })(); return r;"), 2, "letInFunctionInWhile");
assertEquals(run("var r = 0; while (r < 2) (function () { const x = 1; r += x; })(); return r;"), 2, "constInFunctionInWhile");
assertEquals(run("var r = 0; do (function () { function f() { r++; } f(); })(); while (r < 2); return r;"), 2, "functionInFunctionInDoWhile");
assertEquals(run("var r = 0; do (function () { let x = 1; r += x; })(); while (r < 2); return r;"), 2, "letInFunctionInDoWhile");
assertEquals(run("var r = 0; do (function () { const x = 1; r += x; })(); while (r < 2); return r;"), 2, "constInFunctionInDoWhile");
assertEquals(run("var r = 0; if (true) (function () { function f() { r++; } f(); })(); return r;"), 1, "functionInFunctionInIf");
assertEquals(run("var r = 0; if (true) (function () { let x = 1; r += x; })(); return r;"), 1, "letInFunctionInIf");
assertEquals(run("var r = 0; if (true) (function () { const x = 1; r += x; })(); return r;"), 1, "constInFunctionInIf");
assertEquals(run("var r = 0; if (false); else (function () { function f() { r++; } f(); })(); return r;"), 1, "functionInFunctionInElse");
assertEquals(run("var r = 0; if (false); else (function () { let x = 1; r += x; })(); return r;"), 1, "letInFunctionInElse");
assertEquals(run("var r = 0; if (false); else (function () { const x = 1; r += x; })(); return r;"), 1, "constInFunctionInElse");

// Catch block in the body of each kind of statement
assertEquals(run("var r = 0; for (var i = 0; i < 2; i++) try { throw 1; } catch (e) { function f() { r++; } f(); } return r;"), 2, "functionInCatchBlockInFor");
assertEquals(run("var r = 0; for (var i = 0; i < 2; i++) try { throw 1; } catch (e) { let x = 1; r += x; } return r;"), 2, "letInCatchBlockInFor");
assertEquals(run("var r = 0; for (var i = 0; i < 2; i++) try { throw 1; } catch (e) { const x = 1; r += x; } return r;"), 2, "constInCatchBlockInFor");
assertEquals(run("var r = 0; for (var k in { a: 1, b: 2 }) try { throw 1; } catch (e) { function f() { r++; } f(); } return r;"), 2, "functionInCatchBlockInForIn");
assertEquals(run("var r = 0; for (var k in { a: 1, b: 2 }) try { throw 1; } catch (e) { let x = 1; r += x; } return r;"), 2, "letInCatchBlockInForIn");
assertEquals(run("var r = 0; for (var k in { a: 1, b: 2 }) try { throw 1; } catch (e) { const x = 1; r += x; } return r;"), 2, "constInCatchBlockInForIn");
assertEquals(run("var r = 0; for (var v of [1, 2]) try { throw 1; } catch (e) { function f() { r++; } f(); } return r;"), 2, "functionInCatchBlockInForOf");
assertEquals(run("var r = 0; for (var v of [1, 2]) try { throw 1; } catch (e) { let x = 1; r += x; } return r;"), 2, "letInCatchBlockInForOf");
assertEquals(run("var r = 0; for (var v of [1, 2]) try { throw 1; } catch (e) { const x = 1; r += x; } return r;"), 2, "constInCatchBlockInForOf");
assertEquals(run("var r = 0; while (r < 2) try { throw 1; } catch (e) { function f() { r++; } f(); } return r;"), 2, "functionInCatchBlockInWhile");
assertEquals(run("var r = 0; while (r < 2) try { throw 1; } catch (e) { let x = 1; r += x; } return r;"), 2, "letInCatchBlockInWhile");
assertEquals(run("var r = 0; while (r < 2) try { throw 1; } catch (e) { const x = 1; r += x; } return r;"), 2, "constInCatchBlockInWhile");
assertEquals(run("var r = 0; do try { throw 1; } catch (e) { function f() { r++; } f(); } while (r < 2); return r;"), 2, "functionInCatchBlockInDoWhile");
assertEquals(run("var r = 0; do try { throw 1; } catch (e) { let x = 1; r += x; } while (r < 2); return r;"), 2, "letInCatchBlockInDoWhile");
assertEquals(run("var r = 0; do try { throw 1; } catch (e) { const x = 1; r += x; } while (r < 2); return r;"), 2, "constInCatchBlockInDoWhile");
assertEquals(run("var r = 0; if (true) try { throw 1; } catch (e) { function f() { r++; } f(); } return r;"), 1, "functionInCatchBlockInIf");
assertEquals(run("var r = 0; if (true) try { throw 1; } catch (e) { let x = 1; r += x; } return r;"), 1, "letInCatchBlockInIf");
assertEquals(run("var r = 0; if (true) try { throw 1; } catch (e) { const x = 1; r += x; } return r;"), 1, "constInCatchBlockInIf");
assertEquals(run("var r = 0; if (false); else try { throw 1; } catch (e) { function f() { r++; } f(); } return r;"), 1, "functionInCatchBlockInElse");
assertEquals(run("var r = 0; if (false); else try { throw 1; } catch (e) { let x = 1; r += x; } return r;"), 1, "letInCatchBlockInElse");
assertEquals(run("var r = 0; if (false); else try { throw 1; } catch (e) { const x = 1; r += x; } return r;"), 1, "constInCatchBlockInElse");

// Each kind of function
assertEquals(run("var r = 0; while (r < 2) (() => { function f() { r++; } f(); })(); return r;"), 2, "functionInArrowFunction");
assertEquals(run("var r = 0; while (r < 2) (() => { let x = 1; r += x; })(); return r;"), 2, "letInArrowFunction");
assertEquals(run("var r = 0; while (r < 2) (() => { const x = 1; r += x; })(); return r;"), 2, "constInArrowFunction");
assertEquals(run("var r = 0; while (r < 2) [1].forEach(function () { function f() { r++; } f(); }); return r;"), 2, "functionInCallback");
assertEquals(run("var r = 0; while (r < 2) [1].forEach(function () { let x = 1; r += x; }); return r;"), 2, "letInCallback");
assertEquals(run("var r = 0; while (r < 2) [1].forEach(function () { const x = 1; r += x; }); return r;"), 2, "constInCallback");
assertEquals(run("var r = 0; while (r < 2) [1].forEach(e => { function f() { r++; } f(); }); return r;"), 2, "functionInArrowCallback");
assertEquals(run("var r = 0; while (r < 2) [1].forEach(e => { let x = 1; r += x; }); return r;"), 2, "letInArrowCallback");
assertEquals(run("var r = 0; while (r < 2) [1].forEach(e => { const x = 1; r += x; }); return r;"), 2, "constInArrowCallback");
assertEquals(run("var r = 0; while (r < 2) ({ m() { function f() { r++; } f(); } }).m(); return r;"), 2, "functionInMethod");
assertEquals(run("var r = 0; while (r < 2) ({ m() { let x = 1; r += x; } }).m(); return r;"), 2, "letInMethod");
assertEquals(run("var r = 0; while (r < 2) ({ m() { const x = 1; r += x; } }).m(); return r;"), 2, "constInMethod");
assertEquals(run("var r = 0; while (r < 2) ({ ['m']() { function f() { r++; } f(); } }).m(); return r;"), 2, "functionInComputedMethod");
assertEquals(run("var r = 0; while (r < 2) ({ ['m']() { let x = 1; r += x; } }).m(); return r;"), 2, "letInComputedMethod");
assertEquals(run("var r = 0; while (r < 2) ({ ['m']() { const x = 1; r += x; } }).m(); return r;"), 2, "constInComputedMethod");
assertEquals(run("var r = 0; while (r < 2) ({ get p() { function f() { r++; } f(); } }).p; return r;"), 2, "functionInGetter");
assertEquals(run("var r = 0; while (r < 2) ({ get p() { let x = 1; r += x; } }).p; return r;"), 2, "letInGetter");
assertEquals(run("var r = 0; while (r < 2) ({ get p() { const x = 1; r += x; } }).p; return r;"), 2, "constInGetter");
assertEquals(run("var r = 0; while (r < 2) ({ set p(v) { function f() { r++; } f(); } }).p = 1; return r;"), 2, "functionInSetter");
assertEquals(run("var r = 0; while (r < 2) ({ set p(v) { let x = 1; r += x; } }).p = 1; return r;"), 2, "letInSetter");
assertEquals(run("var r = 0; while (r < 2) ({ set p(v) { const x = 1; r += x; } }).p = 1; return r;"), 2, "constInSetter");
assertEquals(run("var r = 0; while (r < 2) (function* () { function f() { r++; } f(); })().next(); return r;"), 2, "functionInGenerator");
assertEquals(run("var r = 0; while (r < 2) (function* () { let x = 1; r += x; })().next(); return r;"), 2, "letInGenerator");
assertEquals(run("var r = 0; while (r < 2) (function* () { const x = 1; r += x; })().next(); return r;"), 2, "constInGenerator");
assertEquals(run("var r = 0; while (r < 2) ({ *m() { function f() { r++; } f(); } }).m().next(); return r;"), 2, "functionInGeneratorMethod");
assertEquals(run("var r = 0; while (r < 2) ({ *m() { let x = 1; r += x; } }).m().next(); return r;"), 2, "letInGeneratorMethod");
assertEquals(run("var r = 0; while (r < 2) ({ *m() { const x = 1; r += x; } }).m().next(); return r;"), 2, "constInGeneratorMethod");
assertEquals(run("var r = 0; while (r < 2) new (function () { function f() { r++; } f(); })(); return r;"), 2, "functionInConstructor");
assertEquals(run("var r = 0; while (r < 2) new (function () { let x = 1; r += x; })(); return r;"), 2, "letInConstructor");
assertEquals(run("var r = 0; while (r < 2) new (function () { const x = 1; r += x; })(); return r;"), 2, "constInConstructor");
assertEquals(run("var r = 0; while (r < 2) (function g() { function f() { r++; } f(); })(); return r;"), 2, "functionInNamedFunction");
assertEquals(run("var r = 0; while (r < 2) (function g() { let x = 1; r += x; })(); return r;"), 2, "letInNamedFunction");
assertEquals(run("var r = 0; while (r < 2) (function g() { const x = 1; r += x; })(); return r;"), 2, "constInNamedFunction");
assertEquals(run("var r = 0; while (r < 2) (function () { 'use strict'; function f() { r++; } f(); })(); return r;"), 2, "functionInStrictFunction");
assertEquals(run("var r = 0; while (r < 2) (function () { 'use strict'; let x = 1; r += x; })(); return r;"), 2, "letInStrictFunction");
assertEquals(run("var r = 0; while (r < 2) (function () { 'use strict'; const x = 1; r += x; })(); return r;"), 2, "constInStrictFunction");
assertEquals(run("var r = 0; while (r < 2) (function () { (function () { function f() { r++; } f(); })(); })(); return r;"), 2, "functionInNestedFunction");
assertEquals(run("var r = 0; while (r < 2) (function () { (function () { let x = 1; r += x; })(); })(); return r;"), 2, "letInNestedFunction");
assertEquals(run("var r = 0; while (r < 2) (function () { (function () { const x = 1; r += x; })(); })(); return r;"), 2, "constInNestedFunction");

// Other declarations
assertEquals(run("var r = 0; while (r < 2) (function () { function* g() { yield 1; } r += g().next().value; })(); return r;"), 2, "generatorInFunction");
assertEquals(run("var r = 0; while (r < 2) (function () { let { a, b: [c] } = { a: 1, b: [0] }; r += a + c; })(); return r;"), 2, "letDestructuringInFunction");
assertEquals(run("var r = 0; while (r < 2) (function () { const { a, b: [c] } = { a: 1, b: [0] }; r += a + c; })(); return r;"), 2, "constDestructuringInFunction");
assertEquals(run("var r = 0; while (r < 2) (function () { let x = 0, y = 1; const z = y; function f() { r += x + z; } f(); })(); return r;"), 2, "severalDeclarationsInFunction");
assertEquals(run("var r = 0; while (r < 2) try { throw 1; } catch (e) { function* g() { yield 1; } r += g().next().value; } return r;"), 2, "generatorInCatchBlock");
assertEquals(run("var r = 0; while (r < 2) try { throw 1; } catch (e) { let { a, b: [c] } = { a: 1, b: [0] }; r += a + c; } return r;"), 2, "letDestructuringInCatchBlock");
assertEquals(run("var r = 0; while (r < 2) try { throw 1; } catch (e) { const { a, b: [c] } = { a: 1, b: [0] }; r += a + c; } return r;"), 2, "constDestructuringInCatchBlock");
assertEquals(run("var r = 0; while (r < 2) try { throw 1; } catch (e) { let x = 0, y = 1; const z = y; function f() { r += x + z; } f(); } return r;"), 2, "severalDeclarationsInCatchBlock");

// Function somewhere in the statement
assertEquals(run("var r = 0; while (r < 2) (function (a = function () { let x = 1; return x; }) { r += a(); })(); return r;"), 2, "functionInDefaultParameter");
assertEquals(run("var r = 0; while (r < 2) ((a = function () { let x = 1; return x; }) => { r += a(); })(); return r;"), 2, "functionInArrowDefaultParameter");
assertEquals(run("var r = 0; while (r < 2) r += +`${(function () { let x = 1; return x; })()}`; return r;"), 2, "functionInTemplateLiteral");
assertEquals(run("var r = 0; while (r < 2) r += [(function () { let x = 1; return x; })()][0]; return r;"), 2, "functionInArrayLiteral");
assertEquals(run("var r = 0; while (r < 2) var a = function () { let x = 1; return x; }, b = r += a(); return r;"), 2, "functionInVar");
assertEquals(run("function g() { for (;;) return (function () { let x = 1; return x; })(); } return g();"), 1, "functionInReturn");
assertEquals(run("var r; try { for (;;) throw (function () { let x = 1; return x; })(); } catch (e) { r = e; } return r;"), 1, "functionInThrow");
assertEquals(run("var r = 0; while (r < 2) l: (function () { let x = 1; r += x; })(); return r;"), 2, "functionInLabeledStatement");
assertEquals(run("var r = 0; while (r < 2) with ({ a: 1 }) (function () { let x = a; r += x; })(); return r;"), 2, "functionInWith");
assertEquals(run("var r = 0; for (var i = 0; i < 2; i++) for (var j of [1, 2]) if (j) (function () { let x = j; r += x; })(); return r;"), 6, "functionInNestedLoops");
assertEquals(run("var r = 0; if (false) r = 5; else if (true) (function () { let x = 1; r = x; })(); else r = 6; return r;"), 1, "functionInElseIf");
assertEquals(run("function g(a) { if (a) return (() => { let x = 1; return x; })(); else return (() => { const x = 2; return x; })(); } return g(true) + '/' + g(false);"), "1/2", "functionInIfAndElse");
assertEquals(run("var r = 0; while (r < 2) (function () { while (r < 2) (function () { let x = 1; r += x; })(); let y = 0; r += y; })(); return r;"), 2, "functionInLoopInFunctionInLoop");

// Function in the head of the statement
assertEquals(run("var r = 0; while ((function () { let x = r; return x < 2; })()) r++; return r;"), 2, "functionInWhileCondition");
assertEquals(run("var r = 0; do r++; while ((function () { let x = r; return x < 2; })()); return r;"), 2, "functionInDoWhileCondition");
assertEquals(run("var r = 0; if ((function () { let x = 1; return x; })()) r = 1; return r;"), 1, "functionInIfCondition");
assertEquals(run("var r = 0; if (false); else if ((function () { let x = 1; return x; })()) r = 1; return r;"), 1, "functionInElseIfCondition");
assertEquals(run("var r = 0; for (var i = (function () { let x = 1; return x; })(); i < 3; i++) r++; return r;"), 2, "functionInForInitializer");
assertEquals(run("var r = 0; for (; (function () { let x = r; return x < 2; })(); ) r++; return r;"), 2, "functionInForCondition");
assertEquals(run("var r = 0; for (var i = 0; i < 2; i += (function () { let x = 1; return x; })()) r++; return r;"), 2, "functionInForIncrement");
assertEquals(run("var r = ''; for (var k in (function () { let x = { a: 1 }; return x; })()) r += k; return r;"), "a", "functionInForInObject");
assertEquals(run("var r = 0; for (var v of (function () { let x = [1, 2]; return x; })()) r += v; return r;"), 3, "functionInForOfIterable");
assertEquals(run("var r = 0; while ((function () { let x = r; return x < 2; })()) { let y = 1; r += y; } return r;"), 2, "blockBodyAfterFunctionInCondition");

// Function declaration as the body of an if statement, which is allowed in sloppy mode
assertEquals(run("if (true) function f() { let x = 1; const y = x; function g() { return y; } return g(); } return f();"), 1, "functionAsIfBody");
assertEquals(run("if (false); else function f() { let x = 1; const y = x; return y; } return f();"), 1, "functionAsElseBody");
assertEquals(run("var r = 0; while (r < 2) (function () { if (true) function f() { return 1; } r += f(); })(); return r;"), 2, "functionAsIfBodyInFunctionInLoop");
assertEquals(run("var r = 0; while (r < 2) try { throw 1; } catch (e) { if (true) function f() { return 1; } r += f(); } return r;"), 2, "functionAsIfBodyInCatchBlockInLoop");

// Other catch blocks
assertEquals(run("var r = 0; while (r < 2) try { throw 1; } catch { function f() { return 1; } let x = f(); const y = x; r += y; } return r;"), 2, "catchBlockWithoutParameter");
assertEquals(run("var r = 0; while (r < 2) try { throw { a: 1 }; } catch ({ a }) { function f() { return a; } let x = f(); const y = x; r += y; } return r;"), 2, "catchBlockWithDestructuring");
assertEquals(run("var r = 0; while (r < 2) for (;;) if (true) try { throw 1; } catch (e) { let x = 1; r += x; break; } return r;"), 2, "catchBlockInNestedLoops");
assertEquals(run("var r = 0; if (false); else if (true) try { throw 1; } catch (e) { let x = 1; r = x; } return r;"), 1, "catchBlockInElseIf");
assertEquals(run("var r = 0; while (r < 2) l: try { throw 1; } catch (e) { let x = 1; r += x; } return r;"), 2, "catchBlockInLabeledStatement");
assertEquals(run("var r = 0; while (r < 2) with ({ a: 1 }) try { throw a; } catch (e) { let x = e; r += x; } return r;"), 2, "catchBlockInWith");
assertEquals(run("var r = 0; while (r < 2) try { throw 1; } catch (e) { try { throw 2; } catch (e2) { let x = 1; r += x; } let y = 0; const z = y; r += z; } return r;"), 2, "catchBlockInCatchBlock");
assertEquals(run("var r = 0; while (r < 2) (function () { try { throw 1; } catch (e) { let x = 1; r += x; } let y = 0; const z = y; r += z; })(); return r;"), 2, "catchBlockInFunction");
assertEquals(run("var r = 0; while (r < 2) try { throw 1; } catch (e) { (function () { let x = 1; r += x; })(); let y = 0; const z = y; r += z; } return r;"), 2, "functionInCatchBlock");
assertEquals(run("var r = 0; while (r < 2) try { throw 1; } catch (e) { while (r < 2) (function () { let x = 1; r += x; })(); let y = 0; r += y; } return r;"), 2, "loopWithFunctionInCatchBlock");

// Other blocks in the body
assertEquals(run("var r = 0; while (r < 2) try { function f() { return 1; } let x = f(); const y = x; r += y; } finally {} return r;"), 2, "tryBlock");
assertEquals(run("var r = 0; while (r < 2) try {} finally { function f() { return 1; } let x = f(); const y = x; r += y; } return r;"), 2, "finallyBlock");
assertEquals(run("var r = 0; while (r < 3) try { let x = 1; r += x; throw 1; } catch (e) { let x = 1; r += x; } finally { let x = 1; const y = x; r += y; } return r;"), 3, "tryCatchAndFinallyBlock");
assertEquals(run("var r = 0; while (r < 2) { function f() { return 1; } let x = f(); const y = x; r += y; } return r;"), 2, "block");
assertEquals(run("var r = 0; while (r < 2) switch (1) { case 1: function f() { return 1; } let x = f(); const y = x; r += y; } return r;"), 2, "switchCase");

// Values
assertEquals(run("var l = []; for (var i = 0; i < 3; i++) (function () { let x = i; l.push(() => x); })(); return l.map(f => f()).join();"), "0,1,2", "letInFunctionIsNewInEveryIteration");
assertEquals(run("var l = []; for (var i = 0; i < 3; i++) try { throw i; } catch (e) { let x = e; l.push(() => x); } return l.map(f => f()).join();"), "0,1,2", "letInCatchBlockIsNewInEveryIteration");
assertEquals(run("var x = 'outer'; if (true) (function () { let x = 'inner'; })(); return x;"), "outer", "letInFunctionIsNotVisibleOutside");
assertEquals(run("var x = 'outer'; if (true) try { throw 1; } catch (e) { let x = 'inner'; } return x;"), "outer", "letInCatchBlockIsNotVisibleOutside");
assertEquals(run("var r = 0; while (r < 2) try { throw 1; } catch (e) { r += f(); function f() { return 1; } } return r;"), 2, "functionIsHoistedInCatchBlock");

// The scripts of issue 2622
assertEquals(run("for (var i = 0; i < 1; i++) [1].forEach(function () { function f() {} f(); }); return 'ok';"), "ok", "issueForEachInFor");
assertEquals(run("for (var key in { a: 1 }) (function () { let x = 1; })(); return 'ok';"), "ok", "issueFunctionInForIn");
assertEquals(run("for (var item of [1]) [1].forEach(value => { const copy = value; }); return 'ok';"), "ok", "issueForEachInForOf");
assertEquals(run("while (false) (function () { const x = 1; })(); return 'ok';"), "ok", "issueFunctionInWhile");
assertEquals(run("do (function () { function f() {} })(); while (false); return 'ok';"), "ok", "issueFunctionInDoWhile");
assertEquals(run("if (true) [1].forEach(function () { let x = 1; }); return 'ok';"), "ok", "issueForEachInIf");
assertEquals(run("for (;;) try { break; } catch (e) { let x = 1; } return 'ok';"), "ok", "issueCatchBlockInFor");
assertEquals(run("for(var n=0;n<1;n++)!function(){function a(){}a()}(); return 'ok';"), "ok", "issueMinified");

// Declarations directly in the body are still not allowed
assertEquals(parse("for (var i = 0; i < 2; i++) let x = 1;"), "SyntaxError", "notAllowedLetInFor");
assertEquals(parse("for (var i = 0; i < 2; i++) const x = 1;"), "SyntaxError", "notAllowedConstInFor");
assertEquals(parse("for (var i = 0; i < 2; i++) function f() {}"), "SyntaxError", "notAllowedFunctionInFor");
assertEquals(parse("for (var k in { a: 1, b: 2 }) let x = 1;"), "SyntaxError", "notAllowedLetInForIn");
assertEquals(parse("for (var k in { a: 1, b: 2 }) const x = 1;"), "SyntaxError", "notAllowedConstInForIn");
assertEquals(parse("for (var k in { a: 1, b: 2 }) function f() {}"), "SyntaxError", "notAllowedFunctionInForIn");
assertEquals(parse("for (var v of [1, 2]) let x = 1;"), "SyntaxError", "notAllowedLetInForOf");
assertEquals(parse("for (var v of [1, 2]) const x = 1;"), "SyntaxError", "notAllowedConstInForOf");
assertEquals(parse("for (var v of [1, 2]) function f() {}"), "SyntaxError", "notAllowedFunctionInForOf");
assertEquals(parse("while (false) let x = 1;"), "SyntaxError", "notAllowedLetInWhile");
assertEquals(parse("while (false) const x = 1;"), "SyntaxError", "notAllowedConstInWhile");
assertEquals(parse("while (false) function f() {}"), "SyntaxError", "notAllowedFunctionInWhile");
assertEquals(parse("do let x = 1; while (false);"), "SyntaxError", "notAllowedLetInDoWhile");
assertEquals(parse("do const x = 1; while (false);"), "SyntaxError", "notAllowedConstInDoWhile");
assertEquals(parse("do function f() {} while (false);"), "SyntaxError", "notAllowedFunctionInDoWhile");
assertEquals(parse("if (true) let x = 1;"), "SyntaxError", "notAllowedLetInIf");
assertEquals(parse("if (true) const x = 1;"), "SyntaxError", "notAllowedConstInIf");
assertEquals(parse("'use strict'; if (true) function f() {}"), "SyntaxError", "notAllowedStrictFunctionInIf");
assertEquals(parse("if (false); else let x = 1;"), "SyntaxError", "notAllowedLetInElse");
assertEquals(parse("if (false); else const x = 1;"), "SyntaxError", "notAllowedConstInElse");
assertEquals(parse("'use strict'; if (false); else function f() {}"), "SyntaxError", "notAllowedStrictFunctionInElse");
assertEquals(parse("while (false) function* g() {}"), "SyntaxError", "notAllowedGeneratorInWhile");
assertEquals(parse("while (false) (function () { while (false) let x = 1; })();"), "SyntaxError", "notAllowedLetInWhileInFunction");
assertEquals(parse("while (false) try {} catch (e) { while (false) let x = 1; }"), "SyntaxError", "notAllowedLetInWhileInCatchBlock");
assertEquals(parse("while (false) with (function () { let y = 1; }) let x = 1;"), "SyntaxError", "notAllowedLetInWhileAfterFunction");
assertEquals(parse("while (false) with (() => { let y = 1; }) let x = 1;"), "SyntaxError", "notAllowedLetInWhileAfterArrowFunction");
assertEquals(parse("while (false) (function () { if (true) let x = 1; })();"), "SyntaxError", "notAllowedLetInIfInFunction");
assertEquals(parse("while (false) try {} catch (e) { if (true) let x = 1; }"), "SyntaxError", "notAllowedLetInIfInCatchBlock");
assertEquals(parse("if (true) with (function () { let y = 1; }) let x = 1;"), "SyntaxError", "notAllowedLetInIfAfterFunction");
assertEquals(parse("if (true) try {} catch (e) { let y = 1; } else let x = 1;"), "SyntaxError", "notAllowedLetInElseAfterCatchBlock");
assertEquals(parse("while (false) (function () { while (false) const x = 1; })();"), "SyntaxError", "notAllowedConstInWhileInFunction");
assertEquals(parse("while (false) try {} catch (e) { while (false) const x = 1; }"), "SyntaxError", "notAllowedConstInWhileInCatchBlock");
assertEquals(parse("while (false) with (function () { let y = 1; }) const x = 1;"), "SyntaxError", "notAllowedConstInWhileAfterFunction");
assertEquals(parse("while (false) with (() => { let y = 1; }) const x = 1;"), "SyntaxError", "notAllowedConstInWhileAfterArrowFunction");
assertEquals(parse("while (false) (function () { if (true) const x = 1; })();"), "SyntaxError", "notAllowedConstInIfInFunction");
assertEquals(parse("while (false) try {} catch (e) { if (true) const x = 1; }"), "SyntaxError", "notAllowedConstInIfInCatchBlock");
assertEquals(parse("if (true) with (function () { let y = 1; }) const x = 1;"), "SyntaxError", "notAllowedConstInIfAfterFunction");
assertEquals(parse("if (true) try {} catch (e) { let y = 1; } else const x = 1;"), "SyntaxError", "notAllowedConstInElseAfterCatchBlock");
assertEquals(parse("while (false) (function () { while (false) function f() {} })();"), "SyntaxError", "notAllowedFunctionInWhileInFunction");
assertEquals(parse("while (false) try {} catch (e) { while (false) function f() {} }"), "SyntaxError", "notAllowedFunctionInWhileInCatchBlock");
assertEquals(parse("while (false) with (function () { let y = 1; }) function f() {}"), "SyntaxError", "notAllowedFunctionInWhileAfterFunction");
assertEquals(parse("while (false) with (() => { let y = 1; }) function f() {}"), "SyntaxError", "notAllowedFunctionInWhileAfterArrowFunction");
assertEquals(parse("while (false) try {} catch (e) { let y = 1; } finally let x = 1;"), "SyntaxError", "notAllowedLetInFinallyWithoutBracesInWhile");
assertEquals(parse("if (true) try {} catch (e) { let y = 1; } finally let x = 1;"), "SyntaxError", "notAllowedLetInFinallyWithoutBracesInIf");
assertEquals(parse("while (false) try {} catch (e) { let y = 1; } finally const x = 1;"), "SyntaxError", "notAllowedConstInFinallyWithoutBracesInWhile");
assertEquals(parse("if (true) try {} catch (e) { let y = 1; } finally const x = 1;"), "SyntaxError", "notAllowedConstInFinallyWithoutBracesInIf");
assertEquals(parse("while (false) try {} catch (e) { let y = 1; } finally function f() {}"), "SyntaxError", "notAllowedFunctionInFinallyWithoutBracesInWhile");
assertEquals(parse("while (false) (function () { let x; let x; })();"), "SyntaxError", "notAllowedLetTwiceInFunction");
assertEquals(parse("while (false) try {} catch (e) { let x; let x; }"), "SyntaxError", "notAllowedLetTwiceInCatchBlock");

"success";
