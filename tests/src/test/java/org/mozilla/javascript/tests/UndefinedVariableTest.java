/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/. */

package org.mozilla.javascript.tests;

import org.junit.jupiter.api.Test;
import org.mozilla.javascript.testutils.Utils;

/**
 * The class compiler stores a local variable as double if all values assigned to it are numbers and
 * the variable is never read before the first assignment. Assignments that are not always executed
 * (e.g. in the right part of a logical expression, a switch case or a try block) have to be taken
 * into account; the value is undefined and not 0.
 */
public class UndefinedVariableTest {

    @Test
    public void or() {
        String code = "function f(a) { var x; a || (x = 1); return String(x); }\n" + "f(true);";
        Utils.assertWithAllModes_ES6("undefined", code);
    }

    @Test
    public void and() {
        String code = "function f(a) { var x; a && (x = 1); return String(x); }\n" + "f(false);";
        Utils.assertWithAllModes_ES6("undefined", code);
    }

    @Test
    public void nullish() {
        String code = "function f(a) { var x; a ?? (x = 1); return String(x); }\n" + "f(0);";
        Utils.assertWithAllModes_ES6("undefined", code);
    }

    @Test
    public void hookElse() {
        String code = "function f(a) { var x; a ? 0 : (x = 1); return String(x); }\n" + "f(true);";
        Utils.assertWithAllModes_ES6("undefined", code);
    }

    @Test
    public void hookThen() {
        String code = "function f(a) { var x; a ? (x = 1) : 0; return String(x); }\n" + "f(false);";
        Utils.assertWithAllModes_ES6("undefined", code);
    }

    @Test
    public void hookBoth() {
        String code =
                "function f(a) { var x; a ? (x = 1) : (x = 2); return String(x); }\n" + "f(false);";
        Utils.assertWithAllModes_ES6("2", code);
    }

    @Test
    public void hookCondition() {
        String code = "function f(a) { var x; (x = 1) ? a : 0; return String(x); }\n" + "f(false);";
        Utils.assertWithAllModes_ES6("1", code);
    }

    @Test
    public void orLeft() {
        String code = "function f(a) { var x; (x = 0) || a; return String(x); }\n" + "f(5);";
        Utils.assertWithAllModes_ES6("0", code);
    }

    @Test
    public void nestedOr() {
        String code =
                "function f(a, b) { var x; a || (b && (x = 1)); return String(x); }\n" + "f(0, 0);";
        Utils.assertWithAllModes_ES6("undefined", code);
    }

    @Test
    public void optionalCall() {
        String code = "function f(o) { var x; o?.m(x = 1); return String(x); }\n" + "f(null);";
        Utils.assertWithAllModes_ES6("undefined", code);
    }

    @Test
    public void optionalElement() {
        String code = "function f(o) { var x; o?.[x = 1]; return String(x); }\n" + "f(null);";
        Utils.assertWithAllModes_ES6("undefined", code);
    }

    @Test
    public void optionalChain() {
        String code = "function f(o) { var x; o?.a.b(x = 1); return String(x); }\n" + "f(null);";
        Utils.assertWithAllModes_ES6("undefined", code);
    }

    @Test
    public void optionalDelete() {
        String code =
                "function f(o) { var x; delete o?.[x = 1]; return String(x); }\n" + "f(null);";
        Utils.assertWithAllModes_ES6("undefined", code);
    }

    @Test
    public void optionalDeleteAssigns() {
        String code = "function f(o) { var x; delete o?.[x = 1]; return String(x); }\n" + "f({});";
        Utils.assertWithAllModes_ES6("1", code);
    }

    @Test
    public void optionalDeleteInChain() {
        String code =
                "function f(o) { var x; delete o?.p?.[x = 1]; return String(x); }\n" + "f({});";
        Utils.assertWithAllModes_ES6("undefined", code);
    }

    @Test
    public void optionalDeleteParenthesized() {
        String code =
                "function f(o) { var x; delete (o?.[x = 1]); return String(x); }\n" + "f(null);";
        Utils.assertWithAllModes_ES6("undefined", code);
    }

    @Test
    public void optionalDeleteResultUsed() {
        String code =
                "function f(o) { var x; var r = delete o?.[x = 1]; return r + ' ' + x; }\n"
                        + "f(null);";
        Utils.assertWithAllModes_ES6("true undefined", code);
    }

    @Test
    public void optionalDeleteIncrement() {
        String code = "function f(o) { var x; delete o?.[x++]; return String(x); }\n" + "f(null);";
        Utils.assertWithAllModes_ES6("undefined", code);
    }

    @Test
    public void deleteElement() {
        String code = "function f(o) { var x; delete o[x = 1]; return String(x); }\n" + "f({});";
        Utils.assertWithAllModes_ES6("1", code);
    }

    @Test
    public void increment() {
        String code = "function f(a) { var x; a || x++; return String(x); }\n" + "f(true);";
        Utils.assertWithAllModes_ES6("undefined", code);
    }

    @Test
    public void useInRight() {
        String code = "function f(a) { var x; return String(a && x); }\n" + "f(true);";
        Utils.assertWithAllModes_ES6("undefined", code);
    }

    @Test
    public void logicalAssign() {
        String code = "function f(a) { var x; a ||= (x = 1); return String(x); }\n" + "f(true);";
        Utils.assertWithAllModes_ES6("undefined", code);
    }

    @Test
    public void nullishAssign() {
        String code = "function f(a) { var x; a ??= (x = 1); return String(x); }\n" + "f(true);";
        Utils.assertWithAllModes_ES6("undefined", code);
    }

    @Test
    public void andAssign() {
        String code = "function f(a) { var x; a &&= (x = 1); return String(x); }\n" + "f(0);";
        Utils.assertWithAllModes_ES6("undefined", code);
    }

    @Test
    public void logicalAssignProperty() {
        String code =
                "function f(o) { var x; o.p ||= (x = 1); return String(x); }\n" + "f({p: 1});";
        Utils.assertWithAllModes_ES6("undefined", code);
    }

    @Test
    public void logicalAssignElement() {
        String code =
                "function f(o) { var x; o['p'] &&= (x = 1); return String(x); }\n" + "f({p: 0});";
        Utils.assertWithAllModes_ES6("undefined", code);
    }

    @Test
    public void defaultParam() {
        String code =
                "function f(a = 1) {\n"
                        + "  var x;\n"
                        + "  [a = (x = 1)] = [5];\n"
                        + "  return String(x);\n"
                        + "}\n"
                        + "f(2);";
        Utils.assertWithAllModes_ES6("undefined", code);
    }

    @Test
    public void destructuringDefault() {
        String code =
                "function f(o) { var x; var {p = (x = 1)} = o; return String(x); }\n"
                        + "f({p: 3});";
        Utils.assertWithAllModes_ES6("undefined", code);
    }

    @Test
    public void switchDefault() {
        String code =
                "function f(a) {\n"
                        + "  var x;\n"
                        + "  switch (a) { case 0: break; default: x = 5; }\n"
                        + "  return String(x);\n"
                        + "}\n"
                        + "f(0);";
        Utils.assertWithAllModes_ES6("undefined", code);
    }

    @Test
    public void switchCase() {
        String code =
                "function f(a) {\n"
                        + "  var x;\n"
                        + "  switch (a) { case 0: x = 5; }\n"
                        + "  return String(x);\n"
                        + "}\n"
                        + "f(1);";
        Utils.assertWithAllModes_ES6("undefined", code);
    }

    @Test
    public void switchSecondCase() {
        String code =
                "function f(a) {\n"
                        + "  var x, r = 'n';\n"
                        + "  switch (a) { case 0: x = 5; break; case 1: r = String(x); }\n"
                        + "  return r;\n"
                        + "}\n"
                        + "f(1);";
        Utils.assertWithAllModes_ES6("undefined", code);
    }

    @Test
    public void switchSkipsFirst() {
        String code =
                "function f(a) {\n"
                        + "  var x;\n"
                        + "  switch (a) { case 0: x = 5; case 1: return String(x); }\n"
                        + "}\n"
                        + "f(1);";
        Utils.assertWithAllModes_ES6("undefined", code);
    }

    @Test
    public void switchReturns() {
        String code =
                "function f(a) {\n"
                        + "  var x;\n"
                        + "  switch (a) {\n"
                        + "    case 0: x = 5;\n"
                        + "    break;\n"
                        + "    case 1: return String(x);\n"
                        + "    default: x = 6;\n"
                        + "  }\n"
                        + "  return String(x);\n"
                        + "}\n"
                        + "f(1);";
        Utils.assertWithAllModes_ES6("undefined", code);
    }

    @Test
    public void switchCaseExpression() {
        String code =
                "function f(a) {\n"
                        + "  var x;\n"
                        + "  switch (a) { case 0: break; case (x = 1): break; }\n"
                        + "  return String(x);\n"
                        + "}\n"
                        + "f(0);";
        Utils.assertWithAllModes_ES6("undefined", code);
    }

    @Test
    public void switchDefaultFirst() {
        String code =
                "function f(a) {\n"
                        + "  var x;\n"
                        + "  switch (a) { default: x = 1; break; case 1: return String(x); }\n"
                        + "  return 'd';\n"
                        + "}\n"
                        + "f(1);";
        Utils.assertWithAllModes_ES6("undefined", code);
    }

    @Test
    public void switchInLoop() {
        String code =
                "function f() {\n"
                        + "  var r = [];\n"
                        + "  for (var i = 0; i < 2; i++) {\n"
                        + "    let x;\n"
                        + "    switch (i) {\n"
                        + "      case 0: x = 1;\n"
                        + "      break;\n"
                        + "      case 1: r.push(String(x));\n"
                        + "    }\n"
                        + "    r.push(String(x));\n"
                        + "  }\n"
                        + "  return r.join();\n"
                        + "}\n"
                        + "f();";
        Utils.assertWithAllModes_ES6("1,undefined,undefined", code);
    }

    @Test
    public void catchAfterThrow() {
        String code =
                "function f() {\n"
                        + "  var x;\n"
                        + "  try { nope(); x = 1; } catch (e) { }\n"
                        + "  return String(x);\n"
                        + "}\n"
                        + "f();";
        Utils.assertWithAllModes_ES6("undefined", code);
    }

    @Test
    public void inCatch() {
        String code =
                "function f() {\n"
                        + "  var x, r;\n"
                        + "  try { nope(); x = 1; } catch (e) { r = String(x); }\n"
                        + "  return r;\n"
                        + "}\n"
                        + "f();";
        Utils.assertWithAllModes_ES6("undefined", code);
    }

    @Test
    public void inFinally() {
        String code =
                "function f() {\n"
                        + "  var x, r;\n"
                        + "  try {\n"
                        + "    try { nope(); x = 1; } finally { r = String(x); }\n"
                        + "  } catch (e) { }\n"
                        + "  return r;\n"
                        + "}\n"
                        + "f();";
        Utils.assertWithAllModes_ES6("undefined", code);
    }

    @Test
    public void inFinallyReturn() {
        String code =
                "function f(a) {\n"
                        + "  var x;\n"
                        + "  try { if (a) return 1; x = 1; } finally { return String(x); }\n"
                        + "}\n"
                        + "f(1);";
        Utils.assertWithAllModes_ES6("undefined", code);
    }

    @Test
    public void catchAssigns() {
        String code =
                "function f(a) {\n"
                        + "  var x;\n"
                        + "  try { a || nope(); } catch (e) { x = 1; }\n"
                        + "  return String(x);\n"
                        + "}\n"
                        + "f(1);";
        Utils.assertWithAllModes_ES6("undefined", code);
    }

    @Test
    public void catchReturnsEarly() {
        String code =
                "function f() {\n"
                        + "  var x;\n"
                        + "  try {\n"
                        + "    nope();\n"
                        + "    x = 1;\n"
                        + "    return 's';\n"
                        + "  } catch (e) {\n"
                        + "    return String(x);\n"
                        + "  }\n"
                        + "}\n"
                        + "f();";
        Utils.assertWithAllModes_ES6("undefined", code);
    }

    @Test
    public void throwInExpression() {
        String code =
                "function f() {\n"
                        + "  var x;\n"
                        + "  try { x = nope(); } catch (e) { }\n"
                        + "  return typeof x;\n"
                        + "}\n"
                        + "f();";
        Utils.assertWithAllModes_ES6("undefined", code);
    }

    @Test
    public void nestedTry() {
        String code =
                "function f() {\n"
                        + "  var x;\n"
                        + "  try {\n"
                        + "    try { nope(); x = 1; } catch (e) { throw e; }\n"
                        + "  } catch (e) {\n"
                        + "    return String(x);\n"
                        + "  }\n"
                        + "}\n"
                        + "f();";
        Utils.assertWithAllModes_ES6("undefined", code);
    }

    @Test
    public void finallyNested() {
        String code =
                "function f() {\n"
                        + "  var x;\n"
                        + "  for (;;) { try { break; x = 1; } finally { } }\n"
                        + "  return String(x);\n"
                        + "}\n"
                        + "f();";
        Utils.assertWithAllModes_ES6("undefined", code);
    }

    @Test
    public void loopZeroTimes() {
        String code =
                "function f(a) {\n"
                        + "  var x;\n"
                        + "  for (var i = 0; i < a; i++) x = i;\n"
                        + "  return String(x);\n"
                        + "}\n"
                        + "f(0);";
        Utils.assertWithAllModes_ES6("undefined", code);
    }

    @Test
    public void forInEmpty() {
        String code =
                "function f(a) { var x; for (var k in a) x = 1; return String(x); }\n" + "f({});";
        Utils.assertWithAllModes_ES6("undefined", code);
    }

    @Test
    public void forOfEmpty() {
        String code =
                "function f(a) { var x; for (var k of a) x = 1; return String(x); }\n" + "f([]);";
        Utils.assertWithAllModes_ES6("undefined", code);
    }

    @Test
    public void breakLabel() {
        String code =
                "function f(a) {\n"
                        + "  var x;\n"
                        + "  l: { if (a) break l; x = 1; } return String(x);\n"
                        + "}\n"
                        + "f(1);";
        Utils.assertWithAllModes_ES6("undefined", code);
    }

    @Test
    public void typeofVar() {
        String code = "function f(a) { var x; a || (x = 1); return typeof x; }\n" + "f(1);";
        Utils.assertWithAllModes_ES6("undefined", code);
    }

    @Test
    public void arithmetic() {
        String code = "function f(a) { var x; a || (x = 1); return String(x + 1); }\n" + "f(1);";
        Utils.assertWithAllModes_ES6("NaN", code);
    }

    @Test
    public void compoundAdd() {
        String code =
                "function f(a) { var x; a || (x = 1); x += 1; return String(x); }\n" + "f(1);";
        Utils.assertWithAllModes_ES6("NaN", code);
    }

    @Test
    public void compare() {
        String code =
                "function f(a) {\n"
                        + "  var x;\n"
                        + "  a || (x = 1);\n"
                        + "  return String(x === undefined);\n"
                        + "}\n"
                        + "f(1);";
        Utils.assertWithAllModes_ES6("true", code);
    }

    @Test
    public void constInBlock() {
        String code =
                "function f(a) {\n"
                        + "  var r = [];\n"
                        + "  for (var i = 0; i < 2; i++) {\n"
                        + "    let x;\n"
                        + "    i || (x = 1);\n"
                        + "    r.push(String(x));\n"
                        + "  }\n"
                        + "  return r.join();\n"
                        + "}\n"
                        + "f();";
        Utils.assertWithAllModes_ES6("1,undefined", code);
    }

    @Test
    public void numbersStay() {
        String code =
                "function f(a) {\n"
                        + "  var x = 0;\n"
                        + "  a || (x = 1);\n"
                        + "  switch (a) { case 1: x++; }\n"
                        + "  return String(x * 2);\n"
                        + "}\n"
                        + "f(1);";
        Utils.assertWithAllModes_ES6("2", code);
    }

    @Test
    public void ifInTryFinally() {
        String code =
                "function f(a) {\n"
                        + "  var x;\n"
                        + "  try { if (a) x = 1; } finally { a = 0; }\n"
                        + "  return String(x);\n"
                        + "}\n"
                        + "f(0);";
        Utils.assertWithAllModes_ES6("undefined", code);
    }

    @Test
    public void breakOutOfTryFinally() {
        String code =
                "function f(a) {\n"
                        + "  var x;\n"
                        + "  l: {\n"
                        + "    try { if (a) break l; } finally { a = 0; } x = 1;\n"
                        + "  } return String(x);\n"
                        + "}\n"
                        + "f(1);";
        Utils.assertWithAllModes_ES6("undefined", code);
    }

    @Test
    public void continueOutOfTryFinally() {
        String code =
                "function f() {\n"
                        + "  var r = [];\n"
                        + "  for (var i = 0; i < 2; i++) {\n"
                        + "    let x;\n"
                        + "    try {\n"
                        + "      if (i == 0) continue;\n"
                        + "      x = 1;\n"
                        + "    } finally {\n"
                        + "      r.push(String(x));\n"
                        + "    }\n"
                        + "    r.push(String(x));\n"
                        + "  }\n"
                        + "  return r.join();\n"
                        + "}\n"
                        + "f();";
        Utils.assertWithAllModes_ES6("undefined,1,1", code);
    }

    @Test
    public void loopInTryFinally() {
        String code =
                "function f(a) {\n"
                        + "  var x;\n"
                        + "  try { for (var i = 0; i < a; i++) x = i; } finally { a = 0; }\n"
                        + "  return String(x);\n"
                        + "}\n"
                        + "f(0);";
        Utils.assertWithAllModes_ES6("undefined", code);
    }

    @Test
    public void throwBeforeAssignInTry() {
        String code =
                "function g(f) { try { return f(); } catch (e) { return e; } }\n"
                        + "function f() {\n"
                        + "  var x;\n"
                        + "  try { nope(); x = 1; } finally { throw String(x); }\n"
                        + "}\n"
                        + "g(f);";
        Utils.assertWithAllModes_ES6("undefined", code);
    }

    @Test
    public void assignInFinally() {
        String code =
                "function f(a) {\n"
                        + "  var x;\n"
                        + "  try { a = 1; } finally { if (!a) x = 1; }\n"
                        + "  return String(x);\n"
                        + "}\n"
                        + "f(0);";
        Utils.assertWithAllModes_ES6("undefined", code);
    }

    @Test
    public void nestedFinally() {
        String code =
                "function g(f) { try { return f(); } catch (e) { return e; } }\n"
                        + "function f() {\n"
                        + "  var x;\n"
                        + "  try {\n"
                        + "    try { nope(); x = 1; } finally { x; }\n"
                        + "  } finally {\n"
                        + "    throw String(x);\n"
                        + "  }\n"
                        + "}\n"
                        + "g(f);";
        Utils.assertWithAllModes_ES6("undefined", code);
    }

    @Test
    public void switchInTryFinally() {
        String code =
                "function f(a) {\n"
                        + "  var x;\n"
                        + "  try {\n"
                        + "    switch (a) { case 0: x = 1; break; case 1: a = 5; }\n"
                        + "  } finally {\n"
                        + "    a++;\n"
                        + "  }\n"
                        + "  return String(x);\n"
                        + "}\n"
                        + "f(1);";
        Utils.assertWithAllModes_ES6("undefined", code);
    }

    @Test
    public void returnFromTryReadInFinally() {
        String code =
                "function f(a) {\n"
                        + "  var x, r = [];\n"
                        + "  (function() {})();\n"
                        + "  try { if (a) return r; x = 1; } finally { r.push(String(x)); }\n"
                        + "  return r;\n"
                        + "}\n"
                        + "f(1).join();";
        Utils.assertWithAllModes_ES6("undefined", code);
    }

    @Test
    public void numberInTryFinally() {
        String code =
                "function f(a) {\n"
                        + "  var s;\n"
                        + "  try {\n"
                        + "    s = 0;\n"
                        + "    for (var i = 0; i < a; i++) { s += i; }\n"
                        + "  } finally {\n"
                        + "    a = 0;\n"
                        + "  }\n"
                        + "  return String(s);\n"
                        + "}\n"
                        + "f(5);";
        Utils.assertWithAllModes_ES6("10", code);
    }

    @Test
    public void computedKeyReads() {
        String code =
                "function f() {\n"
                        + "  var x;\n"
                        + "  var o = {[x]: 1};\n"
                        + "  x = 1;\n"
                        + "  return Object.keys(o).join() + x;\n"
                        + "}\n"
                        + "f();";
        Utils.assertWithAllModes_ES6("undefined1", code);
    }

    @Test
    public void computedKeyAssignsString() {
        String code =
                "function f() {\n"
                        + "  var x = 0;\n"
                        + "  var o = {[x = 's']: 1};\n"
                        + "  return Object.keys(o).join() + x;\n"
                        + "}\n"
                        + "f();";
        Utils.assertWithAllModes_ES6("ss", code);
    }

    @Test
    public void computedKeyAssignsNumber() {
        String code =
                "function f() {\n"
                        + "  var x;\n"
                        + "  var o = {[x = 1]: x};\n"
                        + "  return JSON.stringify(o) + x;\n"
                        + "}\n"
                        + "f();";
        Utils.assertWithAllModes_ES6("{\"1\":1}1", code);
    }

    @Test
    public void computedMethodKey() {
        String code =
                "function f() {\n"
                        + "  var x = 1;\n"
                        + "  var o = {[x = 'm']() { return 3; }};\n"
                        + "  return String(x) + o.m();\n"
                        + "}\n"
                        + "f();";
        Utils.assertWithAllModes_ES6("m3", code);
    }

    @Test
    public void switchFallthrough() {
        String code =
                "function f(a) {\n"
                        + "  var x;\n"
                        + "  switch (a) { case 0: x = 1; case 1: a = 7; }\n"
                        + "  return String(x);\n"
                        + "}\n"
                        + "f(1);";
        Utils.assertWithAllModes_ES6("undefined", code);
    }

    @Test
    public void switchSelectorAssigns() {
        String code =
                "function f(a) {\n"
                        + "  var x;\n"
                        + "  switch (x = a * 2) { case 2: a = 0; }\n"
                        + "  return String(x);\n"
                        + "}\n"
                        + "f(1);";
        Utils.assertWithAllModes_ES6("2", code);
    }

    @Test
    public void switchFirstCaseAssigns() {
        String code =
                "function f(a) {\n"
                        + "  var x;\n"
                        + "  switch (a) { case (x = 3): break; }\n"
                        + "  return String(x);\n"
                        + "}\n"
                        + "f(1);";
        Utils.assertWithAllModes_ES6("3", code);
    }

    @Test
    public void optionalInArgument() {
        String code =
                "function f(o) {\n"
                        + "  var x;\n"
                        + "  var r = String(o?.p, x = 1);\n"
                        + "  return r + x;\n"
                        + "}\n"
                        + "f(null);";
        Utils.assertWithAllModes_ES6("undefined1", code);
    }

    @Test
    public void templateLiteral() {
        String code =
                "function f(a) { var x; var s = `${a || (x = 1)}`; return s + x; }\n" + "f(2);";
        Utils.assertWithAllModes_ES6("2undefined", code);
    }

    @Test
    public void condInCallArg() {
        String code =
                "function f(a) { var x; String(a && (x = 1)); return String(x); }\n" + "f(0);";
        Utils.assertWithAllModes_ES6("undefined", code);
    }

    @Test
    public void whileCondition() {
        String code =
                "function f(a) {\n"
                        + "  var x;\n"
                        + "  while (a && (x = 1)) { a = 0; }\n"
                        + "  return String(x);\n"
                        + "}\n"
                        + "f(0);";
        Utils.assertWithAllModes_ES6("undefined", code);
    }

    @Test
    public void doWhile() {
        String code =
                "function f(a) {\n"
                        + "  var x;\n"
                        + "  do { if (a) break; x = 1; } while (false);\n"
                        + "  return String(x);\n"
                        + "}\n"
                        + "f(1);";
        Utils.assertWithAllModes_ES6("undefined", code);
    }
}
