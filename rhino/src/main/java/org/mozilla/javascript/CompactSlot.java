package org.mozilla.javascript;

public class CompactSlot<
                T extends SlotDescriptor<T, U, O>,
                U extends PropHolder<U>,
                O extends SlotMapOwner<U>>
        extends ACompactSlot<T, U, O> {

    private Object value;
    private T descriptor;

    CompactSlot(T descriptor, int attr) {
        this.descriptor = descriptor;
    }

    @SuppressWarnings("unchecked")
    CompactSlot(Slot<U> oldSlot) {
        super();
        if (oldSlot instanceof ACompactSlot) {
            var cs = (ACompactSlot<T, U, O>) oldSlot;
            this.descriptor = cs.getDescriptor();
        } else {
            this.descriptor =
                    (T)
                            new SimpleDescriptor<U, O>(
                                    oldSlot.getName(),
                                    oldSlot.getIndexOrHash(),
                                    (short) oldSlot.getAttributes());
        }
        this.setRawValue(oldSlot.getRawValue());
    }

    @Override
    Slot<U> copySlot() {
        return new CompactSlot<>(this);
    }

    @Override
    public T getDescriptor() {
        return descriptor;
    }

    @Override
    public Object getOwner() {
        return getRawValue();
    }

    public final Object getRawValue() {
        return value;
    }

    public final void setRawValue(Object value) {
        this.value = value;
    }

    @Override
    void setAttributes(int value) {
        descriptor = descriptor.setAttributes(this, value);
    }

    @Override
    public int hashCode() {
        final int prime = 31;
        int result = 1;
        result = prime * result + descriptor.hashCode();
        return result;
    }

    @Override
    public boolean equals(Object obj) {
        if (this == obj) return true;
        if (obj == null) return false;
        if (getClass() != obj.getClass()) return false;
        CompactSlot other = (CompactSlot) obj;
        if (!descriptor.equals(other.descriptor)) return false;
        return true;
    }
}
