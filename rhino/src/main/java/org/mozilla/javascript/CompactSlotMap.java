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

    /**
     * Adding a descriptor to a shared descriptor map copies it, so maps of this size or larger
     * switch to a private descriptor map which is modified in place.
     */
    static final int PRIVATE_DESCRIPTORS_SIZE = (1 << 10) + (1 << 9);

    private static final int INITIAL_VALUES_SIZE = 4;

    private final CompactDescriptorMap<T, O> descriptors;
    private final Object[] values;
    private final O owner;

    public CompactSlotMap(O owner) {
        this(owner, 0);
    }

    public CompactSlotMap(O owner, int capacity) {
        this.descriptors = new CompactDescriptorMap.Builder<T, O>().build();
        this.values = new Object[capacity];
        this.owner = owner;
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
        owner.setMap(adding(owner, newSlot));
    }

    /** Create a new map containing this map's slots and newSlot, without installing it. */
    CompactSlotMap<T, O> adding(SlotMapOwner<T> owner, Slot<?, T, ?> newSlot) {
        @SuppressWarnings("unchecked")
        var slot = (Slot<?, T, O>) newSlot;
        var newMap = replaceAddingDesc(owner, slot.getDescriptor());
        var holder = newMap.descriptors.query(slot.getName(), slot.getIndexOrHash());
        holder.descriptor.copyValues(slot, holder, newMap);
        return newMap;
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
                var newMap = adding(owner, newSlot);
                owner.setMap(newMap);
                // The new map holds copies of the slot's values, so return a slot backed by it.
                @SuppressWarnings("unchecked")
                var res = (S) newMap.dirtyQuery(newSlot.getName(), newSlot.getIndexOrHash());
                return res;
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
        } else {
            var newDesc = new SimpleDescriptor<T, O>(key, index, (short) attributes);
            var newMap = replaceAddingDesc(owner, newDesc);
            owner.setMap(newMap);
            return new EphemeralSlot<>(newMap.descriptors.query(key, index), newMap);
        }
    }

    @Override
    public void insert(SlotMapOwner<T> owner, Object key, int index, int attributes, Object value) {
        var newDesc = new SimpleDescriptor<T, O>(key, index, (short) attributes);
        var newMap = replaceAddingDesc(owner, newDesc);
        newMap.setInValues(newMap.descriptors.query(key, index), value);
        owner.setMap(newMap);
    }

    DescriptorHolder<T, O> queryHolder(Object key, int index) {
        return descriptors.query(key, index);
    }

    protected CompactSlotMap<T, O> replaceAddingDesc(
            SlotMapOwner<T> owner, SlotDescriptor<?, T, O> newDesc) {
        if (descriptors.isEmpty()) {
            return singleEntryMap(owner, newDesc);
        }
        CompactDescriptorMap<T, O> newDescs;
        if (descriptors.isPrivate()) {
            assert currentMap() == this;
            descriptors.addInPlace(newDesc);
            newDescs = descriptors;
        } else if (descriptors.size() >= PRIVATE_DESCRIPTORS_SIZE) {
            newDescs = descriptors.privateCopy();
            newDescs.addInPlace(newDesc);
        } else {
            newDescs = descriptors.adding(newDesc);
        }
        return copyMap(newDescs, this.owner, valuesForAdding(newDescs));
    }

    /**
     * Create a map with newDescs, which must be this map's shared descriptors with one plain value
     * descriptor added at offset, holding value. The new map is not installed.
     */
    CompactSlotMap<T, O> addingAt(CompactDescriptorMap<T, O> newDescs, int offset, Object value) {
        var newValues = valuesForAdding(newDescs);
        newValues[offset] = value;
        return copyMap(newDescs, this.owner, newValues);
    }

    /**
     * Create a map for owner with newDescs, which must be a cached single entry descriptor map
     * holding a plain value descriptor at offset, holding value. This map must be empty. The new
     * map is not installed.
     */
    @SuppressWarnings("unchecked")
    CompactSlotMap<T, O> addingFirst(
            SlotMapOwner<T> owner, CompactDescriptorMap<T, O> newDescs, int offset, Object value) {
        var newValues =
                values.length >= newDescs.getStorageSize()
                        ? values
                        : new Object[Math.max(newDescs.getStorageSize(), INITIAL_VALUES_SIZE)];
        newValues[offset] = value;
        return copyMap(newDescs, (O) owner, newValues);
    }

    private Object[] valuesForAdding(CompactDescriptorMap<T, O> newDescs) {
        if (values.length >= newDescs.getStorageSize()) {
            return values;
        }
        var newValues = new Object[Math.max(newDescs.getStorageSize(), values.length * 2)];
        System.arraycopy(values, 0, newValues, 0, values.length);
        return newValues;
    }

    private CompactSlotMap<T, O> replaceRemovingDesc(SlotDescriptor<?, T, O> desc) {
        var holder = descriptors.query(desc.getName(), desc.getIndexOrHash());
        CompactDescriptorMap<T, O> newDescs;
        if (descriptors.isPrivate()) {
            assert currentMap() == this;
            descriptors.removeInPlace(desc);
            newDescs = descriptors;
        } else {
            newDescs =
                    CompactDescriptorMap.Builder.startingWith(descriptors)
                            .excludingDescriptor(desc)
                            .build();
        }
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
        return compactIfFragmented(newDescs, newValues);
    }

    private CompactSlotMap<T, O> replaceReplacingDesc(
            SlotDescriptor<?, T, O> desc, SlotDescriptor<?, T, O> newDesc) {
        var holder = descriptors.query(desc.getName(), desc.getIndexOrHash());
        CompactDescriptorMap<T, O> newDescs;
        if (descriptors.isPrivate()) {
            assert currentMap() == this;
            descriptors.replaceInPlace(desc, newDesc);
            newDescs = descriptors;
        } else {
            newDescs = descriptors.replacing(desc, newDesc);
        }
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
        return compactIfFragmented(newDescs, newValues);
    }

    /**
     * Create a map with newDescs and newValues, rebuilding a private descriptor map and its values
     * without gaps if removed or moved descriptors have left too much unused space.
     */
    private CompactSlotMap<T, O> compactIfFragmented(
            CompactDescriptorMap<T, O> newDescs, Object[] newValues) {
        if (!newDescs.isPrivate() || !newDescs.isFragmented()) {
            return copyMap(newDescs, this.owner, newValues);
        }
        var builder = new CompactDescriptorMap.Builder<T, O>();
        var holders = newDescs.holders();
        while (holders.hasNext()) {
            builder = builder.withDescriptor(holders.next().descriptor);
        }
        var compacted = builder.buildPrivate();
        var compactedValues = new Object[compacted.getStorageSize()];
        holders = newDescs.holders();
        var compactedHolders = compacted.holders();
        while (holders.hasNext()) {
            var from = holders.next();
            var to = compactedHolders.next();
            System.arraycopy(
                    newValues,
                    from.getOffset(),
                    compactedValues,
                    to.getOffset(),
                    from.descriptor.requiredStorage());
        }
        return copyMap(compacted, this.owner, compactedValues);
    }

    /** Create a map for owner holding only newDesc, using the cached single entry descriptors. */
    @SuppressWarnings({"unchecked", "rawtypes"})
    protected CompactSlotMap<T, O> singleEntryMap(
            SlotMapOwner<T> owner, SlotDescriptor<?, T, O> newDesc) {
        CompactDescriptorMap<T, O> newDescs = CompactDescriptorMap.getMap((SlotDescriptor) newDesc);
        var newValues =
                values.length >= newDescs.getStorageSize()
                        ? values
                        : new Object[Math.max(newDescs.getStorageSize(), INITIAL_VALUES_SIZE)];
        return copyMap(newDescs, (O) owner, newValues);
    }

    /** Whether the map holds a slot for key or index, without creating a slot. */
    boolean has(Object key, int index) {
        return descriptors.query(key, index) != null;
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
        var descriptors =
                size >= PRIVATE_DESCRIPTORS_SIZE ? builder.buildPrivate() : builder.build();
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
        return new CompactSlotMap<>(copyDescriptors(), (O) newOwner, values.clone());
    }

    /** The descriptors for a copy of this map, which may not share a private descriptor map. */
    CompactDescriptorMap<T, O> copyDescriptors() {
        return descriptors.isPrivate() ? descriptors.privateCopy() : descriptors;
    }

    protected CompactSlotMap<T, O> copyMap(
            CompactDescriptorMap<T, O> descriptors, O owner, Object[] values) {
        return new CompactSlotMap<>(descriptors, owner, values);
    }

    /**
     * A map with no slots which may be shared between owners. Adding a slot installs a new map,
     * using a cached single entry descriptor map, on the owner passed to the operation.
     */
    static class Empty<T extends PropHolder<T>, O extends SlotMapOwner<T>>
            extends CompactSlotMap<T, O> {

        Empty() {
            super(new CompactDescriptorMap.Builder<T, O>().build(), null, new Object[0]);
        }

        @Override
        protected CompactSlotMap<T, O> replaceAddingDesc(
                SlotMapOwner<T> owner, SlotDescriptor<?, T, O> newDesc) {
            return singleEntryMap(owner, newDesc);
        }

        @Override
        public SlotMap<T> copyMap(SlotMapOwner<T> newOwner) {
            return this;
        }
    }
}
