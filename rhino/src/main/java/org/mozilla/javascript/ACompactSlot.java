package org.mozilla.javascript;

import java.util.Objects;
abstract class ACompactSlot<
                T extends SlotDescriptor<T, U, O>,
                U extends PropHolder<U>,
                O extends SlotMapOwner<U>>
        extends Slot<U> {

    ACompactSlot() {}

    ACompactSlot(ACompactSlot<T, U, O> oldSlot) {
        super(oldSlot);
    }

    public abstract T getDescriptor();

    public abstract Object getRawValue();

    public abstract void setRawValue(Object value);

    public abstract Object getOwner();

    @Override
    public final Object getValue(U start) {
        return getDescriptor().getValue(this, start);
    }

    @Override
    public final boolean setValue(Object value, U owner, U start, boolean isThrow) {
        return getDescriptor().setValue(this, value, owner, start, isThrow);
    }

    @Override
    final int getAttributes() {
        return getDescriptor().getAttributes();
    }

    abstract Slot setAttributes(SlotMapOwner<U> owner, int value);

    @Override
    final PropertyDescriptor getPropertyDescriptor(Context cx, U start) {
        return getDescriptor().getPropertyDescriptor(this, cx, start);
    }

    @Override
    boolean isValueSlot() {
        return getDescriptor().isValueDescriptor();
    }

    @Override
    boolean isSetterSlot() {
        return getDescriptor().isSetterDescriptor();
    }

    @Override
    Function getGetterFunction(String name, U start) {
        return getDescriptor().getGetterFunction(this, name, start);
    }

    @Override
    Function getSetterFunction(String name, U start) {
        return getDescriptor().getSetterFunction(this, name, start);
    }

    @Override
    boolean isSameGetterFunction(Object function) {
        return getDescriptor().isSameGetterFunction(this, function);
    }

    @Override
    boolean isSameSetterFunction(Object function) {
        return getDescriptor().isSameSetterFunction(this, function);
    }

    @Override
    public final boolean keyMatches(Object key, int indexOrHash) {
        return indexOrHash == getDescriptor().getIndexOrHash()
                && Objects.equals(getDescriptor().getName(), key);
    }

    @Override
    public final Object getKey() {
        return getDescriptor().getName() != null
                ? getDescriptor().getName()
                : getDescriptor().getIndexOrHash();
    }

    @Override
    public final Object getName() {
        return getDescriptor().getName();
    }

    @Override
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
}
