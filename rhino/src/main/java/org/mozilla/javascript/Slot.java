package org.mozilla.javascript;

import java.util.Objects;

abstract class Slot<
                T extends SlotDescriptor<T, U, O>,
                U extends PropHolder<U>,
                O extends SlotMapOwner<U>> {

    Slot() {}

    Slot(Slot<T, U, O> oldSlot) {    }

    public abstract T getDescriptor();

    public abstract Object getRawValue();

    public abstract void setRawValue(Object value);

    public abstract Object getOwner();

    public final Object getValue(U start) {
        return getDescriptor().getValue(this, start);
    }

    public final boolean setValue(Object value, U owner, U start) {
        return setValue(value, owner, start, Context.isCurrentContextStrict());
    }

    public final boolean setValue(Object value, U owner, U start, boolean isThrow) {
        return getDescriptor().setValue(this, value, owner, start, isThrow);
    }

    final int getAttributes() {
        return getDescriptor().getAttributes();
    }

    abstract Slot<T, U, O> setAttributes(SlotMapOwner<U> owner, int value);

    final PropertyDescriptor getPropertyDescriptor(Context cx, U start) {
        return getDescriptor().getPropertyDescriptor(this, cx, start);
    }

    boolean isValueSlot() {
        return getDescriptor().isValueDescriptor();
    }

    boolean isSetterSlot() {
        return getDescriptor().isSetterDescriptor();
    }

    Function getGetterFunction(String name, U start) {
        return getDescriptor().getGetterFunction(this, name, start);
    }

    Function getSetterFunction(String name, U start) {
        return getDescriptor().getSetterFunction(this, name, start);
    }

    boolean isSameGetterFunction(Object function) {
        return getDescriptor().isSameGetterFunction(this, function);
    }

    boolean isSameSetterFunction(Object function) {
        return getDescriptor().isSameSetterFunction(this, function);
    }

    public final boolean keyMatches(Object key, int indexOrHash) {
        return indexOrHash == getDescriptor().getIndexOrHash()
                && Objects.equals(getDescriptor().getName(), key);
    }

    public final Object getKey() {
        return getDescriptor().getName() != null
                ? getDescriptor().getName()
                : getDescriptor().getIndexOrHash();
    }

    public final Object getName() {
        return getDescriptor().getName();
    }

    public final int getIndexOrHash() {
        return getDescriptor().getIndexOrHash();
    }

    protected void throwNoSetterException(U start, Object newValue) {
        Context cx = Context.getContext();
        if (cx.isStrictMode()
                ||
                // Based on TC39 ES3.1 Draft of 9-Feb-2009, 8.12.4, step 2,
                // we should throw a TypeError in this case.
                cx.hasFeature(Context.FEATURE_STRICT_MODE)) {

            String prop = "";
            if (getDescriptor().getName() != null) {
                prop = "[" + ((Scriptable) start).getClassName() + "]." + getDescriptor().getName();
            }
            throw ScriptRuntime.typeErrorById(
                    "msg.set.prop.no.setter", prop, Context.toString(newValue));
        }
    }

    abstract Slot<T, U, O> copySlot();
}
