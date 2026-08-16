package org.mozilla.javascript;

import java.io.IOException;
import java.io.ObjectInputStream;
import java.io.Serializable;

public abstract class SlotDescriptor<
                T extends SlotDescriptor<T, U, O>,
                U extends PropHolder<U>,
                O extends SlotMapOwner<U>>
        implements Serializable {
    private final Object name;
    private int indexOrHash;
    private final short attributes;

    protected SlotDescriptor(Object name, int indexOrHash, short attributes) {
        this.name = name;
        this.indexOrHash = name == null ? indexOrHash : name.hashCode();
        this.attributes = attributes;
    }

    public Object getName() {
        return name;
    }

    public int getIndexOrHash() {
        return indexOrHash;
    }

    public abstract CompactSlot<T, U, O> createSlot(VarScope scope, O owner, int attr);

    public Object getValue(CompactSlot<T, U, O> slot, U start) {
        return slot.getRawValue();
    }

    public boolean setValue(
            CompactSlot<T, U, O> slot, Object value, U owner, U start, boolean isThrow) {
        if ((attributes & ScriptableObject.READONLY) != 0) {
            if ((attributes & ScriptableObject.STRICTLY_READONLY) != 0 || isThrow) {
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

    public abstract T setAttributes(CompactSlot<T, U, O> slot, int value);

    public int getAttributes() {
        return attributes;
    }

    PropertyDescriptor getPropertyDescriptor(CompactSlot<T, U, O> slot, Context cx, U start) {
        return ScriptableObject.buildDataDescriptor(getValue(slot, start), slot.getAttributes());
    }

    private void readObject(ObjectInputStream in) throws IOException, ClassNotFoundException {
        in.defaultReadObject();
        if (name != null) {
            indexOrHash = name.hashCode();
        }
    }

    public boolean isValueDescriptor() {
        return true;
    }

    public boolean isSetterDescriptor() {
        return false;
    }

    public abstract short requiredStorage();
}
