package org.mozilla.javascript;

import java.io.IOException;
import java.io.InvalidObjectException;
import java.io.ObjectInputStream;
import java.io.ObjectOutputStream;
import java.io.Serial;
import java.io.Serializable;
import java.util.Objects;

public class CompactSlot<
                T extends CompactSlot.Descriptor<T, U, O>,
                U extends PropHolder<U>,
                O extends SlotMapOwner<U>>
        extends Slot<U> {

    public abstract static class Descriptor<
                    T extends CompactSlot.Descriptor<T, U, O>,
                    U extends PropHolder<U>,
                    O extends SlotMapOwner<U>>
            implements Serializable {
        private final Object name;
        private int indexOrHash;
        private final short attributes;

        protected Descriptor(Object name, int indexOrHash, short attributes) {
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
            return ScriptableObject.buildDataDescriptor(
                    getValue(slot, start), slot.getAttributes());
        }

        private void readObject(ObjectInputStream in) throws IOException, ClassNotFoundException {
            Context.checkDeserializationEnabled();
            in.defaultReadObject();
            if (name != null) {
                indexOrHash = name.hashCode();
            }
        }

        @Serial
        private void writeObject(ObjectOutputStream stream) throws IOException {
            Context.checkSerializationEnabled();
            stream.defaultWriteObject();
        }

        @Serial
        private void readObjectNoData() throws InvalidObjectException {
            throw new InvalidObjectException("Missing serialized Rhino object data");
        }

        public boolean isValueDescriptor() {
            return true;
        }

        public boolean isSetterDescriptor() {
            return false;
        }

        public abstract short requiredStorage();
    }

    protected T descriptor;
    private Object value;

    CompactSlot(T descriptor, int attr) {
        super();
        this.descriptor = descriptor;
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

    @Override
    public final Object getValue(U start) {
        return descriptor.getValue(this, start);
    }

    @Override
    public final boolean setValue(Object value, U owner, U start, boolean isThrow) {
        return descriptor.setValue(this, value, owner, start, isThrow);
    }

    @Override
    final int getAttributes() {
        return descriptor.getAttributes();
    }

    @Override
    final void setAttributes(int value) {
        descriptor = descriptor.setAttributes(this, value);
    }

    @Override
    final PropertyDescriptor getPropertyDescriptor(Context cx, U start) {
        return descriptor.getPropertyDescriptor(this, cx, start);
    }

    @Override
    boolean isValueSlot() {
        return descriptor.isValueDescriptor();
    }

    @Override
    boolean isSetterSlot() {
        return descriptor.isSetterDescriptor();
    }

    @Override
    public final boolean keyMatches(Object key, int indexOrHash) {
        return indexOrHash == this.descriptor.getIndexOrHash()
                && Objects.equals(this.descriptor.getName(), key);
    }

    @Override
    public final Object getKey() {
        return descriptor.getName() != null ? descriptor.getName() : descriptor.getIndexOrHash();
    }

    @Override
    public final Object getName() {
        return descriptor.getName();
    }

    @Override
    public final int getIndexOrHash() {
        return descriptor.getIndexOrHash();
    }

    @Override
    protected void throwNoSetterException(U start, Object newValue) {
        Context cx = Context.getContext();
        if (cx.isStrictMode()
                ||
                // Based on TC39 ES3.1 Draft of 9-Feb-2009, 8.12.4, step 2,
                // we should throw a TypeError in this case.
                cx.hasFeature(Context.FEATURE_STRICT_MODE)) {

            String prop = "";
            if (descriptor.getName() != null) {
                prop = "[" + ((Scriptable) start).getClassName() + "]." + descriptor.getName();
            }
            throw ScriptRuntime.typeErrorById(
                    "msg.set.prop.no.setter", prop, Context.toString(newValue));
        }
    }
}
