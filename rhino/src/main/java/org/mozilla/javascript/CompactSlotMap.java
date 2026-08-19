package org.mozilla.javascript;

import static org.mozilla.javascript.CompactDescriptorMap.DescriptorHolder;
import static org.mozilla.javascript.UniqueTag.NOT_FOUND;

import java.util.Iterator;

class CompactSlotMap<T extends PropHolder<T>, O extends SlotMapOwner<T>> implements SlotMap<T> {

    private final CompactDescriptorMap<T, O> descriptors;
    private final Object[] values;
    private final Object owner;

    public CompactSlotMap(CompactDescriptorMap<T, O> descriptors, O owner) {
        this.descriptors = descriptors;
        this.values = new Object[descriptors.getStorageSize()];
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
        } else {
        }
        return null;
    }

    private <S extends Slot<T>> S computeExisting(
            SlotMapOwner<T> owner,
            CompoundOperationMap<T> compoundOp,
            Object key,
            int index,
            SlotComputer<S, T> c,
            DescriptorHolder<T, O> holder,
            DescriptorHolder<T, O> prev,
            int slotIndex) {
        // Modify or remove existing slot
        return null;
    }

    @Override
    public boolean isEmpty() {
        return descriptors.isEmpty();
    }

    @Override
    public Slot<T> modify(SlotMapOwner<T> owner, Object key, int index, int attributes) {
        // TODO Auto-generated method stub
        return null;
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
        // TODO Auto-generated method stub
        return null;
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
}
