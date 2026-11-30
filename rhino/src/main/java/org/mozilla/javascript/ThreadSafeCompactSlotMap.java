package org.mozilla.javascript;

import java.util.concurrent.locks.StampedLock;

class ThreadSafeCompactSlotMap<T extends PropHolder<T>, O extends SlotMapOwner<T>>
        extends CompactSlotMap<T, O> implements LockAwareSlotMap<T> {

    private final StampedLock lock;

    public ThreadSafeCompactSlotMap(O owner, Slot<?, T, O> slot) {
        super(owner, slot);
    }

    public ThreadSafeCompactSlotMap(O owner) {
        super(owner);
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
        long stamp = lock.tryOptimisticRead();
        var s = super.query(key, index);
        if (lock.validate(stamp)) {
            return s;
        }

        stamp = lock.readLock();
        try {
            return super.query(key, index);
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
    protected SlotMap<T> promote(Slot<?, T, ?> newSlot) {
        return new ThreadSafeHashSlotMap<>(lock, this, newSlot);
    }

    @Override
    @SuppressWarnings("unchecked")
    public SlotMap<T> copyMap(SlotMapOwner<T> newOwner) {
        long stamp = lock.readLock();
        try {
            return new ThreadSafeCompactSlotMap<>(
                    getDescriptors(), (O) newOwner, getValues().clone(), new StampedLock());
        } finally {
            lock.unlockRead(stamp);
        }
    }

    @Override
    protected ThreadSafeCompactSlotMap<T, O> copyMap(
            CompactDescriptorMap<T, O> descriptors, O owner, Object[] values) {
        return new ThreadSafeCompactSlotMap<>(descriptors, owner, values, lock);
    }
}
