/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/. */

package org.mozilla.javascript.tests.es6;

import org.junit.jupiter.api.Test;
import org.mozilla.javascript.testutils.Utils;

/**
 * Smoke tests for function, let and const declarations in a loop or if statement without braces.
 * They are not allowed as the body itself, but they are inside of a function or catch block in this
 * body.
 *
 * <p>These are separate methods to make debugging easy. The complete suite is in
 * declaration-in-unbraced-body.js, see {@link DeclarationInUnbracedBody2Test}.
 */
public class DeclarationInUnbracedBodyTest {

    // Declarations in a function

    @Test
    public void functionInFunctionInFor() {
        String code =
                "var r = 0;\n"
                        + "for (var i = 0; i < 2; i++) (function () {\n"
                        + "  function f() { r++; } f();\n"
                        + "})();\n"
                        + "r";
        Utils.assertWithAllModes_ES6(2, code);
    }

    @Test
    public void letInFunctionInForIn() {
        String code =
                "var r = 0;\n"
                        + "for (var k in { a: 1, b: 2 }) (function () {\n"
                        + "  let x = 1; r += x;\n"
                        + "})();\n"
                        + "r";
        Utils.assertWithAllModes_ES6(2, code);
    }

    @Test
    public void constInFunctionInForOf() {
        String code =
                "var r = 0;\n"
                        + "for (var v of [1, 2]) (function () {\n"
                        + "  const x = 1; r += x;\n"
                        + "})();\n"
                        + "r";
        Utils.assertWithAllModes_ES6(2, code);
    }

    @Test
    public void letInFunctionInWhile() {
        String code =
                "var r = 0;\n"
                        + "while (r < 2) (function () {\n"
                        + "  let x = 1; r += x;\n"
                        + "})();\n"
                        + "r";
        Utils.assertWithAllModes_ES6(2, code);
    }

    @Test
    public void functionInFunctionInDoWhile() {
        String code =
                "var r = 0;\n"
                        + "do (function () {\n"
                        + "  function f() { r++; } f();\n"
                        + "})(); while (r < 2);\n"
                        + "r";
        Utils.assertWithAllModes_ES6(2, code);
    }

    @Test
    public void letInFunctionInIf() {
        String code =
                "var r = 0;\n"
                        + "if (true) (function () {\n"
                        + "  let x = 1; r += x;\n"
                        + "})();\n"
                        + "r";
        Utils.assertWithAllModes_ES6(1, code);
    }

    @Test
    public void constInFunctionInElse() {
        String code =
                "var r = 0;\n"
                        + "if (false); else (function () {\n"
                        + "  const x = 1; r += x;\n"
                        + "})();\n"
                        + "r";
        Utils.assertWithAllModes_ES6(1, code);
    }

    @Test
    public void constInArrowCallback() {
        String code =
                "var r = 0;\n"
                        + "while (r < 2) [1].forEach(e => {\n"
                        + "  const x = 1; r += x;\n"
                        + "});\n"
                        + "r";
        Utils.assertWithAllModes_ES6(2, code);
    }

    @Test
    public void letInMethod() {
        String code =
                "var r = 0;\n"
                        + "while (r < 2) ({ m() {\n"
                        + "  let x = 1; r += x;\n"
                        + "} }).m();\n"
                        + "r";
        Utils.assertWithAllModes_ES6(2, code);
    }

    @Test
    public void functionInGenerator() {
        String code =
                "var r = 0;\n"
                        + "while (r < 2) (function* () {\n"
                        + "  function f() { r++; } f();\n"
                        + "})().next();\n"
                        + "r";
        Utils.assertWithAllModes_ES6(2, code);
    }

    @Test
    public void functionInNestedLoops() {
        String code =
                "var r = 0;\n"
                        + "for (var i = 0; i < 2; i++)\n"
                        + "  for (var j of [1, 2])\n"
                        + "    if (j) (function () { let x = j; r += x; })();\n"
                        + "r";
        Utils.assertWithAllModes_ES6(6, code);
    }

    @Test
    public void functionInDefaultParameter() {
        String code =
                "var r = 0;\n"
                        + "while (r < 2) (function (a = function () { let x = 1; return x; }) {\n"
                        + "  r += a();\n"
                        + "})();\n"
                        + "r";
        Utils.assertWithAllModes_ES6(2, code);
    }

    @Test
    public void letInFunctionIsNewInEveryIteration() {
        String code =
                "var l = [];\n"
                        + "for (var i = 0; i < 3; i++) (function () {\n"
                        + "  let x = i; l.push(() => x);\n"
                        + "})();\n"
                        + "l.map(f => f()).join()";
        Utils.assertWithAllModes_ES6("0,1,2", code);
    }

    @Test
    public void issueMinified() {
        String code = "for(var n=0;n<1;n++)!function(){function a(){}a()}();\n" + "'ok'";
        Utils.assertWithAllModes_ES6("ok", code);
    }

    // Declarations in a catch block

    @Test
    public void functionInCatchBlockInFor() {
        String code =
                "var r = 0;\n"
                        + "for (var i = 0; i < 2; i++) try { throw 1; } catch (e) {\n"
                        + "  function f() { r++; } f();\n"
                        + "}\n"
                        + "r";
        Utils.assertWithAllModes_ES6(2, code);
    }

    @Test
    public void letInCatchBlockInWhile() {
        String code =
                "var r = 0;\n"
                        + "while (r < 2) try { throw 1; } catch (e) {\n"
                        + "  let x = 1; r += x;\n"
                        + "}\n"
                        + "r";
        Utils.assertWithAllModes_ES6(2, code);
    }

    @Test
    public void constInCatchBlockInIf() {
        String code =
                "var r = 0;\n"
                        + "if (true) try { throw 1; } catch (e) {\n"
                        + "  const x = 1; r += x;\n"
                        + "}\n"
                        + "r";
        Utils.assertWithAllModes_ES6(1, code);
    }

    @Test
    public void functionInCatchBlockInElse() {
        String code =
                "var r = 0;\n"
                        + "if (false); else try { throw 1; } catch (e) {\n"
                        + "  function f() { r++; } f();\n"
                        + "}\n"
                        + "r";
        Utils.assertWithAllModes_ES6(1, code);
    }

    @Test
    public void catchBlockWithoutParameter() {
        String code =
                "var r = 0;\n"
                        + "while (r < 2) try { throw 1; } catch {\n"
                        + "  function f() { return 1; } let x = f(); const y = x; r += y;\n"
                        + "}\n"
                        + "r";
        Utils.assertWithAllModes_ES6(2, code);
    }

    @Test
    public void catchBlockInCatchBlock() {
        String code =
                "var r = 0;\n"
                        + "while (r < 2) try { throw 1; } catch (e) {\n"
                        + "  try { throw 2; } catch (e2) { let x = 1; r += x; }\n"
                        + "  let y = 0; const z = y; r += z;\n"
                        + "}\n"
                        + "r";
        Utils.assertWithAllModes_ES6(2, code);
    }

    @Test
    public void functionInCatchBlock() {
        String code =
                "var r = 0;\n"
                        + "while (r < 2) try { throw 1; } catch (e) {\n"
                        + "  (function () { let x = 1; r += x; })();\n"
                        + "  let y = 0; const z = y; r += z;\n"
                        + "}\n"
                        + "r";
        Utils.assertWithAllModes_ES6(2, code);
    }

    // Function declaration as the body of an if statement, which is allowed in sloppy mode

    @Test
    public void functionAsIfBody() {
        String code =
                "if (true) function f() {\n"
                        + "  let x = 1; const y = x; function g() { return y; } return g();\n"
                        + "}\n"
                        + "f()";
        Utils.assertWithAllModes_ES6(1, code);
    }

    // Only possible in Rhino

    @Test
    public void functionInForEachIn() {
        String code =
                "var r = 0;\n"
                        + "for each (var v in [1, 2]) (function () { let x = v; r += x; })();\n"
                        + "r";
        Utils.assertWithAllModes_ES6(3, code);
    }

    @Test
    public void catchBlockWithCondition() {
        String code =
                "var r = 0;\n"
                        + "while (r < 2) try { throw 1; }\n"
                        + "  catch (e if e === 2) { let x = 5; r += x; }\n"
                        + "  catch (e if e === 1) { let x = 1; const y = x; r += y; }\n"
                        + "  catch (e) { const x = 7; r += x; }\n"
                        + "r";
        Utils.assertWithAllModes_ES6(2, code);
    }

    @Test
    public void letInFunctionInLoop_1_8() {
        String code =
                "var r = 0;\n"
                        + "while (r < 2) (function () {\n"
                        + "  let x = 1; function f() { r += x; } f();\n"
                        + "})();\n"
                        + "r";
        Utils.assertWithAllModes_1_8(2, code);
    }

    @Test
    public void letInCatchBlockInLoop_1_8() {
        String code =
                "var r = 0;\n"
                        + "while (r < 2) try { throw 1; } catch (e) { let x = 1; r += x; }\n"
                        + "r";
        Utils.assertWithAllModes_1_8(2, code);
    }

    // Declarations directly in the body are still not allowed

    @Test
    public void notAllowedLetInWhile() {
        String code = "while (false) let x = 1;";
        Utils.assertEvaluatorExceptionES6(
                "let declaration not directly within block (test#1)", code);
    }

    @Test
    public void notAllowedConstInIf() {
        String code = "if (true) const x = 1;";
        Utils.assertEvaluatorExceptionES6(
                "const declarations may only appear at the top level or within a block. (test#1)",
                code);
    }

    @Test
    public void notAllowedFunctionInFor() {
        String code = "for (var i = 0; i < 2; i++) function f() {}";
        Utils.assertEvaluatorExceptionES6(
                "let declaration not directly within block (test#1)", code);
    }

    @Test
    public void notAllowedStrictFunctionInIf() {
        String code = "'use strict'; if (true) function f() {}";
        Utils.assertEvaluatorExceptionES6(
                "let declaration not directly within block (test#1)", code);
    }

    @Test
    public void notAllowedLetInWhileInFunction() {
        String code = "while (false) (function () { while (false) let x = 1; })();";
        Utils.assertEvaluatorExceptionES6(
                "let declaration not directly within block (test#1)", code);
    }

    @Test
    public void notAllowedConstInIfInCatchBlock() {
        String code = "while (false) try {} catch (e) { if (true) const x = 1; }";
        Utils.assertEvaluatorExceptionES6(
                "const declarations may only appear at the top level or within a block. (test#1)",
                code);
    }

    @Test
    public void notAllowedConstInIfAfterFunction() {
        String code = "if (true) with (function () { let y = 1; }) const x = 1;";
        Utils.assertEvaluatorExceptionES6(
                "const declarations may only appear at the top level or within a block. (test#1)",
                code);
    }

    @Test
    public void notAllowedLetInFinallyWithoutBracesInIf() {
        String code = "if (true) try {} catch (e) { let y = 1; } finally let x = 1;";
        Utils.assertEvaluatorExceptionES6(
                "let declaration not directly within block (test#1)", code);
    }
}
