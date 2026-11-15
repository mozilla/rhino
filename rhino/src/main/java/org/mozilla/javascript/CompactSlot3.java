package org.mozilla.javascript;

public class CompactSlot3<
                T extends SlotDescriptor<T, U, O>,
                U extends PropHolder<U>,
                O extends SlotMapOwner<U>>
        extends CompactSlot<T, U, O> implements Slot3 {

    private Object value2;
    private Object value3;

    CompactSlot3(T descriptor, int attr) {
        super(descriptor, attr);
    }

    CompactSlot3(CompactSlot3<T, U, O> oldSlot) {
        super(oldSlot);
        this.value2 = oldSlot.value2;
        this.value3 = oldSlot.value3;
    }

    @Override
    CompactSlot3<T, U, O> copySlot() {
        return new CompactSlot3<>(this);
    }

    @Override
    CompactSlot<T, U, O> setAttributes(SlotMapOwner<U> owner, int value) {
        var res = new CompactSlot3<>(getDescriptor().setAttributes(this, value), (short) value);
        res.setRawValue(this.getRawValue());
        res.setRawValue2(this.getRawValue2());
        res.setRawValue3(this.getRawValue3());
        return res;
    }

    @Override
    public final Object getRawValue2() {
        return value2;
    }

    @Override
    public final void setRawValue2(Object value) {
        this.value2 = value;
    }

    @Override
    public final Object getRawValue3() {
        return value3;
    }

    @Override
    public final void setRawValue3(Object value) {
        this.value3 = value;
    }
}
