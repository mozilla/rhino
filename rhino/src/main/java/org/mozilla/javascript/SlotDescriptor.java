package org.mozilla.javascript;

import java.io.IOException;
import java.io.InvalidObjectException;
import java.io.ObjectInputStream;
import java.io.ObjectOutputStream;
import java.io.Serial;
import java.io.Serializable;

abstract class SlotDescriptor<
                T extends SlotDescriptor<T, U, O>,
                U extends PropHolder<U>,
                O extends SlotMapOwner<U>>
        implements Serializable {
    final Object name;
    final int indexOrHash;
    final short attributes;

    protected SlotDescriptor(Object name, int indexOrHash, short attributes) {
        this.name = name;
        this.indexOrHash = name == null ? indexOrHash : name.hashCode();
        this.attributes = attributes;
    }

    public final Object getName() {
        return name;
    }

    public final int getIndexOrHash() {
        return indexOrHash;
    }

    public abstract CompactSlot<T, U, O> createSlot(VarScope scope, O owner, int attr);

    public abstract void populateValues(
            VarScope scope, DescriptorHolder<U, O> holder, CompactSlotMap<U, O> map);

    public abstract void copyValues(
            Slot<?, U, O> slot, DescriptorHolder<U, O> holder, CompactSlotMap<U, O> map);

    public Object getValue(Slot<T, U, O> slot, U start) {
        return slot.getRawValue();
    }

    public Object getValue(CompactSlotMap<U, O> map, DescriptorHolder<U, O> holder, U start) {
        return map.getInValues(holder);
    }

    public boolean setValue(Slot<T, U, O> slot, Object value, U owner, U start, boolean isThrow) {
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
            DescriptorHolder<U, O> holder,
            Object value,
            U owner,
            U start,
            boolean isThrow) {
        if ((attributes & ScriptableObject.READONLY) != 0) {
            if ((attributes & ScriptableObject.STRICTLY_READONLY) != 0 || isThrow) {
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

    public abstract T setAttributes(Slot<T, U, O> slot, int value);

    public abstract T setAttributes(
            CompactSlotMap<U, O> map, DescriptorHolder<U, O> holder, int value);

    public int getAttributes() {
        return attributes;
    }

    PropertyDescriptor getPropertyDescriptor(Slot<T, U, O> slot, Context cx, U start) {
        return ScriptableObject.buildDataDescriptor(getValue(slot, start), slot.getAttributes());
    }

    PropertyDescriptor getPropertyDescriptor(
            CompactSlotMap<U, O> map, DescriptorHolder<U, O> holder, Context cx, U start) {
        return ScriptableObject.buildDataDescriptor(getValue(map, holder, start), getAttributes());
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
        throw new InvalidObjectException("Missing serialized SlotDescriptor data");
    }

    /**
     * Replace a deserialized descriptor with a new instance so that indexOrHash is recalculated
     * from the name, since the hash codes of some keys (such as symbols) are not stable across
     * serialization.
     */
    @Serial
    protected abstract Object readResolve();

    public boolean isValueDescriptor() {
        return true;
    }

    /**
     * Whether the value is held in the first storage location and is returned unchanged by {@link
     * #getValue}, so that it may be read directly from the slot map's values.
     */
    public boolean isPlainValue() {
        return false;
    }

    public boolean isSetterDescriptor() {
        return false;
    }

    public abstract short requiredStorage();

    /** Returns whether the value at {@code index} of this descriptor's storage is serialized. */
    public boolean isValueSerializable(int index) {
        return true;
    }

    Function getGetterFunction(Slot<T, U, O> slot, String name, U start) {
        return null;
    }

    Function getSetterFunction(Slot<T, U, O> slot, String name, U start) {
        return null;
    }

    boolean isSameGetterFunction(Slot<T, U, O> slot, Object function) {
        return false;
    }

    boolean isSameSetterFunction(Slot<T, U, O> slot, Object function) {
        return false;
    }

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

    @Override
    public int hashCode() {
        final int prime = 31;
        int result = 1;
        result = prime * result + ((name == null) ? 0 : name.hashCode());
        result = prime * result + indexOrHash;
        result = prime * result + attributes;
        return result;
    }

    @Override
    public boolean equals(Object obj) {
        if (this == obj) return true;
        if (obj == null) return false;
        if (getClass() != obj.getClass()) return false;
        SlotDescriptor other = (SlotDescriptor) obj;
        if (name == null) {
            if (other.name != null) return false;
        } else if (!name.equals(other.name)) return false;
        if (indexOrHash != other.indexOrHash) return false;
        if (attributes != other.attributes) return false;
        return true;
    }
}
