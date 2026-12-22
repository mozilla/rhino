/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/. */

package org.mozilla.javascript.tests.es6;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;
import org.mozilla.javascript.Context;
import org.mozilla.javascript.Context.EvaluationMethod;
import org.mozilla.javascript.EvaluatorException;
import org.mozilla.javascript.testutils.Utils;

/**
 * Since ES6 a yield expression is an AssignmentExpression; no parentheses are required. A yield
 * inside of the arguments of a call is only supported in interpreted mode.
 */
public class YieldExpressionTest {

    @Test
    public void yieldAsArgument() {
        String code =
                "function f(a, b) { return a + '-' + b; }\n"
                        + "function* g() { return f(yield 1, 2); }\n"
                        + "var it = g(); it.next();\n"
                        + "it.next('x').value;";
        assertInterpreted("x-2", code);
    }

    @Test
    public void yieldAsSecondArgument() {
        String code =
                "function f(a, b) { return a + '-' + b; }\n"
                        + "function* g() { return f(1, yield 2); }\n"
                        + "var it = g(); it.next();\n"
                        + "it.next('x').value;";
        assertInterpreted("1-x", code);
    }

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
    public void yieldStarAsArgument() {
        String code =
                "function* inner() { yield 1; return 'r'; }\n"
                        + "function f(a) { return a; }\n"
                        + "function* g() { return f(yield* inner()); }\n"
                        + "var it = g();\n"
                        + "var res = '' + it.next().value;\n"
                        + "res += ' ' + it.next().value;\n"
                        + "res;";
        assertInterpreted("1 r", code);
    }

    @Test
    public void yieldAsMethodArguments() {
        String code =
                "function* g() {\n"
                        + "  var o = { m: function(a, b) { return a + b; } };\n"
                        + "  return o.m(yield 1, yield 2);\n"
                        + "}\n"
                        + "var it = g(); it.next(); it.next(3);\n"
                        + "it.next(4).value;";
        assertInterpreted(7, code);
    }

    @Test
    public void yieldAsConstructorArgument() {
        String code =
                "function* g() { return new Array(yield 1, 9); }\n"
                        + "var it = g(); it.next();\n"
                        + "'' + it.next(5).value;";
        assertInterpreted("5,9", code);
    }

    @Test
    public void yieldAsArgumentCompiled() {
        Utils.runWithMode(
                cx -> {
                    cx.setLanguageVersion(Context.VERSION_ES6);
                    var scope = cx.initStandardObjects();
                    EvaluatorException e =
                            assertThrows(
                                    EvaluatorException.class,
                                    () ->
                                            cx.evaluateString(
                                                    scope,
                                                    "function* g() { f(yield 1, 2); }",
                                                    "test.js",
                                                    1,
                                                    null));
                    assertTrue(
                            e.getMessage().startsWith("yield expression must be parenthesized"),
                            e.getMessage());
                    return null;
                },
                EvaluationMethod.Compiler);
    }

    @Test
    public void yieldAsArgumentLegacy() {
        Utils.assertEvaluatorException_1_8(
                "yield expression must be parenthesized", "function g() { f(yield 1, 2); }");
    }

    private static void assertInterpreted(final Object expected, final String code) {
        for (EvaluationMethod mode : EvaluationMethod.values()) {
            if (!mode.isInterpreted() || !mode.isValid()) {
                continue;
            }
            Utils.runWithMode(
                    cx -> {
                        cx.setLanguageVersion(Context.VERSION_ES6);
                        var scope = cx.initStandardObjects();
                        Object result = cx.evaluateString(scope, code, "test.js", 1, null);
                        if (expected instanceof Integer && result instanceof Number) {
                            assertEquals(
                                    ((Integer) expected).doubleValue(),
                                    ((Number) result).doubleValue(),
                                    mode.name());
                        } else {
                            assertEquals(expected, result, mode.name());
                        }
                        return null;
                    },
                    mode);
        }
    }
}
