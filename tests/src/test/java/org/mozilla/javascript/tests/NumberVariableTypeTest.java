/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/. */

package org.mozilla.javascript.tests;

import org.junit.jupiter.api.Test;
import org.mozilla.javascript.testutils.Utils;

/**
 * The class compiler stores a local variable as double if all values assigned to it are numbers.
 * The values may come from other variables that are changed later in a loop, and must not be
 * converted to a number then.
 */
public class NumberVariableTypeTest {

    @Test
    public void letInWhile() {
        String code =
                "function f() {\n"
                        + "  var r = [], v = 0, n = 0;\n"
                        + "  while (n++ < 2) { let q = v; v = 's2'; r.push(q); }\n"
                        + "  return r.join();\n"
                        + "}\n"
                        + "f();";
        Utils.assertWithAllModes_ES6("0,s2", code);
    }

    @Test
    public void varInWhile() {
        String code =
                "function f() {\n"
                        + "  var r = [], v = 0, n = 0;\n"
                        + "  while (n++ < 2) { var q = v; v = 's2'; r.push(q); }\n"
                        + "  return r.join();\n"
                        + "}\n"
                        + "f();";
        Utils.assertWithAllModes_ES6("0,s2", code);
    }

    @Test
    public void varInWhileUndefStart() {
        String code =
                "function f() {\n"
                        + "  var r = [], v, n = 0;\n"
                        + "  while (n++ < 2) { var q = v; v = 's2'; r.push(q); }\n"
                        + "  return r.join();\n"
                        + "}\n"
                        + "f();";
        Utils.assertWithAllModes_ES6(",s2", code);
    }

    @Test
    public void assignInWhile() {
        String code =
                "function f() {\n"
                        + "  var r = [], v = 0, n = 0, q;\n"
                        + "  while (n++ < 2) { q = v; v = 's2'; r.push(q); }\n"
                        + "  return r.join();\n"
                        + "}\n"
                        + "f();";
        Utils.assertWithAllModes_ES6("0,s2", code);
    }

    @Test
    public void assignInWhileInit() {
        String code =
                "function f() {\n"
                        + "  var r = [], v = 0, n = 0, q = 0;\n"
                        + "  while (n++ < 2) { q = v; v = 's2'; r.push(q); }\n"
                        + "  return r.join();\n"
                        + "}\n"
                        + "f();";
        Utils.assertWithAllModes_ES6("0,s2", code);
    }

    @Test
    public void letFor() {
        String code =
                "function f() {\n"
                        + "  var r = [], v = 0;\n"
                        + "  for (var n = 0; n < 2; n++) { let q = v; v = 's2'; r.push(q); }\n"
                        + "  return r.join();\n"
                        + "}\n"
                        + "f();";
        Utils.assertWithAllModes_ES6("0,s2", code);
    }

    @Test
    public void constFor() {
        String code =
                "function f() {\n"
                        + "  var r = [], v = 0;\n"
                        + "  for (var n = 0; n < 2; n++) {\n"
                        + "    const q = v;\n"
                        + "    v = 's2';\n"
                        + "    r.push(q);\n"
                        + "  }\n"
                        + "  return r.join();\n"
                        + "}\n"
                        + "f();";
        Utils.assertWithAllModes_ES6("0,s2", code);
    }

    @Test
    public void doWhile() {
        String code =
                "function f() {\n"
                        + "  var r = [], v = 0, n = 0;\n"
                        + "  do { var q = v; v = 's2'; r.push(q); } while (n++ < 1);\n"
                        + "  return r.join();\n"
                        + "}\n"
                        + "f();";
        Utils.assertWithAllModes_ES6("0,s2", code);
    }

    @Test
    public void chain() {
        String code =
                "function f() {\n"
                        + "  var r = [], a = 0, b = 0, c = 0;\n"
                        + "  for (var n = 0; n < 4; n++) {\n"
                        + "    c = b;\n"
                        + "    b = a;\n"
                        + "    a = 's';\n"
                        + "    r.push(c);\n"
                        + "  }\n"
                        + "  return r.join();\n"
                        + "}\n"
                        + "f();";
        Utils.assertWithAllModes_ES6("0,0,s,s", code);
    }

    @Test
    public void plus() {
        String code =
                "function f() {\n"
                        + "  var r = [], v = 0;\n"
                        + "  for (var n = 0; n < 3; n++) {\n"
                        + "    let q = v;\n"
                        + "    v = v + 's';\n"
                        + "    r.push(q);\n"
                        + "  }\n"
                        + "  return r.join();\n"
                        + "}\n"
                        + "f();";
        Utils.assertWithAllModes_ES6("0,0s,0ss", code);
    }

    @Test
    public void inc() {
        String code =
                "function f() {\n"
                        + "  var r = [], v = 0;\n"
                        + "  for (var n = 0; n < 2; n++) {\n"
                        + "    var q = v;\n"
                        + "    q++;\n"
                        + "    v = '5';\n"
                        + "    r.push(q);\n"
                        + "  }\n"
                        + "  return r.join();\n"
                        + "}\n"
                        + "f();";
        Utils.assertWithAllModes_ES6("1,6", code);
    }

    @Test
    public void param() {
        String code =
                "function f(v) {\n"
                        + "  var r = [];\n"
                        + "  for (var n = 0; n < 2; n++) { let q = v; v = 's2'; r.push(q); }\n"
                        + "  return r.join();\n"
                        + "}\n"
                        + "f(0);";
        Utils.assertWithAllModes_ES6("0,s2", code);
    }

    @Test
    public void object() {
        String code =
                "function f() {\n"
                        + "  var v = 0, o;\n"
                        + "  for (var n = 0; n < 2; n++) { let q = v; v = {a:1}; o = q; }\n"
                        + "  return JSON.stringify(o);\n"
                        + "}\n"
                        + "f();";
        Utils.assertWithAllModes_ES6("{\"a\":1}", code);
    }

    @Test
    public void numbersStay() {
        String code =
                "function f() {\n"
                        + "  var s = 0, v = 1;\n"
                        + "  for (var n = 0; n < 5; n++) { let q = v; v = q * 2; s += q; }\n"
                        + "  return String(s);\n"
                        + "}\n"
                        + "f();";
        Utils.assertWithAllModes_ES6("31", code);
    }

    @Test
    public void tryNoAssign() {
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
    public void tryLater() {
        String code =
                "function f() {\n"
                        + "  var x = 1, y;\n"
                        + "  try { y = x; nope(); } catch (e) { x = 's'; }\n"
                        + "  return y + x;\n"
                        + "}\n"
                        + "f();";
        Utils.assertWithAllModes_ES6("1s", code);
    }

    @Test
    public void finallyUndefined() {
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
    public void switchUndefined() {
        String code =
                "function f(a) {\n"
                        + "  var x;\n"
                        + "  switch (a) { case 1: x = 1; }\n"
                        + "  return String(x);\n"
                        + "}\n"
                        + "f(2);";
        Utils.assertWithAllModes_ES6("undefined", code);
    }

    @Test
    public void swap() {
        String code =
                "function f() {\n"
                        + "  var a = 1, b = 'x', r = [];\n"
                        + "  for (var i = 0; i < 3; i++) {\n"
                        + "    var t = a;\n"
                        + "    a = b;\n"
                        + "    b = t;\n"
                        + "    r.push(t);\n"
                        + "  }\n"
                        + "  return r.join();\n"
                        + "}\n"
                        + "f();";
        Utils.assertWithAllModes_ES6("1,x,1", code);
    }

    @Test
    public void backwardChain() {
        String code =
                "function f() {\n"
                        + "  var a = 0, b = 0, c = 0, d = 0, r = [];\n"
                        + "  for (var i = 0; i < 6; i++) {\n"
                        + "    r.push(a);\n"
                        + "    a = b;\n"
                        + "    b = c;\n"
                        + "    c = d;\n"
                        + "    d = 'z';\n"
                        + "  }\n"
                        + "  return r.join();\n"
                        + "}\n"
                        + "f();";
        Utils.assertWithAllModes_ES6("0,0,0,0,z,z", code);
    }

    @Test
    public void nestedLoops() {
        String code =
                "function f() {\n"
                        + "  var a = 0, b = 0, r = [];\n"
                        + "  for (var i = 0; i < 2; i++) {\n"
                        + "    for (var j = 0; j < 2; j++) { r.push(a); a = b; }\n"
                        + "    b = 's';\n"
                        + "  }\n"
                        + "  return r.join();\n"
                        + "}\n"
                        + "f();";
        Utils.assertWithAllModes_ES6("0,0,0,s", code);
    }

    @Test
    public void continueBreak() {
        String code =
                "function f() {\n"
                        + "  var a = 0, b = 0, r = [];\n"
                        + "  for (var i = 0; i < 4; i++) {\n"
                        + "    r.push(a);\n"
                        + "    a = b;\n"
                        + "    if (i == 1) { b = true; continue; }\n"
                        + "    if (i == 3) break;\n"
                        + "  }\n"
                        + "  return r.join();\n"
                        + "}\n"
                        + "f();";
        Utils.assertWithAllModes_ES6("0,0,0,true", code);
    }

    @Test
    public void conditional() {
        String code =
                "function f() {\n"
                        + "  var a = 0, b = 0, r = [];\n"
                        + "  for (var i = 0; i < 3; i++) {\n"
                        + "    a = i ? b : 1;\n"
                        + "    b = null;\n"
                        + "    r.push(a);\n"
                        + "  }\n"
                        + "  return r.map(String).join();\n"
                        + "}\n"
                        + "f();";
        Utils.assertWithAllModes_ES6("1,null,null", code);
    }

    @Test
    public void logical() {
        String code =
                "function f() {\n"
                        + "  var a = 0, b = 0, r = [];\n"
                        + "  for (var i = 0; i < 3; i++) { a = b || 7; b = 's'; r.push(a); }\n"
                        + "  return r.join();\n"
                        + "}\n"
                        + "f();";
        Utils.assertWithAllModes_ES6("7,s,s", code);
    }

    @Test
    public void comma() {
        String code =
                "function f() {\n"
                        + "  var a = 0, b = 0, r = [];\n"
                        + "  for (var i = 0; i < 3; i++) { a = (i, b); b = [i]; r.push(a); }\n"
                        + "  return r.join();\n"
                        + "}\n"
                        + "f();";
        Utils.assertWithAllModes_ES6("0,0,1", code);
    }

    @Test
    public void opAssign() {
        String code =
                "function f() {\n"
                        + "  var a = 0, b = 0, r = [];\n"
                        + "  for (var i = 0; i < 3; i++) { a += b; b = 's'; r.push(a); }\n"
                        + "  return r.join();\n"
                        + "}\n"
                        + "f();";
        Utils.assertWithAllModes_ES6("0,0s,0ss", code);
    }

    @Test
    public void undefinedValue() {
        String code =
                "function f() {\n"
                        + "  var a = 0, b = 0, r = [];\n"
                        + "  for (var i = 0; i < 2; i++) {\n"
                        + "    a = b;\n"
                        + "    b = undefined;\n"
                        + "    r.push(String(a));\n"
                        + "  }\n"
                        + "  return r.join();\n"
                        + "}\n"
                        + "f();";
        Utils.assertWithAllModes_ES6("0,undefined", code);
    }

    @Test
    public void bigint() {
        String code =
                "function f() {\n"
                        + "  var a = 0, b = 0, r = [];\n"
                        + "  for (var i = 0; i < 2; i++) { a = b; b = 5n; r.push(typeof a); }\n"
                        + "  return r.join();\n"
                        + "}\n"
                        + "f();";
        Utils.assertWithAllModes_ES6("number,bigint", code);
    }

    @Test
    public void functionValue() {
        String code =
                "function f() {\n"
                        + "  var a = 0, b = 0, r = [];\n"
                        + "  for (var i = 0; i < 2; i++) { a = b; b = f; r.push(typeof a); }\n"
                        + "  return r.join();\n"
                        + "}\n"
                        + "f();";
        Utils.assertWithAllModes_ES6("number,function", code);
    }

    @Test
    public void labelled() {
        String code =
                "function f() {\n"
                        + "  var a = 0, b = 0, r = [], i = 0;\n"
                        + "  o: while (true) {\n"
                        + "    while (true) {\n"
                        + "      r.push(a);\n"
                        + "      if (i++ > 2) break o;\n"
                        + "      a = b;\n"
                        + "      b = 's';\n"
                        + "      continue o;\n"
                        + "    }\n"
                        + "  }\n"
                        + "  return r.join();\n"
                        + "}\n"
                        + "f();";
        Utils.assertWithAllModes_ES6("0,0,s,s", code);
    }

    @Test
    public void switchLoop() {
        String code =
                "function f() {\n"
                        + "  var a = 0, b = 0, r = [];\n"
                        + "  for (var i = 0; i < 4; i++) {\n"
                        + "    switch (i) {\n"
                        + "      case 0: a = 1;\n"
                        + "      break;\n"
                        + "      case 1: b = 's';\n"
                        + "      break;\n"
                        + "      default: a = b;\n"
                        + "    }\n"
                        + "    r.push(a);\n"
                        + "  }\n"
                        + "  return r.join();\n"
                        + "}\n"
                        + "f();";
        Utils.assertWithAllModes_ES6("1,1,s,s", code);
    }

    @Test
    public void forIn() {
        String code =
                "function f() {\n"
                        + "  var a = 0, b = 0, r = [];\n"
                        + "  for (var k in {x:1, y:2, z:3}) { r.push(a); a = b; b = k; }\n"
                        + "  return r.join();\n"
                        + "}\n"
                        + "f();";
        Utils.assertWithAllModes_ES6("0,0,x", code);
    }

    @Test
    public void sharedByDirectCall() {
        String code =
                "function g(x) { return x; }\n"
                        + "function f() {\n"
                        + "  var a = 0, b = 0, r = [];\n"
                        + "  for (var i = 0; i < 3; i++) { r.push(g(a)); a = b; b = g('s'); }\n"
                        + "  return r.join();\n"
                        + "}\n"
                        + "f();";
        Utils.assertWithAllModes_ES6("0,0,s", code);
    }

    @Test
    public void catchInLoop() {
        String code =
                "function f() {\n"
                        + "  var a = 0, b = 0, r = [];\n"
                        + "  for (var i = 0; i < 3; i++) {\n"
                        + "    r.push(a);\n"
                        + "    a = b;\n"
                        + "    try { throw 1; } catch (e) { b = 'c'; }\n"
                        + "  }\n"
                        + "  return r.join();\n"
                        + "}\n"
                        + "f();";
        Utils.assertWithAllModes_ES6("0,0,c", code);
    }
}
