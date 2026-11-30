package org.mozilla.javascript;

import java.io.Serial;

class SimpleDescriptor<U extends PropHolder<U>, O extends SlotMapOwner<U>>
        extends SlotDescriptor<SimpleDescriptor<U, O>, U, O> {

    @SuppressWarnings("unchecked")
    static <U extends PropHolder<U>, O extends SlotMapOwner<U>>
            CompactSlot<SimpleDescriptor<U, O>, U, O> slotFrom(Slot<?, U, ?> oldSlot) {
        if (oldSlot instanceof CompactSlot cs
                && cs.getDescriptor() instanceof SimpleDescriptor desc) {
            return desc.createSlot(null, null, oldSlot.getAttributes());
        } else {
            return new SimpleDescriptor<U, O>(
                            oldSlot.getName(),
                            oldSlot.getIndexOrHash(),
                            (short) oldSlot.getAttributes())
                    .createSlot(null, null, oldSlot.getAttributes());
        }
    }

    public SimpleDescriptor(Object name, int indexOrHash, short attributes) {
        super(name, indexOrHash, attributes);
    }

    @Override
    public CompactSlot<SimpleDescriptor<U, O>, U, O> createSlot(VarScope scope, O owner, int attr) {
        return new CompactSlot<SimpleDescriptor<U, O>, U, O>(this, attr);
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
    PropertyDescriptor getPropertyDescriptor(
            Slot<SimpleDescriptor<U, O>, U, O> slot, Context cx, U start) {
        return ScriptableObject.buildDataDescriptor(slot.getRawValue(), slot.getAttributes());
    }

    @Override
    public SimpleDescriptor<U, O> setAttributes(
            Slot<SimpleDescriptor<U, O>, U, O> slot, int value) {
        return new SimpleDescriptor<>(getName(), getIndexOrHash(), (short) value);
    }

    @Override
    public SimpleDescriptor<U, O> setAttributes(
            CompactSlotMap<U, O> map, DescriptorHolder<U, O> holder, int value) {
        return new SimpleDescriptor<>(getName(), getIndexOrHash(), (short) value);
    }

    @Override
    public boolean isValueDescriptor() {
        return true;
    }

    @Override
    public boolean isPlainValue() {
        return true;
    }

    @Override
    public boolean isSetterDescriptor() {
        return false;
    }

    public short requiredStorage() {
        return 1;
    }

    @Serial
    @Override
    protected Object readResolve() {
        return new SimpleDescriptor<U, O>(name, indexOrHash, attributes);
    }

    @Override
    public int hashCode() {
        return super.hashCode();
    }

    @Override
    public boolean equals(Object obj) {
        return super.equals(obj);
    }
}
