/* -*- Mode: java; tab-width: 8; indent-tabs-mode: nil; c-basic-offset: 4 -*-
 *
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/. */

package org.mozilla.javascript.tests;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.InputStreamReader;
import java.io.Reader;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.Test;
import org.mozilla.javascript.Callable;
import org.mozilla.javascript.Context;
import org.mozilla.javascript.Context.EvaluationMethod;
import org.mozilla.javascript.ContinuationPending;
import org.mozilla.javascript.Interpreter;
import org.mozilla.javascript.NativeContinuation;
import org.mozilla.javascript.ScriptableObject;
import org.mozilla.javascript.TopLevel;

public class ContinuationComparisonTest {

    @Test
    public void test1() throws Exception {
        // Create two identical executions
        NativeContinuation c1 = createContinuation();
        NativeContinuation c2 = createContinuation();

        assertTrue(NativeContinuation.equalImplementations(c1, c2));
    }

    private static final String HOLD =
            "function hold(i) { return function () { return i; }; }\n"
                    + "function test(v) { var f = hold(v); v = 0; capture(); return f(); }";

    @Test
    public void closuresWithDifferentCapturedValues() {
        assertFalse(equalAfterCapture(HOLD, "0", "1"));
    }

    @Test
    public void closuresWithSameCapturedValues() {
        assertTrue(equalAfterCapture(HOLD, "1", "1"));
    }

    @Test
    public void arrowFunctionsWithDifferentThis() {
        String source =
                "function hold() { return () => this.i; }\n"
                        + "function test(o) { var f = hold.call(o); o = null; capture(); return f(); }";
        assertFalse(equalAfterCapture(source, "({i: 0})", "({i: 1})"));
        assertTrue(equalAfterCapture(source, "({i: 1})", "({i: 1})"));
    }

    @Test
    public void arrowFunctionsWithDifferentNewTarget() {
        String source =
                "function A() {} A.x = 0; function B() {} B.x = 1;\n"
                        + "function Hold() { return () => new.target.x; }\n"
                        + "function test(c) {"
                        + " var f = Reflect.construct(Hold, [], c); c = null; capture(); return f(); }";
        assertFalse(equalAfterCapture(source, "A", "B"));
        assertTrue(equalAfterCapture(source, "A", "A"));
    }

    @Test
    public void methodsWithDifferentHomeObject() {
        String source =
                "function hold(p) { var o = {__proto__: p, m() { return super.i; }};"
                        + " p = null; var m = o.m; o = null; return m; }\n"
                        + "function test(p) { var f = hold(p); p = null; capture(); return f(); }";
        assertFalse(equalAfterCapture(source, "({i: 0})", "({i: 1})"));
        assertTrue(equalAfterCapture(source, "({i: 1})", "({i: 1})"));
    }

    @Test
    public void functionsWithDifferentProperties() {
        String source =
                "function hold(i) { var f = function () {}; f.i = i; i = 0; return f; }\n"
                        + "function test(v) { var f = hold(v); v = 0; capture(); return f.i; }";
        assertFalse(equalAfterCapture(source, "0", "1"));
        assertTrue(equalAfterCapture(source, "1", "1"));
    }

    @Test
    public void thisOfRegularFunctionCreatorIsIgnored() {
        String source =
                "function hold() { return function () { return 1; }; }\n"
                        + "function test(o) { var f = hold.call(o); o = null; capture(); return f(); }";
        assertTrue(equalAfterCapture(source, "({i: 0})", "({i: 1})"));
    }

    @Test
    public void selfReferencingClosures() {
        String source =
                "function hold(i) { var o = {}; o.f = function g() { return o.f === g ? i : -1; };"
                        + " o.f.owner = o; return o.f; }\n"
                        + "function test(v) { var f = hold(v); v = 0; capture(); return f(); }";
        assertFalse(equalAfterCapture(source, "0", "1"));
        assertTrue(equalAfterCapture(source, "1", "1"));
    }

    @Test
    public void strictClosureOverArguments() {
        String source =
                "function hold(i) { 'use strict'; arguments; return function () { return i; }; }\n"
                        + "function test(v) { var f = hold(v); v = 0; capture(); return f(); }";
        assertTrue(equalAfterCapture(source, "1", "1"));
    }

    @Test
    public void closuresInSeparateGlobals() {
        for (int version : new int[] {Context.VERSION_DEFAULT, Context.VERSION_ES6}) {
            try (Context cx = Context.enter()) {
                cx.setLanguageVersion(version);
                cx.setEvaluationMethod(EvaluationMethod.Interpreter);
                NativeContinuation one = captureCall(cx, newGlobal(cx, HOLD), "1");
                NativeContinuation sameOne = captureCall(cx, newGlobal(cx, HOLD), "1");
                NativeContinuation zero = captureCall(cx, newGlobal(cx, HOLD), "0");
                assertTrue(NativeContinuation.equalImplementations(one, sameOne));
                assertFalse(NativeContinuation.equalImplementations(one, zero));
            }
        }
    }

    private static boolean equalAfterCapture(String source, String arg1, String arg2) {
        try (Context cx = Context.enter()) {
            cx.setLanguageVersion(Context.VERSION_ES6);
            cx.setEvaluationMethod(EvaluationMethod.Interpreter);
            TopLevel global = newGlobal(cx, source);
            return NativeContinuation.equalImplementations(
                    captureCall(cx, global, arg1), captureCall(cx, global, arg2));
        }
    }

    private static TopLevel newGlobal(Context cx, String source) {
        TopLevel global = cx.initStandardObjects();
        ScriptableObject.putProperty(
                global,
                "capture",
                (Callable)
                        (c, scope, thisObj, args) -> {
                            throw c.captureContinuation();
                        });
        cx.evaluateString(global, source, "test.js", 1, null);
        return global;
    }

    private static NativeContinuation captureCall(Context cx, TopLevel global, String arg) {
        Object value = cx.evaluateString(global, arg, "arg.js", 1, null);
        Callable test = (Callable) ScriptableObject.getProperty(global, "test");
        ContinuationPending pending =
                assertThrows(
                        ContinuationPending.class,
                        () -> cx.callFunctionWithContinuations(test, global, new Object[] {value}));
        return (NativeContinuation) pending.getContinuation();
    }

    private NativeContinuation createContinuation() throws Exception {
        try (Context cx = Context.enter()) {
            cx.setLanguageVersion(Context.VERSION_DEFAULT);
            cx.setEvaluationMethod(EvaluationMethod.Interpreter);
            TopLevel global = cx.initStandardObjects();
            final AtomicReference<NativeContinuation> captured = new AtomicReference<>();
            ScriptableObject.putProperty(
                    global,
                    "capture",
                    (Callable)
                            (c, scope, thisObj, args) -> {
                                captured.set(Interpreter.captureContinuation(c));
                                return null;
                            });

            // Evaluate program
            try (Reader r =
                    new InputStreamReader(
                            getClass().getResourceAsStream("ContinuationComparisonTest.js"))) {
                cx.executeScriptWithContinuations(
                        cx.compileReader(r, "ContinuationComparisonTest.js", 1, null), global);
            }
            // Make the global standard again
            global.delete("capture");

            return captured.get();
        }
    }
}
