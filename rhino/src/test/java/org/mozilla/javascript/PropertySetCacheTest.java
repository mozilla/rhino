package org.mozilla.javascript;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class PropertySetCacheTest {
    private Context cx;
    private TopLevel top;

    @BeforeEach
    void enter() {
        cx = Context.enter();
        cx.setLanguageVersion(Context.VERSION_ES6);
        top = (TopLevel) cx.initStandardObjects();
    }

    @AfterEach
    void exit() {
        cx.close();
    }

    private Object eval(String source) {
        return cx.evaluateString(top, source, "test", 1, null);
    }

    private static Object get(Object obj, String name) {
        return ScriptableObject.getProperty((Scriptable) obj, name);
    }

    private static CompactDescriptorMap<?, ?> shapeOf(Object obj) {
        return NameCache.shapeOf(obj);
    }

    @Test
    void writesOwnProperty() {
        var obj = eval("({a: 1, b: 2})");
        var cache = PropertySetCache.create(obj, "b");
        assertNotNull(cache);
        assertEquals(PropertySetCache.OWN, cache.getKind());
        assertTrue(PropertySetCache.testOwn(cache, obj));
        assertEquals("x", PropertySetCache.setOwn(cache, obj, "x", cx, top));
        assertEquals("x", get(obj, "b"));

        var other = eval("({a: 3, b: 4})");
        assertTrue(PropertySetCache.testOwn(cache, other));
        PropertySetCache.setOwn(cache, other, "y", cx, top);
        assertEquals("y", get(other, "b"));
        assertEquals("x", get(obj, "b"));
    }

    @Test
    void addsProperty() {
        var obj = eval("({a: 1})");
        var cache = PropertySetCache.create(obj, "b");
        assertNotNull(cache);
        assertEquals(PropertySetCache.ADD, cache.getKind());
        assertEquals(1, cache.getPrototypeDepth());
        assertTrue(PropertySetCache.testAdd(cache, obj));
        PropertySetCache.add(cache, obj, 2, cx, top);
        assertEquals(2, get(obj, "b"));
        assertEquals(1, get(obj, "a"));
        assertFalse(PropertySetCache.testAdd(cache, obj));

        var other = eval("({a: 1})");
        assertTrue(PropertySetCache.testAdd(cache, other));
        PropertySetCache.add(cache, other, 3, cx, top);
        assertSame(shapeOf(obj), shapeOf(other));
        assertEquals(
                "a,b",
                String.join(
                        ",",
                        java.util.Arrays.asList(((Scriptable) other).getIds()).stream()
                                .map(String::valueOf)
                                .toList()));
    }

    @Test
    void addsFirstPropertyToEmptyObjects() {
        var first = eval("({})");
        var second = eval("new Object()");
        var cache = PropertySetCache.create(first, "a");
        assertNotNull(cache);
        assertTrue(PropertySetCache.testAdd(cache, second));
        PropertySetCache.add(cache, first, 1, cx, top);
        PropertySetCache.add(cache, second, 2, cx, top);
        assertEquals(1, get(first, "a"));
        assertEquals(2, get(second, "a"));
        assertSame(shapeOf(first), shapeOf(second));

        var slow = (ScriptableObject) eval("({})");
        slow.put("a", slow, 3);
        assertSame(shapeOf(first), shapeOf(slow));
    }

    @Test
    void addsShadowOfWritablePrototypeProperty() {
        var obj = eval("var proto = {a: 1}; Object.create(proto)");
        var cache = PropertySetCache.create(obj, "a");
        assertNotNull(cache);
        assertEquals(PropertySetCache.ADD, cache.getKind());
        PropertySetCache.add(cache, obj, 2, cx, top);
        assertEquals(2, get(obj, "a"));
        assertEquals(1, eval("proto.a"));
    }

    @Test
    void readOnlyAndAccessorPropertiesAreNotCached() {
        assertNull(
                PropertySetCache.create(
                        eval("Object.defineProperty({}, 'a', {value: 1, writable: false})"), "a"));
        assertNull(PropertySetCache.create(eval("({set a(v) {}})"), "a"));
        assertNull(PropertySetCache.create(eval("Object.create({set a(v) {}})"), "a"));
        assertNull(PropertySetCache.create(eval("Object.create(Object.freeze({a: 1}))"), "a"));
    }

    @Test
    void nonExtensibleObjectsAreNotCached() {
        assertNull(PropertySetCache.create(eval("Object.preventExtensions({a: 1})"), "b"));
        assertNull(PropertySetCache.create(eval("Object.freeze({a: 1})"), "a"));
    }

    @Test
    void addFallsBackForNonExtensibleObject() {
        var cache = PropertySetCache.create(eval("({a: 1})"), "b");
        var obj = eval("'use strict'; var o = {a: 1}; Object.preventExtensions(o); o");
        assertTrue(PropertySetCache.testAdd(cache, obj));
        PropertySetCache.add(cache, obj, 2, cx, top);
        assertSame(Scriptable.NOT_FOUND, get(obj, "b"));
    }

    @Test
    void setOwnFallsBackForSealedObject() {
        var obj = (ScriptableObject) eval("({a: 1})");
        var cache = PropertySetCache.create(obj, "a");
        obj.sealObject();
        assertTrue(PropertySetCache.testOwn(cache, obj));
        assertThrows(
                EvaluatorException.class, () -> PropertySetCache.setOwn(cache, obj, 2, cx, top));
        assertEquals(1, get(obj, "a"));
    }

    @Test
    void prototypeChangesFailAddTest() {
        var obj = eval("var proto = {}; var o = Object.create(proto); o");
        var cache = PropertySetCache.create(obj, "a");
        assertTrue(PropertySetCache.testAdd(cache, obj));

        eval("Object.defineProperty(proto, 'a', {set(v) {}})");
        assertFalse(PropertySetCache.testAdd(cache, obj));

        obj = eval("var o2 = Object.create(proto); o2");
        cache = PropertySetCache.create(obj, "b");
        eval("Object.setPrototypeOf(o2, {})");
        assertFalse(PropertySetCache.testAdd(cache, obj));
    }

    @Test
    void addingToObjectPrototypeFailsAddTest() {
        var obj = eval("({x: 1})");
        var cache = PropertySetCache.create(obj, "a");
        assertEquals(1, cache.getPrototypeDepth());
        eval("Object.defineProperty(Object.prototype, 'a', {set(v) {}, configurable: true})");
        assertFalse(PropertySetCache.testAdd(cache, obj));
        eval("delete Object.prototype.a");
    }

    @Test
    void classesOverridingPropertyAccessAreNotCached() {
        assertNull(PropertySetCache.create(eval("[1, 2]"), "length"));
        assertNull(PropertySetCache.create(eval("[1, 2]"), "foo"));
        assertNull(PropertySetCache.create(eval("Object.create([])"), "foo"));
        assertNull(PropertySetCache.create(eval("new Uint8Array(2)"), "foo"));
        assertNull(PropertySetCache.create("abc", "foo"));
    }

    @Test
    void threadSafeMapsAreNotCached() {
        cx.close();
        var factory =
                new ContextFactory() {
                    @Override
                    protected boolean hasFeature(Context cx, int featureIndex) {
                        return featureIndex == Context.FEATURE_THREAD_SAFE_OBJECTS
                                || super.hasFeature(cx, featureIndex);
                    }
                };
        cx = factory.enterContext();
        cx.setLanguageVersion(Context.VERSION_ES6);
        top = (TopLevel) cx.initStandardObjects();
        assertNull(PropertySetCache.create(eval("({a: 1})"), "a"));
        assertNull(PropertySetCache.create(eval("({a: 1})"), "b"));
        assertNull(PropertySetCache.create(eval("({})"), "b"));
    }
}
