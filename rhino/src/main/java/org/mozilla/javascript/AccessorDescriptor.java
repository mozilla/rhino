package org.mozilla.javascript;

class AccessorDescriptor<T extends ScriptableObject>
        extends SlotDescriptor<AccessorDescriptor<T>, Scriptable, T> {

    public AccessorDescriptor(Object name, int indexOrHash, short attributes) {
        super(name, indexOrHash, attributes);
    }

    Getter getGetter(ACompactSlot<AccessorDescriptor<T>, Scriptable, T> slot) {
        return (Getter) ((Slot3) slot).getRawValue2();
    }

    Getter getGetter(CompactSlotMap<Scriptable, T> map, DescriptorHolder<Scriptable, T> holder) {
        return (Getter) map.getInValues2(holder);
    }

    Setter getSetter(ACompactSlot<AccessorDescriptor<T>, Scriptable, T> slot) {
        return (Setter) ((Slot3) slot).getRawValue3();
    }

    Setter getSetter(CompactSlotMap<Scriptable, T> map, DescriptorHolder<Scriptable, T> holder) {
        return (Setter) map.getInValues3(holder);
    }

    void setGetter(ACompactSlot<AccessorDescriptor<T>, Scriptable, T> slot, Getter getter) {
        ((Slot3) slot).setRawValue2(getter);
    }

    void setGetter(
            CompactSlotMap<Scriptable, T> map,
            DescriptorHolder<Scriptable, T> holder,
            Getter getter) {
        map.setInValues2(holder, getter);
    }

    void setSetter(ACompactSlot<AccessorDescriptor<T>, Scriptable, T> slot, Setter setter) {
        ((Slot3) slot).setRawValue3(setter);
    }

    void setSetter(
            CompactSlotMap<Scriptable, T> map,
            DescriptorHolder<Scriptable, T> holder,
            Setter setter) {
        map.setInValues3(holder, setter);
    }

    @Override
    public Object getValue(
            ACompactSlot<AccessorDescriptor<T>, Scriptable, T> slot, Scriptable start) {
        Getter getter = getGetter(slot);
        if (getter != null) {
            return getter.getValue(start);
        }
        return super.getValue(slot, start);
    }

    @Override
    public Object getValue(
            CompactSlotMap<Scriptable, T> map,
            DescriptorHolder<Scriptable, T> holder,
            Scriptable start) {
        Getter getter = getGetter(map, holder);
        if (getter != null) {
            return getter.getValue(start);
        }
        return super.getValue(map, holder, start);
    }

    @Override
    public boolean setValue(
            ACompactSlot<AccessorDescriptor<T>, Scriptable, T> slot,
            Object value,
            Scriptable owner,
            Scriptable start,
            boolean isThrow) {
        Setter setter = getSetter(slot);
        if (setter == null) {
            if (getGetter(slot) != null) {
                slot.throwNoSetterException(start, value);
                return true;
            }
        } else {
            return setter.setValue(value, owner, start);
        }
        return super.setValue(slot, value, owner, start, isThrow);
    }

    @Override
    public boolean setValue(
            CompactSlotMap<Scriptable, T> map,
            DescriptorHolder<Scriptable, T> holder,
            Object value,
            Scriptable owner,
            Scriptable start,
            boolean isThrow) {
        Setter setter = getSetter(map, holder);
        if (setter == null) {
            if (getGetter(map, holder) != null) {
                throwNoSetterException(start, value);
                return true;
            }
        } else {
            return setter.setValue(value, owner, start);
        }
        return super.setValue(map, holder, value, owner, start, isThrow);
    }

    @Override
    public AccessorDescriptor<T> setAttributes(
            ACompactSlot<AccessorDescriptor<T>, Scriptable, T> slot, int value) {
        return new AccessorDescriptor<>(getName(), getIndexOrHash(), (short) value);
    }

    @Override
    public AccessorDescriptor<T> setAttributes(
            CompactSlotMap<Scriptable, T> map, DescriptorHolder<Scriptable, T> holder, int value) {
        return new AccessorDescriptor<>(getName(), getIndexOrHash(), (short) value);
    }

    @Override
    public PropertyDescriptor getPropertyDescriptor(
            ACompactSlot<AccessorDescriptor<T>, Scriptable, T> slot, Context cx, Scriptable start) {
        return buildPropertyDescriptor(getGetter(slot), getSetter(slot), cx, start);
    }

    @Override
    public PropertyDescriptor getPropertyDescriptor(
            CompactSlotMap<Scriptable, T> map,
            DescriptorHolder<Scriptable, T> holder,
            Context cx,
            Scriptable start) {
        return buildPropertyDescriptor(getGetter(map, holder), getSetter(map, holder), cx, start);
    }

    // This must match AccessorSlot.getPropertyDescriptor.
    private PropertyDescriptor buildPropertyDescriptor(
            Getter getter, Setter setter, Context cx, Scriptable start) {
        int attr = getAttributes();
        PropertyDescriptor desc;
        boolean es6 = cx.getLanguageVersion() >= Context.VERSION_ES6;
        if (es6) {
            desc = new PropertyDescriptor(ScriptableObject.NOT_FOUND, attr, false);
            if (getter == null && setter == null) {
                desc.writable = (attr & ScriptableObject.READONLY) == 0;
            }
        } else {
            desc =
                    new PropertyDescriptor(
                            ScriptableObject.NOT_FOUND, attr, getter == null && setter == null);
        }

        String fName = getName() == null ? "f" : getName().toString();
        if (getter != null) {
            Function f = getter.asGetterFunction(fName, start);
            desc.getter = f == null ? Undefined.instance : f;
        }
        if (setter != null) {
            Function f = setter.asSetterFunction(fName, start);
            desc.setter = f == null ? Undefined.instance : f;
        } else if (es6) {
            desc.setter = Undefined.instance;
        }

        if (es6) {
            desc.enumerable = (attr & ScriptableObject.DONTENUM) == 0;
            desc.configurable = (attr & ScriptableObject.PERMANENT) == 0;
        }
        return desc;
    }

    @Override
    Function getGetterFunction(
            ACompactSlot<AccessorDescriptor<T>, Scriptable, T> slot,
            String name,
            Scriptable start) {
        Getter getter = getGetter(slot);
        return getter == null ? null : getter.asGetterFunction(name, start);
    }

    @Override
    Function getSetterFunction(
            ACompactSlot<AccessorDescriptor<T>, Scriptable, T> slot,
            String name,
            Scriptable start) {
        Setter setter = getSetter(slot);
        return setter == null ? null : setter.asSetterFunction(name, start);
    }

    @Override
    boolean isSameGetterFunction(
            ACompactSlot<AccessorDescriptor<T>, Scriptable, T> slot, Object function) {
        if (function == Scriptable.NOT_FOUND) {
            return true;
        }
        Getter getter = getGetter(slot);
        if (getter == null) {
            return ScriptRuntime.shallowEq(Undefined.instance, function);
        }
        return getter.isSameGetterFunction(function);
    }

    @Override
    boolean isSameSetterFunction(
            ACompactSlot<AccessorDescriptor<T>, Scriptable, T> slot, Object function) {
        if (function == Scriptable.NOT_FOUND) {
            return true;
        }
        Setter setter = getSetter(slot);
        if (setter == null) {
            return ScriptRuntime.shallowEq(Undefined.instance, function);
        }
        return setter.isSameSetterFunction(function);
    }

    static boolean isCompactAccessor(Slot<?> slot) {
        return slot instanceof ACompactSlot
                && ((ACompactSlot<?, ?, ?>) slot).getDescriptor() instanceof AccessorDescriptor;
    }

    /** Convert a compact accessor slot to an {@link AccessorSlot} with the same state. */
    static AccessorSlot toAccessorSlot(Slot<Scriptable> slot) {
        var s3 = (Slot3) slot;
        var newSlot = new AccessorSlot(slot);
        newSlot.setGetter((Getter) s3.getRawValue2());
        newSlot.setSetter((Setter) s3.getRawValue3());
        return newSlot;
    }

    @Override
    public boolean isValueDescriptor() {
        return false;
    }

    @Override
    public boolean isSetterDescriptor() {
        return true;
    }

    @Override
    public CompactSlot<AccessorDescriptor<T>, Scriptable, T> createSlot(
            VarScope scope, T owner, int attr) {
        var slot = new CompactSlot3<>(this, attr);
        slot.setRawValue2(null);
        slot.setRawValue3(null);
        return slot;
    }

    @Override
    public void populateValues(
            VarScope scope,
            DescriptorHolder<Scriptable, T> holder,
            CompactSlotMap<Scriptable, T> map) {
        map.setInValues2(holder, null);
        map.setInValues3(holder, null);
    }

    @Override
    public void copyValues(
            ACompactSlot<?, Scriptable, T> slot,
            DescriptorHolder<Scriptable, T> holder,
            CompactSlotMap<Scriptable, T> map) {
        var s = (Slot3) slot;
        map.setInValues(holder, slot.getRawValue());
        map.setInValues2(holder, s.getRawValue2());
        map.setInValues3(holder, s.getRawValue3());
    }

    public short requiredStorage() {
        return 3;
    }
}
