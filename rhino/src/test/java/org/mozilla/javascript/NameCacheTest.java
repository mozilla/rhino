package org.mozilla.javascript;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class NameCacheTest {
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
                            return NameCacheTest.this.threadSafe;
                        }
                        return super.hasFeature(cx, featureIndex);
                    }
                };
        cx = factory.enterContext();
        cx.setLanguageVersion(Context.VERSION_ES6);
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

    @ParameterizedTest
    @ValueSource(booleans = {false, true})
    void readsOwnBinding(boolean threadSafe) {
        enter(threadSafe);
        var scope = scopeWith("a", "b");
        var cache = NameCache.create(scope, "b");
        assertNotNull(cache);
        assertTrue(NameCache.test(cache, scope));
        assertEquals("bValue", NameCache.get(cache, scope, cx));
    }

    @ParameterizedTest
    @ValueSource(booleans = {false, true})
    void scopesWithSameBindingsShareShape(boolean threadSafe) {
        enter(threadSafe);
        var first = scopeWith("a", "b");
        var second = scopeWith("a", "b");
        second.initializeBinding("b", 42);
        var cache = NameCache.create(first, "b");
        assertTrue(NameCache.test(cache, second));
        assertEquals(42, NameCache.get(cache, second, cx));
    }

    @ParameterizedTest
    @ValueSource(booleans = {false, true})
    void seesUpdatedValue(boolean threadSafe) {
        enter(threadSafe);
        var scope = scopeWith("a");
        var cache = NameCache.create(scope, "a");
        scope.put("a", scope, "changed");
        assertTrue(NameCache.test(cache, scope));
        assertEquals("changed", NameCache.get(cache, scope, cx));
    }

    @ParameterizedTest
    @ValueSource(booleans = {false, true})
    void shapeChangeFailsTest(boolean threadSafe) {
        enter(threadSafe);
        var scope = scopeWith("a");
        var cache = NameCache.create(scope, "a");
        scope.createMutableBinding("b", true);
        assertFalse(NameCache.test(cache, scope));

        var other = new LocalScope(null);
        other.createMutableBinding("a", true);
        other.initializeBinding("a", 1);
        cache = NameCache.create(other, "a");
        assertTrue(other.delete("a"));
        assertFalse(NameCache.test(cache, other));
    }

    @ParameterizedTest
    @ValueSource(booleans = {false, true})
    void differentScopeClassFailsTest(boolean threadSafe) {
        enter(threadSafe);
        var local = scopeWith("a");
        var catchScope = new CatchScope(null);
        catchScope.createMutableBinding("a", false);
        catchScope.initializeBinding("a", "aValue");
        var cache = NameCache.create(local, "a");
        assertFalse(NameCache.test(cache, catchScope));
    }

    @ParameterizedTest
    @ValueSource(booleans = {false, true})
    void uninitializedBindingThrows(boolean threadSafe) {
        enter(threadSafe);
        var scope = new LocalScope(null);
        scope.createMutableBinding("a", false);
        var cache = NameCache.create(scope, "a");
        assertNotNull(cache);
        assertThrows(EcmaError.class, () -> NameCache.get(cache, scope, cx));
        scope.initializeBinding("a", 1);
        assertEquals(1, NameCache.get(cache, scope, cx));
    }

    @ParameterizedTest
    @ValueSource(booleans = {false, true})
    void missingNameIsNotCached(boolean threadSafe) {
        enter(threadSafe);
        assertNull(NameCache.create(scopeWith("a"), "b"));
        assertNull(NameCache.create(new LocalScope(null), "b"));
    }

    @ParameterizedTest
    @ValueSource(booleans = {false, true})
    void privateDescriptorsAreNotCached(boolean threadSafe) {
        enter(threadSafe);
        var scope = new LocalScope(null);
        for (int i = 0; i < CompactSlotMap.PRIVATE_DESCRIPTORS_SIZE + 1; i++) {
            scope.createMutableBinding("p" + i, true);
        }
        assertTrue(((CompactSlotMap<?, ?>) scope.getMap()).getDescriptors().isPrivate());
        assertNull(NameCache.create(scope, "p0"));
    }

    @ParameterizedTest
    @ValueSource(booleans = {false, true})
    void subclassesOverridingLookupAreNotCached(boolean threadSafe) {
        enter(threadSafe);
        var scope =
                new LocalScope(null) {
                    @Override
                    public Object get(String name, VarScope start) {
                        return "overridden";
                    }
                };
        scope.createMutableBinding("a", false);
        scope.initializeBinding("a", 1);
        assertNull(NameCache.create(scope, "a"));
    }

    @ParameterizedTest
    @ValueSource(booleans = {false, true})
    void subclassesInheritingLookupAreCached(boolean threadSafe) {
        enter(threadSafe);
        var scope = new LocalScope(null) {};
        scope.createMutableBinding("a", false);
        scope.initializeBinding("a", 1);
        var cache = NameCache.create(scope, "a");
        assertNotNull(cache);
        assertFalse(NameCache.test(cache, scopeWith("a")));
    }

    @ParameterizedTest
    @ValueSource(booleans = {false, true})
    void topLevelOwnBindingIsCached(boolean threadSafe) {
        enter(threadSafe);
        var scope = new ImporterTopLevel(cx);
        scope.createMutableBinding("a", false);
        scope.initializeBinding("a", 1);
        var cache = NameCache.create(scope, "a");
        assertNotNull(cache);
        assertEquals(1, NameCache.get(cache, scope, cx));
    }

    @ParameterizedTest
    @ValueSource(booleans = {false, true})
    void readsBindingInParentScope(boolean threadSafe) {
        enter(threadSafe);
        var scope = childWith(childWith(scopeWith("a"), "b"), "c");
        var cache = NameCache.create(scope, "a");
        assertNotNull(cache);
        assertEquals(2, cache.getScopeDepth());
        assertEquals(0, cache.getObjectDepth());
        assertEquals("aValue", NameCache.get(cache, scope, cx));

        var other = childWith(childWith(scopeWith("a"), "b"), "c");
        var holder = (ScopeObject) other.getParentScope().getParentScope();
        holder.put("a", holder, "other");
        assertTrue(NameCache.test(cache, other));
        assertEquals("other", NameCache.get(cache, other, cx));
    }

    @ParameterizedTest
    @ValueSource(booleans = {false, true})
    void shadowingBindingFailsTest(boolean threadSafe) {
        enter(threadSafe);
        var scope = childWith(childWith(scopeWith("a"), "b"), "c");
        var cache = NameCache.create(scope, "a");
        ((LocalScope) scope.getParentScope()).createMutableBinding("a", true);
        assertFalse(NameCache.test(cache, scope));
        scope = childWith(childWith(scopeWith("a"), "b"), "c");
        scope.createMutableBinding("a", true);
        assertFalse(NameCache.test(cache, scope));
    }

    @ParameterizedTest
    @ValueSource(booleans = {false, true})
    void differentChainFailsTest(boolean threadSafe) {
        enter(threadSafe);
        var cache = NameCache.create(childWith(scopeWith("a"), "b"), "a");
        assertFalse(NameCache.test(cache, childWith(scopeWith("x", "a"), "b")));
        assertFalse(NameCache.test(cache, childWith(new CatchScope(scopeWith("a")), "b")));
        assertFalse(NameCache.test(cache, scopeWith("b")));
    }

    @ParameterizedTest
    @ValueSource(booleans = {false, true})
    void withScopeIsNotCached(boolean threadSafe) {
        enter(threadSafe);
        var obj = new NativeObject();
        var scope = childWith(new WithScope(scopeWith("a"), obj), "b");
        assertNull(NameCache.create(scope, "a"));
    }

    @ParameterizedTest
    @ValueSource(booleans = {false, true})
    void readsGlobalProperty(boolean threadSafe) {
        enter(threadSafe);
        var top = (TopLevel) cx.initStandardObjects();
        top.getGlobalThis().put("g", top.getGlobalThis(), "gValue");
        var scope = childWith(top, "b");
        var cache = NameCache.create(scope, "g");
        assertNotNull(cache);
        assertEquals(1, cache.getScopeDepth());
        assertEquals(1, cache.getObjectDepth());
        assertEquals("gValue", NameCache.get(cache, scope, cx));

        top.getGlobalThis().put("g", top.getGlobalThis(), "changed");
        assertTrue(NameCache.test(cache, scope));
        assertEquals("changed", NameCache.get(cache, scope, cx));

        top.getGlobalThis().delete("g");
        assertFalse(NameCache.test(cache, scope));
    }

    @ParameterizedTest
    @ValueSource(booleans = {false, true})
    void topLevelBindingShadowsGlobal(boolean threadSafe) {
        enter(threadSafe);
        var top = (TopLevel) cx.initStandardObjects();
        var scope = childWith(top, "b");
        var cache = NameCache.create(scope, "Array");
        assertNotNull(cache);
        top.createMutableBinding("Array", false);
        assertFalse(NameCache.test(cache, scope));
    }

    @ParameterizedTest
    @ValueSource(booleans = {false, true})
    void lazyGlobalIsInitialized(boolean threadSafe) {
        enter(threadSafe);
        var top = (TopLevel) cx.initStandardObjects();
        var scope = childWith(top, "b");
        var cache = NameCache.create(scope, "Math");
        assertNotNull(cache);
        var math = NameCache.get(cache, scope, cx);
        assertTrue(math instanceof NativeMath, String.valueOf(math));
        var initialized = NameCache.create(scope, "Math");
        assertTrue(NameCache.test(initialized, scope));
        assertTrue(math == NameCache.get(initialized, scope, cx));
    }

    @ParameterizedTest
    @ValueSource(booleans = {false, true})
    void accessorGlobalIsNotCached(boolean threadSafe) {
        enter(threadSafe);
        var top = (TopLevel) cx.initStandardObjects();
        cx.evaluateString(
                top,
                "Object.defineProperty(globalThis, 'acc', {get() { return 1; }})",
                "test",
                1,
                null);
        assertNull(NameCache.create(childWith(top, "b"), "acc"));
    }

    @ParameterizedTest
    @ValueSource(booleans = {false, true})
    void readsIsolatePrototype(boolean threadSafe) {
        enter(threadSafe);
        var parent = (TopLevel) cx.initStandardObjects();
        parent.getGlobalThis().put("shared", parent.getGlobalThis(), "sharedValue");
        var isolate = TopLevel.createIsolate(parent);
        var scope = childWith(isolate, "b");
        var cache = NameCache.create(scope, "shared");
        assertNotNull(cache);
        assertEquals(2, cache.getObjectDepth());
        assertEquals("sharedValue", NameCache.get(cache, scope, cx));

        parent.getGlobalThis().put("shared", parent.getGlobalThis(), "changed");
        assertTrue(NameCache.test(cache, scope));
        assertEquals("changed", NameCache.get(cache, scope, cx));

        isolate.getGlobalThis().put("shared", isolate.getGlobalThis(), "own");
        assertFalse(NameCache.test(cache, scope));
    }

    @ParameterizedTest
    @ValueSource(booleans = {false, true})
    void prototypeChangeFailsTest(boolean threadSafe) {
        enter(threadSafe);
        var parent = (TopLevel) cx.initStandardObjects();
        parent.getGlobalThis().put("shared", parent.getGlobalThis(), "sharedValue");
        var isolate = TopLevel.createIsolate(parent);
        var scope = childWith(isolate, "b");
        var cache = NameCache.create(scope, "shared");
        var otherParent = (TopLevel) cx.initStandardObjects();
        otherParent.getGlobalThis().put("shared", otherParent.getGlobalThis(), "otherValue");
        isolate.getGlobalThis().setPrototype(otherParent.getGlobalThis());
        assertFalse(NameCache.test(cache, scope));
    }

    @ParameterizedTest
    @ValueSource(booleans = {false, true})
    void importerGlobalPrototypeIsNotCached(boolean threadSafe) {
        enter(threadSafe);
        var top = new ImporterTopLevel(cx);
        assertNotNull(NameCache.create(childWith(top, "b"), "Array"));
        assertNull(NameCache.create(childWith(top, "b"), "hasOwnProperty"));
    }

    @ParameterizedTest
    @ValueSource(booleans = {false, true})
    void getWithThisReturnsUndefinedThis(boolean threadSafe) {
        enter(threadSafe);
        var top = (TopLevel) cx.initStandardObjects();
        var scope = childWith(top, "b");
        var cache = NameCache.create(scope, "Array");
        var result = NameCache.getWithThis(cache, scope, cx);
        assertTrue(result.getResult() == top.getGlobalThis().get("Array", top.getGlobalThis()));
        assertTrue(result.getThis() == Undefined.instance);
        assertEquals("Array", result.getName());
    }

    @ParameterizedTest
    @ValueSource(booleans = {false, true})
    void getWithThisOptionalReturnsNullForNullish(boolean threadSafe) {
        enter(threadSafe);
        var scope = scopeWith("a");
        var cache = NameCache.create(scope, "a");
        scope.put("a", scope, Undefined.instance);
        assertNull(NameCache.getWithThisOptional(cache, scope, cx));
        scope.put("a", scope, null);
        assertNull(NameCache.getWithThisOptional(cache, scope, cx));
        scope.put("a", scope, 1);
        assertEquals(1, NameCache.getWithThisOptional(cache, scope, cx).getResult());
        assertEquals(1, NameCache.getWithThis(cache, scope, cx).getResult());
    }

    @ParameterizedTest
    @ValueSource(booleans = {false, true})
    void getWithThisChecksInitialization(boolean threadSafe) {
        enter(threadSafe);
        var scope = new LocalScope(null);
        scope.createMutableBinding("a", false);
        var cache = NameCache.create(scope, "a");
        assertThrows(EcmaError.class, () -> NameCache.getWithThis(cache, scope, cx));
        assertThrows(EcmaError.class, () -> NameCache.getWithThisOptional(cache, scope, cx));
    }
}
