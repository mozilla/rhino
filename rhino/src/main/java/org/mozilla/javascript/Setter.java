package org.mozilla.javascript;

import java.io.IOException;
import java.io.InvalidObjectException;
import java.io.ObjectInputStream;
import java.io.ObjectOutputStream;
import java.io.Serial;
import java.io.Serializable;

interface Setter {
    boolean setValue(Object value, Scriptable owner, Scriptable start);

    Function asSetterFunction(String name, Scriptable scope);

    boolean isSameSetterFunction(Object getter);
}

/** Invoke the setter on this slot via reflection using MemberBox. */
final class MemberBoxSetter implements Setter {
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

/** Invoke the setter as a JavaScript function, taking care that it might actually be Undefined. */
final class FunctionSetter implements Setter, Serializable {
    @Serial private static final long serialVersionUID = 7238264785394013126L;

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

    @Serial
    private void writeObject(ObjectOutputStream out) throws IOException {
        Context.checkSerializationEnabled();
        out.defaultWriteObject();
    }

    @Serial
    private void readObject(ObjectInputStream in) throws IOException, ClassNotFoundException {
        Context.checkDeserializationEnabled();
        in.defaultReadObject();
    }

    @Serial
    private void readObjectNoData() throws InvalidObjectException {
        throw new InvalidObjectException("Missing serialized FunctionSetter data");
    }
}
