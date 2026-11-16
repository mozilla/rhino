package org.mozilla.javascript;

import java.io.Serial;

/**
 * A descriptor for values that are retrieved via calls to a {@link LazilyLoadedCtor}. It's used to
 * load built-in objects more efficiently.
 */
class LazySlotDescriptor<U extends PropHolder<U>, O extends SlotMapOwner<U>>
        extends SlotDescriptor<LazySlotDescriptor<U, O>, U, O> {

    public LazySlotDescriptor(Object name, int indexOrHash, short attributes) {
        super(name, indexOrHash, attributes);
    }

    static boolean isLazy(Slot<?, ?, ?> slot) {
        return slot != null && slot.getDescriptor() instanceof LazySlotDescriptor;
    }

    @SuppressWarnings("unchecked")
    static <U extends PropHolder<U>, O extends SlotMapOwner<U>>
            CompactSlot<LazySlotDescriptor<U, O>, U, O> asLazy(Slot<?, ?, ?> slot) {
        return (CompactSlot<LazySlotDescriptor<U, O>, U, O>) slot;
    }

    @Override
    public CompactSlot<LazySlotDescriptor<U, O>, U, O> createSlot(
            VarScope scope, O owner, int attr) {
        return new CompactSlot<>(this, attr);
    }

    @Override
    public void populateValues(
            VarScope scope, DescriptorHolder<U, O> holder, CompactSlotMap<U, O> map) {}

    @Override
    public void copyValues(
            Slot<?, U, O> slot, DescriptorHolder<U, O> holder, CompactSlotMap<U, O> map) {
        map.setInValues(holder, slot.getRawValue());
    }

    @Override
    public Object getValue(Slot<LazySlotDescriptor<U, O>, U, O> slot, U start) {
        Object val = slot.getRawValue();
        if (val instanceof LazilyLoadedCtor) {
            LazilyLoadedCtor<?> initializer = (LazilyLoadedCtor<?>) val;
            try {
                initializer.init();
            } finally {
                val = initializer.getValue();
                slot.setRawValue(val);
            }
        }
        return val;
    }

    @Override
    public Object getValue(CompactSlotMap<U, O> map, DescriptorHolder<U, O> holder, U start) {
        Object val = map.getInValues(holder);
        if (val instanceof LazilyLoadedCtor) {
            LazilyLoadedCtor<?> initializer = (LazilyLoadedCtor<?>) val;
            try {
                initializer.init();
            } finally {
                val = initializer.getValue();
                map.setInValues(holder, val);
            }
        }
        return val;
    }

    @Override
    public LazySlotDescriptor<U, O> setAttributes(
            Slot<LazySlotDescriptor<U, O>, U, O> slot, int value) {
        ScriptableObject.checkValidAttributes(value);
        return new LazySlotDescriptor<>(getName(), getIndexOrHash(), (short) value);
    }

    @Override
    public LazySlotDescriptor<U, O> setAttributes(
            CompactSlotMap<U, O> map, DescriptorHolder<U, O> holder, int value) {
        ScriptableObject.checkValidAttributes(value);
        return new LazySlotDescriptor<>(getName(), getIndexOrHash(), (short) value);
    }

    @Override
    public short requiredStorage() {
        return 1;
    }

    @Serial
    @Override
    protected Object readResolve() {
        return new LazySlotDescriptor<U, O>(name, indexOrHash, attributes);
    }
}
