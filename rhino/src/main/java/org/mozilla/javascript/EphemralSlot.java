package org.mozilla.javascript;

import java.io.Serial;

class EphemeralSlot<
                T extends SlotDescriptor<T, U, O>,
                U extends PropHolder<U>,
                O extends SlotMapOwner<U>>
        extends Slot<T, U, O> implements Slot3 {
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
    EphemeralSlot<T, U, O> setAttributes(SlotMapOwner<U> owner, int value) {
        var newDesc = holder.descriptor.setAttributes(map, holder, value);
        map.replaceDesc(holder.descriptor, newDesc);
        return this;
    }

    @Override
    CompactSlot<T, U, O> copySlot() {
        var desc = getDescriptor();
        var slot = desc.createSlot(null, null, getAttributes());
        if (desc.requiredStorage() > 0) {
            slot.setRawValue(getRawValue());
            if (desc.requiredStorage() == 3 && slot instanceof Slot3) {
                var s3 = (Slot3) slot;
                s3.setRawValue2(getRawValue2());
                s3.setRawValue3(getRawValue3());
            }
        }
        return slot;
    }

    @Serial
    private Object writeReplace() {
        return copySlot();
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
