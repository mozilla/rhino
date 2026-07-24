package org.mozilla.javascript;

import java.io.Serial;
import java.io.Serializable;

/**
 * This is a specialization of property access using some lambda functions designed for properties
 * on built in objects that may be created extremely frequently. It is designed to expose a field on
 * a native Java object as a property via static methods that can get and set this value. Custom
 * operations are also supported for the setting of property attributes (as the class may need to
 * check these during internal operations) and redefinition of the property via a descriptor (as
 * array length has unusual behaviour in this respect).
 *
 * <p>It will generate a plain data descriptor when a property descriptor is produced from it, as
 * the properties we might want to internalise do not necessarily have get and set functions.
 *
 * <p>Holding the `owner` on this object and passing it to the various accessor functions was a
 * design choice to reduce object creation under the current slot implementation, and to facilitate
 * the separation of slots and descriptors in future.
 *
 * <p>The owner must be held specifically as the current slot APIs do not pass in the owner of the
 * map from which a slot was fetched. We store it in the slot's value field as this is not used for
 * any real value storage on a built in slot.
 */
public class BuiltInSlot<T extends ScriptableObject>
        extends CompactSlot<BuiltInSlot.Descriptor<T>, Scriptable, T> {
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
                CompactSlot<BuiltInSlot.Descriptor<T>, Scriptable, T> current,
                Object id,
                PropertyDescriptor info,
                boolean checkValid,
                Object key,
                int index);
    }

    public static class Descriptor<T extends ScriptableObject>
            extends CompactSlot.Descriptor<BuiltInSlot.Descriptor<T>, Scriptable, T> {
        @Serial private static final long serialVersionUID = 8728562620206845355L;

        public static <T extends ScriptableObject> Descriptor<T> builtInDesc(
                Object name, Getter<T> getter) {
            return new Descriptor<T>(
                    name,
                    0,
                    getter,
                    BuiltInSlot::defaultSetter,
                    BuiltInSlot::defaultAttrSetter,
                    BuiltInSlot::defaultPropDescSetter);
        }

        public static <T extends ScriptableObject> Descriptor<T> builtInDesc(
                Object name, Getter<T> getter, Setter<T> setter) {
            return new Descriptor<>(
                    name,
                    0,
                    getter,
                    setter,
                    BuiltInSlot::defaultAttrSetter,
                    BuiltInSlot::defaultPropDescSetter);
        }

        public static <T extends ScriptableObject> Descriptor<T> builtInDesc(
                Object name, Getter<T> getter, Setter<T> setter, AttributeSetter<T> attrUpdater) {
            return new Descriptor<>(
                    name, 0, getter, setter, attrUpdater, BuiltInSlot::defaultPropDescSetter);
        }

        public static <T extends ScriptableObject> Descriptor<T> builtInDesc(
                Object name,
                Getter<T> getter,
                Setter<T> setter,
                AttributeSetter<T> attrUpdater,
                PropDescriptionSetter<T> propDescSetter) {
            return new Descriptor<>(name, 0, getter, setter, attrUpdater, propDescSetter);
        }

        private final Getter<T> getter;
        private final Setter<T> setter;
        private final AttributeSetter<T> attrUpdater;
        private final PropDescriptionSetter<T> propDescSetter;

        public Descriptor(
                Object name,
                int indexOrHash,
                Getter<T> getter,
                Setter<T> setter,
                AttributeSetter<T> attrUpdater,
                PropDescriptionSetter<T> propDescSetter) {
            super(name, indexOrHash);
            this.getter = getter;
            this.setter = setter;
            this.attrUpdater = attrUpdater;
            this.propDescSetter = propDescSetter;
        }

        @Override
        @SuppressWarnings("unchecked")
        public Object getValue(
                CompactSlot<BuiltInSlot.Descriptor<T>, Scriptable, T> slot, Scriptable start) {
            return getter.apply(((T) slot.getRawValue()), start);
        }

        @Override
        @SuppressWarnings("unchecked")
        public boolean setValue(
                CompactSlot<BuiltInSlot.Descriptor<T>, Scriptable, T> slot,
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
        public void setAttributes(CompactSlot<Descriptor<T>, Scriptable, T> slot, int value) {
            attrUpdater.apply(((T) slot.getRawValue()), value);
            super.setAttributes(slot, value);
        }

        @Override
        public CompactSlot<BuiltInSlot.Descriptor<T>, Scriptable, T> createSlot(T owner, int attr) {
            return new BuiltInSlot<>(this, attr, owner);
        }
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
            CompactSlot<BuiltInSlot.Descriptor<T>, Scriptable, T> current,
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

    private BuiltInSlot(Descriptor<T> descriptor, int attr, T builtIn) {
        super(descriptor, attr);
        this.value = builtIn;
    }

    private BuiltInSlot(BuiltInSlot<T> slot) {
        super(slot);
    }

    @Override
    Slot<Scriptable> copySlot() {
        var res = new BuiltInSlot<T>(this);
        return res;
    }

    /* When setting a property descriptor we need to set the property
    _without_ the normal checks on readonly and similar. */
    @SuppressWarnings("unchecked")
    static <T extends ScriptableObject> boolean setValueFromDescriptor(
            BuiltInSlot<T> slot,
            Object value,
            Scriptable owner,
            Scriptable start,
            boolean isThrow) {
        return slot.descriptor.setter.apply(((T) slot.value), value, owner, start, isThrow);
    }

    static boolean isBuiltIn(Slot<?> slot) {
        return slot instanceof CompactSlot<?, ?, ?> cs
                && cs.descriptor instanceof BuiltInSlot.Descriptor;
    }

    @SuppressWarnings("unchecked")
    static <T extends ScriptableObject> boolean applyNewDescriptor(
            CompactSlot<BuiltInSlot.Descriptor<T>, Scriptable, T> slot,
            Object id,
            PropertyDescriptor info,
            boolean checkValid,
            Object key,
            int index) {
        return slot.descriptor.propDescSetter.apply(
                ((T) slot.value), slot, id, info, checkValid, key, index);
    }
}
