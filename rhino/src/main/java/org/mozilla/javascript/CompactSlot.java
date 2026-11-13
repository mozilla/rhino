package org.mozilla.javascript;

class CompactSlot<
                T extends SlotDescriptor<T, U, O>,
                U extends PropHolder<U>,
                O extends SlotMapOwner<U>>
        extends ACompactSlot<T, U, O> {

    private Object value;
    private final T descriptor;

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
    CompactSlot<T, U, O> setAttributes(SlotMapOwner<U> owner, int value) {
        var res = new CompactSlot<>(descriptor.setAttributes(this, value), (short) value);
        res.setRawValue(this.getRawValue());
        return res;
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
        if (this == obj)
            return true;
        if (obj == null)
            return false;
        if (getClass() != obj.getClass())
            return false;
        CompactSlot other = (CompactSlot) obj;
        if (!descriptor.equals(other.descriptor))
            return false;
        return true;
    }

    public static <T extends PropHolder<T>, O extends SlotMapOwner<T>>
CompactSlot<SimpleDescriptor<T, O>, T, O> newSlot(Object name, int index, int attributes) {
        var desc = new SimpleDescriptor<T, O>(name, index, (short) attributes);
        return new CompactSlot<>(desc, attributes);
    }
}
