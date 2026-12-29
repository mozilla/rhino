package org.mozilla.javascript.tests.es6;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;
import org.mozilla.javascript.Context;
import org.mozilla.javascript.ContextFactory;
import org.mozilla.javascript.LazilyLoadedCtor;
import org.mozilla.javascript.ScriptRuntime;
import org.mozilla.javascript.TopLevel;
import org.mozilla.javascript.testutils.Utils;

/**
 * Some built-ins are created at the first access, until then the slot holds a LazilyLoadedCtor as
 * placeholder. Property descriptors have to contain the real object, also if asking for the
 * descriptor is the first access.
 */
public class LazyLoadSlotDescriptorTest {

    /** Object.getOwnPropertyDescriptor returns the object, not the placeholder. */
    @Test
    public void globalObject() {
        Utils.assertWithAllModes_ES6(
                "object true",
                "var d = Object.getOwnPropertyDescriptor(this, 'Math');\n"
                        + "typeof d.value + ' ' + (d.value === Math)");
    }

    @Test
    public void constructorFunction() {
        Utils.assertWithAllModes_ES6(
                "function true",
                "var d = Object.getOwnPropertyDescriptor(this, 'WeakRef');\n"
                        + "typeof d.value + ' ' + (d.value === WeakRef)");
    }

    @Test
    public void javaPackages() {
        Utils.assertWithAllModes_ES6(
                "object true",
                "var d = Object.getOwnPropertyDescriptor(this, 'Packages');\n"
                        + "typeof d.value + ' ' + (d.value === Packages)");
    }

    @Test
    public void javaImporter() {
        Utils.assertWithAllModes_ES6(
                "function true",
                "var d = Object.getOwnPropertyDescriptor(this, 'JavaImporter');\n"
                        + "typeof d.value + ' ' + (d.value === JavaImporter)");
    }

    /** The value from the descriptor works without any other access to the property. */
    @Test
    public void valueIsUsable() {
        Utils.assertWithAllModes_ES6(
                3.0, "Object.getOwnPropertyDescriptor(this, 'Math').value.max(1, 3, 2)");
    }

    /** The descriptor does not disturb later normal access. */
    @Test
    public void valueUsableAfterwards() {
        Utils.assertWithAllModes_ES6(
                "[1]", "Object.getOwnPropertyDescriptor(this, 'JSON');\n" + "JSON.stringify([1])");
    }

    @Test
    public void attributes() {
        Utils.assertWithAllModes_ES6(
                "true false true",
                "var d = Object.getOwnPropertyDescriptor(this, 'Math');\n"
                        + "d.writable + ' ' + d.enumerable + ' ' + d.configurable");
    }

    @Test
    public void descriptorKeys() {
        Utils.assertWithAllModes_ES6(
                "value,writable,enumerable,configurable",
                "Object.keys(Object.getOwnPropertyDescriptor(this, 'Math')).join()");
    }

    @Test
    public void sameDescriptorBeforeAndAfterAccess() {
        Utils.assertWithAllModes_ES6(
                true,
                "var a = Object.getOwnPropertyDescriptor(this, 'Reflect');\n"
                        + "Reflect;\n"
                        + "var b = Object.getOwnPropertyDescriptor(this, 'Reflect');\n"
                        + "Object.keys(a).every(k => a[k] === b[k])");
    }

    @Test
    public void getOwnPropertyDescriptors() {
        Utils.assertWithAllModes_ES6(
                true, "Object.getOwnPropertyDescriptors(this).Math.value === Math");
    }

    /** No global may expose something that is not a JavaScript value. */
    @Test
    public void allGlobals() {
        Utils.assertWithAllModes_ES6(
                "",
                "var all = Object.getOwnPropertyDescriptors(this);\n"
                        + "var bad = [];\n"
                        + "for (var k in all) {\n"
                        + "    try {\n"
                        + "        typeof all[k].value;\n"
                        + "    } catch (e) {\n"
                        + "        bad.push(k);\n"
                        + "    }\n"
                        + "}\n"
                        + "bad.join()");
    }

    @Test
    public void allGlobalsHaveTheValueOfTheProperty() {
        Utils.assertWithAllModes_ES6(
                "",
                "var g = this;\n"
                        + "var all = Object.getOwnPropertyDescriptors(g);\n"
                        + "Object.keys(all)\n"
                        + "    .filter(k => k !== 'all' && 'value' in all[k])\n"
                        + "    .filter(k => !Object.is(all[k].value, g[k]))\n"
                        + "    .join()");
    }

    @Test
    public void reflect() {
        Utils.assertWithAllModes_ES6(
                true, "Reflect.getOwnPropertyDescriptor(this, 'Math').value === Math");
    }

    @Test
    public void proxyWithoutTrap() {
        Utils.assertWithAllModes_ES6(
                true,
                "Object.getOwnPropertyDescriptor(new Proxy(this, {}), 'Math').value === Math");
    }

    @Test
    public void proxyWithTrap() {
        Utils.assertWithAllModes_ES6(
                true,
                "var p = new Proxy(this, {\n"
                        + "  getOwnPropertyDescriptor:\n"
                        + "    (t, k) => Object.getOwnPropertyDescriptor(t, k)\n"
                        + "});\n"
                        + "Object.getOwnPropertyDescriptor(p, 'Math').value === Math");
    }

    @Test
    public void copyWithDefineProperty() {
        Utils.assertWithAllModes_ES6(
                true,
                "var o = {};\n"
                        + "var d = Object.getOwnPropertyDescriptor(this, 'Math');\n"
                        + "Object.defineProperty(o, 'm', d);\n"
                        + "o.m === Math");
    }

    @Test
    public void copyWithObjectCreate() {
        Utils.assertWithAllModes_ES6(
                true,
                "var o = Object.create(null, Object.getOwnPropertyDescriptors(this));\n"
                        + "o.Math === Math && o.JSON === JSON");
    }

    @Test
    public void sealGlobalObject() {
        Utils.assertWithAllModes_ES6(
                true,
                "Object.seal(this);\n"
                        + "Object.getOwnPropertyDescriptor(this, 'Math').value === Math");
    }

    /** The late initialization made the property writable again. */
    @Test
    public void freezeGlobalObject() {
        Utils.assertWithAllModes_ES6(
                "object true",
                "Object.freeze(this);\n"
                        + "Math;\n"
                        + "Math = 5;\n"
                        + "typeof Math + ' ' + Object.isFrozen(this)");
    }

    /** The late initialization failed, it could not define the property any more. */
    @Test
    public void freezeGlobalObjectJavaPackages() {
        Utils.assertWithAllModes_ES6(
                "object function",
                "Object.freeze(this);\n" + "typeof Packages + ' ' + typeof JavaImporter");
    }

    @Test
    public void sealedScope() {
        try (Context cx = new ContextFactory().enterContext()) {
            cx.setLanguageVersion(Context.VERSION_ES6);
            TopLevel scope = cx.initStandardObjects(null, true);
            assertEquals(
                    true,
                    evaluate(
                            cx,
                            scope,
                            "Object.getOwnPropertyDescriptor(this, 'Math').value === Math"));
        }
    }

    @Test
    public void threadSafeObjects() {
        ContextFactory factory =
                Utils.contextFactoryWithFeatures(Context.FEATURE_THREAD_SAFE_OBJECTS);
        try (Context cx = factory.enterContext()) {
            cx.setLanguageVersion(Context.VERSION_ES6);
            TopLevel scope = cx.initStandardObjects();
            assertEquals(
                    true,
                    evaluate(
                            cx,
                            scope,
                            "Object.getOwnPropertyDescriptors(this).Packages.value === Packages"));
        }
    }

    /** The initializer stores the property on its own and returns null. */
    @Test
    public void initializerDefinesProperty() {
        try (Context cx = new ContextFactory().enterContext()) {
            cx.setLanguageVersion(Context.VERSION_ES6);
            TopLevel scope = cx.initStandardObjects();
            new LazilyLoadedCtor<>(
                    scope,
                    "lazy",
                    false,
                    true,
                    (lcx, lscope, isSealed) -> {
                        lscope.put("lazy", lscope, "loaded");
                        return null;
                    });
            assertEquals(
                    "loaded",
                    evaluate(cx, scope, "Object.getOwnPropertyDescriptor(this, 'lazy').value"));
        }
    }

    /** An error in the initializer is reported like for a normal access. */
    @Test
    public void initializerFails() {
        try (Context cx = new ContextFactory().enterContext()) {
            cx.setLanguageVersion(Context.VERSION_ES6);
            TopLevel scope = cx.initStandardObjects();
            new LazilyLoadedCtor<>(
                    scope,
                    "lazy",
                    false,
                    true,
                    (lcx, lscope, isSealed) -> {
                        throw ScriptRuntime.constructError("TypeError", "init failed");
                    });
            assertEquals(
                    "TypeError: init failed",
                    evaluate(
                            cx,
                            scope,
                            "try {\n"
                                    + "  Object.getOwnPropertyDescriptor(this, 'lazy');\n"
                                    + "  'no error';\n"
                                    + "} catch (e) {\n"
                                    + "  '' + e;\n"
                                    + "}"));
        }
    }

    /** The class of the built-in is not available. */
    @Test
    public void classNotFound() {
        try (Context cx = new ContextFactory().enterContext()) {
            cx.setLanguageVersion(Context.VERSION_ES6);
            TopLevel scope = cx.initStandardObjects();
            new LazilyLoadedCtor<>(scope, "lazy", "no.such.Class", false);
            assertEquals(
                    "undefined",
                    evaluate(
                            cx,
                            scope,
                            "typeof Object.getOwnPropertyDescriptor(this, 'lazy').value"));
        }
    }

    private static Object evaluate(Context cx, TopLevel scope, String script) {
        return cx.evaluateString(scope, script, "test", 1, null);
    }
}
