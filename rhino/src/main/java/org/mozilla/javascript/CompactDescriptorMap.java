/* -*- Mode: java; tab-width: 8; indent-tabs-mode: nil; c-basic-offset: 4 -*-
 *
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/. */

package org.mozilla.javascript;

import java.util.Iterator;
import java.util.NoSuchElementException;
import java.util.Objects;

/*
 * This class implements an ordered map of SlotDescriptor instances using an embedded
 * hash table, following the same design as EmbeddedSlotMap. The descriptor is embedded directly
 * into the hash table rather than creating an intermediate object, and the definition order of
 * the descriptors is preserved via a linked list. Only add and query are supported.
 */
public class CompactDescriptorMap<U extends PropHolder<U>, O extends SlotMapOwner<U>> {

    static class DescriptorHolder<U extends PropHolder<U>, O extends SlotMapOwner<U>> {
        private final SlotDescriptor<?, U, O> descriptor;
        private final short offset;
        private DescriptorHolder<U, O> next;
        private DescriptorHolder<U, O> orderedNext;

        private DescriptorHolder(SlotDescriptor<?, U, O> descriptor, short offset) {
            this.descriptor = descriptor;
            this.offset = offset;
        }

        private short nextOffset() {
            return (short) (offset + descriptor.requiredStorage());
        }

        public SlotDescriptor<?, U, O> getDescriptor() {
            return descriptor;
        }

        public int getOffset() {
            return offset;
        }
    }

    private DescriptorHolder<U, O>[] descriptors;

    // gateways into the definition-order linked list of descriptors
    private DescriptorHolder<U, O> firstAdded;
    private DescriptorHolder<U, O> lastAdded;

    private int count;
    private boolean hasIndex = false;

    // initial table size, must be a power of 2
    private static final int INITIAL_SLOT_SIZE = 4;

    private static final class Iter<U extends PropHolder<U>, O extends SlotMapOwner<U>>
            implements Iterator<SlotDescriptor<?, U, O>> {
        private DescriptorHolder<U, O> next;

        Iter(DescriptorHolder<U, O> holder) {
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
            next = next.orderedNext;
            return ret.descriptor;
        }
    }

    private CompactDescriptorMap(
            DescriptorHolder<U, O>[] descriptors,
            DescriptorHolder<U, O> first,
            DescriptorHolder<U, O> last,
            int count,
            boolean hasIndex) {
        this.descriptors = descriptors;
        this.firstAdded = first;
        this.lastAdded = last;
        this.count = count;
        this.hasIndex = hasIndex;
    }

    public int size() {
        return count;
    }

    public boolean isEmpty() {
        return count == 0;
    }

    public Iterator<SlotDescriptor<?, U, O>> iterator() {
        return new Iter<U, O>(firstAdded);
    }

    /** Locate the descriptor with the given name or index. */
    public DescriptorHolder<U, O> query(Object key, int index) {
        if (descriptors == null || (key == null && !hasIndex)) {
            return null;
        }

        int indexOrHash = (key != null ? key.hashCode() : index);
        int slotIndex = getSlotIndex(descriptors.length, indexOrHash);
        for (DescriptorHolder<U, O> holder = descriptors[slotIndex];
                holder != null;
                holder = holder.next) {
            if (matches(holder.descriptor, key, indexOrHash)) {
                return holder;
            }
        }
        return null;
    }

    public short getStorageSize() {
        return lastAdded.nextOffset();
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

    public static class Builder<U extends PropHolder<U>, O extends SlotMapOwner<U>> {
        private DescriptorHolder<U, O>[] descriptors;

        // gateways into the definition-order linked list of descriptors
        private DescriptorHolder<U, O> firstAdded;
        private DescriptorHolder<U, O> lastAdded;

        private int count;
        private boolean hasIndex = false;

        public Builder() {}

        private Builder(SlotDescriptor<?, U, O> descriptor) {
            withDescriptor(descriptor);
        }

        private Builder(CompactDescriptorMap<U, O> oldMap) {
            descriptors = oldMap.descriptors;
            firstAdded = oldMap.firstAdded;
            lastAdded = oldMap.lastAdded;
            count = oldMap.count;
            hasIndex = oldMap.hasIndex;
        }

        public static <U extends PropHolder<U>, O extends SlotMapOwner<U>>
                Builder<U, O> startingWith(CompactDescriptorMap<U, O> oldMap) {
            return new Builder<>(oldMap);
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
            }

            // Check if the table is not too full before inserting.
            if (4 * (count + 1) > 3 * descriptors.length) {
                // table size must be a power of 2 -- always grow by x2!
                DescriptorHolder<U, O>[] newDescriptors =
                        new DescriptorHolder[descriptors.length * 2];
                copyTable(descriptors, newDescriptors);
                descriptors = newDescriptors;
            }

            insertNewDescriptor(descriptor);
            return this;
        }

        public CompactDescriptorMap<U, O> build() {
            return new CompactDescriptorMap<>(descriptors, firstAdded, lastAdded, count, hasIndex);
        }

        private void insertNewDescriptor(SlotDescriptor<?, U, O> descriptor) {
            ++count;
            // add new descriptor to the ordered linked list
            short offset = (lastAdded == null) ? 0 : lastAdded.nextOffset();
            var newHolder = new DescriptorHolder<U, O>(descriptor, offset);
            if (lastAdded != null) {
                lastAdded.orderedNext = newHolder;
            }
            if (firstAdded == null) {
                firstAdded = newHolder;
            }
            lastAdded = newHolder;
            if (descriptor.getName() == null) hasIndex = true;
            addKnownAbsentDescriptor(descriptors, newHolder);
        }

        private void copyTable(
                DescriptorHolder<U, O>[] oldHolders, DescriptorHolder<U, O>[] newHolders) {
            for (var holder : oldHolders) {
                while (holder != null) {
                    var nextHolder = holder.next;
                    addKnownAbsentDescriptor(newHolders, holder);
                    holder = nextHolder;
                }
            }
        }

        /**
         * Add a descriptor with keys that are known to be absent from the table. This is an
         * optimization to use when inserting into an empty table or after table growth.
         */
        private void addKnownAbsentDescriptor(
                DescriptorHolder<U, O>[] addDescriptors, DescriptorHolder<U, O> holder) {
            final int insertPos =
                    getSlotIndex(addDescriptors.length, holder.descriptor.getIndexOrHash());
            holder.next = addDescriptors[insertPos];
            addDescriptors[insertPos] = holder;
        }
    }
}
