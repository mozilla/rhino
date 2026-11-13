package org.mozilla.javascript;

import java.io.IOException;
import java.io.InvalidObjectException;
import java.io.ObjectInputStream;
import java.io.ObjectOutputStream;
import java.io.Serial;
import java.io.Serializable;

/**
 * A Slot is the base class for all properties stored in the ScriptableObject class. There are a
 * number of different types of slots. This base class represents an "ordinary" property such as a
 * primitive type or another object. Separate classes are used to represent properties that have
 * various types of getter and setter methods.
 */
abstract class Slot<T extends PropHolder<T>> implements Serializable {
    Slot() {}

    abstract Slot<T> copySlot();

    /**
     * Return true if this is a base-class "Slot". Sadly too much code breaks if we try to do this
     * any other way.
     */
    boolean isValueSlot() {
        return true;
    }

    /**
     * Return true if this is a "setter slot" which, which we need to know for some legacy support.
     */
    boolean isSetterSlot() {
        return false;
    }

    protected Slot(Slot<T> oldSlot) {
        setRawValue(oldSlot.getRawValue());
    }

    public final boolean setValue(Object value, T owner, T start) {
        return setValue(value, owner, start, Context.isCurrentContextStrict());
    }

    public abstract boolean setValue(Object value, T owner, T start, boolean isThrow);

    public abstract Object getValue(T start);

    public abstract Object getRawValue();

    public abstract void setRawValue(Object value);

    abstract int getAttributes();

    abstract Slot<T> setAttributes(SlotMapOwner<T> owner, int value);

    PropertyDescriptor getPropertyDescriptor(Context cx, T scope) {
        return ScriptableObject.buildDataDescriptor(getRawValue(), getAttributes());
    }

    protected abstract void throwNoSetterException(T start, Object newValue);

    /**
     * Return a JavaScript function that represents the "setter". This is used by some legacy
     * functionality. Return null if there is no setter.
     */
    Function getSetterFunction(String name, T scope) {
        return null;
    }

    /** Same for the "getter." */
    Function getGetterFunction(String name, T scope) {
        return null;
    }

    /**
     * Compare the JavaScript function that represents the "setter" to the provided Object. We do
     * this to avoid generating a new function object when it might not be required. Specifically,
     * if we have a cached funciion object that has not yet been generated then we don't have to
     * generate it because it cannot be the same as the provided function.
     */
    boolean isSameSetterFunction(Object function) {
        return false;
    }

    /** Same for the "getter" function. */
    boolean isSameGetterFunction(Object function) {
        return false;
    }

    public abstract boolean keyMatches(Object key, int indexOrHash);

    public abstract Object getKey();

    public abstract Object getName();

    public abstract int getIndexOrHash();

    @Serial
    private void readObject(ObjectInputStream stream) throws IOException, ClassNotFoundException {
        Context.checkDeserializationEnabled();
        stream.defaultReadObject();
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
}
