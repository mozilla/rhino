package org.mozilla.javascript.tests.es6;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

import org.junit.jupiter.api.Test;
import org.mozilla.javascript.Context;
import org.mozilla.javascript.ContextFactory;
import org.mozilla.javascript.LazilyLoadedCtor;
import org.mozilla.javascript.ScriptableObject;
import org.mozilla.javascript.SymbolKey;
import org.mozilla.javascript.TopLevel;
import org.mozilla.javascript.testutils.Utils;

/**
 * Some built-ins are created at the first access. Attributes that were changed before that have to
 * survive the initialization.
 */
public class LazyLoadSlotAttributesTest {
    private static final int LOCKED = ScriptableObject.READONLY | ScriptableObject.PERMANENT;

    @Test
    public void readOnly() {
        Utils.assertWithAllModes_ES6(
                "object",
                "Object.defineProperty(this, 'Math', { writable: false });\n"
                        + "Math;\n"
                        + "Math = 5;\n"
                        + "typeof Math");
    }

    @Test
    public void notConfigurable() {
        Utils.assertWithAllModes_ES6(
                "object",
                "Object.defineProperty(this, 'Math', { configurable: false });\n"
                        + "Math;\n"
                        + "delete this.Math;\n"
                        + "typeof Math");
    }

    @Test
    public void enumerable() {
        Utils.assertWithAllModes_ES6(
                true,
                "Object.defineProperty(this, 'Math', { enumerable: true });\n"
                        + "Math;\n"
                        + "this.propertyIsEnumerable('Math')");
    }

    @Test
    public void allAttributes() {
        Utils.assertWithAllModes_ES6(
                "false true false",
                "Object.defineProperty(this, 'Math',\n"
                        + "    { writable: false, enumerable: true, configurable: false });\n"
                        + "Math;\n"
                        + "var d = Object.getOwnPropertyDescriptor(this, 'Math');\n"
                        + "d.writable + ' ' + d.enumerable + ' ' + d.configurable");
    }

    /** An empty descriptor changes nothing. */
    @Test
    public void noAttributes() {
        Utils.assertWithAllModes_ES6(
                "true false true",
                "Object.defineProperty(this, 'Math', {});\n"
                        + "Math;\n"
                        + "var d = Object.getOwnPropertyDescriptor(this, 'Math');\n"
                        + "d.writable + ' ' + d.enumerable + ' ' + d.configurable");
    }

    @Test
    public void valueIsUnchanged() {
        Utils.assertWithAllModes_ES6(
                3.0,
                "Object.defineProperty(this, 'Math', { writable: false });\n"
                        + "Math.max(1, 3, 2)");
    }

    @Test
    public void constructorFunction() {
        Utils.assertWithAllModes_ES6(
                "false false false",
                "Object.defineProperty(this, 'WeakRef', { writable: false, configurable: false"
                        + " });\n"
                        + "WeakRef;\n"
                        + "var d = Object.getOwnPropertyDescriptor(this, 'WeakRef');\n"
                        + "d.writable + ' ' + d.enumerable + ' ' + d.configurable");
    }

    /** The late initialization failed, because the property was read-only. */
    @Test
    public void readOnlyPackages() {
        Utils.assertWithAllModes_ES6(
                "object",
                "Object.defineProperty(this, 'Packages', { writable: false });\n"
                        + "typeof Packages");
    }

    @Test
    public void readOnlyJava() {
        Utils.assertWithAllModes_ES6(
                "function",
                "Object.defineProperty(this, 'java', { writable: false, configurable: false });\n"
                        + "typeof java.lang.String");
    }

    @Test
    public void readOnlyJavaImporter() {
        Utils.assertWithAllModes_ES6(
                "function",
                "Object.defineProperty(this, 'JavaImporter', { writable: false });\n"
                        + "typeof JavaImporter");
    }

    @Test
    public void readOnlyJavaAdapter() {
        Utils.assertWithAllModes_ES6(
                "function",
                "Object.defineProperty(this, 'JavaAdapter', { writable: false });\n"
                        + "typeof JavaAdapter");
    }

    /** Packages and java are created together. */
    @Test
    public void readOnlyJavaKeepsAttributes() {
        Utils.assertWithAllModes_ES6(
                "false false false",
                "Object.defineProperty(this, 'java', { writable: false, configurable: false });\n"
                        + "Packages;\n"
                        + "var d = Object.getOwnPropertyDescriptor(this, 'java');\n"
                        + "d.writable + ' ' + d.enumerable + ' ' + d.configurable");
    }

    @Test
    public void changedTwice() {
        Utils.assertWithAllModes_ES6(
                "false true true",
                "Object.defineProperty(this, 'Math', { enumerable: true });\n"
                        + "Object.defineProperty(this, 'Math', { writable: false });\n"
                        + "var d = Object.getOwnPropertyDescriptor(this, 'Math');\n"
                        + "d.writable + ' ' + d.enumerable + ' ' + d.configurable");
    }

    @Test
    public void notConfigurableRejectsChange() {
        Utils.assertWithAllModes_ES6(
                "TypeError",
                "Object.defineProperty(this, 'Math', { configurable: false });\n"
                        + "Math;\n"
                        + "try {\n"
                        + "    Object.defineProperty(this, 'Math', { enumerable: true });\n"
                        + "    'no error';\n"
                        + "} catch (e) {\n"
                        + "    e.name;\n"
                        + "}");
    }

    @Test
    public void reflect() {
        Utils.assertWithAllModes_ES6(
                "true false false true",
                "var r = Reflect.defineProperty(this, 'Math', { writable: false });\n"
                        + "Math;\n"
                        + "var d = Object.getOwnPropertyDescriptor(this, 'Math');\n"
                        + "r + ' ' + d.writable + ' ' + d.enumerable + ' ' + d.configurable");
    }

    @Test
    public void defineProperties() {
        Utils.assertWithAllModes_ES6(
                "false false true",
                "Object.defineProperties(this, { Math: { writable: false } });\n"
                        + "Math;\n"
                        + "var d = Object.getOwnPropertyDescriptor(this, 'Math');\n"
                        + "d.writable + ' ' + d.enumerable + ' ' + d.configurable");
    }

    @Test
    public void proxy() {
        Utils.assertWithAllModes_ES6(
                "false false true",
                "Object.defineProperty(new Proxy(this, {}), 'Math', { writable: false });\n"
                        + "Math;\n"
                        + "var d = Object.getOwnPropertyDescriptor(this, 'Math');\n"
                        + "d.writable + ' ' + d.enumerable + ' ' + d.configurable");
    }

    /** A new value replaces the built-in. */
    @Test
    public void newValue() {
        Utils.assertWithAllModes_ES6(
                "5 false",
                "Object.defineProperty(this, 'Math', { value: 5, writable: false });\n"
                        + "var d = Object.getOwnPropertyDescriptor(this, 'Math');\n"
                        + "Math + ' ' + d.writable");
    }

    /** A getter replaces the built-in. */
    @Test
    public void newGetter() {
        Utils.assertWithAllModes_ES6(
                7, "Object.defineProperty(this, 'Math', { get: () => 7 });\n" + "Math");
    }

    @Test
    public void threadSafeObjects() {
        ContextFactory factory =
                Utils.contextFactoryWithFeatures(Context.FEATURE_THREAD_SAFE_OBJECTS);
        try (Context cx = factory.enterContext()) {
            cx.setLanguageVersion(Context.VERSION_ES6);
            TopLevel scope = cx.initStandardObjects();
            assertEquals(
                    "object",
                    evaluate(
                            cx,
                            scope,
                            "Object.defineProperty(this, 'Packages', { writable: false });\n"
                                    + "typeof Packages"));
        }
    }

    /** The built-in is not created, if it is replaced anyway. */
    @Test
    public void newValueDoesNotInitialize() {
        try (Context cx = new ContextFactory().enterContext()) {
            cx.setLanguageVersion(Context.VERSION_ES6);
            TopLevel scope = cx.initStandardObjects();
            boolean[] initialized = new boolean[1];
            new LazilyLoadedCtor<>(
                    scope,
                    "lazy",
                    false,
                    true,
                    (lcx, lscope, isSealed) -> {
                        initialized[0] = true;
                        return "loaded";
                    });
            assertEquals(
                    "new",
                    evaluate(
                            cx,
                            scope,
                            "Object.defineProperty(this, 'lazy', { value: 'new' }).lazy"));
            assertFalse(initialized[0]);
        }
    }

    @Test
    public void setAttributesFromJava() {
        try (Context cx = new ContextFactory().enterContext()) {
            cx.setLanguageVersion(Context.VERSION_ES6);
            TopLevel scope = cx.initStandardObjects();
            scope.setAttributes("Math", LOCKED);
            assertEquals("object", evaluate(cx, scope, "Math = 5; delete this.Math; typeof Math"));
            assertEquals(LOCKED, scope.getAttributes("Math"));
        }
    }

    @Test
    public void setAttributesFromJavaPackages() {
        try (Context cx = new ContextFactory().enterContext()) {
            cx.setLanguageVersion(Context.VERSION_ES6);
            TopLevel scope = cx.initStandardObjects();
            scope.setAttributes("Packages", LOCKED);
            assertEquals("object", evaluate(cx, scope, "typeof Packages"));
            assertEquals(LOCKED, scope.getAttributes("Packages"));
        }
    }

    /** The initializer replaces the lazy property by a getter. */
    @Test
    public void setAttributesFromJavaInitializerDefinesGetter() {
        try (Context cx = new ContextFactory().enterContext()) {
            cx.setLanguageVersion(Context.VERSION_ES6);
            TopLevel scope = cx.initStandardObjects();
            ScriptableObject global = scope.getGlobalThis();
            new LazilyLoadedCtor<>(
                    scope,
                    "lazy",
                    false,
                    true,
                    (lcx, lscope, isSealed) -> {
                        global.defineProperty("lazy", () -> "from getter", null, 0);
                        return null;
                    });
            global.setAttributes("lazy", ScriptableObject.DONTENUM | ScriptableObject.PERMANENT);
            assertEquals("from getter", evaluate(cx, scope, "lazy"));
            assertEquals(
                    ScriptableObject.DONTENUM | ScriptableObject.PERMANENT,
                    global.getAttributes("lazy"));
        }
    }

    /** Properties that are not lazy are not affected. */
    @Test
    public void setAttributesFromJavaOtherKeys() {
        try (Context cx = new ContextFactory().enterContext()) {
            cx.setLanguageVersion(Context.VERSION_ES6);
            TopLevel scope = cx.initStandardObjects();
            ScriptableObject obj = (ScriptableObject) cx.newObject(scope);
            obj.put("name", obj, 1);
            obj.put(3, obj, 1);
            obj.put(SymbolKey.TO_STRING_TAG, obj, "tag");
            obj.setAttributes("name", LOCKED);
            obj.setAttributes(3, LOCKED);
            obj.setAttributes(SymbolKey.TO_STRING_TAG, LOCKED);
            assertEquals(LOCKED, obj.getAttributes("name"));
            assertEquals(LOCKED, obj.getAttributes(3));
            assertEquals(LOCKED, obj.getAttributes(SymbolKey.TO_STRING_TAG));
        }
    }

    private static Object evaluate(Context cx, TopLevel scope, String script) {
        return cx.evaluateString(scope, script, "test", 1, null);
    }
}
