package org.mozilla.javascript;

import java.io.Serial;

class LambdaAccessorDescriptor<T extends ScriptableObject>
        extends SlotDescriptor<LambdaAccessorDescriptor<T>, Scriptable, T> {

    private final ScriptableObject.LambdaGetterFunction getter;
    private final ScriptableObject.LambdaSetterFunction setter;

    public LambdaAccessorDescriptor(
            Object name,
            int indexOrHash,
            ScriptableObject.LambdaGetterFunction getter,
            ScriptableObject.LambdaSetterFunction setter,
            short attributes) {
        super(name, indexOrHash, attributes);
        this.getter = getter;
        this.setter = setter;
    }

    @Override
    public Object getValue(
            Slot<LambdaAccessorDescriptor<T>, Scriptable, T> slot, Scriptable start) {
        if (getter != null) {
            return getter.apply(start);
        }
        return super.getValue(slot, start);
    }

    @Override
    public Object getValue(
            CompactSlotMap<Scriptable, T> map,
            DescriptorHolder<Scriptable, T> holder,
            Scriptable start) {
        if (getter != null) {
            return getter.apply(start);
        }
        return super.getValue(map, holder, start);
    }

    @Override
    public boolean setValue(
            Slot<LambdaAccessorDescriptor<T>, Scriptable, T> slot,
            Object value,
            Scriptable owner,
            Scriptable start,
            boolean isThrow) {
        if (setter == null) {
            slot.throwNoSetterException(start, value);
        } else {
            setter.accept(start, value);
        }
        return true;
    }

    @Override
    public boolean setValue(
            CompactSlotMap<Scriptable, T> map,
            DescriptorHolder<Scriptable, T> holder,
            Object value,
            Scriptable owner,
            Scriptable start,
            boolean isThrow) {
        if (setter == null) {
            throwNoSetterException(start, value);
        } else {
            setter.accept(start, value);
        }
        return true;
    }

    @Override
    public PropertyDescriptor getPropertyDescriptor(
            Slot<LambdaAccessorDescriptor<T>, Scriptable, T> slot, Context cx, Scriptable start) {
        var cs3 = (Slot3) slot;
        int attr = slot.getAttributes();
        PropertyDescriptor desc;
        boolean es6 = cx.getLanguageVersion() >= Context.VERSION_ES6;

        desc = new PropertyDescriptor(ScriptableObject.NOT_FOUND, attr, false);
        desc.getter = cs3.getRawValue2();
        desc.setter = setter != null ? cs3.getRawValue3() : Undefined.instance;

        if (es6) {
            desc.enumerable = (attr & ScriptableObject.DONTENUM) == 0;
            desc.configurable = (attr & ScriptableObject.PERMANENT) == 0;
        }
        return desc;
    }

    @Override
    public PropertyDescriptor getPropertyDescriptor(
            CompactSlotMap<Scriptable, T> map,
            DescriptorHolder<Scriptable, T> holder,
            Context cx,
            Scriptable start) {
        int attr = getAttributes();
        PropertyDescriptor desc;
        boolean es6 = cx.getLanguageVersion() >= Context.VERSION_ES6;

        desc = new PropertyDescriptor(ScriptableObject.NOT_FOUND, attr, false);
        desc.getter = map.getInValues2(holder);
        desc.setter = setter != null ? map.getInValues3(holder) : Undefined.instance;

        if (es6) {
            desc.enumerable = (attr & ScriptableObject.DONTENUM) == 0;
            desc.configurable = (attr & ScriptableObject.PERMANENT) == 0;
        }
        return desc;
    }

    @Override
    public boolean isValueDescriptor() {
        return false;
    }

    @Override
    public boolean isSetterDescriptor() {
        return true;
    }

    static boolean isAccessor(Slot<?, ?, ?> slot) {
        return slot != null && slot.getDescriptor() instanceof LambdaAccessorDescriptor;
    }

    @SuppressWarnings("unchecked")
    static <T extends PropHolder<T>>
            Slot<LambdaAccessorDescriptor<ScriptableObject>, Scriptable, ScriptableObject>
                    asAccessor(Slot<?, ?, ?> slot) {
        return (Slot<LambdaAccessorDescriptor<ScriptableObject>, Scriptable, ScriptableObject>)
                slot;
    }

    @SuppressWarnings("unchecked")
    static <T extends PropHolder<T>>
            CompactSlot3<AccessorDescriptor<ScriptableObject>, Scriptable, ScriptableObject>
                    toAccessor(Slot<?, ?, ?> slot) {
        var lSlot =
                (Slot<LambdaAccessorDescriptor<ScriptableObject>, Scriptable, ScriptableObject>)
                        slot;
        return lSlot.getDescriptor().toAccessorSlot(lSlot);
    }

    @Override
    public CompactSlot<LambdaAccessorDescriptor<T>, Scriptable, T> createSlot(
            VarScope scope, T owner, int attr) {
        var slot = new CompactSlot3<>(this, attr);
        slot.setRawValue2(makeGetter(scope));
        if (setter != null) {
            slot.setRawValue3(makeSetter(scope));
        }
        return slot;
    }

    public CompactSlot3<AccessorDescriptor<T>, Scriptable, T> toAccessorSlot(
            Slot<LambdaAccessorDescriptor<T>, Scriptable, T> slot) {
        var s3 = (Slot3) slot;
        var accessorDesc = new AccessorDescriptor<T>(name, indexOrHash, attributes);
        var newSlot = new CompactSlot3<>(accessorDesc, 0);
        if (getter != null) {
            accessorDesc.setGetter(newSlot, new FunctionGetter(s3.getRawValue2()));
        }
        if (setter != null) {
            accessorDesc.setSetter(newSlot, new FunctionSetter(s3.getRawValue3()));
        }
        return newSlot;
    }

    private Object makeGetter(VarScope scope) {
        return getter == null
                ? Undefined.instance
                : new LambdaFunction(
                        scope,
                        "get " + super.getName(),
                        0,
                        (cx1, scope1, thisObj, args) -> getter.apply(thisObj),
                        false);
    }

    private Object makeSetter(VarScope scope) {
        return setter == null
                ? Undefined.instance
                : new LambdaFunction(
                        scope,
                        "set " + super.getName(),
                        1,
                        (cx1, scope1, thisObj, args) -> {
                            setter.accept(thisObj, args.length > 0 ? args[0] : Undefined.instance);
                            return Undefined.instance;
                        },
                        false);
    }

    @Override
    public void populateValues(
            VarScope scope,
            DescriptorHolder<Scriptable, T> holder,
            CompactSlotMap<Scriptable, T> map) {
        map.setInValues2(holder, makeGetter(scope));
        map.setInValues3(holder, makeSetter(scope));
    }

    @Override
    public void copyValues(
            Slot<?, Scriptable, T> slot,
            DescriptorHolder<Scriptable, T> holder,
            CompactSlotMap<Scriptable, T> map) {
        var s = (Slot3) slot;
        map.setInValues(holder, slot.getRawValue());
        map.setInValues2(holder, s.getRawValue2());
        map.setInValues3(holder, s.getRawValue3());
    }

    @Override
    public LambdaAccessorDescriptor<T> setAttributes(
            Slot<LambdaAccessorDescriptor<T>, Scriptable, T> slot, int value) {
        return new LambdaAccessorDescriptor<>(
                getName(), getIndexOrHash(), getter, setter, (short) value);
    }

    @Override
    public LambdaAccessorDescriptor<T> setAttributes(
            CompactSlotMap<Scriptable, T> map, DescriptorHolder<Scriptable, T> holder, int value) {
        return new LambdaAccessorDescriptor<>(
                getName(), getIndexOrHash(), getter, setter, (short) value);
    }

    public short requiredStorage() {
        return 3;
    }

    @Override
    public boolean isValueSerializable(int index) {
        return index == 0;
    }

    @Override
    public int hashCode() {
        final int prime = 31;
        int result = super.hashCode();
        result = prime * result + ((getter == null) ? 0 : getter.hashCode());
        result = prime * result + ((setter == null) ? 0 : setter.hashCode());
        return result;
    }

    @Override
    public boolean equals(Object obj) {
        if (this == obj) return true;
        if (!super.equals(obj)) return false;
        if (getClass() != obj.getClass()) return false;
        LambdaAccessorDescriptor other = (LambdaAccessorDescriptor) obj;
        if (getter == null) {
            if (other.getter != null) return false;
        } else if (!getter.equals(other.getter)) return false;
        if (setter == null) {
            if (other.setter != null) return false;
        } else if (!setter.equals(other.setter)) return false;
        return true;
    }

    @Serial
    @Override
    protected Object readResolve() {
        return new LambdaAccessorDescriptor<T>(name, indexOrHash, getter, setter, attributes);
    }
}
