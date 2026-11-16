package org.mozilla.javascript;

import java.io.IOException;
import java.io.InvalidObjectException;
import java.io.ObjectInputStream;
import java.io.ObjectOutputStream;
import java.io.Serial;
import java.io.Serializable;

class CompactSlot<
                T extends SlotDescriptor<T, U, O>,
                U extends PropHolder<U>,
                O extends SlotMapOwner<U>>
        extends Slot<T, U, O> implements Serializable {

    private static final long serialVersionUID = -2733320874455179906L;

    private Object value;
    private final T descriptor;

    CompactSlot(T descriptor, int attr) {
        this.descriptor = descriptor;
    }

    @SuppressWarnings("unchecked")
    CompactSlot(Slot<T, U, O> oldSlot) {
        super();
        this.descriptor = oldSlot.getDescriptor();
        this.setRawValue(oldSlot.getRawValue());
    }

    @Override
    CompactSlot<T, U, O> copySlot() {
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
        if (this == obj) return true;
        if (obj == null) return false;
        if (getClass() != obj.getClass()) return false;
        CompactSlot other = (CompactSlot) obj;
        if (!descriptor.equals(other.descriptor)) return false;
        return true;
    }

    public static <T extends PropHolder<T>, O extends SlotMapOwner<T>>
            CompactSlot<SimpleDescriptor<T, O>, T, O> newSlot(
                    Object name, int index, int attributes) {
        var desc = new SimpleDescriptor<T, O>(name, index, (short) attributes);
        return new CompactSlot<>(desc, attributes);
    }

    @Serial
    private void writeObject(ObjectOutputStream out) throws IOException {
        Context.checkSerializationEnabled();
        out.defaultWriteObject();
    }

    @Serial
    private void readObject(ObjectInputStream in) throws IOException, ClassNotFoundException {
        Context.checkDeserializationEnabled();
        in.defaultReadObject();
    }

    @Serial
    private void readObjectNoData() throws InvalidObjectException {
        throw new InvalidObjectException("Missing serialized CompactSlot data");
    }
}
