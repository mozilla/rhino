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
            }
        } else {
            setter.setValue(value, owner, start);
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
            }
        } else {
            setter.setValue(value, owner, start);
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
        int attr = slot.getAttributes();
        PropertyDescriptor desc;
        boolean es6 = cx.getLanguageVersion() >= Context.VERSION_ES6;

        desc = new PropertyDescriptor(ScriptableObject.NOT_FOUND, attr, false);
        desc.getter = getGetter(slot);
        var setter = getSetter(slot);
        desc.setter = setter != null ? setter : Undefined.instance;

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
        desc.getter = getGetter(map, holder);
        var setter = getSetter(map, holder);
        desc.setter = setter != null ? setter : Undefined.instance;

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
        map.setInValues(holder, s.getRawValue2());
        map.setInValues(holder, s.getRawValue3());
    }

    public short requiredStorage() {
        return 3;
    }
}
