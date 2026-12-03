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
 * The scope a name is bound to, which lets a call site find it without hash lookups while every
 * object on the lookup path has the same shape. Whether an object has a name is determined by its
 * shape alone, so the binding found depends only on the shapes of the scopes, and of the global
 * object and its prototypes, which {@link ScriptRuntime#bind} looks in.
 *
 * <p>A name which is not bound is also cached, by checking that no scope, nor the global object or
 * any of its prototypes, has it.
 *
 * <p>This class is an internal API used by compiled code and may change without notice.
 */
public final class BindCache {
    private final Class<?>[] scopeClasses;
    private final CompactDescriptorMap<?, ?>[] scopeShapes;
    private final Class<?> globalClass;
    private final CompactDescriptorMap<?, ?>[] objShapes;
    private final WeakReference<?>[] protos;
    private final boolean bound;
    private final String name;

    private BindCache(
            List<Class<?>> scopeClasses,
            List<CompactDescriptorMap<?, ?>> scopeShapes,
            Class<?> globalClass,
            List<CompactDescriptorMap<?, ?>> objShapes,
            List<WeakReference<?>> protos,
            boolean bound,
            String name) {
        this.scopeClasses = scopeClasses.toArray(new Class<?>[0]);
        this.scopeShapes = scopeShapes.toArray(new CompactDescriptorMap<?, ?>[0]);
        this.globalClass = globalClass;
        this.objShapes =
                objShapes == null ? null : objShapes.toArray(new CompactDescriptorMap<?, ?>[0]);
        this.protos = protos == null ? null : protos.toArray(new WeakReference<?>[0]);
        this.bound = bound;
        this.name = name;
    }

    /**
     * Create a cache for binding name in scope, or return null if the lookup passes through objects
     * whose lookup cannot be cached.
     */
    public static BindCache create(VarScope scope, String name) {
        var classes = new ArrayList<Class<?>>();
        var shapes = new ArrayList<CompactDescriptorMap<?, ?>>();
        for (VarScope s = scope; s != null; s = s.getParentScope()) {
            if (!SCOPE_CACHEABLE.get(s.getClass())) {
                return null;
            }
            var shape = NameCache.shapeOf(s);
            if (shape == null) {
                return null;
            }
            classes.add(s.getClass());
            shapes.add(shape);
            if (shape.query(name, 0) != null) {
                return new BindCache(classes, shapes, null, null, null, true, name);
            }
            if (s instanceof TopLevel) {
                return createForGlobal(classes, shapes, ((TopLevel) s).getGlobalThis(), name);
            }
        }
        return null;
    }

    private static BindCache createForGlobal(
            List<Class<?>> classes,
            List<CompactDescriptorMap<?, ?>> shapes,
            ScriptableObject global,
            String name) {
        var objShapes = new ArrayList<CompactDescriptorMap<?, ?>>();
        var protos = new ArrayList<WeakReference<?>>();
        protos.add(null);
        Scriptable obj = global;
        while (obj != null) {
            if (NameCache.OBJECT_KIND.get(obj.getClass()) == NameCache.NOT_CACHEABLE) {
                return null;
            }
            var shape = NameCache.shapeOf(obj);
            if (shape == null) {
                return null;
            }
            objShapes.add(shape);
            if (shape.query(name, 0) != null) {
                return new BindCache(
                        classes, shapes, global.getClass(), objShapes, protos, true, name);
            }
            if (!HAS_ONLY_OWN.get(obj.getClass())) {
                return null;
            }
            obj = obj.getPrototype();
            protos.add(new WeakReference<>(obj));
        }
        protos.remove(protos.size() - 1);
        return new BindCache(classes, shapes, global.getClass(), objShapes, protos, false, name);
    }

    /** Whether scope, and the objects the name is looked up in, still have the cached shapes. */
    public static boolean test(BindCache cache, VarScope scope) {
        VarScope s = scope;
        int last = cache.scopeClasses.length - 1;
        for (int i = 0; ; i++) {
            if (s == null
                    || s.getClass() != cache.scopeClasses[i]
                    || NameCache.shapeOf(s) != cache.scopeShapes[i]) {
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
        if (obj.getClass() != cache.globalClass || NameCache.shapeOf(obj) != cache.objShapes[0]) {
            return false;
        }
        for (int i = 1; i < cache.objShapes.length; i++) {
            var proto = obj.getPrototype();
            if (proto == null
                    || proto != cache.protos[i].get()
                    || NameCache.shapeOf(proto) != cache.objShapes[i]) {
                return false;
            }
            obj = (ScriptableObject) proto;
        }
        return cache.bound || obj.getPrototype() == null;
    }

    /**
     * Find the scope the name is bound to, or null, from a scope which has passed {@link #test}.
     */
    public static VarScope bind(BindCache cache, VarScope scope, Context cx) {
        if (cx.useDynamicScope) {
            return ScriptRuntime.bind(cx, scope, cache.name);
        }
        if (!cache.bound) {
            return null;
        }
        for (int i = cache.scopeClasses.length - 1; i > 0; i--) {
            scope = scope.getParentScope();
        }
        return scope;
    }

    /** Whether the name was bound when the cache was created. */
    public boolean isBound() {
        return bound;
    }

    /** The number of scopes the name is looked up in, for debugging. */
    public int getScopeDepth() {
        return scopeClasses.length - 1;
    }

    /** The number of global objects and prototypes the name is looked up in, for debugging. */
    public int getObjectDepth() {
        return objShapes == null ? 0 : objShapes.length;
    }

    /** Scope classes which find their own bindings, and their global object's, in their map. */
    private static final ClassValue<Boolean> SCOPE_CACHEABLE =
            new ClassValue<>() {
                @Override
                protected Boolean computeValue(Class<?> c) {
                    return NameCache.SCOPE_CACHEABLE.get(c)
                            && NameSetCache.isScopeMethod(c, "has", String.class, VarScope.class);
                }
            };

    /** Global object and prototype classes which only report properties held in their map. */
    private static final ClassValue<Boolean> HAS_ONLY_OWN =
            new ClassValue<>() {
                @Override
                protected Boolean computeValue(Class<?> c) {
                    if (NameCache.OBJECT_KIND.get(c) != NameCache.OWN_ONLY) {
                        return false;
                    }
                    var has = NameSetCache.declarer(c, "has", String.class, Scriptable.class);
                    return has == ScriptableObject.class || has == SlotMapOwner.class;
                }
            };
}
