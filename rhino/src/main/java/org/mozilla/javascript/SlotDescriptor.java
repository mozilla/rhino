package org.mozilla.javascript;

import static org.mozilla.javascript.CompactDescriptorMap.DescriptorHolder;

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

    public Object getValue(ACompactSlot<T, U, O> slot, U start) {
        return slot.getRawValue();
    }

    public Object getValue(CompactSlotMap<U, O> map, DescriptorHolder<U, O> holder, U start) {
        return map.getInValues(holder);
    }

    public boolean setValue(
            ACompactSlot<T, U, O> slot, Object value, U owner, U start, boolean isThrow) {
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

    public boolean setValue(
            CompactSlotMap<U, O> map,
            DescriptorHolder <U, O> holder,
            Object value,
            U owner,
            U start,
            boolean isThrow) {
        if ((attributes & ScriptableObject.READONLY) != 0) {
            if (isThrow) {
                throw ScriptRuntime.typeErrorById("msg.modify.readonly", getName());
            }
            return true;
        }
        if (owner == start) {
            map.setInValues(holder, value);
            ;
            return true;
        }
        return false;
    }

    public abstract T setAttributes(ACompactSlot<T, U, O> slot, int value);

    public abstract T setAttributes(
            CompactSlotMap<U, O> map, DescriptorHolder<U, O> holder, int value);

    public int getAttributes() {
        return attributes;
    }

    PropertyDescriptor getPropertyDescriptor(ACompactSlot<T, U, O> slot, Context cx, U start) {
        return ScriptableObject.buildDataDescriptor(getValue(slot, start), slot.getAttributes());
    }

    PropertyDescriptor getPropertyDescriptor(
            CompactSlotMap<U, O> map, DescriptorHolder<U, O> holder, Context cx, U start) {
        return ScriptableObject.buildDataDescriptor(getValue(map, holder, start), getAttributes());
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

    protected void throwNoSetterException(U start, Object newValue) {
        Context cx = Context.getContext();
        if (cx.isStrictMode()
                ||
                // Based on TC39 ES3.1 Draft of 9-Feb-2009, 8.12.4, step 2,
                // we should throw a TypeError in this case.
                cx.hasFeature(Context.FEATURE_STRICT_MODE)) {

            String prop = "";
            if (getName() != null) {
                prop = "[" + ((Scriptable) start).getClassName() + "]." + getName();
            }
            throw ScriptRuntime.typeErrorById(
                    "msg.set.prop.no.setter", prop, Context.toString(newValue));
        }
    }
}
