package org.mozilla.javascript;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class NameSetCacheTest {
    private Context cx;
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
                            return NameSetCacheTest.this.threadSafe;
                        }
                        return super.hasFeature(cx, featureIndex);
                    }
                };
        cx = factory.enterContext();
        cx.setLanguageVersion(Context.VERSION_ES6);
    }

    private void enter() {
        enter(false);
    }

    private static LocalScope scopeWith(String... names) {
        return childWith(null, names);
    }

    private static LocalScope childWith(VarScope parent, String... names) {
        var scope = new LocalScope(parent);
        for (var name : names) {
            scope.createMutableBinding(name, false);
            scope.initializeBinding(name, name + "Value");
        }
        return scope;
    }

    private static CompactDescriptorMap<?, ?> shapeOf(SlotMapOwner<?> owner) {
        return ((CompactSlotMap<?, ?>) owner.getMap()).getDescriptors();
    }

    @ParameterizedTest
    @ValueSource(booleans = {false, true})
    void assignsOwnBinding(boolean threadSafe) {
        enter(threadSafe);
        var scope = scopeWith("a", "b");
        var cache = NameSetCache.create(scope, scope, "b", false);
        if (threadSafe) {
            assertNull(cache);
            return;
        }
        assertEquals(NameSetCache.OWN, cache.getKind());
        assertTrue(NameSetCache.testOwn(cache, scope));
        assertEquals(42, NameSetCache.setOwn(cache, scope, 42, cx, scope));
        assertEquals(42, scope.get("b", scope));
        assertEquals("aValue", scope.get("a", scope));

        var other = scopeWith("a", "b");
        assertTrue(NameSetCache.testOwn(cache, other));
        NameSetCache.setOwn(cache, other, 7, cx, other);
        assertEquals(7, other.get("b", other));
        assertEquals(42, scope.get("b", scope));
    }

    @Test
    void shapeOrClassChangeFailsTest() {
        enter();
        var scope = scopeWith("a");
        var cache = NameSetCache.create(scope, scope, "a", false);
        assertFalse(NameSetCache.testOwn(cache, null));
        var catchScope = new CatchScope(null);
        catchScope.createMutableBinding("a", false);
        catchScope.initializeBinding("a", 1);
        assertFalse(NameSetCache.testOwn(cache, catchScope));
        scope.createMutableBinding("b", true);
        assertFalse(NameSetCache.testOwn(cache, scope));
    }

    @Test
    void readOnlyBindingIsNotCached() {
        enter();
        var scope = new LocalScope(null);
        scope.createImmutableBinding("c", true);
        scope.initializeBinding("c", 1);
        assertNull(NameSetCache.create(scope, scope, "c", false));
    }

    @Test
    void uninitializedBindingThrows() {
        enter();
        var scope = new LocalScope(null);
        scope.createMutableBinding("a", false);
        var cache = NameSetCache.create(scope, scope, "a", false);
        assertNotNull(cache);
        assertThrows(EcmaError.class, () -> NameSetCache.setOwn(cache, scope, 1, cx, scope));
        scope.initializeBinding("a", 1);
        NameSetCache.setOwn(cache, scope, 2, cx, scope);
        assertEquals(2, scope.get("a", scope));
    }

    @Test
    void subclassesOverridingAssignmentAreNotCached() {
        enter();
        var putScope =
                new LocalScope(null) {
                    @Override
                    public boolean put(String name, VarScope start, Object value) {
                        return false;
                    }
                };
        putScope.createMutableBinding("a", false);
        assertNull(NameSetCache.create(putScope, putScope, "a", false));

        var bindingScope =
                new LocalScope(null) {
                    @Override
                    public boolean setMutableBinding(String name, Object value, boolean strict) {
                        return false;
                    }
                };
        bindingScope.createMutableBinding("a", false);
        assertNull(NameSetCache.create(bindingScope, bindingScope, "a", false));
    }

    @Test
    void topLevelOwnBindingIsCached() {
        enter();
        var top = (TopLevel) cx.initStandardObjects();
        top.createMutableBinding("t", false);
        top.initializeBinding("t", 1);
        var scope = childWith(top, "b");
        var cache = NameSetCache.create(top, scope, "t", true);
        assertEquals(NameSetCache.OWN, cache.getKind());
        NameSetCache.setOwn(cache, top, 2, cx, scope);
        assertEquals(2, top.get("t", top));
    }

    @ParameterizedTest
    @ValueSource(booleans = {false, true})
    void assignsGlobalProperty(boolean threadSafe) {
        enter(threadSafe);
        var top = (TopLevel) cx.initStandardObjects();
        var global = top.getGlobalThis();
        global.put("g", global, "gValue");
        var scope = childWith(top, "b");
        var cache = NameSetCache.create(top, scope, "g", false);
        if (threadSafe) {
            assertNull(cache);
            return;
        }
        assertEquals(NameSetCache.GLOBAL, cache.getKind());
        assertTrue(NameSetCache.testGlobal(cache, top));
        assertEquals(5, NameSetCache.setGlobal(cache, top, 5, cx, scope));
        assertEquals(5, global.get("g", global));

        top.createMutableBinding("g", false);
        assertFalse(NameSetCache.testGlobal(cache, top));
    }

    @Test
    void globalShapeChangeFailsTest() {
        enter();
        var top = (TopLevel) cx.initStandardObjects();
        var global = top.getGlobalThis();
        global.put("g", global, "gValue");
        var cache = NameSetCache.create(top, top, "g", false);
        global.delete("g");
        assertFalse(NameSetCache.testGlobal(cache, top));
        assertFalse(NameSetCache.testGlobal(cache, null));
    }

    @Test
    void accessorGlobalIsNotCached() {
        enter();
        var top = (TopLevel) cx.initStandardObjects();
        cx.evaluateString(
                top,
                "Object.defineProperty(globalThis, 'acc', {set(v) {}, get() { return 1; }})",
                "test",
                1,
                null);
        assertNull(NameSetCache.create(top, childWith(top, "b"), "acc", false));
    }

    /** A top level scope whose global object has the same shape as others made by this method. */
    private static TopLevel sharedShapeTopLevel() {
        var global = new NativeObject();
        global.put("x", global, 1);
        global.put("y", global, 2);
        return new TopLevel(global);
    }

    @ParameterizedTest
    @ValueSource(booleans = {false, true})
    void addsGlobalProperty(boolean threadSafe) {
        enter(threadSafe);
        var top = (TopLevel) cx.initStandardObjects();
        var scope = childWith(top, "b");
        var cache = NameSetCache.create(null, scope, "n", false);
        if (threadSafe) {
            assertNull(cache);
            return;
        }
        assertEquals(NameSetCache.ADD, cache.getKind());
        assertTrue(NameSetCache.testAdd(cache, null, 1, cx, scope));
        assertEquals(1, NameSetCache.add(cache, null, 1, cx, scope));
        var global = top.getGlobalThis();
        assertEquals(1, global.get("n", global));
        assertEquals(0, global.getAttributes("n"));
        assertFalse(NameSetCache.testAdd(cache, null, 1, cx, scope));
    }

    @Test
    void globalsWithSameShapeShareTransition() {
        enter();
        var first = sharedShapeTopLevel();
        var firstScope = childWith(first, "b");
        var cache = NameSetCache.create(null, firstScope, "n", false);
        NameSetCache.add(cache, null, 1, cx, firstScope);

        var second = sharedShapeTopLevel();
        var secondScope = childWith(second, "b");
        assertTrue(NameSetCache.testAdd(cache, null, 2, cx, secondScope));
        assertFalse(NameSetCache.testAdd(cache, second, 2, cx, secondScope));
        NameSetCache.add(cache, null, 2, cx, secondScope);
        var firstGlobal = first.getGlobalThis();
        var secondGlobal = second.getGlobalThis();
        assertEquals(1, firstGlobal.get("n", firstGlobal));
        assertEquals(2, secondGlobal.get("n", secondGlobal));
        assertEquals(1, secondGlobal.get("x", secondGlobal));

        var third = sharedShapeTopLevel();
        ScriptRuntime.setName(null, 3, cx, third, "n");
        assertSame(shapeOf(firstGlobal), shapeOf(secondGlobal));
        assertSame(shapeOf(firstGlobal), shapeOf(third.getGlobalThis()));
    }

    @Test
    void isolatesShareTransition() {
        enter();
        var parent = (TopLevel) cx.initStandardObjects();
        var first = TopLevel.createIsolate(parent);
        var cache = NameSetCache.create(null, first, "n", false);
        NameSetCache.add(cache, null, 1, cx, first);
        var second = TopLevel.createIsolate(parent);
        assertTrue(NameSetCache.testAdd(cache, null, 2, cx, second));
        NameSetCache.add(cache, null, 2, cx, second);
        assertEquals(2, second.getGlobalThis().get("n", second.getGlobalThis()));
        assertSame(shapeOf(first.getGlobalThis()), shapeOf(second.getGlobalThis()));
    }

    @Test
    void strictAssignmentToUnboundNameIsNotCached() {
        enter();
        var top = (TopLevel) cx.initStandardObjects();
        assertNull(NameSetCache.create(null, top, "n", true));
    }

    @Test
    void topLevelBindingFailsAddTest() {
        enter();
        var top = (TopLevel) cx.initStandardObjects();
        var cache = NameSetCache.create(null, top, "n", false);
        top.createMutableBinding("n", false);
        assertFalse(NameSetCache.testAdd(cache, null, 1, cx, top));
    }

    @Test
    void prototypeGainingNameFailsAddTest() {
        enter();
        var parent = (TopLevel) cx.initStandardObjects();
        var isolate = TopLevel.createIsolate(parent);
        var scope = childWith(isolate, "b");
        var cache = NameSetCache.create(null, scope, "n", false);
        assertNotNull(cache);
        assertTrue(NameSetCache.testAdd(cache, null, 1, cx, scope));
        parent.getGlobalThis().put("n", parent.getGlobalThis(), 0);
        assertFalse(NameSetCache.testAdd(cache, null, 1, cx, scope));
    }

    @Test
    void addToNonExtensibleGlobalFallsBack() {
        enter();
        var top = (TopLevel) cx.initStandardObjects();
        var cache = NameSetCache.create(null, top, "n", false);
        var global = top.getGlobalThis();
        global.preventExtensions();
        assertEquals(1, NameSetCache.add(cache, null, 1, cx, top));
        assertFalse(global.has("n", global));
    }

    @Test
    void addToImporterGlobalIsCached() {
        enter();
        var top = new ImporterTopLevel(cx);
        var cache = NameSetCache.create(null, top, "n", false);
        assertNotNull(cache);
        NameSetCache.add(cache, null, 1, cx, top);
        assertEquals(1, top.getGlobalThis().get("n", top.getGlobalThis()));
    }
}
