package org.mozilla.javascript;

import static org.mozilla.javascript.CompactDescriptorMap.DescriptorHolder;
import static org.mozilla.javascript.SlotMap.SlotComputer;
import static org.mozilla.javascript.UniqueTag.NOT_FOUND;

import java.util.Iterator;
import java.util.Objects;

class CompactSlotMap<T extends PropHolder<T>, O extends SlotMapOwner<T>> implements SlotMap<T> {

    private final CompactDescriptorMap<T, O> descriptors;
    private final Object[] values;
    private final O owner;

    public CompactSlotMap(CompactDescriptorMap<T, O> descriptors, O owner) {
        this.descriptors = descriptors;
        this.values = new Object[descriptors.getStorageSize()];
        this.owner = owner;
    }

    private CompactSlotMap(CompactDescriptorMap<T, O> descriptors, O owner, Object[] values) {
        this.descriptors = descriptors;
        this.values = values;
        this.owner = owner;
    }

    @Override
    public void add(SlotMapOwner<T> owner, Slot<T> newSlot) {
        if (newSlot instanceof CompactSlot) {
            @SuppressWarnings("unchecked")
            var cs = (CompactSlot<?, T, O>) newSlot;
            var newDescs =
                    CompactDescriptorMap.Builder.startingWith(descriptors)
                            .withDescriptor(cs.getDescriptor())
                            .build();
            Object[] newValues;
            if (newDescs.getStorageSize() != values.length) {
                newValues = new Object[newDescs.getStorageSize()];
                System.arraycopy(values, 0, newValues, 0, values.length);
            } else {
                newValues = values;
            }
            // Replace this map with the new one.
        } else {
            // Make an embedded slot map and add all the slots.
        }
    }

    @Override
    public <S extends Slot<T>> S compute(
            SlotMapOwner<T> owner,
            CompoundOperationMap<T> mutableMap,
            Object key,
            int index,
            SlotComputer<S, T> compute) {
        var holder = descriptors.query(key, index);
        if (holder != null) {
            var slot = new EphemeralSlot<>(holder, this);
            return computeExisting(owner, mutableMap, key, index, compute, slot);
        } else {
            return computeNew(owner, mutableMap, key, index, compute);
        }
    }

    private <S extends Slot<T>> S computeExisting(
            SlotMapOwner<T> owner,
            CompoundOperationMap<T> compoundOp,
            Object key,
            int index,
            SlotComputer<S, T> c,
            EphemeralSlot<?, T, O> slot) {
        S newSlot = c.compute(key, index, slot, compoundOp, owner);
        if (!compoundOp.touched) {
            if (newSlot == null) {
                // Need to delete this slot actually
                removeSlot(slot);
            } else if (!Objects.equals(slot, newSlot)) {
                // Replace slot in hash table
                replaceSlot(slot, newSlot);
            }
            return newSlot;
        } else {
            return compoundOp.compute(owner, compoundOp, key, index, (k, i, s, m, o) -> newSlot);
        }
    }

    private <S extends Slot<T>> S computeNew(
            SlotMapOwner<T> owner,
            CompoundOperationMap<T> compoundOp,
            Object key,
            int index,
            SlotComputer<S, T> c) {
        S newSlot = c.compute(key, index, null, compoundOp, owner);
        if (newSlot != null) {
            if (!compoundOp.touched) {
                add(owner, newSlot);
            } else {
                owner.getMap().add(owner, newSlot);
            }
        }
        return newSlot;
    }

    public void removeSlot(EphemeralSlot<?, T, O> s) {}

    public <S extends Slot<T>> void replaceSlot(EphemeralSlot<?, T, O> s, S newSlot) {}

    @Override
    public boolean isEmpty() {
        return descriptors.isEmpty();
    }

    @Override
    public Slot<T> modify(SlotMapOwner<T> owner, Object key, int index, int attributes) {
        var holder = descriptors.query(key, index);
        if (holder != null) {
            return new EphemeralSlot<>(holder, this);
        } else {
            var builder = CompactDescriptorMap.Builder.startingWith(descriptors);
            builder =
                    builder.withDescriptor(new SimpleDescriptor<>(key, index, (short) attributes));
            var newDescs = builder.build();
            Object[] newValues;
            if (values.length < newDescs.getStorageSize()) {
                newValues = new Object[newDescs.getStorageSize()];
                System.arraycopy(values, 0, newValues, 0, values.length);
            } else {
                newValues = values;
            }
            var newMap = new CompactSlotMap<T, O>(newDescs, this.owner, newValues);
            owner.setMap(newMap);
            return new EphemeralSlot<>(newDescs.query(key, index), newMap);
        }
    }

    @Override
    public Slot<T> query(Object key, int index) {
        var holder = descriptors.query(key, index);
        if (holder != null) {
            return holder.getDescriptor().createSlot(null, null, index);
        }
        return null;
    }

    @Override
    public Object queryValue(T start, Object key, int index) {
        var holder = descriptors.query(key, index);
        if (holder != null) {
            return holder.getDescriptor().getValue(null, start);
        }
        return NOT_FOUND;
    }

    @Override
    public int size() {
        return descriptors.size();
    }

    @Override
    public Iterator<Slot<T>> iterator() {
        return new Iter(descriptors.iterator(), this);
    }

    Object getInValues(DescriptorHolder<T, O> holder) {
        return values[holder.getOffset()];
    }

    void setInValues(DescriptorHolder<T, O> holder, Object value) {
        values[holder.getOffset()] = value;
    }

    Object getInValues2(DescriptorHolder<T, O> holder) {
        return values[holder.getOffset() + 1];
    }

    void setInValues2(DescriptorHolder<T, O> holder, Object value) {
        values[holder.getOffset() + 1] = value;
    }

    Object getInValues3(DescriptorHolder<T, O> holder) {
        return values[holder.getOffset() + 2];
    }

    void setInValues3(DescriptorHolder<T, O> holder, Object value) {
        values[holder.getOffset() + 3] = value;
    }

    Object getOwner() {
        return owner;
    }

    private static class Iter<T extends PropHolder<T>, O extends SlotMapOwner<T>>
            implements Iterator<Slot<T>> {
        Iterator<CompactDescriptorMap.DescriptorHolder<T, O>> holders;
        CompactSlotMap<T, O> map;

        Iter(
                Iterator<CompactDescriptorMap.DescriptorHolder<T, O>> holders,
                CompactSlotMap<T, O> map) {
            this.holders = holders;
            this.map = map;
        }

        public boolean hasNext() {
            return holders.hasNext();
        }

        public Slot<T> next() {
            return new EphemeralSlot<>(holders.next(), map);
        }
    }
}
