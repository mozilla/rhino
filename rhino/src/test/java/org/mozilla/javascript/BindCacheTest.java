package org.mozilla.javascript;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class BindCacheTest {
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
                            return BindCacheTest.this.threadSafe;
                        }
                        return super.hasFeature(cx, featureIndex);
                    }
                };
        cx = factory.enterContext();
        cx.setLanguageVersion(Context.VERSION_ES6);
    }

    private static LocalScope childWith(VarScope parent, String... names) {
        var scope = new LocalScope(parent);
        for (var name : names) {
            scope.createMutableBinding(name, false);
            scope.initializeBinding(name, name + "Value");
        }
        return scope;
    }

    private void assertBindsLikeRuntime(BindCache cache, VarScope scope, String name) {
        assertTrue(BindCache.test(cache, scope));
        assertSame(ScriptRuntime.bind(cx, scope, name), BindCache.bind(cache, scope, cx));
    }

    @ParameterizedTest
    @ValueSource(booleans = {false, true})
    void bindsOwnScope(boolean threadSafe) {
        enter(threadSafe);
        var scope = childWith(null, "a", "b");
        var cache = BindCache.create(scope, "b");
        assertNotNull(cache);
        assertTrue(cache.isBound());
        assertEquals(0, cache.getScopeDepth());
        assertSame(scope, BindCache.bind(cache, scope, cx));
    }

    @ParameterizedTest
    @ValueSource(booleans = {false, true})
    void bindsParentScope(boolean threadSafe) {
        enter(threadSafe);
        var parent = childWith(null, "a");
        var scope = childWith(parent, "b");
        var cache = BindCache.create(scope, "a");
        assertEquals(1, cache.getScopeDepth());
        assertSame(parent, BindCache.bind(cache, scope, cx));

        var otherParent = childWith(null, "a");
        var other = childWith(otherParent, "b");
        assertTrue(BindCache.test(cache, other));
        assertSame(otherParent, BindCache.bind(cache, other, cx));
    }

    @ParameterizedTest
    @ValueSource(booleans = {false, true})
    void uninitializedBindingIsBound(boolean threadSafe) {
        enter(threadSafe);
        var scope = new LocalScope(null);
        scope.createMutableBinding("a", false);
        var cache = BindCache.create(scope, "a");
        assertSame(scope, BindCache.bind(cache, scope, cx));
    }

    @ParameterizedTest
    @ValueSource(booleans = {false, true})
    void shadowingBindingFailsTest(boolean threadSafe) {
        enter(threadSafe);
        var parent = childWith(null, "a");
        var scope = childWith(parent, "b");
        var cache = BindCache.create(scope, "a");
        scope.createMutableBinding("a", false);
        assertFalse(BindCache.test(cache, scope));
    }

    @ParameterizedTest
    @ValueSource(booleans = {false, true})
    void bindsGlobalProperty(boolean threadSafe) {
        enter(threadSafe);
        var top = (TopLevel) cx.initStandardObjects();
        top.getGlobalThis().put("g", top.getGlobalThis(), "gValue");
        var scope = childWith(top, "b");
        var cache = BindCache.create(scope, "g");
        assertTrue(cache.isBound());
        assertEquals(1, cache.getScopeDepth());
        assertEquals(1, cache.getObjectDepth());
        assertBindsLikeRuntime(cache, scope, "g");
        assertSame(top, BindCache.bind(cache, scope, cx));

        top.getGlobalThis().delete("g");
        assertFalse(BindCache.test(cache, scope));
    }

    @ParameterizedTest
    @ValueSource(booleans = {false, true})
    void bindsGlobalAccessor(boolean threadSafe) {
        enter(threadSafe);
        var top = (TopLevel) cx.initStandardObjects();
        cx.evaluateString(
                top,
                "Object.defineProperty(globalThis, 'acc', {get() { return 1; }})",
                "test",
                1,
                null);
        var scope = childWith(top, "b");
        var cache = BindCache.create(scope, "acc");
        assertNotNull(cache);
        assertSame(top, BindCache.bind(cache, scope, cx));
    }

    @ParameterizedTest
    @ValueSource(booleans = {false, true})
    void bindsGlobalPrototypeProperty(boolean threadSafe) {
        enter(threadSafe);
        var top = (TopLevel) cx.initStandardObjects();
        var scope = childWith(top, "b");
        var cache = BindCache.create(scope, "hasOwnProperty");
        assertNotNull(cache);
        assertEquals(2, cache.getObjectDepth());
        assertBindsLikeRuntime(cache, scope, "hasOwnProperty");
    }

    @ParameterizedTest
    @ValueSource(booleans = {false, true})
    void unboundName(boolean threadSafe) {
        enter(threadSafe);
        var top = (TopLevel) cx.initStandardObjects();
        var scope = childWith(top, "b");
        var cache = BindCache.create(scope, "missing");
        assertNotNull(cache);
        assertFalse(cache.isBound());
        assertTrue(BindCache.test(cache, scope));
        assertNull(BindCache.bind(cache, scope, cx));

        top.getGlobalThis().put("missing", top.getGlobalThis(), 1);
        assertFalse(BindCache.test(cache, scope));
    }

    @ParameterizedTest
    @ValueSource(booleans = {false, true})
    void unboundNameAddedToPrototypeFailsTest(boolean threadSafe) {
        enter(threadSafe);
        var top = (TopLevel) cx.initStandardObjects();
        var scope = childWith(top, "b");
        var cache = BindCache.create(scope, "missing");
        cx.evaluateString(top, "Object.prototype.missing = 1", "test", 1, null);
        assertFalse(BindCache.test(cache, scope));
    }

    @ParameterizedTest
    @ValueSource(booleans = {false, true})
    void unboundNameWithIsolatePrototype(boolean threadSafe) {
        enter(threadSafe);
        var parent = (TopLevel) cx.initStandardObjects();
        var isolate = TopLevel.createIsolate(parent);
        var scope = childWith(isolate, "b");
        var cache = BindCache.create(scope, "missing");
        assertNotNull(cache);
        assertNull(BindCache.bind(cache, scope, cx));

        parent.getGlobalThis().put("missing", parent.getGlobalThis(), 1);
        assertFalse(BindCache.test(cache, scope));
        cache = BindCache.create(scope, "missing");
        assertTrue(cache.isBound());
        assertSame(isolate, BindCache.bind(cache, scope, cx));
    }

    @ParameterizedTest
    @ValueSource(booleans = {false, true})
    void importerGlobal(boolean threadSafe) {
        enter(threadSafe);
        var top = new ImporterTopLevel(cx);
        assertNotNull(BindCache.create(childWith(top, "b"), "Array"));
        assertNull(BindCache.create(childWith(top, "b"), "missing"));
    }

    @ParameterizedTest
    @ValueSource(booleans = {false, true})
    void scopeWithoutTopLevelIsUnboundButNotCached(boolean threadSafe) {
        enter(threadSafe);
        assertNull(BindCache.create(childWith(null, "a"), "b"));
    }
}
