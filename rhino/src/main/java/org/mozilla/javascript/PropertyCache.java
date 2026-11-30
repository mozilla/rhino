/* -*- Mode: java; tab-width: 8; indent-tabs-mode: nil; c-basic-offset: 4 -*-
 *
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/. */

package org.mozilla.javascript;

import java.lang.ref.WeakReference;
import java.util.ArrayList;

/**
 * The location of a property in an object or its prototype chain, which lets a call site read the
 * property without hash lookups while the object and its prototypes have the same shapes. A shape
 * is a shared {@link CompactDescriptorMap}, identified by reference. Prototypes may change without
 * changing an object's shape, so each prototype is also checked by identity.
 *
 * <p>Only objects of classes which do not override any of the property access methods of {@link
 * Scriptable} are cached, so that every lookup is known to be a slot map lookup.
 *
 * <p>This class is an internal API used by compiled code and may change without notice.
 */
public final class PropertyCache {
    private final Class<?> objClass;
    private final CompactDescriptorMap<?, ?>[] shapes;
    private final WeakReference<?>[] protos;
    private final int offset;
    private final boolean lazy;
    private final String name;

    private PropertyCache(
            Class<?> objClass,
            CompactDescriptorMap<?, ?>[] shapes,
            WeakReference<?>[] protos,
            DescriptorHolder<?, ?> holder,
            String name) {
        this.objClass = objClass;
        this.shapes = shapes;
        this.protos = protos;
        this.offset = holder.getOffset();
        this.lazy = !holder.getDescriptor().isPlainValue();
        this.name = name;
    }

    /**
     * Create a cache for reading name from obj, or return null if the property is not found in
     * objects whose lookup can be cached, or is not held as a plain or lazily loaded value.
     */
    public static PropertyCache create(Object obj, String name) {
        if (!(obj instanceof ScriptableObject)) {
            return null;
        }
        var shapes = new ArrayList<CompactDescriptorMap<?, ?>>();
        var protos = new ArrayList<WeakReference<?>>();
        protos.add(null);
        Scriptable o = (Scriptable) obj;
        while (o != null) {
            if (!CACHEABLE.get(o.getClass())) {
                return null;
            }
            var shape = NameCache.shapeOf(o);
            if (shape == null) {
                return null;
            }
            shapes.add(shape);
            var holder = shape.query(name, 0);
            if (holder != null) {
                return cacheable(holder)
                        ? new PropertyCache(
                                obj.getClass(),
                                shapes.toArray(new CompactDescriptorMap<?, ?>[0]),
                                protos.toArray(new WeakReference<?>[0]),
                                holder,
                                name)
                        : null;
            }
            o = o.getPrototype();
            protos.add(new WeakReference<>(o));
        }
        return null;
    }

    /** Whether obj, and the prototypes the property is looked up in, have the cached shapes. */
    public static boolean test(PropertyCache cache, Object obj) {
        if (obj == null
                || obj.getClass() != cache.objClass
                || NameCache.shapeOf(obj) != cache.shapes[0]) {
            return false;
        }
        Scriptable o = (Scriptable) obj;
        for (int i = 1; i < cache.shapes.length; i++) {
            var proto = o.getPrototype();
            if (proto == null
                    || proto != cache.protos[i].get()
                    || NameCache.shapeOf(proto) != cache.shapes[i]) {
                return false;
            }
            o = proto;
        }
        return true;
    }

    /** Read the cached property from an object which has passed {@link #test}. */
    public static Object get(PropertyCache cache, Object obj, Context cx, VarScope scope) {
        var value = cachedValue(cache, obj);
        if (value == Scriptable.NOT_FOUND) {
            return ScriptRuntime.getObjectProp(obj, cache.name, cx, scope);
        }
        return value;
    }

    /** Like {@link #get}, but for a lookup which does not warn if the property does not exist. */
    public static Object getNoWarn(PropertyCache cache, Object obj, Context cx, VarScope scope) {
        var value = cachedValue(cache, obj);
        if (value == Scriptable.NOT_FOUND) {
            return ScriptRuntime.getObjectPropNoWarn(obj, cache.name, cx, scope);
        }
        return value;
    }

    /**
     * Read the cached property, and the "this" for calling it, from an object which has passed
     * {@link #test}.
     */
    public static ScriptRuntime.LookupResult getWithThis(
            PropertyCache cache, Object obj, Context cx, VarScope scope) {
        var value = cachedValue(cache, obj);
        if (value == Scriptable.NOT_FOUND) {
            return ScriptRuntime.getPropAndThis(obj, cache.name, cx, scope);
        }
        return new ScriptRuntime.LookupResult(value, (Scriptable) obj, cache.name);
    }

    /**
     * Like {@link #getWithThis}, but for an optional call, which returns null for nullish values.
     */
    public static ScriptRuntime.LookupResult getWithThisOptional(
            PropertyCache cache, Object obj, Context cx, VarScope scope) {
        var value = cachedValue(cache, obj);
        if (value == Scriptable.NOT_FOUND) {
            return ScriptRuntime.getPropAndThisOptional(obj, cache.name, cx, scope);
        }
        if (!(value instanceof Callable) && (value == null || Undefined.isUndefined(value))) {
            return null;
        }
        return new ScriptRuntime.LookupResult(value, (Scriptable) obj, cache.name);
    }

    /**
     * The cached value, or {@link Scriptable#NOT_FOUND} if the full lookup must be done because the
     * value is lazily loaded.
     */
    private static Object cachedValue(PropertyCache cache, Object obj) {
        var o = (ScriptableObject) obj;
        for (int i = cache.shapes.length - 1; i > 0; i--) {
            o = (ScriptableObject) o.getPrototype();
        }
        var value = ((CompactSlotMap<?, ?>) o.getMap()).getValues()[cache.offset];
        if (cache.lazy && value instanceof LazilyLoadedCtor) {
            return Scriptable.NOT_FOUND;
        }
        return value;
    }

    /** The number of prototypes the property is looked up in, for debugging. */
    public int getPrototypeDepth() {
        return shapes.length - 1;
    }

    private static boolean cacheable(DescriptorHolder<?, ?> holder) {
        var desc = holder.getDescriptor();
        return desc.isPlainValue() || desc instanceof LazySlotDescriptor;
    }

    /**
     * Classes which inherit every property access method from {@link ScriptableObject}, so that
     * their properties are only held in their slot map.
     */
    static final ClassValue<Boolean> CACHEABLE =
            new ClassValue<>() {
                @Override
                protected Boolean computeValue(Class<?> c) {
                    if (!ScriptableObject.class.isAssignableFrom(c)
                            || VarScope.class.isAssignableFrom(c)) {
                        return false;
                    }
                    return inherited(c, "get", String.class, Scriptable.class)
                            && inherited(c, "get", int.class, Scriptable.class)
                            && inherited(c, "get", Symbol.class, Scriptable.class)
                            && inherited(c, "has", String.class, Scriptable.class)
                            && inherited(c, "has", int.class, Scriptable.class)
                            && inherited(c, "has", Symbol.class, Scriptable.class)
                            && inherited(c, "put", String.class, Scriptable.class, Object.class)
                            && inherited(c, "put", int.class, Scriptable.class, Object.class)
                            && inherited(c, "put", Symbol.class, Scriptable.class, Object.class)
                            && inherited(
                                    c,
                                    "putOwnProperty",
                                    String.class,
                                    Scriptable.class,
                                    Object.class,
                                    boolean.class)
                            && inherited(c, "isExtensible")
                            && inherited(c, "delete", String.class)
                            && inherited(c, "delete", int.class)
                            && inherited(c, "delete", Symbol.class)
                            && inherited(c, "getOwnPropertyDescriptor", Context.class, Object.class)
                            && inherited(
                                    c,
                                    "defineOwnProperty",
                                    Context.class,
                                    Object.class,
                                    PropertyDescriptor.class)
                            && inherited(
                                    c,
                                    "defineOwnProperty",
                                    Context.class,
                                    Object.class,
                                    PropertyDescriptor.class,
                                    boolean.class)
                            && inherited(c, "getPrototype")
                            && inherited(c, "getMap");
                }
            };

    /** Whether c does not override the method declared by, or inherited by, ScriptableObject. */
    private static boolean inherited(Class<?> c, String name, Class<?>... params) {
        for (Class<?> k = c; k != ScriptableObject.class; k = k.getSuperclass()) {
            try {
                return k.getDeclaredMethod(name, params) == null;
            } catch (NoSuchMethodException e) {
                // Look in the superclass.
            } catch (SecurityException e) {
                return false;
            }
        }
        return true;
    }
}
