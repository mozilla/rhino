/* -*- Mode: java; tab-width: 8; indent-tabs-mode: nil; c-basic-offset: 4 -*-
 *
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/. */

package org.mozilla.javascript;

import java.util.ArrayList;

/**
 * The location a name assignment writes to, which lets a call site assign the name without hash
 * lookups while the objects involved have the same shape. The scope the name is bound to has
 * already been found by {@link ScriptRuntime#bind}, so an assignment to an existing binding only
 * checks the shape of that scope, or of its global object if the name is held there.
 *
 * <p>An assignment to a name that is not bound adds it to the global object. Such an assignment
 * caches the shape the global object transitions to, and checks that the top level scope, the
 * global object and its prototypes do not hold the name. The prototypes are checked by class and
 * shape rather than identity, so that global objects with their own standard objects share the
 * cache.
 *
 * <p>This class is an internal API used by compiled code and may change without notice.
 */
public final class NameSetCache {
    /** The name is held in the bound scope's own slot map. */
    public static final int OWN = 0;

    /** The bound scope is a {@link TopLevel} and the name is held in its global object. */
    public static final int GLOBAL = 1;

    /** The name is not bound, and is added to the global object. */
    public static final int ADD = 2;

    private final int kind;
    private final Class<?> scopeClass;
    private final CompactDescriptorMap<?, ?> scopeShape;
    private final Class<?> globalClass;
    private final CompactDescriptorMap<?, ?>[] objShapes;
    private final Class<?>[] protoClasses;
    private final CompactDescriptorMap<?, ?> newShape;
    private final int offset;
    private final boolean strict;
    private final String name;

    private NameSetCache(
            int kind,
            Class<?> scopeClass,
            CompactDescriptorMap<?, ?> scopeShape,
            Class<?> globalClass,
            CompactDescriptorMap<?, ?>[] objShapes,
            Class<?>[] protoClasses,
            CompactDescriptorMap<?, ?> newShape,
            int offset,
            boolean strict,
            String name) {
        this.kind = kind;
        this.scopeClass = scopeClass;
        this.scopeShape = scopeShape;
        this.globalClass = globalClass;
        this.objShapes = objShapes;
        this.protoClasses = protoClasses;
        this.newShape = newShape;
        this.offset = offset;
        this.strict = strict;
        this.name = name;
    }

    /**
     * Create a cache for assigning name in the scope it was bound to, or for adding it to the
     * global object of scope if it was not bound, or return null if the assignment cannot be
     * cached. A strict assignment to a name which is not bound is an error, so is never cached.
     */
    public static NameSetCache create(VarScope bound, VarScope scope, String name, boolean strict) {
        if (bound == null) {
            return strict ? null : createAdd(scope, name);
        }
        if (!SCOPE_WRITABLE.get(bound.getClass())) {
            return null;
        }
        var shape = NameCache.shapeOf(bound);
        if (shape == null) {
            return null;
        }
        var holder = shape.query(name, 0);
        if (holder != null) {
            return writable(holder) && writableShapeOf(bound) == shape
                    ? new NameSetCache(
                            OWN,
                            bound.getClass(),
                            shape,
                            null,
                            null,
                            null,
                            null,
                            holder.getOffset(),
                            strict,
                            name)
                    : null;
        }
        if (!(bound instanceof TopLevel)) {
            return null;
        }
        var global = ((TopLevel) bound).getGlobalThis();
        if (!GLOBAL_WRITABLE.get(global.getClass())) {
            return null;
        }
        var globalShape = writableShapeOf(global);
        if (globalShape == null) {
            return null;
        }
        holder = globalShape.query(name, 0);
        if (holder == null || !writable(holder)) {
            return null;
        }
        return new NameSetCache(
                GLOBAL,
                bound.getClass(),
                shape,
                global.getClass(),
                new CompactDescriptorMap<?, ?>[] {globalShape},
                null,
                null,
                holder.getOffset(),
                strict,
                name);
    }

    @SuppressWarnings({"unchecked", "rawtypes"})
    private static NameSetCache createAdd(VarScope scope, String name) {
        VarScope top = topOf(scope);
        if (!(top instanceof TopLevel) || !SCOPE_WRITABLE.get(top.getClass())) {
            return null;
        }
        var topShape = NameCache.shapeOf(top);
        if (topShape == null || topShape.query(name, 0) != null) {
            return null;
        }
        var global = ((TopLevel) top).getGlobalThis();
        if (!GLOBAL_WRITABLE.get(global.getClass())) {
            return null;
        }
        var globalShape = writableShapeOf(global);
        if (globalShape == null
                || globalShape.isEmpty()
                || globalShape.size() >= CompactSlotMap.PRIVATE_DESCRIPTORS_SIZE
                || globalShape.query(name, 0) != null) {
            return null;
        }
        var objShapes = new ArrayList<CompactDescriptorMap<?, ?>>();
        var protoClasses = new ArrayList<Class<?>>();
        objShapes.add(globalShape);
        protoClasses.add(null);
        for (Scriptable obj = global.getPrototype(); obj != null; obj = obj.getPrototype()) {
            if (!PROTO_WITHOUT_NAME.get(obj.getClass())) {
                return null;
            }
            var shape = NameCache.shapeOf(obj);
            if (shape == null || shape.query(name, 0) != null) {
                return null;
            }
            objShapes.add(shape);
            protoClasses.add(obj.getClass());
        }
        CompactDescriptorMap newShape =
                ((CompactDescriptorMap) globalShape)
                        .adding(new SimpleDescriptor(name, 0, (short) 0));
        return new NameSetCache(
                ADD,
                top.getClass(),
                topShape,
                global.getClass(),
                objShapes.toArray(new CompactDescriptorMap<?, ?>[0]),
                protoClasses.toArray(new Class<?>[0]),
                newShape,
                newShape.query(name, 0).getOffset(),
                false,
                name);
    }

    /** The kind of assignment cached, one of {@link #OWN}, {@link #GLOBAL} or {@link #ADD}. */
    public int getKind() {
        return kind;
    }

    /** Whether the bound scope still has the cached shape. */
    public static boolean testOwn(NameSetCache cache, VarScope bound) {
        return bound != null
                && bound.getClass() == cache.scopeClass
                && writableShapeOf(bound) == cache.scopeShape;
    }

    /** Assign the name in a bound scope which has passed {@link #testOwn}. */
    public static Object setOwn(
            NameSetCache cache, VarScope bound, Object value, Context cx, VarScope scope) {
        var owner = (SlotMapOwner<?>) bound;
        var values = ((CompactSlotMap<?, ?>) owner.getMap()).getValues();
        if (owner.isSealed() || values[cache.offset] == VarScope.UNINITIALIZED) {
            return fallback(cache, bound, value, cx, scope);
        }
        values[cache.offset] = value;
        return value;
    }

    /** Whether the bound top level scope, and its global object, still have the cached shapes. */
    public static boolean testGlobal(NameSetCache cache, VarScope bound) {
        if (bound == null
                || bound.getClass() != cache.scopeClass
                || NameCache.shapeOf(bound) != cache.scopeShape) {
            return false;
        }
        var global = ((TopLevel) bound).getGlobalThis();
        return global.getClass() == cache.globalClass
                && writableShapeOf(global) == cache.objShapes[0];
    }

    /**
     * Assign the name in the global object of a bound scope which has passed {@link #testGlobal}.
     */
    public static Object setGlobal(
            NameSetCache cache, VarScope bound, Object value, Context cx, VarScope scope) {
        var global = ((TopLevel) bound).getGlobalThis();
        var values = ((CompactSlotMap<?, ?>) global.getMap()).getValues();
        if (global.isSealed() || values[cache.offset] == VarScope.UNINITIALIZED) {
            return fallback(cache, bound, value, cx, scope);
        }
        values[cache.offset] = value;
        return value;
    }

    /**
     * Whether the name is still not bound, and the top level scope of scope, its global object and
     * the global object's prototypes still have the cached shapes.
     */
    public static boolean testAdd(
            NameSetCache cache, VarScope bound, Object value, Context cx, VarScope scope) {
        if (bound != null) {
            return false;
        }
        VarScope top = topOf(scope);
        if (top.getClass() != cache.scopeClass || NameCache.shapeOf(top) != cache.scopeShape) {
            return false;
        }
        ScriptableObject obj = ((TopLevel) top).getGlobalThis();
        if (obj.getClass() != cache.globalClass || writableShapeOf(obj) != cache.objShapes[0]) {
            return false;
        }
        for (int i = 1; i < cache.objShapes.length; i++) {
            var proto = obj.getPrototype();
            if (proto == null
                    || proto.getClass() != cache.protoClasses[i]
                    || NameCache.shapeOf(proto) != cache.objShapes[i]) {
                return false;
            }
            obj = (ScriptableObject) proto;
        }
        return obj.getPrototype() == null;
    }

    /** Add the name to the global object of a scope which has passed {@link #testAdd}. */
    @SuppressWarnings({"unchecked", "rawtypes"})
    public static Object add(
            NameSetCache cache, VarScope bound, Object value, Context cx, VarScope scope) {
        if (cx.useDynamicScope
                || cx.hasFeature(Context.FEATURE_STRICT_MODE)
                || cx.hasFeature(Context.FEATURE_STRICT_VARS)) {
            return fallback(cache, bound, value, cx, scope);
        }
        var global = ((TopLevel) topOf(scope)).getGlobalThis();
        if (!global.isExtensible() || global.isSealed()) {
            return fallback(cache, bound, value, cx, scope);
        }
        var map = (CompactSlotMap) global.getMap();
        global.setMap(map.addingAt((CompactDescriptorMap) cache.newShape, cache.offset, value));
        return value;
    }

    private static Object fallback(
            NameSetCache cache, VarScope bound, Object value, Context cx, VarScope scope) {
        return cache.strict
                ? ScriptRuntime.strictSetName(bound, value, cx, scope, cache.name)
                : ScriptRuntime.setName(bound, value, cx, scope, cache.name);
    }

    private static VarScope topOf(VarScope scope) {
        for (VarScope parent = scope.getParentScope();
                parent != null;
                parent = parent.getParentScope()) {
            scope = parent;
        }
        return scope;
    }

    private static boolean writable(DescriptorHolder<?, ?> holder) {
        var desc = holder.getDescriptor();
        return desc.isPlainValue() && (desc.getAttributes() & ScriptableObject.READONLY) == 0;
    }

    /**
     * The shape of an object whose values may be written directly, which excludes maps that must be
     * locked to be modified.
     */
    private static CompactDescriptorMap<?, ?> writableShapeOf(Object obj) {
        if (obj instanceof SlotMapOwner<?> owner
                && owner.getMap().getClass() == CompactSlotMap.class) {
            var descriptors = ((CompactSlotMap<?, ?>) owner.getMap()).getDescriptors();
            return descriptors.isPrivate() ? null : descriptors;
        }
        return null;
    }

    /** Scope classes which assign their own bindings, or their global object's, in their map. */
    private static final ClassValue<Boolean> SCOPE_WRITABLE =
            new ClassValue<>() {
                @Override
                protected Boolean computeValue(Class<?> c) {
                    if (!NameCache.SCOPE_CACHEABLE.get(c)) {
                        return false;
                    }
                    return isScopeMethod(
                                    c,
                                    "setMutableBinding",
                                    String.class,
                                    Object.class,
                                    boolean.class)
                            && isScopeMethod(c, "put", String.class, VarScope.class, Object.class)
                            && isScopeMethod(c, "has", String.class, VarScope.class)
                            && declarer(
                                            c,
                                            "putOwnProperty",
                                            String.class,
                                            VarScope.class,
                                            Object.class,
                                            boolean.class)
                                    == ScopeObject.class;
                }
            };

    /** Global object classes which assign and add their own properties in their slot map. */
    private static final ClassValue<Boolean> GLOBAL_WRITABLE =
            new ClassValue<>() {
                @Override
                protected Boolean computeValue(Class<?> c) {
                    return NameCache.OBJECT_KIND.get(c) != NameCache.NOT_CACHEABLE
                            && declarer(c, "put", String.class, Scriptable.class, Object.class)
                                    == ScriptableObject.class
                            && declarer(
                                            c,
                                            "putOwnProperty",
                                            String.class,
                                            Scriptable.class,
                                            Object.class,
                                            boolean.class)
                                    == ScriptableObject.class;
                }
            };

    /** Prototype classes which only report properties held in their own slot map. */
    private static final ClassValue<Boolean> PROTO_WITHOUT_NAME =
            new ClassValue<>() {
                @Override
                protected Boolean computeValue(Class<?> c) {
                    if (NameCache.OBJECT_KIND.get(c) != NameCache.OWN_ONLY) {
                        return false;
                    }
                    var has = declarer(c, "has", String.class, Scriptable.class);
                    return has == ScriptableObject.class || has == SlotMapOwner.class;
                }
            };

    static boolean isScopeMethod(Class<?> c, String name, Class<?>... params) {
        var d = declarer(c, name, params);
        return d == ScopeObject.class || d == TopLevel.class;
    }

    /** The class declaring the method c would invoke, including non-public methods. */
    static Class<?> declarer(Class<?> c, String name, Class<?>... params) {
        for (Class<?> k = c; k != null; k = k.getSuperclass()) {
            try {
                return k.getDeclaredMethod(name, params).getDeclaringClass();
            } catch (NoSuchMethodException e) {
                // Look in the superclass.
            } catch (SecurityException e) {
                return null;
            }
        }
        return null;
    }
}
