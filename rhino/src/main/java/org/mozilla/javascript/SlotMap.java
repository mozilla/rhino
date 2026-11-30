/* -*- Mode: java; tab-width: 8; indent-tabs-mode: nil; c-basic-offset: 4 -*-
 *
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/. */

package org.mozilla.javascript;

import static org.mozilla.javascript.UniqueTag.NOT_FOUND;

import java.io.IOException;
import java.io.ObjectOutputStream;

/**
 * A SlotMap is an interface to the main data structure that contains all the "Slots" that back a
 * ScriptableObject. It is the primary property map in Rhino. It is Iterable but does not implement
 * java.util.Map because that comes with a bunch of overhead that we do not need.
 *
 * <p>This class generally has a bit of a strange interface, and its interactions with
 * ScriptableObject are complex. Many attempts to make this interface more elegant have resulted in
 * substantial performance regressions so we are doing the best that we can.
 */
public interface SlotMap<T extends PropHolder<T>> extends Iterable<Slot<?, T, ?>> {

    @SuppressWarnings("AndroidJdkLibsChecker")
    // https://developer.android.com/reference/java/lang/FunctionalInterface added in API level 24
    @FunctionalInterface
    public interface SlotComputer<S extends Slot<?, T, ?>, T extends PropHolder<T>> {
        S compute(
                Object key,
                int index,
                Slot<?, T, ?> existing,
                CompoundOperationMap<T> mutableMap,
                SlotMapOwner<T> owner);
    }

    /** Return the size of the map. */
    int size();

    /** Return whether the map is empty. */
    boolean isEmpty();

    /**
     * Return the Slot that matches EITHER "key" or "index". (It will use "key" if it is not null,
     * and otherwise "index".) If no slot exists, then create a default slot class.
     *
     * @param key The key for the slot, which should be a String or a Symbol.
     * @param index if key is zero, then this will be used as the key instead.
     * @param attributes the attributes to be set on the slot if a new slot is created. Existing
     *     slots will not be modified.
     * @return a Slot, which will be created anew if no such slot exists.
     */
    Slot<?, T, ?> modify(SlotMapOwner<T> owner, Object key, int index, int attributes);

    /**
     * Retrieve the slot at EITHER key or index, or return null if the slot cannot be found.
     *
     * @param key The key for the slot, which should be a String or a Symbol.
     * @param index if key is zero, then this will be used as the key instead.
     * @return either the Slot that matched the key and index, or null
     */
    Slot<?, T, ?> query(Object key, int index);

    /**
     * Retrieve the value at EITHER key or index, or return NOT_FOUND if the slot cannot be found.
     *
     * @param key The key for the slot, which should be a String or a Symbol.
     * @param index if key is zero, then this will be used as the key instead.
     * @return either the value that matched the key and index, or NOT_FOUND.
     */
    default Object queryValue(T start, Object key, int index) {
        var slot = query(key, index);
        if (slot == null) {
            return NOT_FOUND;
        } else {
            return slot.getValue(start);
        }
    }

    /**
     * Retrieve the value of a data property known to be stored at {@code offset}. Maps without a
     * fixed layout look the property up by name.
     */
    default Object getAtOffset(T start, int offset, String name) {
        return queryValue(start, name, 0);
    }

    /**
     * Set the value of a writable data property known to be stored at {@code offset}. Maps without
     * a fixed layout look the property up by name.
     */
    default void putAtOffset(T start, T owner, int offset, String name, Object value) {
        setValue(start, owner, name, 0, value);
    }

    /**
     * Sets the value at EITHER key or index if the slot exists, and returns a boolean indicating
     * success.
     *
     * @param start The object this property operation started at
     * @param owner The owner of this slot map
     * @param key The key for the slot, which should be a String or a Symbol.
     * @param index if key is zero, then this will be used as the key instead.
     * @param value The value being set
     * @return either the value that matched the key and index, or NOT_FOUND.
     */
    default boolean setValue(T start, T owner, Object key, int index, Object value) {
        var slot = query(key, index);
        if (slot == null) {
            return false;
        } else {
            return slot.setValue(value, owner, start);
        }
    }

    /**
     * Sets the value at EITHER key or index creating the slot if required, and returns a boolean
     * indicating success.
     *
     * @param start The object this property operation started at
     * @param owner The owner of this slot map
     * @param key The key for the slot, which should be a String or a Symbol.
     * @param index if key is zero, then this will be used as the key instead.
     * @param value The value being set
     * @return either the value that matched the key and index, or NOT_FOUND.
     */
    default boolean setValueOrCreate(T start, T owner, Object key, int index, Object value) {
        @SuppressWarnings("unchecked")
        var slot = modify((SlotMapOwner<T>) owner, key, index, 0);
        return slot.setValue(value, (T) owner, start);
    }

    /**
     * Replace the value of key with the slot computed by the "compute" method. If "compute" throws
     * an exception, make no change. If "compute" returns null, remove the mapping, otherwise,
     * replace any existing mapping with the result of "compute", and create a new mapping if none
     * exists. This is equivalent to the "compute" method on the Map interface, which simplifies
     * code and is more efficient than making multiple calls to this interface. In order to allow
     * use of multiple Slot subclasses, this function is templatized.
     */
    default <S extends Slot<?, T, ?>> S compute(
            SlotMapOwner<T> owner, Object key, int index, SlotComputer<S, T> compute) {
        try (var mutableMap = owner.startCompoundOp(true)) {
            return mutableMap.compute(owner, mutableMap, key, index, compute);
        }
    }

    <S extends Slot<?, T, ?>> S compute(
            SlotMapOwner<T> owner,
            CompoundOperationMap<T> mutableMap,
            Object key,
            int index,
            SlotComputer<S, T> compute);

    /**
     * Insert a new slot to the map. Both "name" and "indexOrHash" must be populated. Note that
     * ScriptableObject generally adds slots via the "modify" method.
     */
    void add(SlotMapOwner<T> owner, Slot<?, T, ?> newSlot);

    /**
     * Insert a new data property with the given attributes and value. The caller must ensure that
     * no slot already exists for the key or index.
     */
    default void insert(
            SlotMapOwner<T> owner, Object key, int index, int attributes, Object value) {
        var newSlot =
                new SimpleDescriptor<T, SlotMapOwner<T>>(key, index, (short) attributes)
                        .createSlot(null, null, attributes);
        newSlot.setRawValue(value);
        add(owner, newSlot);
    }

    default int dirtySize() {
        return size();
    }

    default CompoundOperationMap<T> startCompoundOp(SlotMapOwner<T> owner, boolean forWriting) {
        return new CompoundOperationMap<T>(owner);
    }

    /**
     * Write the contents of this map for serialization. The first value written must be a boolean
     * indicating whether the map was written in compact form.
     */
    default void writeMap(ObjectOutputStream out) throws IOException {
        out.writeBoolean(false);
        out.writeInt(dirtySize());
        for (var slot : this) {
            out.writeObject(slot);
        }
    }

    default SlotMap<T> copyMap(SlotMapOwner<T> newOwner) {
        throw new UnsupportedOperationException();
    }
}
