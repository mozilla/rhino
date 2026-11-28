package org.mozilla.javascript;

import java.io.Serial;
import java.io.Serializable;

public class BuiltInDescriptor<T extends ScriptableObject>
        extends SlotDescriptor<BuiltInDescriptor<T>, Scriptable, T> {
    @Serial private static final long serialVersionUID = 8728562620206845355L;

    public interface Getter<T extends ScriptableObject> extends Serializable {
        Object apply(T builtIn, Scriptable start);
    }

    public interface Setter<T extends ScriptableObject> extends Serializable {
        boolean apply(T builtIn, Object value, Scriptable owner, Scriptable start, boolean isThrow);
    }

    public interface AttributeSetter<U extends ScriptableObject> extends Serializable {
        void apply(U builtIn, int attributes);
    }

    public interface PropDescriptionSetter<T extends ScriptableObject> extends Serializable {
        boolean apply(
                T builtIn,
                Slot<BuiltInDescriptor<T>, Scriptable, T> current,
                Object id,
                PropertyDescriptor info,
                boolean checkValid,
                Object key,
                int index);
    }

    public static <T extends ScriptableObject> BuiltInDescriptor<T> builtInDesc(
            Object name, Getter<T> getter, int attributes) {
        return new BuiltInDescriptor<T>(
                name,
                0,
                getter,
                BuiltInDescriptor::defaultSetter,
                BuiltInDescriptor::defaultAttrSetter,
                BuiltInDescriptor::defaultPropDescSetter,
                (short) attributes);
    }

    public static <T extends ScriptableObject> BuiltInDescriptor<T> builtInDesc(
            Object name, Getter<T> getter, Setter<T> setter, int attributes) {
        return new BuiltInDescriptor<>(
                name,
                0,
                getter,
                setter,
                BuiltInDescriptor::defaultAttrSetter,
                BuiltInDescriptor::defaultPropDescSetter,
                (short) attributes);
    }

    public static <T extends ScriptableObject> BuiltInDescriptor<T> builtInDesc(
            Object name,
            Getter<T> getter,
            Setter<T> setter,
            AttributeSetter<T> attrUpdater,
            int attributes) {
        return new BuiltInDescriptor<>(
                name,
                0,
                getter,
                setter,
                attrUpdater,
                BuiltInDescriptor::defaultPropDescSetter,
                (short) attributes);
    }

    public static <T extends ScriptableObject> BuiltInDescriptor<T> builtInDesc(
            Object name,
            Getter<T> getter,
            Setter<T> setter,
            AttributeSetter<T> attrUpdater,
            PropDescriptionSetter<T> propDescSetter,
            int attributes) {
        return new BuiltInDescriptor<>(
                name, 0, getter, setter, attrUpdater, propDescSetter, (short) attributes);
    }

    /* When setting a property descriptor we need to set the property
    _without_ the normal checks on readonly and similar. */
    @SuppressWarnings("unchecked")
    static <T extends ScriptableObject> boolean setValueFromDescriptor(
            Slot<BuiltInDescriptor<T>, Scriptable, T> slot,
            Object value,
            Scriptable owner,
            Scriptable start,
            boolean isThrow) {
        return slot.getDescriptor()
                .setter
                .apply(((T) slot.getRawValue()), value, owner, start, isThrow);
    }

    static boolean isBuiltIn(Slot<?, ?, ?> slot) {
        return slot != null && slot.getDescriptor() instanceof BuiltInDescriptor;
    }

    @SuppressWarnings("unchecked")
    static <T extends ScriptableObject> boolean applyNewDescriptor(
            Slot<BuiltInDescriptor<T>, Scriptable, T> slot,
            Object id,
            PropertyDescriptor info,
            boolean checkValid,
            Object key,
            int index) {
        return slot.getDescriptor()
                .propDescSetter
                .apply(((T) slot.getRawValue()), slot, id, info, checkValid, key, index);
    }

    private static <T extends ScriptableObject> boolean defaultSetter(
            T builtIn, Object value, Scriptable owner, Scriptable start, boolean isThrow) {
        return true;
    }

    private static <T extends ScriptableObject> void defaultAttrSetter(T builtIn, int attributes) {
        // Do nothing.
    }

    private static <T extends ScriptableObject> boolean defaultPropDescSetter(
            T builtIn,
            Slot<BuiltInDescriptor<T>, Scriptable, T> current,
            Object id,
            PropertyDescriptor info,
            boolean checkValid,
            Object key,
            int index) {
        try (var map = builtIn.startCompoundOp(true)) {
            return ScriptableObject.defineOrdinaryProperty(
                    ScriptableObject::setSlotValue, builtIn, map, id, info, checkValid, key, index);
        }
    }

    private final Getter<T> getter;
    private final Setter<T> setter;
    private final AttributeSetter<T> attrUpdater;
    private final PropDescriptionSetter<T> propDescSetter;

    public BuiltInDescriptor(
            Object name,
            int indexOrHash,
            Getter<T> getter,
            Setter<T> setter,
            AttributeSetter<T> attrUpdater,
            PropDescriptionSetter<T> propDescSetter,
            short attributes) {
        super(name, indexOrHash, attributes);
        this.getter = getter;
        this.setter = setter;
        this.attrUpdater = attrUpdater;
        this.propDescSetter = propDescSetter;
    }

    @Override
    @SuppressWarnings("unchecked")
    public Object getValue(Slot<BuiltInDescriptor<T>, Scriptable, T> slot, Scriptable start) {
        return getter.apply(((T) slot.getOwner()), start);
    }

    @Override
    @SuppressWarnings("unchecked")
    public Object getValue(
            CompactSlotMap<Scriptable, T> map,
            DescriptorHolder<Scriptable, T> holder,
            Scriptable start) {
        return getter.apply(((T) map.getInValues(holder)), start);
    }

    @Override
    @SuppressWarnings("unchecked")
    public boolean setValue(
            Slot<BuiltInDescriptor<T>, Scriptable, T> slot,
            Object value,
            Scriptable owner,
            Scriptable start,
            boolean isThrow) {
        if ((slot.getAttributes() & ScriptableObject.READONLY) != 0) {
            if (isThrow) {
                throw ScriptRuntime.typeErrorById("msg.modify.readonly", getName());
            }
            return true;
        }
        if (owner == start) {
            return setter.apply(((T) slot.getRawValue()), value, owner, start, isThrow);
        }
        return false;
    }

    @Override
    @SuppressWarnings("unchecked")
    public boolean setValue(
            CompactSlotMap<Scriptable, T> map,
            DescriptorHolder<Scriptable, T> holder,
            Object value,
            Scriptable owner,
            Scriptable start,
            boolean isThrow) {
        if ((getAttributes() & ScriptableObject.READONLY) != 0) {
            if (isThrow) {
                throw ScriptRuntime.typeErrorById("msg.modify.readonly", getName());
            }
            return true;
        }
        if (owner == start) {
            return setter.apply(((T) map.getOwner()), value, owner, start, isThrow);
        }
        return false;
    }

    @Override
    @SuppressWarnings("unchecked")
    public BuiltInDescriptor<T> setAttributes(
            Slot<BuiltInDescriptor<T>, Scriptable, T> slot, int value) {
        attrUpdater.apply(((T) slot.getRawValue()), value);
        return new BuiltInDescriptor<>(
                getName(),
                getIndexOrHash(),
                getter,
                setter,
                attrUpdater,
                propDescSetter,
                (short) value);
    }

    @Override
    @SuppressWarnings("unchecked")
    public BuiltInDescriptor<T> setAttributes(
            CompactSlotMap<Scriptable, T> map, DescriptorHolder<Scriptable, T> holder, int value) {
        attrUpdater.apply(((T) map.getOwner()), value);
        return new BuiltInDescriptor<>(
                getName(),
                getIndexOrHash(),
                getter,
                setter,
                attrUpdater,
                propDescSetter,
                (short) value);
    }

    @Override
    public CompactSlot<BuiltInDescriptor<T>, Scriptable, T> createSlot(
            VarScope scope, T owner, int attr) {
        var slot = new CompactSlot<>(this, attr);
        slot.setRawValue(owner);
        return slot;
    }

    @Override
    public void populateValues(
            VarScope scope,
            DescriptorHolder<Scriptable, T> holder,
            CompactSlotMap<Scriptable, T> map) {
        // We only have the owner, so do nothing.
    }

    @Override
    public void copyValues(
            Slot<?, Scriptable, T> slot,
            DescriptorHolder<Scriptable, T> holder,
            CompactSlotMap<Scriptable, T> map) {
        // We only have the owner, so do nothing.
    }

    public short requiredStorage() {
        return 0;
    }

    @Override
    public int hashCode() {
        final int prime = 31;
        int result = super.hashCode();
        result = prime * result + ((getter == null) ? 0 : getter.hashCode());
        result = prime * result + ((setter == null) ? 0 : setter.hashCode());
        result = prime * result + ((attrUpdater == null) ? 0 : attrUpdater.hashCode());
        result = prime * result + ((propDescSetter == null) ? 0 : propDescSetter.hashCode());
        return result;
    }

    @Override
    public boolean equals(Object obj) {
        if (this == obj) return true;
        if (!super.equals(obj)) return false;
        if (getClass() != obj.getClass()) return false;
        BuiltInDescriptor other = (BuiltInDescriptor) obj;
        if (!getter.equals(other.getter)) return false;
        if (!setter.equals(other.setter)) return false;
        if (!attrUpdater.equals(other.attrUpdater)) return false;
        if (!propDescSetter.equals(other.propDescSetter)) return false;
        return true;
    }

    @Serial
    @Override
    protected Object readResolve() {
        return new BuiltInDescriptor<T>(
                name, indexOrHash, getter, setter, attrUpdater, propDescSetter, attributes);
    }
}
