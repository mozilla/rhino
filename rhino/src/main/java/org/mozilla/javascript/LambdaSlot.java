package org.mozilla.javascript;

import java.io.Serial;
import java.util.function.Consumer;
import java.util.function.Supplier;

/**
 * This is a specialization of property access using some lambda functions. It behaves exactly like
 * any other slot that has only a value, but instead of getting the value directly, it comes from
 * calling the functions. This makes it different from GetterSlot, which lets the user see directly
 * that there is a getter or a setter function involved. This makes this class useful for
 * implementing properties that behave like any other JavaScript property but which are implemented
 * using some native functionality without using reflection.
 */
class LambdaSlot extends StandardSlot<Scriptable> {
    @Serial private static final long serialVersionUID = -3046681698806493052L;

    LambdaSlot(Object name, int index) {
        super(name, index, 0);
    }

    LambdaSlot(Slot<Scriptable> oldSlot) {
        super(oldSlot);
    }

    @Override
    LambdaSlot copySlot() {
        var newSlot = new LambdaSlot(this);
        newSlot.value = value;
        newSlot.getter = getter;
        newSlot.setter = setter;
        return newSlot;
    }

    transient Supplier<Object> getter;
    transient Consumer<Object> setter;

    @Override
    boolean isValueSlot() {
        return false;
    }

    @Override
    boolean isSetterSlot() {
        return false;
    }

    @Override
    LambdaSlot setAttributes(SlotMapOwner<Scriptable> owner, int value) {
        // TODO Auto-generated method stub
        return (LambdaSlot) super.setAttributes(owner, value);
    }

    @Override
    PropertyDescriptor getPropertyDescriptor(Context cx, Scriptable scope) {
        return new PropertyDescriptor(getter == null ? value : getter.get(), getAttributes(), true);
    }

    @Override
    public boolean setValue(Object value, Scriptable owner, Scriptable start, boolean isThrow) {
        if (setter != null) {
            if (owner == start) {
                setter.accept(value);
                return true;
            }
            return false;
        }
        return super.setValue(value, owner, start, isThrow);
    }

    @Override
    public Object getValue(Scriptable start) {
        if (getter != null) {
            return getter.get();
        }
        return super.getValue(start);
    }
}
