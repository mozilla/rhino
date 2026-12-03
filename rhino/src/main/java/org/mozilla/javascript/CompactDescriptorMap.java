/* -*- Mode: java; tab-width: 8; indent-tabs-mode: nil; c-basic-offset: 4 -*-
 *
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/. */

package org.mozilla.javascript;

import java.util.Iterator;
import java.util.NoSuchElementException;
import java.util.Objects;
import java.util.concurrent.ConcurrentHashMap;

/* We want these maps to be reusable as much as possible in terms of their memory footprint. So the descriptors must be immutable, and the structures that chain them together should also be. To that end we do not want to use a simple next / orderedNext model based on references but should instead base it on offsets into the map. This allows a slot to be added without have to regenerate the entire chain. The downside is that the slot itself will need to store its own offset into the flat array.
 */

/*
 * This class implements an ordered map of SlotDescriptor instances using an embedded,
 * chained hash table. The descriptor holders are embedded directly into the hash table, and the
 * definition order of the descriptors is preserved by their position in a flat array. Maps are
 * normally immutable and shared between slot maps, but a private map belongs to a single slot map
 * and is modified in place, so that large objects do not copy their descriptors on every change.
 */
public class CompactDescriptorMap<U extends PropHolder<U>, O extends SlotMapOwner<U>> {

    DescriptorHolder<U, O>[] descriptors;
    DescriptorHolder<U, O>[] flatDescs;

    int count;
    int hwm;
    // Storage is not necessarily laid out in definition order, because a replaced descriptor may
    // need more storage than it had.
    int storageSize;
    // The storage used by descriptors currently in the map, as removed or moved descriptors leave
    // gaps.
    int liveStorage;
    boolean hasIndex = false;
    // A private map belongs to a single slot map and is modified in place rather than copied.
    final boolean isPrivate;

    // Maps may be shared between threads, so the cached successor is published as a single object.
    private volatile Successor<U, O> successor;

    private static final class Successor<U extends PropHolder<U>, O extends SlotMapOwner<U>> {
        final SlotDescriptor<?, U, O> descriptor;
        // Whether descriptor replaced one with the same key, rather than being added.
        final boolean replacement;
        final CompactDescriptorMap<U, O> map;

        Successor(
                SlotDescriptor<?, U, O> descriptor,
                boolean replacement,
                CompactDescriptorMap<U, O> map) {
            this.descriptor = descriptor;
            this.replacement = replacement;
            this.map = map;
        }
    }

    private static final ConcurrentHashMap<SlotDescriptor<?, ?, ?>, CompactDescriptorMap<?, ?>>
            singleEntryCache = new ConcurrentHashMap<>();

    public static <
                    T extends SlotDescriptor<T, U, O>,
                    U extends PropHolder<U>,
                    O extends SlotMapOwner<U>>
            CompactDescriptorMap<U, O> getMap(SlotDescriptor<T, U, O> desc) {
        var map =
                (CompactDescriptorMap<U, O>)
                        singleEntryCache.computeIfAbsent(
                                desc, k -> new Builder().withDescriptor(k).build());
        return map;
    }

    // initial table size, must be a power of 2
    private static final int INITIAL_SLOT_SIZE = 4;

    private static final class Iter<U extends PropHolder<U>, O extends SlotMapOwner<U>>
            implements Iterator<SlotDescriptor<?, U, O>> {
        private DescriptorHolder<U, O> next;
        private final CompactDescriptorMap<U, O> map;

        Iter(DescriptorHolder<U, O> holder, CompactDescriptorMap<U, O> map) {
            this.map = map;
            next = holder;
        }

        @Override
        public boolean hasNext() {
            return next != null;
        }

        @Override
        public SlotDescriptor<?, U, O> next() {
            var ret = next;
            if (ret == null) {
                throw new NoSuchElementException();
            }
            next = next.getOrderedNext(map);
            return ret.descriptor;
        }
    }

    private static final class HolderIter<U extends PropHolder<U>, O extends SlotMapOwner<U>>
            implements Iterator<DescriptorHolder<U, O>> {
        private DescriptorHolder<U, O> next;
        private final CompactDescriptorMap<U, O> map;

        HolderIter(DescriptorHolder<U, O> holder, CompactDescriptorMap<U, O> map) {
            this.map = map;
            next = holder;
        }

        @Override
        public boolean hasNext() {
            return next != null;
        }

        @Override
        public DescriptorHolder<U, O> next() {
            var ret = next;
            if (ret == null) {
                throw new NoSuchElementException();
            }
            next = next.getOrderedNext(map);
            return ret;
        }
    }

    private CompactDescriptorMap(
            DescriptorHolder<U, O>[] descriptors,
            DescriptorHolder<U, O>[] flatDescs,
            int count,
            int hwm,
            int storageSize,
            int liveStorage,
            boolean hasIndex,
            boolean isPrivate) {
        this.descriptors = descriptors;
        this.flatDescs = flatDescs;
        this.count = count;
        this.hwm = hwm;
        this.storageSize = storageSize;
        this.liveStorage = liveStorage;
        this.hasIndex = hasIndex;
        this.isPrivate = isPrivate;
    }

    public boolean isPrivate() {
        return isPrivate;
    }

    /** Create a private copy of this map which may be modified in place. */
    public CompactDescriptorMap<U, O> privateCopy() {
        return Builder.startingWith(this).buildPrivate();
    }

    /**
     * Whether removed or moved descriptors have left enough unused space that the map should be
     * rebuilt.
     */
    public boolean isFragmented() {
        return hwm + 1 > 2 * count + 8 || storageSize > 2 * liveStorage + 8;
    }

    /** Add a descriptor to this private map in place. */
    public void addInPlace(SlotDescriptor<?, U, O> newDesc) {
        assert isPrivate;
        absorb(Builder.inPlace(this).withDescriptor(newDesc));
    }

    /** Remove a descriptor from this private map in place. */
    public void removeInPlace(SlotDescriptor<?, U, O> desc) {
        assert isPrivate;
        absorb(Builder.inPlace(this).excludingDescriptor(desc));
    }

    /** Replace a descriptor in this private map in place. */
    public void replaceInPlace(SlotDescriptor<?, U, O> oldDesc, SlotDescriptor<?, U, O> newDesc) {
        assert isPrivate;
        absorb(Builder.inPlace(this).replacingDescriptor(oldDesc, newDesc));
    }

    private void absorb(Builder<U, O> builder) {
        descriptors = builder.descriptors;
        flatDescs = builder.flatDescs;
        count = builder.count;
        hwm = builder.hwm;
        storageSize = builder.storageSize;
        liveStorage = builder.liveStorage;
        hasIndex = builder.hasIndex;
    }

    public int size() {
        return count;
    }

    public boolean isEmpty() {
        return count == 0;
    }

    public Iterator<SlotDescriptor<?, U, O>> iterator() {
        return new Iter<U, O>(getFirst(), this);
    }

    public Iterator<DescriptorHolder<U, O>> holders() {
        return new HolderIter<U, O>(getFirst(), this);
    }

    /** Locate the descriptor with the given name or index. */
    public DescriptorHolder<U, O> query(Object key, int index) {
        if (descriptors == null || (key == null && !hasIndex)) {
            return null;
        }

        int indexOrHash = (key != null ? key.hashCode() : index);
        int slotIndex = getSlotIndex(descriptors.length, indexOrHash);
        for (var holder = descriptors[slotIndex];
                holder != null;
                holder = holder.getNext(flatDescs)) {
            if (matches(holder.descriptor, key, indexOrHash)) {
                return holder;
            }
        }
        return null;
    }

    // public CompactDescriptorMap<U, O> withoutDescriptor(DescriptorHolder<U, O> holder) {
    //     var builder = Builder.startingWith(this);

    // }

    public int getStorageSize() {
        return storageSize;
    }

    public DescriptorHolder<U, O> getFirst() {
        int pos = 0;
        if (flatDescs == null) return null;
        while (pos < flatDescs.length && flatDescs[pos] == null) {
            pos++;
        }
        if (pos == flatDescs.length) return null;
        return flatDescs[pos];
    }

    private boolean matches(SlotDescriptor<?, U, O> descriptor, Object key, int indexOrHash) {
        return indexOrHash == descriptor.getIndexOrHash()
                && Objects.equals(descriptor.getName(), key);
    }

    private static int getSlotIndex(int tableSize, int indexOrHash) {
        // This is a Java trick to efficiently "mod" the hash code by the table size.
        // It only works if the table size is a power of 2.
        // The performance improvement is measurable.
        return indexOrHash & (tableSize - 1);
    }

    public CompactDescriptorMap<U, O> adding(SlotDescriptor<?, U, O> newDesc) {
        assert !isPrivate;
        var s = successor;
        if (s == null || s.replacement || !newDesc.equals(s.descriptor)) {
            s =
                    new Successor<>(
                            newDesc,
                            false,
                            Builder.startingWith(this).withDescriptor(newDesc).build());
            successor = s;
        }
        return s.map;
    }

    /**
     * The shared map with oldDesc replaced by newDesc, which has the same key. The descriptor
     * replaced is determined by newDesc's key, so the successor is identified by newDesc alone.
     */
    public CompactDescriptorMap<U, O> replacing(
            SlotDescriptor<?, U, O> oldDesc, SlotDescriptor<?, U, O> newDesc) {
        assert !isPrivate;
        var s = successor;
        if (s == null || !s.replacement || !newDesc.equals(s.descriptor)) {
            s =
                    new Successor<>(
                            newDesc,
                            true,
                            Builder.startingWith(this)
                                    .replacingDescriptor(oldDesc, newDesc)
                                    .build());
            successor = s;
        }
        return s.map;
    }

    public static class Builder<U extends PropHolder<U>, O extends SlotMapOwner<U>> {
        private DescriptorHolder<U, O>[] descriptors;
        private DescriptorHolder<U, O>[] flatDescs;

        private int count;
        private int hwm;
        private int storageSize;
        private int liveStorage;
        private boolean hasIndex = false;

        public Builder() {
            hwm = -1;
        }

        private Builder(SlotDescriptor<?, U, O> descriptor) {
            count = 0;
            hwm = -1;
            withDescriptor(descriptor);
        }

        private Builder(CompactDescriptorMap<U, O> oldMap, boolean copy) {
            if (copy) {
                descriptors = oldMap.descriptors == null ? null : oldMap.descriptors.clone();
                flatDescs = oldMap.flatDescs == null ? null : oldMap.flatDescs.clone();
            } else {
                descriptors = oldMap.descriptors;
                flatDescs = oldMap.flatDescs;
            }
            count = oldMap.count;
            hwm = oldMap.hwm;
            storageSize = oldMap.storageSize;
            liveStorage = oldMap.liveStorage;
            hasIndex = oldMap.hasIndex;
        }

        /** A builder which modifies the map's own tables. */
        private static <U extends PropHolder<U>, O extends SlotMapOwner<U>> Builder<U, O> inPlace(
                CompactDescriptorMap<U, O> map) {
            return new Builder<>(map, false);
        }

        public static <U extends PropHolder<U>, O extends SlotMapOwner<U>>
                Builder<U, O> startingWith(CompactDescriptorMap<U, O> oldMap) {
            return new Builder<>(oldMap, true);
        }

        public static <U extends PropHolder<U>, O extends SlotMapOwner<U>>
                Builder<U, O> startingWith(SlotDescriptor<?, U, O> descriptor) {
            return new Builder<>(descriptor);
        }

        /** Add a descriptor to the map, preserving definition order. */
        @SuppressWarnings("unchecked")
        public Builder<U, O> withDescriptor(SlotDescriptor<?, U, O> descriptor) {
            if (descriptors == null) {
                descriptors = new DescriptorHolder[INITIAL_SLOT_SIZE];
                flatDescs = new DescriptorHolder[INITIAL_SLOT_SIZE];
            }

            // Check if the table is not too full before inserting.
            if (4 * (count + 1) > 3 * descriptors.length) {
                // table size must be a power of 2 -- always grow by x2!
                DescriptorHolder<U, O>[] newDescriptors =
                        new DescriptorHolder[descriptors.length * 2];
                copyTable(descriptors, newDescriptors, flatDescs);
                descriptors = newDescriptors;
            }
            if (hwm + 1 == flatDescs.length) {
                DescriptorHolder<U, O>[] newFlatDescs = new DescriptorHolder[flatDescs.length * 2];
                System.arraycopy(flatDescs, 0, newFlatDescs, 0, flatDescs.length);
                flatDescs = newFlatDescs;
            }

            insertNewDescriptor(descriptor);
            return this;
        }

        public Builder<U, O> excludingDescriptor(SlotDescriptor<?, U, O> desc) {
            int index = getSlotIndex(descriptors.length, desc.getIndexOrHash());
            DescriptorHolder<U, O> holder = descriptors[index];
            DescriptorHolder<U, O> head = holder;
            DescriptorHolder<U, O> prev = null;

            while (holder != null && holder.descriptor != desc) {
                prev = holder;
                holder = holder.getNext(flatDescs);
            }
            if (head == holder) {
                descriptors[index] = holder.getNext(flatDescs);
            } else {
                var newPrev = prev.withNext(holder.next);
                flatDescs[prev.flatOffset] = newPrev;
                if (prev == head) {
                    descriptors[index] = newPrev;
                }
            }
            flatDescs[holder.flatOffset] = null;
            if (holder.flatOffset == hwm) {
                while (hwm >= 0 && flatDescs[hwm] == null) {
                    hwm--;
                }
            }
            count--;
            liveStorage -= desc.requiredStorage();
            if (holder.nextOffset() == storageSize) {
                storageSize = 0;
                for (int i = 0; i <= hwm; i++) {
                    if (flatDescs[i] != null && flatDescs[i].nextOffset() > storageSize) {
                        storageSize = flatDescs[i].nextOffset();
                    }
                }
            }

            return this;
        }

        public Builder<U, O> replacingDescriptor(
                SlotDescriptor<?, U, O> oldDesc, SlotDescriptor<?, U, O> newDesc) {
            int index = getSlotIndex(descriptors.length, oldDesc.getIndexOrHash());
            DescriptorHolder<U, O> holder = descriptors[index];
            DescriptorHolder<U, O> head = holder;
            DescriptorHolder<U, O> prev = null;

            while (holder != null && holder.descriptor != oldDesc) {
                prev = holder;
                holder = holder.getNext(flatDescs);
            }
            int offset = holder.offset;
            liveStorage += newDesc.requiredStorage() - holder.descriptor.requiredStorage();
            if (newDesc.requiredStorage() > holder.descriptor.requiredStorage()) {
                offset = storageSize;
                storageSize += newDesc.requiredStorage();
            }
            var newHolder = new DescriptorHolder<>(newDesc, offset, holder.flatOffset, holder.next);
            if (head == holder) {
                descriptors[index] = newHolder;
            }
            flatDescs[newHolder.flatOffset] = newHolder;

            return this;
        }

        public CompactDescriptorMap<U, O> build() {
            return new CompactDescriptorMap<>(
                    descriptors, flatDescs, count, hwm, storageSize, liveStorage, hasIndex, false);
        }

        /** Build a map which may be modified in place by its single owner. */
        public CompactDescriptorMap<U, O> buildPrivate() {
            return new CompactDescriptorMap<>(
                    descriptors, flatDescs, count, hwm, storageSize, liveStorage, hasIndex, true);
        }

        private void insertNewDescriptor(SlotDescriptor<?, U, O> descriptor) {
            // add new descriptor to the ordered linked list
            count++;
            int offset = storageSize;
            storageSize += descriptor.requiredStorage();
            liveStorage += descriptor.requiredStorage();
            if (descriptor.getName() == null) hasIndex = true;
            addKnownAbsentDescriptor(descriptors, flatDescs, descriptor, offset, ++hwm);
        }

        private void copyTable(
                DescriptorHolder<U, O>[] oldHolders,
                DescriptorHolder<U, O>[] newHolders,
                DescriptorHolder<U, O>[] flatDescs) {
            for (var holder : oldHolders) {
                while (holder != null) {
                    var nextHolder = holder.next;
                    addKnownAbsentDescriptor(
                            newHolders,
                            flatDescs,
                            holder.descriptor,
                            holder.offset,
                            holder.flatOffset);
                    holder = nextHolder == -1 ? null : flatDescs[nextHolder];
                }
            }
        }

        /**
         * Add a descriptor with keys that are known to be absent from the table. This is an
         * optimization to use when inserting into an empty table or after table growth.
         */
        private void addKnownAbsentDescriptor(
                DescriptorHolder<U, O>[] addDescriptors,
                DescriptorHolder<U, O>[] flatDescriptors,
                SlotDescriptor<?, U, O> desc,
                int offset,
                int flatOffset) {
            final int insertPos = getSlotIndex(addDescriptors.length, desc.getIndexOrHash());
            var nextHolder = addDescriptors[insertPos];
            var nextOffset = nextHolder != null ? nextHolder.flatOffset : -1;
            var holder = new DescriptorHolder<>(desc, offset, flatOffset, nextOffset);
            addDescriptors[insertPos] = holder;
            flatDescriptors[flatOffset] = holder;
        }
    }
}
