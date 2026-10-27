package org.mozilla.javascript;

public class SimpleDescriptor<U extends PropHolder<U>, O extends SlotMapOwner<U>>
        extends CompactSlot.Descriptor<SimpleDescriptor<U, O>, U, O> {

    @SuppressWarnings("unchecked")
    static <U extends PropHolder<U>, O extends SlotMapOwner<U>>
            CompactSlot<SimpleDescriptor<U, O>, U, O> slotFrom(Slot<U> oldSlot) {
        if (oldSlot instanceof CompactSlot cs && cs.descriptor instanceof SimpleDescriptor desc) {
            return desc.createSlot(null, oldSlot.getAttributes());
        } else {
            return new SimpleDescriptor<U, O>(oldSlot.getName(), oldSlot.getIndexOrHash())
                    .createSlot(null, oldSlot.getAttributes());
        }
    }

    protected SimpleDescriptor(Object name, int indexOrHash) {
        super(name, indexOrHash);
    }

    @Override
    public CompactSlot<SimpleDescriptor<U, O>, U, O> createSlot(O owner, int attr) {
        return new CompactSlot<SimpleDescriptor<U, O>, U, O>(this, attr);
    }

    @Override
    PropertyDescriptor getPropertyDescriptor(
            CompactSlot<SimpleDescriptor<U, O>, U, O> slot, Context cx, U start) {
        return ScriptableObject.buildDataDescriptor(slot.getRawValue(), slot.getAttributes());
    }

    @Override
    public Object getValue(CompactSlot<SimpleDescriptor<U, O>, U, O> slot, U start) {
        return slot.getRawValue();
    }

    @Override
    public boolean setValue(
            CompactSlot<SimpleDescriptor<U, O>, U, O> slot,
            Object value,
            U owner,
            U start,
            boolean isThrow) {
        if ((slot.getAttributes() & ScriptableObject.READONLY) != 0) {
            if ((slot.getAttributes() & ScriptableObject.STRICTLY_READONLY) != 0 || isThrow) {
                throw ScriptRuntime.typeErrorById("msg.modify.readonly", getName());
            }
            return true;
        }
        if (owner == start) {
            slot.setRawValue(value);
            ;
            return true;
        }
        return false;
    }
}
