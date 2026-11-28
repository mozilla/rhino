package org.mozilla.javascript.tests;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;
import org.mozilla.javascript.Context;
import org.mozilla.javascript.ContextFactory;
import org.mozilla.javascript.testutils.Utils;

/** Accesses to an activation's own properties, which compilers address by offset. */
class ActivationOffsetAccessTest {

    @Test
    void readWriteAndIncDec() {
        Utils.assertWithAllModes_ES6(
                "8,4",
                "function f(a) { var b = a; b++; ++b; b += 1; a = b * 2; eval('');"
                        + " return a + ',' + b; }\n"
                        + "f(1)");
    }

    @Test
    void strictReadWrite() {
        Utils.assertWithAllModes_ES6(
                "3",
                "'use strict'; function f(a) { var b; b = a; b++; eval(''); return b; }\n"
                        + "String(f(2))");
    }

    @Test
    void callsAndTypeof() {
        Utils.assertWithAllModes_ES6(
                "6,undefinedfunction",
                "function f() { var h = function(x) { return x * 2; }; var u; eval('');"
                        + " return h(g()) + ',' + typeof u + typeof g;"
                        + " function g() { return 3; } }\n"
                        + "f()");
    }

    @Test
    void functionStatementCanBeReassigned() {
        Utils.assertWithAllModes_ES6(
                "function3",
                "function f() { eval(''); var r = typeof g; g = 3; return r + g;"
                        + " function g() {} }\n"
                        + "f()");
    }

    @Test
    void constRead() {
        Utils.assertWithAllModes_ES6(
                "2", "function f() { const c = 1; eval(''); return c + 1; }\n" + "String(f())");
    }

    @Test
    void letReadBeforeInitialization() {
        Utils.assertEcmaErrorES6(
                "ReferenceError:",
                "function f() { try { throw 0; x = 1; } catch (e) {} return x; let x = 2; }\n"
                        + "f()");
    }

    @Test
    void letTypeofBeforeInitialization() {
        Utils.assertEcmaErrorES6(
                "ReferenceError:", "function f() { eval(''); typeof x; let x = 2; }\n" + "f()");
    }

    @Test
    void letWriteBeforeInitialization() {
        Utils.assertEcmaErrorES6(
                "ReferenceError:", "function f() { eval(''); x = 1; let x = 2; }\n" + "f()");
    }

    @Test
    void letIncDecBeforeInitialization() {
        Utils.assertEcmaErrorES6(
                "ReferenceError:", "function f() { eval(''); x++; let x = 2; }\n" + "f()");
    }

    @Test
    void letCallBeforeInitialization() {
        Utils.assertEcmaErrorES6(
                "ReferenceError:",
                "function f() { eval(''); x(); let x = function() {}; }\n" + "f()");
    }

    @Test
    void constReadBeforeInitialization() {
        Utils.assertEcmaErrorES6(
                "ReferenceError:", "function f() { eval(''); x; const x = 2; }\n" + "f()");
    }

    @Test
    void evalAddsVariables() {
        Utils.assertWithAllModes_ES6(
                "3", "function f(a) { eval('var z = 1'); a++; return a + z; }\n" + "String(f(1))");
    }

    @Test
    void evalPromotesActivationMap() {
        Utils.assertWithAllModes_ES6(
                "3,3,199",
                "function f(a) { var b = 2; var s = '';"
                        + " for (var i = 0; i < 200; i++) s += 'var v' + i + ' = ' + i + ';';"
                        + " eval(s); a += b; b++; return a + ',' + b + ',' + v199; }\n"
                        + "f(1)");
    }

    @Test
    void withShadowsActivation() {
        Utils.assertWithAllModes_ES6(
                "1,4,4,9",
                "function f() { var x = 1; var y = 0; var o = {x: 2}; var r;"
                        + " with (o) { x = 3; x++; r = x; y = 9; }"
                        + " return x + ',' + o.x + ',' + r + ',' + y; }\n"
                        + "f()");
    }

    @Test
    void withBindsBeforeEvaluatingValue() {
        Utils.assertWithAllModes_ES6(
                "1,5",
                "function f() { var x = 1; var o = {x: 2};"
                        + " with (o) { x = (delete o.x, 5); } return x + ',' + o.x; }\n"
                        + "f()");
    }

    @Test
    void catchShadowsActivation() {
        Utils.assertWithAllModes_ES6(
                "1,3,7",
                "function f() { var e = 1; var r; var s;"
                        + " try { throw 2; } catch (e) { e++; r = e; s = 7; }"
                        + " eval(''); return e + ',' + r + ',' + s; }\n"
                        + "f()");
    }

    @Test
    void blockScopeShadowsActivation() {
        Utils.assertWithAllModes_ES6(
                "1,6",
                "function f() { var x = 1; var z; { let x = 2; x++; let y = 5; z = y + 1; }"
                        + " eval(''); return x + ',' + z; }\n"
                        + "f()");
    }

    @Test
    void argumentsAliasesParameters() {
        Utils.assertWithAllModes_1_8(
                "5,7",
                "function f(a) { arguments[0] = 5; var r = a; a = 7;"
                        + " return r + ',' + arguments[0]; }\n"
                        + "f(1)");
    }

    @Test
    void closuresShareActivation() {
        Utils.assertWithAllModes_ES6(
                "2",
                "function f() { var c = 0; eval(''); function inc() { c++; }"
                        + " inc(); inc(); return c; }\n"
                        + "String(f())");
    }

    @Test
    void generatorKeepsActivationAcrossYield() {
        Utils.assertWithAllModes_ES6(
                "2",
                "function* g() { var x = 0; eval(''); while (true) { x++; yield x; } }\n"
                        + "var it = g(); it.next(); String(it.next().value)");
    }

    @Test
    void threadSafeObjects() {
        ContextFactory factory =
                new ContextFactory() {
                    @Override
                    protected boolean hasFeature(Context cx, int featureIndex) {
                        if (featureIndex == Context.FEATURE_THREAD_SAFE_OBJECTS) {
                            return true;
                        }
                        return super.hasFeature(cx, featureIndex);
                    }
                };
        Utils.runWithAllModes(
                factory,
                cx -> {
                    cx.setLanguageVersion(Context.VERSION_ES6);
                    var scope = cx.initStandardObjects();
                    Object result =
                            cx.evaluateString(
                                    scope,
                                    "function f(a) { var b = a; b++; eval('var z = 1');"
                                            + " return a + b + z; }\n"
                                            + "String(f(1))",
                                    "test",
                                    1,
                                    null);
                    assertEquals("4", result);
                    return null;
                });
    }
}
