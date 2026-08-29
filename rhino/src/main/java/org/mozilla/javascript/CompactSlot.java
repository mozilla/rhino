package org.mozilla.javascript;

public class CompactSlot<
                T extends SlotDescriptor<T, U, O>,
                U extends PropHolder<U>,
                O extends SlotMapOwner<U>>
        extends ACompactSlot<T, U, O> {

    private Object value;

    CompactSlot(T descriptor, int attr) {
        super(descriptor);
    }

    CompactSlot(CompactSlot<T, U, O> oldSlot) {
        super(oldSlot);
        this.descriptor = oldSlot.descriptor;
    }

    @Override
    Slot<U> copySlot() {
        return new CompactSlot<>(this);
    }

    public final Object getRawValue() {
        return value;
    }

    public final void setRawValue(Object value) {
        this.value = value;
    }
}
