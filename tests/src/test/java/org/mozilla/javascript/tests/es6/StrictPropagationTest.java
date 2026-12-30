package org.mozilla.javascript.tests.es6;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;
import org.mozilla.javascript.Context;
import org.mozilla.javascript.LambdaFunction;
import org.mozilla.javascript.NativeObject;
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

    @Test
    public void strictIsNotPropagatedWhenRunningDynamically() {
        final String outer = "function outer() { 'use strict'; return includeDynamic() } outer()";
        final String nested = "var r;\n" + WRITE_TO_FROZEN + "r";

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
                    assertEquals("ignored", res);

                    return null;
                });
    }

    private static final String WITH_STATEMENT = "with ({ a: 1 }) { a }";

    private static String strictCaller(String body) {
        return "function caller() {\n  'use strict';\n" + body + "}\ncaller()";
    }

    @Test
    public void indirectEvalInStrictCallerIsSloppy() {
        String script = strictCaller("  var e = eval;\n  return e('" + WITH_STATEMENT + "');\n");
        Utils.assertWithAllModes_ES6(1, script);
    }

    @Test
    public void optionalEvalCallInStrictCallerIsSloppy() {
        String script = strictCaller("  return eval?.('" + WITH_STATEMENT + "');\n");
        Utils.assertWithAllModes_ES6(1, script);
    }

    @Test
    public void foldedEvalTargetInStrictCallerIsSloppy() {
        String script = strictCaller("  return (1 && eval)('" + WITH_STATEMENT + "');\n");
        Utils.assertWithAllModes_ES6(1, script);
    }

    @Test
    public void parenthesizedEvalInStrictCallerIsStrict() {
        String script =
                strictCaller(
                        "  try { return (eval)('"
                                + WITH_STATEMENT
                                + "'); } catch (e) { return e.name; }\n");
        Utils.assertWithAllModes_ES6("SyntaxError", script);
    }

    @Test
    public void evalThroughWithObjectInStrictCallerIsStrict() {
        String script =
                "with (Object.create(this)) {\n"
                        + "  (function() {\n"
                        + "    'use strict';\n"
                        + "    try { return eval('"
                        + WITH_STATEMENT
                        + "'); } catch (e) { return e.name; }\n"
                        + "  })();\n"
                        + "}";
        Utils.assertWithAllModes_ES6("SyntaxError", script);
    }

    @Test
    public void evalThroughWithObjectInSloppyCallerIsSloppy() {
        String script =
                "with (Object.create(this)) {\n"
                        + "  (function() { var a = 1; return eval('with ({}) { a }'); })();\n"
                        + "}";
        Utils.assertWithAllModes_ES6(1, script);
    }

    @Test
    public void evalFromAnotherRealmDoesNotInheritStrictness() {
        Utils.runWithAllModes(
                cx -> {
                    cx.setLanguageVersion(Context.VERSION_ES6);
                    TopLevel scope = TopLevel.createIsolate(cx.initSafeStandardObjects());
                    TopLevel other = cx.initSafeStandardObjects();
                    scope.put("otherEval", scope, other.get("eval", other));
                    String script =
                            "with ({eval: otherEval}) {\n"
                                    + "  (function() { 'use strict'; return eval('"
                                    + WITH_STATEMENT
                                    + "'); })();\n"
                                    + "}";
                    assertEquals(1, cx.evaluateString(scope, script, "test", 1, null));
                    return null;
                });
    }

    @Test
    public void evalThroughWithObjectKeepsPrimitiveThis() {
        String script =
                "with ({eval: eval}) {\n"
                        + "  (function() { 'use strict'; return eval('typeof this'); }).call(7);\n"
                        + "}";
        Utils.assertWithAllModes_ES6("number", script);
    }

    @Test
    public void directEvalInScopeWithoutCachedBuiltins() {
        Utils.runWithAllModes(
                cx -> {
                    cx.setLanguageVersion(Context.VERSION_ES6);
                    TopLevel shared = cx.initStandardObjects(new TopLevel());
                    NativeObject global = new NativeObject();
                    global.setPrototype(shared.getGlobalThis());
                    TopLevel scope = new TopLevel(global);
                    String script = "(function() { var a = 1; return eval('typeof a'); })()";
                    assertEquals("number", cx.evaluateString(scope, script, "test", 1, null));
                    return null;
                });
    }

    @Test
    public void replacedEvalIsNotCachedAsBuiltin() {
        Utils.runWithAllModes(
                cx -> {
                    cx.setLanguageVersion(Context.VERSION_ES6);
                    TopLevel scope = cx.initStandardObjects(new TopLevel());
                    cx.evaluateString(
                            scope, "eval = function() { return 'mine'; }", "test", 1, null);
                    scope.cacheBuiltins(false);
                    assertEquals("mine", cx.evaluateString(scope, "eval('1')", "test", 1, null));
                    return null;
                });
    }

    @Test
    public void indirectEvalInStrictCallerRunsSloppy() {
        String script = strictCaller("  return (0, eval)(`var r;\n" + WRITE_TO_FROZEN + "r`);\n");
        Utils.assertWithAllModes_ES6("ignored", script);
    }

    @Test
    public void strictEvalInSloppyCallerRunsStrict() {
        String script = "eval(`'use strict'; var r;\n" + WRITE_TO_FROZEN + "r`)";
        Utils.assertWithAllModes_ES6("TypeError", script);
    }

    @Test
    public void strictCallerAfterIndirectEval() {
        String script =
                strictCaller("  var r;\n  (0, eval)('1');\n" + WRITE_TO_FROZEN + "  return r;\n");
        Utils.assertWithAllModes_ES6("TypeError", script);
    }

    @Test
    public void strictCallerAfterIndirectEvalThrew() {
        String script =
                strictCaller(
                        "  var r;\n"
                                + "  try { (0, eval)('throw 1'); } catch (e) {}\n"
                                + WRITE_TO_FROZEN
                                + "  return r;\n");
        Utils.assertWithAllModes_ES6("TypeError", script);
    }

    @Test
    public void sloppyGeneratorResumedByStrictCaller() {
        String script =
                "function* g() {\n"
                        + "  var r;\n"
                        + "  yield 1;\n"
                        + WRITE_TO_FROZEN
                        + "  yield r;\n"
                        + "}\n"
                        + strictCaller("  var it = g();\n  it.next();\n  return it.next().value\n");
        Utils.assertWithAllModes_ES6("ignored", script);
    }

    @Test
    public void strictCallerAfterGeneratorFromIndirectEval() {
        String script =
                strictCaller(
                        "  var r;\n"
                                + "  var it = (0, eval)('(function*() { yield 1; })()');\n"
                                + "  Array.from(it);\n"
                                + WRITE_TO_FROZEN
                                + "  return r;\n");
        Utils.assertWithAllModes_ES6("TypeError", script);
    }

    @Test
    public void strictCallerAfterGeneratorFromIndirectEvalThrew() {
        String script =
                strictCaller(
                        "  var r;\n"
                                + "  var it = (0, eval)('(function*() { yield 1; throw 2; })()');\n"
                                + "  try { Array.from(it); } catch (e) {}\n"
                                + WRITE_TO_FROZEN
                                + "  return r;\n");
        Utils.assertWithAllModes_ES6("TypeError", script);
    }

    private static String strictGenerator(String parameter) {
        return "var g = (function() {\n"
                + "  'use strict';\n"
                + "  return function*("
                + parameter
                + ") { yield a; };\n"
                + "})();\n";
    }

    @Test
    public void strictGeneratorDefaultParameterIsStrict() {
        String script =
                strictGenerator("a = eval('" + WITH_STATEMENT + "')")
                        + "var r;\n"
                        + "try { r = g().next().value; } catch (e) { r = e.name; }\n"
                        + "r";
        Utils.assertWithAllModes_ES6("SyntaxError", script);
    }

    @Test
    public void sloppyCallerAfterStrictGeneratorDefaultParameter() {
        String script = strictGenerator("a = 1") + "var r;\ng();\n" + WRITE_TO_FROZEN + "r";
        Utils.assertWithAllModes_ES6("ignored", script);
    }

    @Test
    public void sloppyCallerAfterStrictGeneratorDefaultParameterThrew() {
        String script =
                strictGenerator("a = null.x")
                        + "var r;\n"
                        + "try { g(); } catch (e) {}\n"
                        + WRITE_TO_FROZEN
                        + "r";
        Utils.assertWithAllModes_ES6("ignored", script);
    }
}
