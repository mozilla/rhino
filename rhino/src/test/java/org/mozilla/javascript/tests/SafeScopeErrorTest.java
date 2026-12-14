package org.mozilla.javascript.tests;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.DayOfWeek;
import org.junit.jupiter.api.Test;
import org.mozilla.javascript.Context;
import org.mozilla.javascript.ContextFactory;
import org.mozilla.javascript.Scriptable;
import org.mozilla.javascript.ScriptableObject;
import org.mozilla.javascript.testutils.Utils;

/**
 * Scopes initialized with {@link Context#initSafeStandardObjects()} must not expose the underlying
 * Java exception on caught error objects, while scopes initialized with {@link
 * Context#initStandardObjects()} still do.
 */
class SafeScopeErrorTest {

    private static final boolean[] MODES = {true, false};

    private static final String PROBE =
            "(function () {"
                    + "var out = {};"
                    + "try {"
                    + "null.foo;"
                    + "} catch (e) {"
                    + "out.rhinoException = ('rhinoException' in e);"
                    + "out.javaException = ('javaException' in e);"
                    + "out.name = e.name;"
                    + "out.lineNumber = e.lineNumber;"
                    + "}"
                    + "return out;"
                    + "})();";

    private static final String REFLECTION_CHAIN =
            "(function () {"
                    + "var out = {ok: false};"
                    + "try {"
                    + "try {"
                    + "null.foo;"
                    + "} catch (e) {"
                    + "var cls = e.rhinoException.getClass();"
                    + "var R = cls.forName('java.lang.Runtime');"
                    + "var rt = R.getMethod('getRuntime', null).invoke(null, null);"
                    + "out.free = '' + rt.freeMemory();"
                    + "out.ok = true;"
                    + "}"
                    + "} catch (err) {"
                    + "out.ok = false;"
                    + "}"
                    + "return out;"
                    + "})();";

    private static final String HOST_PROBE =
            "(function () {"
                    + "var out = {};"
                    + "try {"
                    + "boomer.boom();"
                    + "} catch (e) {"
                    + "out.rhinoException = ('rhinoException' in e);"
                    + "out.javaException = ('javaException' in e);"
                    + "out.name = e.name;"
                    + "}"
                    + "return out;"
                    + "})();";

    private static final String EXCEPTION_PROBE =
            "(function () {"
                    + "var out = {};"
                    + "try {"
                    + "null.foo;"
                    + "} catch (e) {"
                    + "out.exc = typeof __exception__;"
                    + "}"
                    + "return out;"
                    + "})();";

    @Test
    void safeScopeDoesNotExposeJavaException() {
        for (boolean interpreted : MODES) {
            try (Context cx = Context.enter()) {
                cx.setInterpretedMode(interpreted);
                Scriptable scope = cx.initSafeStandardObjects();
                Scriptable out = (Scriptable) cx.evaluateString(scope, PROBE, "probe", 1, null);
                assertFalse(asBool(out, "rhinoException"), "interpreted=" + interpreted);
                assertFalse(asBool(out, "javaException"), "interpreted=" + interpreted);
                assertEquals("TypeError", asString(out, "name"), "interpreted=" + interpreted);
                assertEquals(1, asInt(out, "lineNumber"), "interpreted=" + interpreted);
            }
        }
    }

    @Test
    void safeScopeBlocksReflectionChainToRuntime() {
        for (boolean interpreted : MODES) {
            try (Context cx = Context.enter()) {
                cx.setInterpretedMode(interpreted);
                Scriptable scope = cx.initSafeStandardObjects();
                Scriptable out =
                        (Scriptable) cx.evaluateString(scope, REFLECTION_CHAIN, "poc", 1, null);
                assertFalse(asBool(out, "ok"), "interpreted=" + interpreted);
            }
        }
    }

    @Test
    void safeScopeDoesNotExposeHostException() {
        for (boolean interpreted : MODES) {
            try (Context cx = Context.enter()) {
                cx.setInterpretedMode(interpreted);
                Scriptable scope = cx.initSafeStandardObjects();
                scope.put("boomer", scope, new Boomer());
                Scriptable out = (Scriptable) cx.evaluateString(scope, HOST_PROBE, "host", 1, null);
                assertFalse(asBool(out, "rhinoException"), "interpreted=" + interpreted);
                assertFalse(asBool(out, "javaException"), "interpreted=" + interpreted);
                assertEquals("JavaException", asString(out, "name"), "interpreted=" + interpreted);
            }
        }
    }

    /**
     * Member lookup for a wrapped Java object walks the whole class hierarchy, including JDK
     * classes such as {@link Throwable} and enums whose private members cannot be made accessible
     * on JDKs with strong encapsulation (Java 16+) unless the respective packages are opened for
     * reflective access. Inaccessible members must be skipped rather than failing the lookup.
     */
    @Test
    void standardScopeExposesUsableJavaException() {
        ContextFactory factory =
                Utils.contextFactoryWithFeatures(Context.FEATURE_ENHANCED_JAVA_ACCESS);
        for (boolean interpreted : MODES) {
            try (Context cx = factory.enterContext()) {
                cx.setInterpretedMode(interpreted);
                Scriptable scope = cx.initStandardObjects();
                scope.put("boomer", scope, new Boomer());
                scope.put("dayOfWeek", scope, DayOfWeek.MONDAY);
                Scriptable out =
                        (Scriptable)
                                cx.evaluateString(
                                        scope,
                                        "(function () {"
                                                + "var out = {};"
                                                + "try {"
                                                + "boomer.boom();"
                                                + "} catch (e) {"
                                                + "out.javaException = ('javaException' in e);"
                                                + "out.message = '' + e.javaException.getMessage();"
                                                + "}"
                                                + "out.day = '' + dayOfWeek;"
                                                + "return out;"
                                                + "})();",
                                        "host",
                                        1,
                                        null);
                assertTrue(asBool(out, "javaException"), "interpreted=" + interpreted);
                assertEquals(
                        "boom",
                        Context.toString(ScriptableObject.getProperty(out, "message")),
                        "interpreted=" + interpreted);
                assertEquals(
                        "MONDAY",
                        Context.toString(ScriptableObject.getProperty(out, "day")),
                        "interpreted=" + interpreted);
            }
        }
    }

    @Test
    void safeScopeHidesEnhancedJavaAccessException() {
        ContextFactory factory =
                Utils.contextFactoryWithFeatures(Context.FEATURE_ENHANCED_JAVA_ACCESS);
        for (boolean interpreted : MODES) {
            try (Context cx = factory.enterContext()) {
                cx.setInterpretedMode(interpreted);
                Scriptable safeScope = cx.initSafeStandardObjects();
                Scriptable safeOut =
                        (Scriptable) cx.evaluateString(safeScope, EXCEPTION_PROBE, "exc", 1, null);
                assertEquals("undefined", asString(safeOut, "exc"), "interpreted=" + interpreted);

                Scriptable standardScope = cx.initStandardObjects();
                Scriptable standardOut =
                        (Scriptable)
                                cx.evaluateString(standardScope, EXCEPTION_PROBE, "exc", 1, null);
                assertEquals("object", asString(standardOut, "exc"), "interpreted=" + interpreted);
            }
        }
    }

    @Test
    void standardScopeStillExposesRhinoException() {
        for (boolean interpreted : MODES) {
            try (Context cx = Context.enter()) {
                cx.setInterpretedMode(interpreted);
                Scriptable scope = cx.initStandardObjects();
                Scriptable out = (Scriptable) cx.evaluateString(scope, PROBE, "probe", 1, null);
                assertTrue(asBool(out, "rhinoException"), "interpreted=" + interpreted);
                assertFalse(asBool(out, "javaException"), "interpreted=" + interpreted);
                assertEquals("TypeError", asString(out, "name"), "interpreted=" + interpreted);
            }
        }
    }

    @Test
    void scopeUpgradedToStandardExposesRhinoException() {
        for (boolean interpreted : MODES) {
            try (Context cx = Context.enter()) {
                cx.setInterpretedMode(interpreted);
                ScriptableObject scope = cx.initSafeStandardObjects();
                cx.initStandardObjects(scope);
                Scriptable out = (Scriptable) cx.evaluateString(scope, PROBE, "probe", 1, null);
                assertTrue(asBool(out, "rhinoException"), "interpreted=" + interpreted);
            }
        }
    }

    private static boolean asBool(Scriptable scope, String key) {
        return (Boolean) ScriptableObject.getProperty(scope, key);
    }

    private static String asString(Scriptable scope, String key) {
        return (String) ScriptableObject.getProperty(scope, key);
    }

    private static int asInt(Scriptable scope, String key) {
        return ((Number) ScriptableObject.getProperty(scope, key)).intValue();
    }

    public static class Boomer {
        public void boom() {
            throw new RuntimeException("boom");
        }
    }
}
