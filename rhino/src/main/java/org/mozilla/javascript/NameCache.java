/* -*- Mode: java; tab-width: 8; indent-tabs-mode: nil; c-basic-offset: 4 -*-
 *
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/. */

package org.mozilla.javascript;

/**
 * The location of a name in a scope's slot map, which lets a call site read the name without a hash
 * lookup while the scope has the same shape. A shape is a shared {@link CompactDescriptorMap},
 * which is immutable, so it is identified by reference. Private descriptor maps are modified in
 * place and are never cached.
 *
 * <p>This class is an internal API used by compiled code and may change without notice.
 */
public final class NameCache {
    private final Class<?> scopeClass;
    private final CompactDescriptorMap<?, ?> descriptors;
    private final int offset;
    private final String name;

    private NameCache(
            Class<?> scopeClass, CompactDescriptorMap<?, ?> descriptors, int offset, String name) {
        this.scopeClass = scopeClass;
        this.descriptors = descriptors;
        this.offset = offset;
        this.name = name;
    }

    /**
     * Create a cache for reading name from scope, or return null if the name is not held as a plain
     * value in the scope's own cacheable slot map.
     */
    public static NameCache create(VarScope scope, String name) {
        if (!isCacheableScope(scope)) {
            return null;
        }
        var descriptors = shapeOf((ScopeObject) scope);
        if (descriptors == null) {
            return null;
        }
        var holder = descriptors.query(name, 0);
        if (holder == null || !holder.getDescriptor().isPlainValue()) {
            return null;
        }
        return new NameCache(scope.getClass(), descriptors, holder.getOffset(), name);
    }

    /** Whether scope still has the shape this cache was created for. */
    public static boolean test(NameCache cache, VarScope scope) {
        return scope.getClass() == cache.scopeClass
                && ((ScopeObject) scope).getMap() instanceof CompactSlotMap<?, ?> map
                && map.getDescriptors() == cache.descriptors;
    }

    /** Read the cached name from a scope which has passed {@link #test}. */
    public static Object get(NameCache cache, VarScope scope, Context cx) {
        var map = (CompactSlotMap<?, ?>) ((ScopeObject) scope).getMap();
        var value = map.getValues()[cache.offset];
        if (value == VarScope.UNINITIALIZED || cx.useDynamicScope) {
            return ScriptRuntime.name(cx, scope, cache.name);
        }
        return value;
    }

    /**
     * Scope classes which look up their own bindings directly in their slot map, because they do
     * not override that lookup. {@link TopLevel} checks its own map before the global object, so a
     * binding found there may be cached.
     */
    private static final ClassValue<Boolean> CACHEABLE =
            new ClassValue<>() {
                @Override
                protected Boolean computeValue(Class<?> c) {
                    if (!ScopeObject.class.isAssignableFrom(c)) {
                        return false;
                    }
                    try {
                        var get = c.getMethod("get", String.class, VarScope.class);
                        var getMap = c.getMethod("getMap");
                        return (get.getDeclaringClass() == ScopeObject.class
                                        || get.getDeclaringClass() == TopLevel.class)
                                && getMap.getDeclaringClass() == SlotMapOwner.class;
                    } catch (NoSuchMethodException | SecurityException e) {
                        return false;
                    }
                }
            };

    private static boolean isCacheableScope(VarScope scope) {
        return CACHEABLE.get(scope.getClass());
    }

    private static CompactDescriptorMap<?, ?> shapeOf(ScopeObject scope) {
        if (scope.getMap() instanceof CompactSlotMap<?, ?> map
                && !map.getDescriptors().isPrivate()) {
            return map.getDescriptors();
        }
        return null;
    }
}
