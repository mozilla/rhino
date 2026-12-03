package org.mozilla.javascript;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class PropertyCacheTest {
    private Context cx;
    private TopLevel top;
    private boolean threadSafe;

    @AfterEach
    void exit() {
        if (cx != null) {
            cx.close();
        }
    }

    private void enter(boolean threadSafe) {
        this.threadSafe = threadSafe;
        var factory =
                new ContextFactory() {
                    @Override
                    protected boolean hasFeature(Context cx, int featureIndex) {
                        if (featureIndex == Context.FEATURE_THREAD_SAFE_OBJECTS) {
                            return PropertyCacheTest.this.threadSafe;
                        }
                        return super.hasFeature(cx, featureIndex);
                    }
                };
        cx = factory.enterContext();
        cx.setLanguageVersion(Context.VERSION_ES6);
        top = (TopLevel) cx.initStandardObjects();
    }

    private Object eval(String source) {
        return cx.evaluateString(top, source, "test", 1, null);
    }

    @ParameterizedTest
    @ValueSource(booleans = {false, true})
    void readsOwnProperty(boolean threadSafe) {
        enter(threadSafe);
        var obj = eval("({a: 1, b: 'bValue'})");
        var cache = PropertyCache.create(obj, "b");
        assertNotNull(cache);
        assertEquals(0, cache.getPrototypeDepth());
        assertTrue(PropertyCache.test(cache, obj));
        assertEquals("bValue", PropertyCache.get(cache, obj, cx, top));
    }

    @ParameterizedTest
    @ValueSource(booleans = {false, true})
    void objectsWithSamePropertiesShareShape(boolean threadSafe) {
        enter(threadSafe);
        var first = eval("({a: 1, b: 2})");
        var second = eval("({a: 3, b: 4})");
        var cache = PropertyCache.create(first, "b");
        assertTrue(PropertyCache.test(cache, second));
        assertEquals(4, PropertyCache.get(cache, second, cx, top));
    }

    @ParameterizedTest
    @ValueSource(booleans = {false, true})
    void seesUpdatedValue(boolean threadSafe) {
        enter(threadSafe);
        var obj = (ScriptableObject) eval("({a: 1})");
        var cache = PropertyCache.create(obj, "a");
        obj.put("a", obj, "changed");
        assertTrue(PropertyCache.test(cache, obj));
        assertEquals("changed", PropertyCache.get(cache, obj, cx, top));
    }

    @ParameterizedTest
    @ValueSource(booleans = {false, true})
    void shapeChangeFailsTest(boolean threadSafe) {
        enter(threadSafe);
        var obj = (ScriptableObject) eval("({a: 1})");
        var cache = PropertyCache.create(obj, "a");
        obj.put("b", obj, 2);
        assertFalse(PropertyCache.test(cache, obj));

        obj = (ScriptableObject) eval("({a: 1})");
        cache = PropertyCache.create(obj, "a");
        assertTrue(obj.delete("a"));
        assertFalse(PropertyCache.test(cache, obj));
    }

    @ParameterizedTest
    @ValueSource(booleans = {false, true})
    void readsFromPrototype(boolean threadSafe) {
        enter(threadSafe);
        var obj = eval("var proto = {m: 'mValue'}; Object.create(proto)");
        var cache = PropertyCache.create(obj, "m");
        assertNotNull(cache);
        assertEquals(1, cache.getPrototypeDepth());
        assertTrue(PropertyCache.test(cache, obj));
        assertEquals("mValue", PropertyCache.get(cache, obj, cx, top));

        eval("proto.m = 'changed'");
        assertTrue(PropertyCache.test(cache, obj));
        assertEquals("changed", PropertyCache.get(cache, obj, cx, top));
    }

    @ParameterizedTest
    @ValueSource(booleans = {false, true})
    void prototypeChangesFailTest(boolean threadSafe) {
        enter(threadSafe);
        var obj = eval("var proto = {m: 1}; var o = Object.create(proto); o");
        var cache = PropertyCache.create(obj, "m");

        eval("Object.setPrototypeOf(o, {m: 2})");
        assertFalse(PropertyCache.test(cache, obj));

        eval("Object.setPrototypeOf(o, proto); proto.n = 3");
        assertFalse(PropertyCache.test(cache, obj));
    }

    @ParameterizedTest
    @ValueSource(booleans = {false, true})
    void shadowingOwnPropertyFailsTest(boolean threadSafe) {
        enter(threadSafe);
        var obj = eval("var o = Object.create({m: 1}); o");
        var cache = PropertyCache.create(obj, "m");
        eval("o.m = 2");
        assertFalse(PropertyCache.test(cache, obj));
    }

    @Test
    void readsMethodFromBuiltinPrototype() {
        enter(false);
        var obj = eval("({})");
        var cache = PropertyCache.create(obj, "hasOwnProperty");
        assertNotNull(cache);
        assertTrue(PropertyCache.test(cache, obj));
        var result = PropertyCache.getWithThis(cache, obj, cx, top);
        assertSame(eval("Object.prototype.hasOwnProperty"), result.getResult());
        assertSame(obj, result.getThis());
    }

    @Test
    void optionalReadOfNullishValue() {
        enter(false);
        var obj = eval("({a: undefined, b: null, c: 1})");
        assertNull(PropertyCache.getWithThisOptional(PropertyCache.create(obj, "a"), obj, cx, top));
        assertNull(PropertyCache.getWithThisOptional(PropertyCache.create(obj, "b"), obj, cx, top));
        assertEquals(
                1,
                PropertyCache.getWithThisOptional(PropertyCache.create(obj, "c"), obj, cx, top)
                        .getResult());
    }

    @Test
    void accessorIsNotCached() {
        enter(false);
        var obj = eval("({get a() { return 1; }})");
        assertNull(PropertyCache.create(obj, "a"));
    }

    @Test
    void missingPropertyIsNotCached() {
        enter(false);
        assertNull(PropertyCache.create(eval("({a: 1})"), "b"));
    }

    @Test
    void classesOverridingPropertyAccessAreNotCached() {
        enter(false);
        assertNull(PropertyCache.create(eval("[1, 2]"), "length"));
        assertNull(PropertyCache.create(eval("new Uint8Array(2)"), "length"));
        assertNull(PropertyCache.create(eval("new String('abc')"), "length"));
        assertFalse(PropertyCache.CACHEABLE.get(NativeArray.class));
        assertTrue(PropertyCache.CACHEABLE.get(NativeObject.class));
    }

    @Test
    void objectsInheritingFromArrayAreNotCached() {
        enter(false);
        assertNull(PropertyCache.create(eval("Object.create([])"), "length"));
    }

    @Test
    void primitivesAreNotCached() {
        enter(false);
        assertNull(PropertyCache.create("abc", "length"));
        assertNull(PropertyCache.create(1.0, "toFixed"));
    }

    @Test
    void differentClassFailsTest() {
        enter(false);
        var obj = eval("({a: 1})");
        var cache = PropertyCache.create(obj, "a");
        assertFalse(PropertyCache.test(cache, "a"));
        assertFalse(PropertyCache.test(cache, null));
    }
}
