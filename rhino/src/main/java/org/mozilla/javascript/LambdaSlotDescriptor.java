package org.mozilla.javascript;

import java.io.Serial;
import java.util.Objects;
import java.util.function.Consumer;
import java.util.function.Supplier;

/**
 * A descriptor for properties implemented using some lambda functions. It behaves exactly like any
 * other value property, but instead of getting the value directly, it comes from calling the
 * functions. This makes it different from accessor properties, which let the user see directly that
 * there is a getter or a setter function involved.
 */
class LambdaSlotDescriptor<O extends SlotMapOwner<Scriptable>>
        extends SlotDescriptor<LambdaSlotDescriptor<O>, Scriptable, O> {

    private final transient Supplier<Object> getter;
    private final transient Consumer<Object> setter;

    public LambdaSlotDescriptor(
            Object name,
            int indexOrHash,
            Supplier<Object> getter,
            Consumer<Object> setter,
            short attributes) {
        super(name, indexOrHash, attributes);
        this.getter = getter;
        this.setter = setter;
    }

    static boolean isLambda(Slot<?, ?, ?> slot) {
        return slot instanceof Slot
                && ((Slot<?, ?, ?>) slot).getDescriptor() instanceof LambdaSlotDescriptor;
    }

    @Override
    public CompactSlot<LambdaSlotDescriptor<O>, Scriptable, O> createSlot(
            VarScope scope, O owner, int attr) {
        return new CompactSlot<>(this, attr);
    }

    @Override
    public void populateValues(
            VarScope scope,
            DescriptorHolder<Scriptable, O> holder,
            CompactSlotMap<Scriptable, O> map) {}

    @Override
    public void copyValues(
            Slot<?, Scriptable, O> slot,
            DescriptorHolder<Scriptable, O> holder,
            CompactSlotMap<Scriptable, O> map) {
        map.setInValues(holder, slot.getRawValue());
    }

    @Override
    public Object getValue(Slot<LambdaSlotDescriptor<O>, Scriptable, O> slot, Scriptable start) {
        if (getter != null) {
            return getter.get();
        }
        return super.getValue(slot, start);
    }

    @Override
    public Object getValue(
            CompactSlotMap<Scriptable, O> map,
            DescriptorHolder<Scriptable, O> holder,
            Scriptable start) {
        if (getter != null) {
            return getter.get();
        }
        return super.getValue(map, holder, start);
    }

    @Override
    public boolean setValue(
            Slot<LambdaSlotDescriptor<O>, Scriptable, O> slot,
            Object value,
            Scriptable owner,
            Scriptable start,
            boolean isThrow) {
        if (setter != null) {
            if (owner == start) {
                setter.accept(value);
                return true;
            }
            return false;
        }
        return super.setValue(slot, value, owner, start, isThrow);
    }

    @Override
    public boolean setValue(
            CompactSlotMap<Scriptable, O> map,
            DescriptorHolder<Scriptable, O> holder,
            Object value,
            Scriptable owner,
            Scriptable start,
            boolean isThrow) {
        if (setter != null) {
            if (owner == start) {
                setter.accept(value);
                return true;
            }
            return false;
        }
        return super.setValue(map, holder, value, owner, start, isThrow);
    }

    @Override
    public LambdaSlotDescriptor<O> setAttributes(
            Slot<LambdaSlotDescriptor<O>, Scriptable, O> slot, int value) {
        ScriptableObject.checkValidAttributes(value);
        return new LambdaSlotDescriptor<>(
                getName(), getIndexOrHash(), getter, setter, (short) value);
    }

    @Override
    public LambdaSlotDescriptor<O> setAttributes(
            CompactSlotMap<Scriptable, O> map, DescriptorHolder<Scriptable, O> holder, int value) {
        ScriptableObject.checkValidAttributes(value);
        return new LambdaSlotDescriptor<>(
                getName(), getIndexOrHash(), getter, setter, (short) value);
    }

    @Override
    public boolean isValueDescriptor() {
        return false;
    }

    @Override
    public boolean isSetterDescriptor() {
        return false;
    }

    @Override
    public short requiredStorage() {
        return 1;
    }

    @Override
    public int hashCode() {
        return 31 * (31 * super.hashCode() + Objects.hashCode(getter)) + Objects.hashCode(setter);
    }

    @Override
    public boolean equals(Object obj) {
        if (this == obj) return true;
        if (!super.equals(obj)) return false;
        LambdaSlotDescriptor<?> other = (LambdaSlotDescriptor<?>) obj;
        return Objects.equals(getter, other.getter) && Objects.equals(setter, other.setter);
    }

    @Serial
    @Override
    protected Object readResolve() {
        return new LambdaSlotDescriptor<O>(name, indexOrHash, getter, setter, attributes);
    }
}
