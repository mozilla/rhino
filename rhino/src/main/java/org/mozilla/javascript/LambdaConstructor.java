/* -*- Mode: java; tab-width: 8; indent-tabs-mode: nil; c-basic-offset: 4 -*-
 *
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/. */

package org.mozilla.javascript;

import java.io.Serial;

/**
 * This class implements a JavaScript function that may be used as a constructor by delegating to an
 * interface that can be easily implemented as a lambda. The LambdaFunction class may be used to add
 * functions to the prototype that are also implemented as lambdas.
 *
 * <p>In micro benchmarks (as of 2021) using this class to implement a built-in class is about 15%
 * more efficient than using IdScriptableObject, and about 25% faster than using reflection via the
 * ScriptableObject.defineClass() family of methods. Furthermore, it results in code that more
 * directly maps to JavaScript idioms than either methods, it is much easier to implement than
 * IdScriptableObject, and the lambda pattern makes it easier to maintain state in various ways that
 * don't always map directly to the existing concepts.
 */
public class LambdaConstructor extends LambdaFunction {

    @Serial private static final long serialVersionUID = 2691205302914111400L;

    /** If this flag is set, the constructor may be invoked as an ordinary function */
    public static final int CONSTRUCTOR_FUNCTION = 1;

    /** If this flag is set, the constructor may be invoked using "new" */
    public static final int CONSTRUCTOR_NEW = 1 << 1;

    /** By default, the constructor may be invoked either way */
    public static final int CONSTRUCTOR_DEFAULT = CONSTRUCTOR_FUNCTION | CONSTRUCTOR_NEW;

    // Lambdas may be serialized, which means that we need the target to be serializable.
    protected final SerializableConstructable targetConstructor;
    private final int flags;

    /**
     * Create a new function that may be used as a constructor. The new object will have the
     * Function prototype and no parent. The caller is responsible for binding this object to the
     * appropriate scope. The new constructor function can be invoked using "new" or by calling it
     * directly, and in either case will result in a new object being returned and wired to the
     * correct prototype and scope.
     *
     * @param scope scope of the calling context
     * @param name name of the function
     * @param length the arity of the function
     * @param target an object that implements the function in Java. Since Constructable is a
     *     single-function interface this will typically be implemented as a lambda.
     */
    public LambdaConstructor(
            VarScope scope, String name, int length, SerializableConstructable target) {
        super(scope, name, length, null);
        this.targetConstructor = target;
        this.flags = CONSTRUCTOR_DEFAULT;
    }

    /**
     * Create a new function that may be used as a constructor. The new object will have the
     * Function prototype and no parent. The caller is responsible for binding this object to the
     * appropriate scope. The "flags" argument controls whether the function may be invoked using
     * "new," via a direct call, or both. If allowed by the flags, then the constructor will have
     * the same effect either way. If not allowed by the flags, then a TypeError will be thrown.
     *
     * @param scope scope of the calling context
     * @param name name of the function
     * @param length the arity of the function
     * @param flags which may be a combination of CONSTRUCTOR_NEW and CONSTRUCTOR_FUNCTION
     * @param target an object that implements the function in Java. Since Constructable is a
     *     single-function interface this will typically be implemented as a lambda.
     */
    public LambdaConstructor(
            VarScope scope, String name, int length, int flags, SerializableConstructable target) {
        super(scope, name, length, null);
        this.targetConstructor = target;
        this.flags = flags;
    }

    /**
     * Create a new function that may be used as a constructor. The new object will have the
     * Function prototype and no parent. The caller is responsible for binding this object to the
     * appropriate scope. The new constructor function will have different behavior depending on
     * whether it is invoked via "new" or via a direct call. In the case of "new", a new object with
     * a prototype and scope chain be returned, but in the case of a direct call, the user must
     * implement whatever they need. This is typically used in the case of functions like the native
     * Date constructor, which has totally different behavior depending on how it's invoked.
     *
     * @param scope scope of the calling context
     * @param name name of the function
     * @param length the arity of the function
     * @param target an object that implements the function in Java. Since Constructable is a
     *     single-function interface this will typically be implemented as a lambda.
     */
    public LambdaConstructor(
            VarScope scope,
            String name,
            int length,
            SerializableCallable target,
            SerializableConstructable targetConstructor) {
        super(scope, name, length, target, true);
        this.targetConstructor = targetConstructor;
        this.flags =
                (target != null ? CONSTRUCTOR_FUNCTION : 0)
                        | (targetConstructor != null ? CONSTRUCTOR_NEW : 0);
    }

    public LambdaConstructor(
            VarScope scope,
            String name,
            int length,
            Object prototype,
            SerializableCallable target,
            SerializableConstructable targetConstructor) {
        super(scope, name, length, target, false);
        setPrototypeProperty(prototype);
        this.targetConstructor = targetConstructor;
        this.flags =
                (target != null ? CONSTRUCTOR_FUNCTION : 0)
                        | (targetConstructor != null ? CONSTRUCTOR_NEW : 0);
    }

    protected Constructable getTargetConstructor() {
        return targetConstructor;
    }

    @Override
    public Object call(Context cx, Object nt, VarScope scope, Object thisObj, Object[] args) {
        if ((flags & CONSTRUCTOR_FUNCTION) == 0) {
            throw ScriptRuntime.typeErrorById("msg.constructor.no.function", getFunctionName());
        }
        scope = getDeclarationScope();
        if (target == null) {
            return fireConstructor(cx, scope, args);
        }
        return target.call(cx, scope, thisObj, args);
    }

    @Override
    public Scriptable construct(Context cx, Object nt, VarScope scope, Object[] args) {
        if ((flags & CONSTRUCTOR_NEW) == 0) {
            throw ScriptRuntime.typeErrorById("msg.no.new", getFunctionName());
        }
        return fireConstructor(cx, getDeclarationScope(), args);
    }

    private Scriptable fireConstructor(Context cx, VarScope scope, Object[] args) {
        Scriptable obj = targetConstructor.construct(cx, scope, args);
        obj.setPrototype(getClassPrototype());
        obj.setParentScope(scope);
        return obj;
    }

    /**
     * Define a function property on the prototype of the constructor using a LambdaFunction under
     * the covers.
     */
    public void definePrototypeMethod(
            VarScope scope, String name, int length, SerializableCallable target) {
        definePrototypeMethod(scope, name, length, target, DONTENUM, DONTENUM | READONLY);
    }

    /**
     * Define a function property on the prototype of the constructor using a LambdaFunction under
     * the covers.
     */
    public void definePrototypeMethod(
            VarScope scope,
            String name,
            int length,
            SerializableCallable target,
            int attributes,
            int propertyAttributes) {
        LambdaFunction f = new LambdaFunction(scope, name, length, target, false);
        f.setStandardPropertyAttributes(propertyAttributes);
        ScriptableObject proto = getPrototypeScriptable();
        proto.defineProperty(name, f, attributes);
    }

    /**
     * Define a function property on the prototype of the constructor using a LambdaFunction under
     * the covers.
     */
    public void definePrototypeMethod(
            VarScope scope, SymbolKey name, int length, SerializableCallable target) {
        definePrototypeMethod(scope, name, length, target, DONTENUM, DONTENUM | READONLY);
    }

    public void definePrototypeMethod(
            VarScope scope,
            SymbolKey name,
            int length,
            SerializableCallable target,
            int attributes) {
        definePrototypeMethod(scope, name, length, target, attributes, DONTENUM | READONLY);
    }

    /**
     * Define a function property on the prototype of the constructor using a LambdaFunction under
     * the covers.
     */
    public void definePrototypeMethod(
            VarScope scope,
            SymbolKey name,
            int length,
            SerializableCallable target,
            int attributes,
            int propertyAttributes) {
        LambdaFunction f =
                new LambdaFunction(scope, "[" + name.getName() + "]", length, target, false);
        f.setStandardPropertyAttributes(propertyAttributes);
        ScriptableObject proto = getPrototypeScriptable();
        proto.defineProperty(name, f, attributes);
    }

    /**
     * Define a function property on the prototype of the constructor using a LambdaFunction under
     * the covers.
     */
    public void definePrototypeMethod(
            VarScope scope,
            String name,
            int length,
            Object prototype,
            SerializableCallable target,
            int attributes,
            int propertyAttributes) {
        LambdaFunction f = new LambdaFunction(scope, name, length, prototype, target);
        f.setStandardPropertyAttributes(propertyAttributes);
        ScriptableObject proto = getPrototypeScriptable();
        proto.defineProperty(name, f, attributes);
    }

    /**
     * Define a function property on the prototype of the constructor using a KnownBuiltInFunction
     * under the covers.
     */
    public void defineKnownBuiltInPrototypeMethod(
            Object tag,
            VarScope scope,
            String name,
            int length,
            Object prototype,
            SerializableCallable target,
            int attributes,
            int propertyAttributes) {
        KnownBuiltInFunction f =
                new KnownBuiltInFunction(tag, scope, name, length, prototype, target);
        f.setStandardPropertyAttributes(propertyAttributes);
        ScriptableObject proto = getPrototypeScriptable();
        proto.defineProperty(name, f, attributes);
    }

    /**
     * Define a function property on the prototype of the constructor using a LambdaFunction under
     * the covers.
     */
    public void definePrototypeMethod(
            VarScope scope,
            SymbolKey name,
            int length,
            Object prototype,
            SerializableCallable target,
            int attributes,
            int propertyAttributes) {
        LambdaFunction f =
                new LambdaFunction(scope, "[" + name.getName() + "]", length, prototype, target);
        f.setStandardPropertyAttributes(propertyAttributes);
        ScriptableObject proto = getPrototypeScriptable();
        proto.defineProperty(name, f, attributes);
    }

    /** Define a property that may be of any type on the prototype of this constructor. */
    public void definePrototypeProperty(String name, Object value, int attributes) {
        ScriptableObject proto = getPrototypeScriptable();
        proto.defineProperty(name, value, attributes);
    }

    public void definePrototypeProperty(SymbolKey key, Object value, int attributes) {
        ScriptableObject proto = getPrototypeScriptable();
        proto.defineProperty(key, value, attributes);
    }

    public void definePrototypeProperty(Context cx, String name, ScriptableObject descriptor) {
        ScriptableObject proto = getPrototypeScriptable();
        proto.defineOwnProperty(cx, name, descriptor);
    }

    public void definePrototypeProperty(Context cx, SymbolKey key, ScriptableObject descriptor) {
        ScriptableObject proto = getPrototypeScriptable();
        proto.defineOwnProperty(cx, key, descriptor);
    }

    /**
     * Define a property on the prototype using a function. The function will be wired to a
     * JavaScript function, so the resulting property will look just like one that was defined using
     * "Object.defineOwnProperty" with a property descriptor.
     *
     * @deprecated use {@link #definePrototypeAccessor} instead.
     */
    @Deprecated
    public void definePrototypeProperty(
            Context cx, String name, ScriptableObject.LambdaGetterFunction getter, int attributes) {
        ScriptableObject proto = getPrototypeScriptable();
        proto.defineProperty(cx, getDeclarationScope(), name, getter, null, attributes);
    }

    /**
     * @deprecated use {@link #defineAccessor} instead.
     */
    @Deprecated
    public void defineProperty(
            Context cx, String name, LambdaGetterFunction getter, int attributes) {
        defineProperty(cx, name, getter, null, attributes);
    }

    /**
     * @deprecated use {@link #definePrototypeAccessor} instead.
     */
    @Deprecated
    public void definePrototypeProperty(
            Context cx, String name, ScriptableObject.LambdaGetterFunction getter) {
        definePrototypeProperty(cx, name, getter, DONTENUM | READONLY);
    }

    /**
     * @deprecated use {@link #definePrototypeAccessor} instead.
     */
    @Deprecated
    public void definePrototypeProperty(
            Context cx,
            SymbolKey key,
            ScriptableObject.LambdaGetterFunction getter,
            int attributes) {
        ScriptableObject proto = getPrototypeScriptable();
        proto.defineProperty(cx, getDeclarationScope(), key, getter, null, attributes);
    }

    /**
     * Define a property on the prototype using functions for getter and setter. The function will
     * be wired to a JavaScript function, so the resulting property will look just like one that was
     * defined using "Object.defineOwnProperty" with a property descriptor.
     *
     * @deprecated use {@link #definePrototypeAccessor} instead.
     */
    @Deprecated
    public void definePrototypeProperty(
            Context cx,
            String name,
            ScriptableObject.LambdaGetterFunction getter,
            ScriptableObject.LambdaSetterFunction setter,
            int attributes) {
        ScriptableObject proto = getPrototypeScriptable();
        proto.defineProperty(cx, getDeclarationScope(), name, getter, setter, attributes);
    }

    /**
     * @deprecated use {@link #definePrototypeAccessor} instead.
     */
    @Deprecated
    public void definePrototypeProperty(
            Context cx,
            String name,
            ScriptableObject.LambdaGetterFunction getter,
            ScriptableObject.LambdaSetterFunction setter) {
        definePrototypeProperty(cx, name, getter, setter, DONTENUM);
    }

    /**
     * @deprecated use {@link #definePrototypeAccessor} instead.
     */
    @Deprecated
    public void definePrototypeProperty(
            Context cx,
            SymbolKey key,
            ScriptableObject.LambdaGetterFunction getter,
            ScriptableObject.LambdaSetterFunction setter,
            int attributes) {
        ScriptableObject proto = getPrototypeScriptable();
        proto.defineProperty(cx, getDeclarationScope(), key, getter, setter, attributes);
    }

    /**
     * @deprecated use {@link #definePrototypeAccessor} instead.
     */
    @Deprecated
    public void definePrototypeProperty(
            Context cx,
            SymbolKey name,
            ScriptableObject.LambdaGetterFunction getter,
            ScriptableObject.LambdaSetterFunction setter) {
        definePrototypeProperty(cx, name, getter, setter, DONTENUM);
    }

    /**
     * Define an accessor property on the prototype. The getter and setter are wrapped in {@link
     * LambdaFunction}s named "get name" and "set name" using this constructor's declaration scope.
     * At least one of getter and setter must be non-null.
     */
    public void definePrototypeAccessor(
            Context cx,
            String name,
            SerializableCallable getter,
            SerializableCallable setter,
            int attributes) {
        installAccessor(cx, getPrototypeScriptable(), name, name, getter, setter, attributes);
    }

    public void definePrototypeAccessor(
            Context cx,
            SymbolKey key,
            SerializableCallable getter,
            SerializableCallable setter,
            int attributes) {
        installAccessor(
                cx,
                getPrototypeScriptable(),
                key,
                "[" + key.getName() + "]",
                getter,
                setter,
                attributes);
    }

    /**
     * Define an accessor property directly on the constructor. The getter and setter are wrapped in
     * {@link LambdaFunction}s named "get name" and "set name" using this constructor's declaration
     * scope. At least one of getter and setter must be non-null.
     */
    public void defineAccessor(
            Context cx,
            String name,
            SerializableCallable getter,
            SerializableCallable setter,
            int attributes) {
        installAccessor(cx, this, name, name, getter, setter, attributes);
    }

    public void defineAccessor(
            Context cx,
            SymbolKey key,
            SerializableCallable getter,
            SerializableCallable setter,
            int attributes) {
        installAccessor(cx, this, key, "[" + key.getName() + "]", getter, setter, attributes);
    }

    private void installAccessor(
            Context cx,
            ScriptableObject target,
            Object key,
            String name,
            SerializableCallable getter,
            SerializableCallable setter,
            int attributes) {
        if (getter == null && setter == null)
            throw ScriptRuntime.typeError("at least one of {getter, setter} is required");
        VarScope scope = getDeclarationScope();
        Object getterFn =
                getter == null
                        ? Undefined.instance
                        : new LambdaFunction(scope, "get " + name, 0, getter, false);
        Object setterFn =
                setter == null
                        ? Undefined.instance
                        : new LambdaFunction(scope, "set " + name, 1, setter, false);
        target.defineOwnProperty(
                cx,
                key,
                new PropertyDescriptor(
                        (attributes & DONTENUM) == 0,
                        NOT_FOUND,
                        (attributes & PERMANENT) == 0,
                        getterFn,
                        setterFn,
                        NOT_FOUND),
                false);
    }

    /** Define a property on the prototype that has the same value as another property. */
    public void definePrototypeAlias(String name, SymbolKey alias, int attributes) {
        ScriptableObject proto = getPrototypeScriptable();
        Object val = proto.get(name, proto);
        proto.defineProperty(alias, val, attributes);
    }

    /** Define a property on the prototype that has the same value as another property. */
    public void definePrototypeAlias(String name, String alias, int attributes) {
        ScriptableObject proto = getPrototypeScriptable();
        Object val = proto.get(name, proto);
        proto.defineProperty(alias, val, attributes);
    }

    /**
     * @deprecated use {@link #defineAccessor} instead.
     */
    @Deprecated
    public void defineProperty(
            Context cx,
            String name,
            LambdaGetterFunction getter,
            LambdaSetterFunction setter,
            int attributes) {
        defineProperty(cx, getDeclarationScope(), name, getter, setter, attributes);
    }

    /**
     * Define a function property directly on the constructor that is implemented under the covers
     * by a LambdaFunction.
     *
     * @param name the key to use to look up the new function property, and also the value to return
     *     for the "name" property of the Function object
     * @param length the value to return for the "length" property of the Function object
     * @param target the target to call when the method is invoked
     */
    public void defineConstructorMethod(
            VarScope scope, String name, int length, SerializableCallable target) {
        defineConstructorMethod(scope, name, length, target, DONTENUM, DONTENUM | READONLY);
    }

    /**
     * Define a function property directly on the constructor that is implemented under the covers
     * by a LambdaFunction.
     *
     * @param key the Symbol to use to look up the property
     * @param name the value to return for the "name" property of the Function object
     * @param length the value to return for the "length" property of the Function object
     * @param target the target to call when the method is invoked
     */
    public void defineConstructorMethod(
            VarScope scope, SymbolKey key, String name, int length, SerializableCallable target) {
        defineConstructorMethod(scope, name, length, target);
    }

    /**
     * Define a function property directly on the constructor that is implemented under the covers
     * by a LambdaFunction, and override the properties of its "name", "length", and "arity"
     * properties.
     */
    public void defineConstructorMethod(
            VarScope scope,
            String name,
            int length,
            SerializableCallable target,
            int attributes,
            int propertyAttributes) {
        LambdaFunction f = new LambdaFunction(scope, name, length, target, false);
        f.setStandardPropertyAttributes(propertyAttributes);
        defineProperty(name, f, attributes);
    }

    /**
     * Define a function property directly on the constructor that is implemented under the covers
     * by a LambdaFunction, and override the properties of its "name", "length", "arity", and
     * "protoyupe" properties.
     */
    public void defineConstructorMethod(
            VarScope scope,
            String name,
            int length,
            Object prototype,
            SerializableCallable target,
            int attributes,
            int propertyAttributes) {
        LambdaFunction f = new LambdaFunction(scope, name, length, prototype, target);
        f.setStandardPropertyAttributes(propertyAttributes);
        defineProperty(name, f, attributes);
    }

    /**
     * Replace the default "Object" prototype with a prototype of a specific implementation. This is
     * only necessary for a few built-in constructors, like Boolean, that must have their prototype
     * be an object with a specific "internal data slot."
     */
    public void setPrototypeScriptable(ScriptableObject proto) {
        proto.setParentScope(getDeclarationScope());
        setPrototypeProperty(proto);
        Scriptable objectProto = getObjectPrototype(getDeclarationScope());
        if (proto != objectProto) {
            // not the one we just made, it must remain grounded
            proto.setPrototype(objectProto);
        }
        proto.defineProperty("constructor", this, DONTENUM);
    }

    /**
     * A convenience method to convert JavaScript's "this" object into a target class and throw a
     * TypeError if it does not match. This is useful for implementing lambda functions, as "this"
     * in JavaScript doesn't necessarily map to an instance of the class.
     */
    @SuppressWarnings("unchecked")
    public static <T> T convertThisObject(Object thisObj, Class<T> targetClass) {
        if (!targetClass.isInstance(thisObj)) {
            throw ScriptRuntime.typeErrorById("msg.this.not.instance", targetClass.getSimpleName());
        }
        return (T) thisObj;
    }

    private ScriptableObject getPrototypeScriptable() {
        Object prop = getPrototypeProperty();
        if (!(prop instanceof ScriptableObject)) {
            throw ScriptRuntime.typeError("Not properly a lambda constructor");
        }
        return (ScriptableObject) prop;
    }

    @Override
    public boolean isConstructor() {
        return true;
    }
}
