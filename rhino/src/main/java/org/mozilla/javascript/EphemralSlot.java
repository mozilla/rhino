package org.mozilla.javascript;

class EphemeralSlot<
                T extends SlotDescriptor<T, U, O>,
                U extends PropHolder<U>,
                O extends SlotMapOwner<U>>
        extends ACompactSlot<T, U, O> implements Slot3 {
    private final CompactDescriptorMap.DescriptorHolder<U, O> holder;
    private final CompactSlotMap<U, O> map;

    @SuppressWarnings("unchecked")
    EphemeralSlot(CompactDescriptorMap.DescriptorHolder<U, O> holder, CompactSlotMap<U, O> map) {
        super((T) holder.getDescriptor());
        this.holder = holder;
        this.map = map;
    }

    @Override
    public Object getRawValue() {
        return map.getInValues(holder);
    }

    @Override
    public void setRawValue(Object vaule) {
        map.setInValues(holder, vaule);
    }

    @Override
    public Object getRawValue2() {
        return map.getInValues2(holder);
    }

    @Override
    public void setRawValue2(Object vaule) {
        map.setInValues2(holder, vaule);
    }

    @Override
    public Object getRawValue3() {
        return map.getInValues3(holder);
    }

    @Override
    public void setRawValue3(Object vaule) {
        map.setInValues3(holder, vaule);
    }

    @Override
    Slot<U> copySlot() {
        throw new Error();
    }
}
