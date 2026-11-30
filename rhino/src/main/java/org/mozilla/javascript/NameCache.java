/* -*- Mode: java; tab-width: 8; indent-tabs-mode: nil; c-basic-offset: 4 -*-
 *
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/. */

package org.mozilla.javascript;

import java.lang.ref.WeakReference;
import java.util.ArrayList;
import java.util.List;

/**
 * The location of a name in a scope chain, which lets a call site read the name without hash
 * lookups while every object it passes through has the same shape. A shape is a shared {@link
 * CompactDescriptorMap}, which is immutable, so it is identified by reference. Private descriptor
 * maps are modified in place and are never cached.
 *
 * <p>The name is found either in a scope's own slot map, or through the global object of a {@link
 * TopLevel} scope, possibly on that global object's prototype chain. Prototypes may change without
 * changing an object's shape, so each prototype is also checked by identity.
 *
 * <p>This class is an internal API used by compiled code and may change without notice.
 */
public final class NameCache {
    private static final int NOT_CACHEABLE = 0;
    private static final int OWN_FIRST = 1;
    private static final int OWN_ONLY = 2;

    private final Class<?>[] scopeClasses;
    private final CompactDescriptorMap<?, ?>[] scopeShapes;
    private final Class<?> globalClass;
    private final CompactDescriptorMap<?, ?>[] objShapes;
    private final WeakReference<?>[] protos;
    private final int offset;
    private final boolean lazy;
    private final String name;

    private NameCache(
            Class<?>[] scopeClasses,
            CompactDescriptorMap<?, ?>[] scopeShapes,
            Class<?> globalClass,
            CompactDescriptorMap<?, ?>[] objShapes,
            WeakReference<?>[] protos,
            DescriptorHolder<?, ?> holder,
            String name) {
        this.scopeClasses = scopeClasses;
        this.scopeShapes = scopeShapes;
        this.globalClass = globalClass;
        this.objShapes = objShapes;
        this.protos = protos;
        this.offset = holder.getOffset();
        this.lazy = !holder.getDescriptor().isPlainValue();
        this.name = name;
    }

    /**
     * Create a cache for reading name from scope, or return null if the name is not found in
     * objects whose lookup can be cached, or is not held as a plain or lazily loaded value.
     */
    public static NameCache create(VarScope scope, String name) {
        var classes = new ArrayList<Class<?>>();
        var shapes = new ArrayList<CompactDescriptorMap<?, ?>>();
        for (VarScope s = scope; s != null; s = s.getParentScope()) {
            if (!SCOPE_CACHEABLE.get(s.getClass())) {
                return null;
            }
            var shape = shapeOf((ScopeObject) s);
            if (shape == null) {
                return null;
            }
            classes.add(s.getClass());
            shapes.add(shape);
            var holder = shape.query(name, 0);
            if (holder != null) {
                return cacheable(holder)
                        ? new NameCache(
                                classes.toArray(new Class<?>[0]),
                                shapes.toArray(new CompactDescriptorMap<?, ?>[0]),
                                null,
                                null,
                                null,
                                holder,
                                name)
                        : null;
            }
            if (s instanceof TopLevel) {
                return createForGlobal(classes, shapes, ((TopLevel) s).getGlobalThis(), name);
            }
        }
        return null;
    }

    private static NameCache createForGlobal(
            List<Class<?>> classes,
            List<CompactDescriptorMap<?, ?>> shapes,
            ScriptableObject global,
            String name) {
        var objShapes = new ArrayList<CompactDescriptorMap<?, ?>>();
        var protos = new ArrayList<WeakReference<?>>();
        protos.add(null);
        Scriptable obj = global;
        while (obj != null) {
            int kind = OBJECT_KIND.get(obj.getClass());
            if (kind == NOT_CACHEABLE) {
                return null;
            }
            var shape = shapeOf((ScriptableObject) obj);
            if (shape == null) {
                return null;
            }
            objShapes.add(shape);
            var holder = shape.query(name, 0);
            if (holder != null) {
                return cacheable(holder)
                        ? new NameCache(
                                classes.toArray(new Class<?>[0]),
                                shapes.toArray(new CompactDescriptorMap<?, ?>[0]),
                                global.getClass(),
                                objShapes.toArray(new CompactDescriptorMap<?, ?>[0]),
                                protos.toArray(new WeakReference<?>[0]),
                                holder,
                                name)
                        : null;
            }
            if (kind != OWN_ONLY) {
                return null;
            }
            obj = obj.getPrototype();
            protos.add(new WeakReference<>(obj));
        }
        return null;
    }

    /** Whether scope, and the objects the name is looked up in, still have the cached shapes. */
    public static boolean test(NameCache cache, VarScope scope) {
        VarScope s = scope;
        int last = cache.scopeClasses.length - 1;
        for (int i = 0; ; i++) {
            if (s == null
                    || s.getClass() != cache.scopeClasses[i]
                    || shapeOf((ScopeObject) s) != cache.scopeShapes[i]) {
                return false;
            }
            if (i == last) {
                break;
            }
            s = s.getParentScope();
        }
        if (cache.objShapes == null) {
            return true;
        }
        ScriptableObject obj = ((TopLevel) s).getGlobalThis();
        if (obj.getClass() != cache.globalClass || shapeOf(obj) != cache.objShapes[0]) {
            return false;
        }
        for (int i = 1; i < cache.objShapes.length; i++) {
            var proto = obj.getPrototype();
            if (proto == null
                    || proto != cache.protos[i].get()
                    || shapeOf((ScriptableObject) proto) != cache.objShapes[i]) {
                return false;
            }
            obj = (ScriptableObject) proto;
        }
        return true;
    }

    /** Read the cached name from a scope which has passed {@link #test}. */
    public static Object get(NameCache cache, VarScope scope, Context cx) {
        var value = cachedValue(cache, scope, cx);
        if (value == Scriptable.NOT_FOUND) {
            return ScriptRuntime.name(cx, scope, cache.name);
        }
        return value;
    }

    /**
     * Read the cached name, and the "this" for calling it, from a scope which has passed {@link
     * #test}. The lookup never passes through a {@link WithScope}, so "this" is always undefined.
     */
    public static ScriptRuntime.LookupResult getWithThis(
            NameCache cache, VarScope scope, Context cx) {
        var value = cachedValue(cache, scope, cx);
        if (value == Scriptable.NOT_FOUND) {
            return ScriptRuntime.getNameAndThis(cache.name, cx, scope);
        }
        return new ScriptRuntime.LookupResult(value, Undefined.instance, cache.name);
    }

    /**
     * Like {@link #getWithThis}, but for an optional call, which returns null for nullish values.
     */
    public static ScriptRuntime.LookupResult getWithThisOptional(
            NameCache cache, VarScope scope, Context cx) {
        var value = cachedValue(cache, scope, cx);
        if (value == Scriptable.NOT_FOUND) {
            return ScriptRuntime.getNameAndThisOptional(cache.name, cx, scope);
        }
        if (!(value instanceof Callable) && (value == null || Undefined.isUndefined(value))) {
            return null;
        }
        return new ScriptRuntime.LookupResult(value, Undefined.instance, cache.name);
    }

    /**
     * The cached value, or {@link Scriptable#NOT_FOUND} if the full lookup must be done because the
     * value is uninitialized or lazily loaded, or because the scope is dynamic.
     */
    private static Object cachedValue(NameCache cache, VarScope scope, Context cx) {
        SlotMapOwner<?> owner = (ScopeObject) scope;
        for (int i = cache.scopeClasses.length - 1; i > 0; i--) {
            owner = (ScopeObject) ((ScopeObject) owner).getParentScope();
        }
        if (cache.objShapes != null) {
            ScriptableObject obj = ((TopLevel) owner).getGlobalThis();
            for (int i = cache.objShapes.length - 1; i > 0; i--) {
                obj = (ScriptableObject) obj.getPrototype();
            }
            owner = obj;
        }
        var value = ((CompactSlotMap<?, ?>) owner.getMap()).getValues()[cache.offset];
        if (value == VarScope.UNINITIALIZED
                || (cache.lazy && value instanceof LazilyLoadedCtor)
                || cx.useDynamicScope) {
            return Scriptable.NOT_FOUND;
        }
        return value;
    }

    /** The number of scopes the name is looked up in, for debugging. */
    public int getScopeDepth() {
        return scopeClasses.length - 1;
    }

    /** The number of global objects and prototypes the name is looked up in, for debugging. */
    public int getObjectDepth() {
        return objShapes == null ? 0 : objShapes.length;
    }

    private static boolean cacheable(DescriptorHolder<?, ?> holder) {
        var desc = holder.getDescriptor();
        return desc.isPlainValue() || desc instanceof LazySlotDescriptor;
    }

    private static CompactDescriptorMap<?, ?> shapeOf(SlotMapOwner<?> owner) {
        if (owner.getMap() instanceof CompactSlotMap<?, ?> map
                && !map.getDescriptors().isPrivate()) {
            return map.getDescriptors();
        }
        return null;
    }

    /**
     * Scope classes which look up their own bindings directly in their slot map, because they do
     * not override that lookup. {@link TopLevel} checks its own map before its global object.
     */
    private static final ClassValue<Boolean> SCOPE_CACHEABLE =
            new ClassValue<>() {
                @Override
                protected Boolean computeValue(Class<?> c) {
                    if (!ScopeObject.class.isAssignableFrom(c)) {
                        return false;
                    }
                    try {
                        var get =
                                c.getMethod("get", String.class, VarScope.class)
                                        .getDeclaringClass();
                        return (get == ScopeObject.class || get == TopLevel.class)
                                && inheritsMapAccess(c);
                    } catch (NoSuchMethodException | SecurityException e) {
                        return false;
                    }
                }
            };

    /**
     * Whether objects of a class look up properties only in their own slot map, or in their own
     * slot map before looking anywhere else.
     */
    private static final ClassValue<Integer> OBJECT_KIND =
            new ClassValue<>() {
                @Override
                protected Integer computeValue(Class<?> c) {
                    if (!ScriptableObject.class.isAssignableFrom(c)) {
                        return NOT_CACHEABLE;
                    }
                    try {
                        var get =
                                c.getMethod("get", String.class, Scriptable.class)
                                        .getDeclaringClass();
                        var getPrototype = c.getMethod("getPrototype").getDeclaringClass();
                        if (!inheritsMapAccess(c) || getPrototype != ScriptableObject.class) {
                            return NOT_CACHEABLE;
                        }
                        if (get == ScriptableObject.class || get == SlotMapOwner.class) {
                            return OWN_ONLY;
                        }
                        if (get == ImporterTopLevel.ImporterGlobalThis.class) {
                            return OWN_FIRST;
                        }
                        return NOT_CACHEABLE;
                    } catch (NoSuchMethodException | SecurityException e) {
                        return NOT_CACHEABLE;
                    }
                }
            };

    private static boolean inheritsMapAccess(Class<?> c) throws NoSuchMethodException {
        return c.getMethod("getMap").getDeclaringClass() == SlotMapOwner.class;
    }
}
