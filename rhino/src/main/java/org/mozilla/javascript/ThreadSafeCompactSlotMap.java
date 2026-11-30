package org.mozilla.javascript;

import static org.mozilla.javascript.UniqueTag.NOT_FOUND;

import java.util.concurrent.locks.StampedLock;

class ThreadSafeCompactSlotMap<T extends PropHolder<T>, O extends SlotMapOwner<T>>
        extends CompactSlotMap<T, O> implements LockAwareSlotMap<T> {

    private final StampedLock lock;

    public ThreadSafeCompactSlotMap(O owner) {
        this(owner, 0);
    }

    public ThreadSafeCompactSlotMap(O owner, int capacity) {
        super(owner, capacity);
        this.lock = new StampedLock();
    }

    public ThreadSafeCompactSlotMap(
            VarScope scope, CompactDescriptorMap<T, O> descriptors, O owner) {
        super(scope, descriptors, owner);
        this.lock = new StampedLock();
    }

    protected ThreadSafeCompactSlotMap(
            CompactDescriptorMap<T, O> descriptors, O owner, Object[] values, StampedLock lock) {
        super(descriptors, owner, values);
        this.lock = lock;
    }

    @Override
    public int size() {
        long stamp = lock.tryOptimisticRead();
        int s = super.size();
        if (lock.validate(stamp)) {
            return s;
        }

        stamp = lock.readLock();
        try {
            return super.size();
        } finally {
            lock.unlockRead(stamp);
        }
    }

    @Override
    public int dirtySize() {
        assert lock.isReadLocked() || lock.isWriteLocked();
        return super.size();
    }

    @Override
    public boolean isEmpty() {
        long stamp = lock.tryOptimisticRead();
        boolean e = super.isEmpty();
        if (lock.validate(stamp)) {
            return e;
        }

        stamp = lock.readLock();
        try {
            return super.isEmpty();
        } finally {
            lock.unlockRead(stamp);
        }
    }

    @Override
    public Slot<?, T, ?> modify(SlotMapOwner<T> owner, Object key, int index, int attributes) {
        final long stamp = lock.writeLock();
        try {
            return super.modify(owner, key, index, attributes);
        } finally {
            lock.unlockWrite(stamp);
        }
    }

    @Override
    public <S extends Slot<?, T, ?>> S compute(
            SlotMapOwner<T> owner,
            CompoundOperationMap<T> mutableMap,
            Object key,
            int index,
            SlotComputer<S, T> c) {
        final long stamp = lock.writeLock();
        try {
            return super.compute(owner, mutableMap, key, index, c);
        } finally {
            lock.unlockWrite(stamp);
        }
    }

    @Override
    public Slot<?, T, ?> query(Object key, int index) {
        // A private descriptor map is modified in place, so can't be read optimistically.
        if (!getDescriptors().isPrivate()) {
            long stamp = lock.tryOptimisticRead();
            var s = super.query(key, index);
            if (lock.validate(stamp)) {
                return s;
            }
        }

        long stamp = lock.readLock();
        try {
            return super.query(key, index);
        } finally {
            lock.unlockRead(stamp);
        }
    }

    @Override
    public Object queryValue(T start, Object key, int index) {
        if (!getDescriptors().isPrivate()) {
            return super.queryValue(start, key, index);
        }
        DescriptorHolder<T, O> holder;
        long stamp = lock.readLock();
        try {
            holder = queryHolder(key, index);
        } finally {
            lock.unlockRead(stamp);
        }
        // Getters may run arbitrary code, so are called without the lock.
        return holder == null ? NOT_FOUND : holder.getDescriptor().getValue(this, holder, start);
    }

    @Override
    boolean has(Object key, int index) {
        if (!getDescriptors().isPrivate()) {
            return super.has(key, index);
        }
        long stamp = lock.readLock();
        try {
            return super.has(key, index);
        } finally {
            lock.unlockRead(stamp);
        }
    }

    @Override
    public Object getAtOffset(T start, int offset, String name) {
        long stamp = lock.tryOptimisticRead();
        var v = super.getAtOffset(start, offset, name);
        if (lock.validate(stamp)) {
            return v;
        }

        stamp = lock.readLock();
        try {
            return super.getAtOffset(start, offset, name);
        } finally {
            lock.unlockRead(stamp);
        }
    }

    @Override
    public void putAtOffset(T start, T owner, int offset, String name, Object value) {
        final long stamp = lock.writeLock();
        try {
            super.putAtOffset(start, owner, offset, name, value);
        } finally {
            lock.unlockWrite(stamp);
        }
    }

    @Override
    public void add(SlotMapOwner<T> owner, Slot<?, T, ?> newSlot) {
        final long stamp = lock.writeLock();
        try {
            super.add(owner, newSlot);
        } finally {
            lock.unlockWrite(stamp);
        }
    }

    @Override
    public void insert(SlotMapOwner<T> owner, Object key, int index, int attributes, Object value) {
        final long stamp = lock.writeLock();
        try {
            super.insert(owner, key, index, attributes, value);
        } finally {
            lock.unlockWrite(stamp);
        }
    }

    @Override
    public void addWithLock(SlotMapOwner<T> owner, Slot<?, T, ?> newSlot) {
        super.add(owner, newSlot);
    }

    @Override
    public <S extends Slot<?, T, ?>> S computeWithLock(
            SlotMapOwner<T> owner,
            CompoundOperationMap<T> mutableMap,
            Object key,
            int index,
            SlotComputer<S, T> compute) {
        return super.compute(owner, mutableMap, key, index, compute);
    }

    @Override
    public boolean isEmptyWithLock() {
        return super.isEmpty();
    }

    @Override
    public Slot<?, T, ?> modifyWithLock(
            SlotMapOwner<T> owner, Object key, int index, int attributes) {
        return super.modify(owner, key, index, attributes);
    }

    @Override
    public Slot<?, T, ?> queryWithLock(Object key, int index) {
        return super.query(key, index);
    }

    @Override
    public int sizeWithLock() {
        return super.size();
    }

    @Override
    public long getReadLock() {
        return lock.readLock();
    }

    @Override
    public long getWriteLock() {
        return lock.writeLock();
    }

    @Override
    public void releaseLock(long stamp) {
        lock.unlock(stamp);
    }

    @Override
    @SuppressWarnings("unchecked")
    public SlotMap<T> copyMap(SlotMapOwner<T> newOwner) {
        long stamp = lock.readLock();
        try {
            return new ThreadSafeCompactSlotMap<>(
                    copyDescriptors(), (O) newOwner, getValues().clone(), new StampedLock());
        } finally {
            lock.unlockRead(stamp);
        }
    }

    @Override
    protected ThreadSafeCompactSlotMap<T, O> copyMap(
            CompactDescriptorMap<T, O> descriptors, O owner, Object[] values) {
        return new ThreadSafeCompactSlotMap<>(descriptors, owner, values, lock);
    }

    /**
     * A thread safe map with no slots which may be shared between owners. It never takes its lock;
     * operations which add a slot build a new map with its own lock and try to install it on the
     * owner, retrying against the owner's current map if another thread replaced it first.
     */
    static final class Empty<T extends PropHolder<T>, O extends SlotMapOwner<T>>
            extends ThreadSafeCompactSlotMap<T, O> {

        Empty() {
            super(
                    new CompactDescriptorMap.Builder<T, O>().build(),
                    null,
                    new Object[0],
                    new StampedLock());
        }

        @Override
        public Slot<?, T, ?> modify(SlotMapOwner<T> owner, Object key, int index, int attributes) {
            var newMap =
                    replaceAddingDesc(
                            owner, new SimpleDescriptor<T, O>(key, index, (short) attributes));
            var currentMap = SlotMapOwner.ThreadedAccess.checkAndReplaceMap(owner, this, newMap);
            if (currentMap != this) {
                return currentMap.modify(owner, key, index, attributes);
            }
            return newMap.dirtyQuery(key, index);
        }

        @Override
        public void insert(
                SlotMapOwner<T> owner, Object key, int index, int attributes, Object value) {
            var newMap =
                    replaceAddingDesc(
                            owner, new SimpleDescriptor<T, O>(key, index, (short) attributes));
            newMap.setInValues(newMap.queryHolder(key, index), value);
            var currentMap = SlotMapOwner.ThreadedAccess.checkAndReplaceMap(owner, this, newMap);
            if (currentMap != this) {
                currentMap.insert(owner, key, index, attributes, value);
            }
        }

        @Override
        public void add(SlotMapOwner<T> owner, Slot<?, T, ?> newSlot) {
            if (newSlot != null) {
                var newMap = adding(owner, newSlot);
                var currentMap =
                        SlotMapOwner.ThreadedAccess.checkAndReplaceMap(owner, this, newMap);
                if (currentMap != this) {
                    currentMap.add(owner, newSlot);
                }
            }
        }

        @Override
        public <S extends Slot<?, T, ?>> S compute(
                SlotMapOwner<T> owner,
                CompoundOperationMap<T> compoundOp,
                Object key,
                int index,
                SlotComputer<S, T> c) {
            var newSlot = c.compute(key, index, null, compoundOp, owner);
            if (newSlot == null) {
                return null;
            }
            var newMap = adding(owner, newSlot);
            var currentMap = SlotMapOwner.ThreadedAccess.checkAndReplaceMap(owner, this, newMap);
            if (currentMap != this) {
                return currentMap.compute(owner, key, index, c);
            }
            @SuppressWarnings("unchecked")
            var res = (S) newMap.dirtyQuery(newSlot.getName(), newSlot.getIndexOrHash());
            return res;
        }

        @Override
        public CompoundOperationMap<T> startCompoundOp(SlotMapOwner<T> owner, boolean forWriting) {
            @SuppressWarnings("unchecked")
            var newMap = new ThreadSafeCompactSlotMap<T, O>((O) owner);
            var currentMap = SlotMapOwner.ThreadedAccess.checkAndReplaceMap(owner, this, newMap);
            return (currentMap == this ? newMap : currentMap).startCompoundOp(owner, forWriting);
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

        @Override
        protected ThreadSafeCompactSlotMap<T, O> copyMap(
                CompactDescriptorMap<T, O> descriptors, O owner, Object[] values) {
            return new ThreadSafeCompactSlotMap<>(descriptors, owner, values, new StampedLock());
        }
    }
}
