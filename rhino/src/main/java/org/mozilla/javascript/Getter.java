package org.mozilla.javascript;

import java.io.IOException;
import java.io.InvalidObjectException;
import java.io.ObjectInputStream;
import java.io.ObjectOutputStream;
import java.io.Serial;
import java.io.Serializable;

interface Getter {
    Object getValue(Scriptable start);

    Function asGetterFunction(String name, Scriptable start);

    boolean isSameGetterFunction(Object getter);
}

/** This is a Getter that delegates to a Java function via a MemberBox. */
final class MemberBoxGetter implements Getter {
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
final class FunctionGetter implements Getter, Serializable {
    @Serial private static final long serialVersionUID = -3447270397937163294L;

    // The value of the function might actually be Undefined, so we need an Object
    // here.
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
        throw new InvalidObjectException("Missing serialized FunctionGetter data");
    }
}
