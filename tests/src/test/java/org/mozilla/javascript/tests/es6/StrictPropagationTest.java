package org.mozilla.javascript.tests.es6;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;
import org.mozilla.javascript.Context;
import org.mozilla.javascript.LambdaFunction;
import org.mozilla.javascript.SerializableCallable;
import org.mozilla.javascript.TopLevel;
import org.mozilla.javascript.testutils.Utils;

public class StrictPropagationTest {

    @Test
    public void strictIsNotPropagatedWhenLoadingDynamically() {
        final String outer = "function outer() { 'use strict'; includeDynamic() } outer(); x";
        // This works in non-strict mode, and is a ReferenceError in strict mode
        final String nested = "(function() { x = 'x'; })()";

        Utils.runWithAllModes(
                cx -> {
                    cx.setLanguageVersion(Context.VERSION_ES6);
                    TopLevel scope = cx.initStandardObjects(new TopLevel());

                    SerializableCallable includeDynamic =
                            (cx2, scope2, thisObj, args) ->
                                    cx2.evaluateString(scope2, nested, "nested", 1, null);
                    scope.put(
                            "includeDynamic",
                            scope,
                            new LambdaFunction(scope, "includeDynamic", 0, includeDynamic));

                    Object res = cx.evaluateString(scope, outer, "outer", 1, null);
                    assertEquals("x", res);

                    return null;
                });
    }

    private static final String WRITE_TO_FROZEN =
            "var o = Object.freeze({ a: 1 });\n"
                    + "try { o.a = 2; r = 'ignored'; } catch (e) { r = e.name; }\n";

    @Test
    public void sloppyCallerAfterStrictFunctionThrew() {
        String script =
                "function f() { 'use strict'; throw 1; }\n"
                        + "var r;\n"
                        + "try { f(); } catch (e) {}\n"
                        + WRITE_TO_FROZEN
                        + "r";
        Utils.assertWithAllModes_ES6("ignored", script);
    }

    @Test
    public void sloppyCallerAfterStrictFunctionWithActivationThrew() {
        String script =
                "function f() { 'use strict'; var g = () => arguments; throw g(); }\n"
                        + "var r;\n"
                        + "try { f(); } catch (e) {}\n"
                        + WRITE_TO_FROZEN
                        + "r";
        Utils.assertWithAllModes_ES6("ignored", script);
    }

    @Test
    public void strictCallerAfterSloppyFunctionThrew() {
        String script =
                "function f() { throw 1; }\n"
                        + "function caller() {\n"
                        + "  'use strict';\n"
                        + "  var r;\n"
                        + "  try { f(); } catch (e) {}\n"
                        + WRITE_TO_FROZEN
                        + "  return r;\n"
                        + "}\n"
                        + "caller()";
        Utils.assertWithAllModes_ES6("TypeError", script);
    }

    @Test
    public void strictCallerAfterSloppyFunctionWithActivationThrew() {
        String script =
                "function f() { var g = function() { return arguments; }; throw g(); }\n"
                        + "function caller() {\n"
                        + "  'use strict';\n"
                        + "  var r;\n"
                        + "  try { f(); } catch (e) {}\n"
                        + WRITE_TO_FROZEN
                        + "  return r;\n"
                        + "}\n"
                        + "caller()";
        Utils.assertWithAllModes_ES6("TypeError", script);
    }

    @Test
    public void sloppyCallerAfterStrictFunctionThrewThroughSloppyOne() {
        String script =
                "function inner() { 'use strict'; throw 1; }\n"
                        + "function middle() { inner(); }\n"
                        + "var r;\n"
                        + "try { middle(); } catch (e) {}\n"
                        + WRITE_TO_FROZEN
                        + "r";
        Utils.assertWithAllModes_ES6("ignored", script);
    }

    @Test
    public void strictCallerAfterSloppyFunctionThrewThroughStrictOne() {
        String script =
                "function inner() { throw 1; }\n"
                        + "function middle() { 'use strict'; inner(); }\n"
                        + "function caller() {\n"
                        + "  'use strict';\n"
                        + "  var r;\n"
                        + "  try { middle(); } catch (e) {}\n"
                        + WRITE_TO_FROZEN
                        + "  return r;\n"
                        + "}\n"
                        + "caller()";
        Utils.assertWithAllModes_ES6("TypeError", script);
    }
}
