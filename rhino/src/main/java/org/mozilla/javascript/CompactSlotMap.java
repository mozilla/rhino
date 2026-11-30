package org.mozilla.javascript;

import static org.mozilla.javascript.UniqueTag.NOT_FOUND;

import java.io.IOException;
import java.io.ObjectInputStream;
import java.io.ObjectOutputStream;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Iterator;
import java.util.Objects;
import java.util.concurrent.locks.StampedLock;

public class CompactSlotMap<T extends PropHolder<T>, O extends SlotMapOwner<T>>
        implements SlotMap<T> {

    // Adding a descriptor copies the descriptor map, so large maps are promoted to a hash map.
    private static final int MAX_COMPACT_SIZE = SlotMapOwner.LARGE_HASH_SIZE;

    private final CompactDescriptorMap<T, O> descriptors;
    private final Object[] values;
    private final O owner;

    public CompactSlotMap(O owner) {
        this.descriptors = new CompactDescriptorMap.Builder<T, O>().build();
        this.values = new Object[0];
        this.owner = owner;
    }

    public CompactSlotMap(O owner, Slot<?, T, O> slot) {
        this.descriptors = CompactDescriptorMap.getMap(slot.getDescriptor());
        this.values = new Object[4];
        this.owner = owner;
        var holder = descriptors.getFirst();
        holder.descriptor.copyValues(slot, holder, this);
    }

    public CompactSlotMap(VarScope scope, CompactDescriptorMap<T, O> descriptors, O owner) {
        this.descriptors = descriptors;
        this.values = new Object[descriptors.getStorageSize()];
        this.owner = owner;
        var holders = descriptors.holders();
        while (holders.hasNext()) {
            var holder = holders.next();
            holder.getDescriptor().populateValues(scope, holder, this);
        }
    }

    protected CompactSlotMap(CompactDescriptorMap<T, O> descriptors, O owner, Object[] values) {
        this.descriptors = descriptors;
        this.values = values;
        this.owner = owner;
    }

    @Override
    public void add(SlotMapOwner<T> owner, Slot<?, T, ?> newSlot) {
        createNewEntry(owner, newSlot);
    }

    private void createNewEntry(SlotMapOwner<T> owner, Slot<?, T, ?> newSlot) {
        owner.setMap(adding(newSlot));
    }

    /** Create a new map containing this map's slots and newSlot, without installing it. */
    SlotMap<T> adding(Slot<?, T, ?> newSlot) {
        if (newSlot instanceof CompactSlot && descriptors.size() < MAX_COMPACT_SIZE) {
            @SuppressWarnings("unchecked")
            var cs = (CompactSlot<?, T, O>) newSlot;
            var newMap = replaceAddingDesc(cs.getDescriptor());
            var holder = newMap.descriptors.query(cs.getName(), cs.getIndexOrHash());
            holder.descriptor.copyValues(cs, holder, newMap);
            return newMap;
        }
        return promote(newSlot);
    }

    /** Create a non-compact map containing copies of all of this map's slots and newSlot. */
    protected SlotMap<T> promote(Slot<?, T, ?> newSlot) {
        return new HashSlotMap<>(this, newSlot);
    }

    @Override
    public <S extends Slot<?, T, ?>> S compute(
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

    private <S extends Slot<?, T, ?>> S computeExisting(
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
            } else if (newSlot instanceof EphemeralSlot
                    && ((EphemeralSlot<?, T, ?>) newSlot).isBoundTo(owner.getMap())) {
                // The computation has already installed its change in the current map.
                return newSlot;
            } else if (!Objects.equals(slot, newSlot)) {
                // Replace slot in hash table
                return replaceSlot(slot, newSlot);
            }
            return newSlot;
        } else {
            return compoundOp.compute(owner, compoundOp, key, index, (k, i, s, m, o) -> newSlot);
        }
    }

    private <S extends Slot<?, T, ?>> S computeNew(
            SlotMapOwner<T> owner,
            CompoundOperationMap<T> compoundOp,
            Object key,
            int index,
            SlotComputer<S, T> c) {
        S newSlot = c.compute(key, index, null, compoundOp, owner);
        if (newSlot != null) {
            if (!compoundOp.touched) {
                var newMap = adding(newSlot);
                owner.setMap(newMap);
                if (newMap instanceof CompactSlotMap) {
                    // The new map holds copies of the slot's values, so return a slot backed by it.
                    @SuppressWarnings("unchecked")
                    var res =
                            (S)
                                    ((CompactSlotMap<T, O>) newMap)
                                            .dirtyQuery(
                                                    newSlot.getName(), newSlot.getIndexOrHash());
                    return res;
                }
            } else {
                owner.getMap().add(owner, newSlot);
            }
        }
        return newSlot;
    }

    public void removeSlot(EphemeralSlot<?, T, O> s) {
        var newMap = replaceRemovingDesc(s.getDescriptor());
        owner.setMap(newMap);
    }

    public <S extends Slot<?, T, ?>> S replaceSlot(EphemeralSlot<?, T, O> s, S newSlot) {
        @SuppressWarnings("unchecked")
        var s2 = ((Slot<?, T, O>) newSlot);
        var newMap = replaceReplacingDesc(s.getDescriptor(), s2.getDescriptor());
        var target = newMap.dirtyQuery(s2.getName(), s2.getIndexOrHash());
        if (s2.getDescriptor().requiredStorage() > 0) {
            target.setRawValue(s2.getRawValue());
        }
        if (s2.getDescriptor().requiredStorage() == 3
                && newSlot instanceof Slot3
                && target instanceof Slot3) {
            var from = (Slot3) newSlot;
            var to = (Slot3) target;
            to.setRawValue2(from.getRawValue2());
            to.setRawValue3(from.getRawValue3());
        }
        owner.setMap(newMap);
        @SuppressWarnings("unchecked")
        var res = (S) target;
        return res;
    }

    public CompactSlotMap<T, O> replaceDesc(
            SlotDescriptor<?, T, O> oldDesc, SlotDescriptor<?, T, O> newDesc) {
        var newMap = replaceReplacingDesc(oldDesc, newDesc);
        owner.setMap(newMap);
        return newMap;
    }

    /**
     * The map currently installed on this map's owner. Operations which replace the map make this
     * one stale, but slots bound to it may still be in use.
     */
    SlotMap<T> currentMap() {
        return owner == null ? this : owner.getMap();
    }

    /**
     * Query a map without taking its lock. Callers inside a compound operation already hold the
     * lock, and the locks are not reentrant.
     */
    static <T extends PropHolder<T>> Slot<?, T, ?> queryWithoutLock(
            SlotMap<T> map, Object key, int index) {
        if (map instanceof CompactSlotMap) {
            return ((CompactSlotMap<T, ?>) map).dirtyQuery(key, index);
        } else if (map instanceof LockAwareSlotMap) {
            return ((LockAwareSlotMap<T>) map).queryWithLock(key, index);
        }
        return map.query(key, index);
    }

    @Override
    public boolean isEmpty() {
        return descriptors.isEmpty();
    }

    @Override
    public Slot<?, T, ?> modify(SlotMapOwner<T> owner, Object key, int index, int attributes) {
        var holder = descriptors.query(key, index);
        if (holder != null) {
            return new EphemeralSlot<>(holder, this);
        } else if (descriptors.size() >= MAX_COMPACT_SIZE) {
            var newSlot =
                    new SimpleDescriptor<T, O>(key, index, (short) attributes)
                            .createSlot(null, null, attributes);
            owner.setMap(promote(newSlot));
            return newSlot;
        } else {
            var newDesc = new SimpleDescriptor<T, O>(key, index, (short) attributes);
            var newMap = replaceAddingDesc(newDesc);
            owner.setMap(newMap);
            return new EphemeralSlot<>(newMap.descriptors.query(key, index), newMap);
        }
    }

    @Override
    public void insert(SlotMapOwner<T> owner, Object key, int index, int attributes, Object value) {
        var newDesc = new SimpleDescriptor<T, O>(key, index, (short) attributes);
        if (descriptors.size() >= MAX_COMPACT_SIZE) {
            var newSlot = newDesc.createSlot(null, null, attributes);
            newSlot.setRawValue(value);
            owner.setMap(promote(newSlot));
        } else {
            var newMap = replaceAddingDesc(newDesc);
            newMap.setInValues(newMap.descriptors.query(key, index), value);
            owner.setMap(newMap);
        }
    }

    DescriptorHolder<T, O> queryHolder(Object key, int index) {
        return descriptors.query(key, index);
    }

    private CompactSlotMap<T, O> replaceAddingDesc(SlotDescriptor<?, T, O> newDesc) {
        var newDescs = descriptors.adding(newDesc);
        Object[] newValues;
        if (values.length < newDescs.getStorageSize()) {
            newValues = new Object[Math.max(newDescs.getStorageSize(), values.length * 2)];
            System.arraycopy(values, 0, newValues, 0, values.length);
        } else {
            newValues = values;
        }
        return copyMap(newDescs, this.owner, newValues);
    }

    private CompactSlotMap<T, O> replaceRemovingDesc(SlotDescriptor<?, T, O> desc) {
        var holder = descriptors.query(desc.getName(), desc.getIndexOrHash());
        var builder = CompactDescriptorMap.Builder.startingWith(descriptors);
        builder = builder.excludingDescriptor(desc);
        var newDescs = builder.build();
        Object[] newValues;
        if (desc.requiredStorage() > 0) {
            if (desc.requiredStorage() == 3) {
                values[holder.getOffset() + 2] = null;
                values[holder.getOffset() + 1] = null;
            }
            values[holder.getOffset()] = null;
        }
        if (values.length < newDescs.getStorageSize()) {
            newValues = new Object[newDescs.getStorageSize()];
            System.arraycopy(values, 0, newValues, 0, values.length);
        } else {
            newValues = values;
        }
        return copyMap(newDescs, this.owner, newValues);
    }

    private CompactSlotMap<T, O> replaceReplacingDesc(
            SlotDescriptor<?, T, O> desc, SlotDescriptor<?, T, O> newDesc) {
        var holder = descriptors.query(desc.getName(), desc.getIndexOrHash());
        var builder = CompactDescriptorMap.Builder.startingWith(descriptors);
        builder = builder.replacingDescriptor(desc, newDesc);
        var newDescs = builder.build();
        Object[] newValues;
        if (values.length < newDescs.getStorageSize()) {
            newValues = new Object[newDescs.getStorageSize()];
            System.arraycopy(values, 0, newValues, 0, values.length);
        } else {
            newValues = values;
        }
        var newHolder = newDescs.query(newDesc.getName(), newDesc.getIndexOrHash());
        if (newHolder.getOffset() != holder.getOffset()) {
            // The descriptor needed more storage, so it was moved; clear its old storage.
            Arrays.fill(
                    newValues,
                    holder.getOffset(),
                    holder.getOffset() + desc.requiredStorage(),
                    null);
        }
        return copyMap(newDescs, this.owner, newValues);
    }

    @Override
    public Slot<?, T, ?> query(Object key, int index) {
        return dirtyQuery(key, index);
    }

    Slot<?, T, ?> dirtyQuery(Object key, int index) {
        var holder = descriptors.query(key, index);
        if (holder != null) {
            return new EphemeralSlot<>(holder, this);
        }
        return null;
    }

    @Override
    public Object queryValue(T start, Object key, int index) {
        var holder = descriptors.query(key, index);
        if (holder != null) {
            return holder.getDescriptor().getValue(this, holder, start);
        }
        return NOT_FOUND;
    }

    @Override
    public Object getAtOffset(T start, int offset, String name) {
        return values[offset];
    }

    @Override
    public void putAtOffset(T start, T owner, int offset, String name, Object value) {
        values[offset] = value;
    }

    @Override
    public int size() {
        return descriptors.size();
    }

    @Override
    public Iterator<Slot<?, T, ?>> iterator() {
        return new Iter<T, O>(descriptors.holders(), this);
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
        values[holder.getOffset() + 2] = value;
    }

    Object getOwner() {
        return owner;
    }

    CompactDescriptorMap<T, O> getDescriptors() {
        return descriptors;
    }

    Object[] getValues() {
        return values;
    }

    private static class Iter<T extends PropHolder<T>, O extends SlotMapOwner<T>>
            implements Iterator<Slot<?, T, ?>> {
        Iterator<DescriptorHolder<T, O>> holders;
        CompactSlotMap<T, O> map;

        Iter(Iterator<DescriptorHolder<T, O>> holders, CompactSlotMap<T, O> map) {
            this.holders = holders;
            this.map = map;
        }

        public boolean hasNext() {
            return holders.hasNext();
        }

        public Slot<?, T, ?> next() {
            return new EphemeralSlot<>(holders.next(), map);
        }
    }

    public void debugPrint() {
        var holders = descriptors.holders();
        System.err.println("Compact map:");
        while (holders.hasNext()) {
            var holder = holders.next();
            System.err.printf(
                    "    %s, %d : %d = %s\n",
                    holder.descriptor.getName(),
                    holder.descriptor.getIndexOrHash(),
                    holder.getOffset(),
                    values[holder.getOffset()]);
        }
    }

    @Override
    public void writeMap(ObjectOutputStream out) throws IOException {
        out.writeBoolean(true);
        out.writeInt(descriptors.size());
        var holders = descriptors.holders();
        while (holders.hasNext()) {
            var holder = holders.next();
            out.writeObject(holder.descriptor);
            for (int i = 0; i < holder.descriptor.requiredStorage(); i++) {
                if (holder.descriptor.isValueSerializable(i)) {
                    out.writeObject(values[holder.getOffset() + i]);
                }
            }
        }
    }

    static <T extends PropHolder<T>, O extends SlotMapOwner<T>> CompactSlotMap<T, O> readMap(
            ObjectInputStream in, O owner) throws IOException, ClassNotFoundException {
        int size = in.readInt();
        var builder = new CompactDescriptorMap.Builder<T, O>();
        var descValues = new ArrayList<Object>();
        for (int i = 0; i < size; i++) {
            @SuppressWarnings("unchecked")
            var desc = (SlotDescriptor<?, T, O>) in.readObject();
            builder = builder.withDescriptor(desc);
            for (int j = 0; j < desc.requiredStorage(); j++) {
                descValues.add(desc.isValueSerializable(j) ? in.readObject() : null);
            }
        }
        var descriptors = builder.build();
        var values = new Object[descriptors.getStorageSize()];
        int pos = 0;
        var holders = descriptors.holders();
        while (holders.hasNext()) {
            var holder = holders.next();
            for (int j = 0; j < holder.descriptor.requiredStorage(); j++) {
                values[holder.getOffset() + j] = descValues.get(pos++);
            }
        }
        Context cx = Context.getCurrentContext();
        if ((cx != null) && cx.hasFeature(Context.FEATURE_THREAD_SAFE_OBJECTS)) {
            return new ThreadSafeCompactSlotMap<>(descriptors, owner, values, new StampedLock());
        }
        return new CompactSlotMap<>(descriptors, owner, values);
    }

    @Override
    @SuppressWarnings("unchecked")
    public SlotMap<T> copyMap(SlotMapOwner<T> newOwner) {
        return new CompactSlotMap<>(descriptors, (O) newOwner, values.clone());
    }

    protected CompactSlotMap<T, O> copyMap(
            CompactDescriptorMap<T, O> descriptors, O owner, Object[] values) {
        return new CompactSlotMap<>(descriptors, owner, values);
    }
}
