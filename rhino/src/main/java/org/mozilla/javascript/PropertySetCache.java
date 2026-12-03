/* -*- Mode: java; tab-width: 8; indent-tabs-mode: nil; c-basic-offset: 4 -*-
 *
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/. */

package org.mozilla.javascript;

import java.lang.ref.WeakReference;
import java.util.ArrayList;

/**
 * The effect of a property assignment, which lets a call site assign the property without hash
 * lookups while the object and its prototypes have the same shapes. Only objects of classes which
 * do not override any of the property access methods of {@link Scriptable} are cached.
 *
 * <p>An assignment either writes a writable plain value the object holds itself, or adds a plain
 * value to the object. The latter happens when the property is not found on the prototype chain, or
 * is found on a prototype as a writable plain value. Such an assignment caches the shape the object
 * transitions to, and checks each prototype by identity and shape, since a prototype which gains
 * the property as an accessor or read only value changes the effect of the assignment.
 *
 * <p>This class is an internal API used by compiled code and may change without notice.
 */
public final class PropertySetCache {
    /** The object holds the property as a writable plain value. */
    public static final int OWN = 0;

    /** The property is added to the object. */
    public static final int ADD = 1;

    private final int kind;
    private final Class<?> objClass;
    private final CompactDescriptorMap<?, ?>[] shapes;
    private final WeakReference<?>[] protos;
    private final boolean protosEnd;
    private final CompactDescriptorMap<?, ?> newShape;
    private final int offset;
    private final String name;

    private PropertySetCache(
            int kind,
            Class<?> objClass,
            CompactDescriptorMap<?, ?>[] shapes,
            WeakReference<?>[] protos,
            boolean protosEnd,
            CompactDescriptorMap<?, ?> newShape,
            int offset,
            String name) {
        this.kind = kind;
        this.objClass = objClass;
        this.shapes = shapes;
        this.protos = protos;
        this.protosEnd = protosEnd;
        this.newShape = newShape;
        this.offset = offset;
        this.name = name;
    }

    /**
     * Create a cache for assigning name on obj, or return null if the assignment cannot be cached.
     */
    @SuppressWarnings({"unchecked", "rawtypes"})
    public static PropertySetCache create(Object obj, String name) {
        if (!(obj instanceof ScriptableObject) || !PropertyCache.CACHEABLE.get(obj.getClass())) {
            return null;
        }
        var so = (ScriptableObject) obj;
        var shape = writableShapeOf(so);
        if (shape == null || !so.isExtensible() || so.isSealed()) {
            return null;
        }
        var holder = shape.query(name, 0);
        if (holder != null) {
            return writable(holder)
                    ? new PropertySetCache(
                            OWN,
                            obj.getClass(),
                            new CompactDescriptorMap<?, ?>[] {shape},
                            null,
                            false,
                            null,
                            holder.getOffset(),
                            name)
                    : null;
        }
        if (shape.size() >= CompactSlotMap.PRIVATE_DESCRIPTORS_SIZE) {
            return null;
        }

        var shapes = new ArrayList<CompactDescriptorMap<?, ?>>();
        var protos = new ArrayList<WeakReference<?>>();
        shapes.add(shape);
        protos.add(null);
        boolean protosEnd = true;
        for (Scriptable p = so.getPrototype(); p != null; p = p.getPrototype()) {
            if (!PropertyCache.CACHEABLE.get(p.getClass())) {
                return null;
            }
            var protoShape = NameCache.shapeOf(p);
            if (protoShape == null) {
                return null;
            }
            shapes.add(protoShape);
            protos.add(new WeakReference<>(p));
            var protoHolder = protoShape.query(name, 0);
            if (protoHolder != null) {
                if (!writable(protoHolder)) {
                    return null;
                }
                protosEnd = false;
                break;
            }
        }

        var desc = new SimpleDescriptor(name, 0, (short) 0);
        CompactDescriptorMap newShape =
                shape.isEmpty()
                        ? CompactDescriptorMap.getMap(desc)
                        : ((CompactDescriptorMap) shape).adding(desc);
        return new PropertySetCache(
                ADD,
                obj.getClass(),
                shapes.toArray(new CompactDescriptorMap<?, ?>[0]),
                protos.toArray(new WeakReference<?>[0]),
                protosEnd,
                newShape,
                newShape.query(name, 0).getOffset(),
                name);
    }

    /** The kind of assignment cached, one of {@link #OWN} or {@link #ADD}. */
    public int getKind() {
        return kind;
    }

    /** The number of prototypes checked by the cache, for debugging. */
    public int getPrototypeDepth() {
        return shapes.length - 1;
    }

    /** Whether obj still has the cached shape. */
    public static boolean testOwn(PropertySetCache cache, Object obj) {
        return obj != null
                && obj.getClass() == cache.objClass
                && writableShapeOf(obj) == cache.shapes[0];
    }

    /** Assign the property on an object which has passed {@link #testOwn}. */
    public static Object setOwn(
            PropertySetCache cache, Object obj, Object value, Context cx, VarScope scope) {
        var so = (ScriptableObject) obj;
        if (so.isSealed()) {
            return ScriptRuntime.setObjectProp(obj, cache.name, value, cx, scope);
        }
        ((CompactSlotMap<?, ?>) so.getMap()).getValues()[cache.offset] = value;
        return value;
    }

    /** Whether obj, and the prototypes checked when adding the property, have the cached shapes. */
    public static boolean testAdd(PropertySetCache cache, Object obj) {
        if (obj == null
                || obj.getClass() != cache.objClass
                || !sameShape(writableShapeOf(obj), cache.shapes[0])) {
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
        return !cache.protosEnd || o.getPrototype() == null;
    }

    /** Add the property to an object which has passed {@link #testAdd}. */
    @SuppressWarnings({"unchecked", "rawtypes"})
    public static Object add(
            PropertySetCache cache, Object obj, Object value, Context cx, VarScope scope) {
        var so = (ScriptableObject) obj;
        if (!so.isExtensible() || so.isSealed()) {
            return ScriptRuntime.setObjectProp(obj, cache.name, value, cx, scope);
        }
        var map = (CompactSlotMap) so.getMap();
        var newShape = (CompactDescriptorMap) cache.newShape;
        so.setMap(
                map.isEmpty()
                        ? map.addingFirst(so, newShape, cache.offset, value)
                        : map.addingAt(newShape, cache.offset, value));
        return value;
    }

    /**
     * Whether shape matches the cached one. Empty maps hold no descriptors, and adding to any of
     * them gives the same single entry map, so they all match.
     */
    private static boolean sameShape(
            CompactDescriptorMap<?, ?> shape, CompactDescriptorMap<?, ?> cached) {
        return shape == cached || (shape != null && cached.isEmpty() && shape.isEmpty());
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
        if (obj instanceof SlotMapOwner<?> owner) {
            var map = owner.getMap();
            if (map.getClass() == CompactSlotMap.class
                    || map.getClass() == CompactSlotMap.Empty.class) {
                var descriptors = ((CompactSlotMap<?, ?>) map).getDescriptors();
                return descriptors.isPrivate() ? null : descriptors;
            }
        }
        return null;
    }
}
