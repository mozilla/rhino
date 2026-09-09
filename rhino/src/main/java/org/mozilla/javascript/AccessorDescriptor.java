package org.mozilla.javascript;

public class AccessorDescriptor<T extends ScriptableObject>
        extends SlotDescriptor<AccessorDescriptor<T>, Scriptable, T> {

    interface Getter {
        Object getValue(Scriptable start);

        Function asGetterFunction(String name, Scriptable start);

        boolean isSameGetterFunction(Object getter);
    }

    /** This is a Getter that delegates to a Java function via a MemberBox. */
    static final class MemberBoxGetter implements Getter {
        final MemberBox member;

        MemberBoxGetter(MemberBox member) {
            this.member = member;
        }

        @Override
        public Object getValue(Scriptable start) {
            if (member.delegateTo == null) {
                return member.invoke(start, ScriptRuntime.emptyArgs);
            }
            return member.invoke(member.delegateTo, new Object[] {start});
        }

        @Override
        public Function asGetterFunction(String name, Scriptable start) {
            return member.asGetterFunction(name);
        }

        @Override
        public boolean isSameGetterFunction(Object function) {
            return member.isSameGetterFunction(function);
        }
    }

    /** This is a getter that delegates to a JavaScript function. */
    static final class FunctionGetter implements Getter {
        // The value of the function might actually be Undefined, so we need an Object here.
        final Object target;

        FunctionGetter(Object target) {
            this.target = target;
        }

        @Override
        public Object getValue(Scriptable start) {
            if (target instanceof Function) {
                Function t = (Function) target;
                Context cx = Context.getContext();
                return t.call(cx, t.getDeclarationScope(), start, ScriptRuntime.emptyArgs);
            }
            return Undefined.instance;
        }

        @Override
        public Function asGetterFunction(String name, Scriptable start) {
            return target instanceof Function ? (Function) target : null;
        }

        @Override
        public boolean isSameGetterFunction(Object function) {
            return ScriptRuntime.shallowEq(
                    target instanceof Function ? (Function) target : Undefined.instance, function);
        }
    }

    interface Setter {
        boolean setValue(Object value, Scriptable owner, Scriptable start);

        Function asSetterFunction(String name, Scriptable scope);

        boolean isSameSetterFunction(Object getter);
    }

    /** Invoke the setter on this slot via reflection using MemberBox. */
    static final class MemberBoxSetter implements Setter {
        final MemberBox member;

        MemberBoxSetter(MemberBox member) {
            this.member = member;
        }

        @Override
        public boolean setValue(Object value, Scriptable owner, Scriptable start) {
            Context cx = Context.getContext();
            var pTypes = member.getArgTypes();
            // XXX: cache tag since it is already calculated in
            // defineProperty ?
            var valueType = pTypes[pTypes.length - 1];
            boolean isNullable = member.getArgNullability().isNullable(pTypes.length - 1);
            int tag = FunctionObject.getTypeTag(valueType);
            Object actualArg = FunctionObject.convertArg(cx, member.scope, value, tag, isNullable);

            if (member.delegateTo == null) {
                member.invoke(start, new Object[] {actualArg});
            } else {
                member.invoke(member.delegateTo, new Object[] {start, actualArg});
            }
            return true;
        }

        @Override
        public Function asSetterFunction(String name, Scriptable start) {
            return member.asSetterFunction(name);
        }

        @Override
        public boolean isSameSetterFunction(Object function) {
            return member.isSameSetterFunction(function);
        }
    }

    /**
     * Invoke the setter as a JavaScript function, taking care that it might actually be Undefined.
     */
    static final class FunctionSetter implements Setter {
        final Object target;

        FunctionSetter(Object target) {
            this.target = target;
        }

        @Override
        public boolean setValue(Object value, Scriptable owner, Scriptable start) {
            if (target instanceof Function) {
                Function t = (Function) target;
                Context cx = Context.getContext();
                t.call(cx, t.getDeclarationScope(), start, new Object[] {value});
            }
            return true;
        }

        @Override
        public Function asSetterFunction(String name, Scriptable scope) {
            return target instanceof Function ? (Function) target : null;
        }

        @Override
        public boolean isSameSetterFunction(Object function) {
            return ScriptRuntime.shallowEq(
                    target instanceof Function ? (Function) target : Undefined.instance, function);
        }
    }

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
