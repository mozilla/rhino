package org.mozilla.javascript;

class EphemeralSlot<
                T extends SlotDescriptor<T, U, O>,
                U extends PropHolder<U>,
                O extends SlotMapOwner<U>>
        extends ACompactSlot<T, U, O> implements Slot3 {
    private final DescriptorHolder<U, O> holder;
    private final CompactSlotMap<U, O> map;

    @SuppressWarnings("unchecked")
    EphemeralSlot(DescriptorHolder<U, O> holder, CompactSlotMap<U, O> map) {
        super();
        this.holder = holder;
        this.map = map;
    }

    @Override
    public T getDescriptor() {
        @SuppressWarnings("unchecked")
        var desc = (T) holder.descriptor;
        return desc;
    }

    @Override
    public Object getOwner() {
        return map.getOwner();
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
    void setAttributes(int value) {
        var newDesc = holder.descriptor.setAttributes(map, holder, value);
        map.replaceDesc(holder.descriptor, newDesc);
    }

    @Override
    Slot<U> copySlot() {
        throw new Error();
    }

    @Override
    public int hashCode() {
        final int prime = 31;
        int result = 1;
        result = prime * result + (holder.hashCode());
        result = prime * result + (map.hashCode());
        return result;
    }

    @Override
    public boolean equals(Object obj) {
        if (this == obj) return true;
        if (obj == null) return false;
        if (getClass() != obj.getClass()) return false;
        EphemeralSlot other = (EphemeralSlot) obj;
        if (!holder.equals(other.holder)) return false;
        if (!map.equals(other.map)) return false;
        return true;
    }
}
