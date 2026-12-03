package org.mozilla.javascript.tests;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;
import org.mozilla.javascript.Context;
import org.mozilla.javascript.testutils.Utils;

class ActivationPropertiesTest {

    @Test
    void paramsAndVars() {
        Utils.assertWithAllModes_ES6(
                "1,2,undefined,undefined",
                "function f(a, b, c) { var d; return eval('[String(a), b, String(c), String(d)].join()'); }\n"
                        + "f(1, 2)");
    }

    @Test
    void duplicateParamsUseLastValue() {
        Utils.assertWithAllModes_1_8(
                "2", "function f(a, a) { return eval('a'); }\n" + "String(f(1, 2))");
    }

    @Test
    void duplicateParamsMissingArgIsUndefined() {
        Utils.assertWithAllModes_1_8(
                "undefined", "function f(a, a) { return eval('a'); }\n" + "String(f(1))");
    }

    @Test
    void varSharingParamNameKeepsArgument() {
        Utils.assertWithAllModes_ES6(
                "1", "function f(a) { var a; return eval('a'); }\n" + "String(f(1))");
    }

    @Test
    void restParam() {
        Utils.assertWithAllModes_ES6(
                "1|2,3|0",
                "function f(a, ...r) { return eval('a + \"|\" + r.join()'); }\n"
                        + "function g(a, ...r) { return eval('r.length'); }\n"
                        + "f(1, 2, 3) + '|' + g()");
    }

    @Test
    void argumentsObject() {
        Utils.assertWithAllModes_ES6(
                "3,true",
                "function f(a) { return eval('arguments.length + \",\" + (arguments[2] === 3)'); }\n"
                        + "f(1, 2, 3)");
    }

    @Test
    void paramNamedArgumentsShadowsArgumentsObject() {
        Utils.assertWithAllModes_ES6(
                "7", "function f(arguments) { return eval('arguments'); }\n" + "String(f(7))");
    }

    @Test
    void varNamedArgumentsIsArgumentsObject() {
        Utils.assertWithAllModes_ES6(
                "2",
                "function f(a) { var arguments; return eval('arguments.length'); }\n"
                        + "String(f(1, 2))");
    }

    @Test
    void arrowFunctionUsesOuterArguments() {
        Utils.assertWithAllModes_ES6(
                "3",
                "function f() { var g = () => eval('arguments.length'); return g(); }\n"
                        + "String(f(1, 2, 3))");
    }

    @Test
    void functionStatementSharingVarName() {
        Utils.assertWithAllModes_ES6(
                "function",
                "function f() { var g; function g() {} return eval('typeof g'); }\n" + "f()");
    }

    @Test
    void constVar() {
        Utils.assertWithAllModes_1_8(
                "1", "function f() { const c = 1; c = 2; return eval('c'); }\n" + "String(f())");
    }

    @Test
    void newPropertiesCanBeAdded() {
        Utils.assertWithAllModes_ES6(
                "1,2",
                "function f(a) { eval('var b = 2'); return eval('a + \",\" + b'); }\n" + "f(1)");
    }

    @Test
    void threadSafeObjects() {
        Utils.runWithAllModes(
                Utils.contextFactoryWithFeatures(Context.FEATURE_THREAD_SAFE_OBJECTS),
                cx -> {
                    cx.setLanguageVersion(Context.VERSION_ES6);
                    var scope = cx.initStandardObjects();
                    var result =
                            cx.evaluateString(
                                    scope,
                                    "function f(a, ...r) { var v = 3; eval('var w = 4');"
                                            + " return eval('[a, r.join(), v, w, arguments.length].join()'); }\n"
                                            + "f(1, 2, 3)",
                                    "test",
                                    1,
                                    null);
                    assertEquals("1,2,3,3,4,3", result);
                    return null;
                });
    }
}
