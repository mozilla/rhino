/* -*- Mode: java; tab-width: 8; indent-tabs-mode: nil; c-basic-offset: 4 -*-
 *
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/. */

package org.mozilla.javascript;

/**
 * Represents a property descriptor as defined by the ECMAScript specification.
 *
 * <p>A property descriptor is a record that captures information about how a property may be
 * accessed and modified. Property descriptors can describe either data properties (with value and
 * writable attributes) or accessor properties (with get and set attributes).
 *
 * @see <a href="https://tc39.es/ecma262/#sec-property-descriptor-specification-type">ECMAScript
 *     Property Descriptor Specification Type</a>
 */
public final class PropertyDescriptor {
    public Boolean enumerable = null;
    public Boolean writable = null;
    public Boolean configurable = null;
    private Callable getter = null;
    private Callable setter = null;
    // A getter or setter may be present but undefined, which is represented by null
    private boolean hasGetter;
    private boolean hasSetter;
    public Object value = ScriptableObject.NOT_FOUND;
    boolean accessorDescriptor;

    private static Boolean asBoolean(Object value) {
        return value == Scriptable.NOT_FOUND ? null : ScriptRuntime.toBoolean(value);
    }

    private static Callable asCallable(Object value) {
        if (value == Scriptable.NOT_FOUND || value == Undefined.instance) {
            return null;
        } else if (value instanceof Callable f) {
            return f;
        } else {
            throw ScriptRuntime.notFunctionError(value);
        }
    }

    /**
     * Create a property descriptor from a JavaScript descriptor object.
     *
     * <p>The descriptor object should have properties corresponding to the descriptor attributes:
     * value, writable, get, set, enumerable, configurable.
     *
     * @param desc the descriptor object
     */
    public PropertyDescriptor(ScriptableObject desc) {
        enumerable = asBoolean(ScriptableObject.getProperty(desc, "enumerable"));
        writable = asBoolean(ScriptableObject.getProperty(desc, "writable"));
        configurable = asBoolean(ScriptableObject.getProperty(desc, "configurable"));
        Object get = ScriptableObject.getProperty(desc, "get");
        getter = asCallable(get);
        hasGetter = get != Scriptable.NOT_FOUND;
        Object set = ScriptableObject.getProperty(desc, "set");
        setter = asCallable(set);
        hasSetter = set != Scriptable.NOT_FOUND;
        value = ScriptableObject.getProperty(desc, "value");
        accessorDescriptor = hasGetter || hasSetter;
    }

    /**
     * Create a data property descriptor.
     *
     * @param enumerable whether the property is enumerable
     * @param writable whether the property is writable
     * @param configurable whether the property is configurable
     * @param value the property value
     */
    public PropertyDescriptor(
            boolean enumerable, boolean writable, boolean configurable, Object value) {
        this.enumerable = enumerable;
        this.writable = writable;
        this.configurable = configurable;
        this.value = value;
        accessorDescriptor = false;
    }

    /**
     * Create a property descriptor with explicit attribute objects.
     *
     * <p>A null attribute, getter or setter is absent, as is a value of NOT_FOUND.
     *
     * @param enumerable the enumerable attribute
     * @param writable the writable attribute
     * @param configurable the configurable attribute
     * @param getter the get function
     * @param setter the set function
     * @param value the property value
     */
    public PropertyDescriptor(
            Boolean enumerable,
            Boolean writable,
            Boolean configurable,
            Callable getter,
            Callable setter,
            Object value) {
        this.enumerable = enumerable;
        this.writable = writable;
        this.configurable = configurable;
        this.getter = getter;
        this.setter = setter;
        this.hasGetter = getter != null;
        this.hasSetter = setter != null;
        this.value = value;
        accessorDescriptor = hasGetter || hasSetter;
    }

    /**
     * Create a property descriptor from a value and attributes.
     *
     * @param value the property value
     * @param attributes the ScriptableObject attributes (READONLY, DONTENUM, PERMANENT)
     * @param defineWritable whether to define the writable attribute
     */
    public PropertyDescriptor(Object value, int attributes, boolean defineWritable) {
        this.value = value;
        if (defineWritable) {
            writable = (attributes & ScriptableObject.READONLY) == 0;
        }
        enumerable = (attributes & ScriptableObject.DONTENUM) == 0;
        configurable = (attributes & ScriptableObject.PERMANENT) == 0;
    }

    /**
     * Convert this descriptor to a JavaScript descriptor object.
     *
     * @param scope the scope in which to create the object
     * @return a JavaScript descriptor object
     */
    public Scriptable toObject(VarScope scope) {
        ScriptableObject desc = new NativeObject();
        ScriptRuntime.setBuiltinProtoAndParent(desc, scope, TopLevel.Builtins.Object);
        if (hasValue()) desc.defineProperty("value", value, ScriptableObject.EMPTY);
        if (hasWritable()) desc.defineProperty("writable", writable, ScriptableObject.EMPTY);
        if (hasGetter())
            desc.defineProperty(
                    "get", getter == null ? Undefined.instance : getter, ScriptableObject.EMPTY);
        if (hasSetter())
            desc.defineProperty(
                    "set", setter == null ? Undefined.instance : setter, ScriptableObject.EMPTY);
        if (hasEnumerable()) desc.defineProperty("enumerable", enumerable, ScriptableObject.EMPTY);
        if (hasConfigurable())
            desc.defineProperty("configurable", configurable, ScriptableObject.EMPTY);
        return desc;
    }

    public boolean isWritable() {
        return Boolean.TRUE.equals(writable);
    }

    public boolean isWritable(boolean value) {
        return ((Boolean) value).equals(writable);
    }

    public boolean hasWritable() {
        return writable != null;
    }

    public boolean isEnumerable() {
        return Boolean.TRUE.equals(enumerable);
    }

    public boolean isEnumerable(boolean value) {
        return ((Boolean) value).equals(enumerable);
    }

    public boolean hasEnumerable() {
        return enumerable != null;
    }

    public boolean isConfigurable() {
        return Boolean.TRUE.equals(configurable);
    }

    public boolean isConfigurable(boolean value) {
        return ((Boolean) value).equals(configurable);
    }

    public boolean hasConfigurable() {
        return configurable != null;
    }

    public boolean hasValue() {
        return value != ScriptableObject.NOT_FOUND;
    }

    public boolean hasGetter() {
        return hasGetter;
    }

    public boolean hasSetter() {
        return hasSetter;
    }

    /** Returns the getter, or null if it is absent or undefined. */
    public Callable getGetter() {
        return getter;
    }

    /** Returns the setter, or null if it is absent or undefined. */
    public Callable getSetter() {
        return setter;
    }

    /** Sets the getter as present, with null meaning undefined. */
    public void setGetter(Callable getter) {
        this.getter = getter;
        hasGetter = true;
        accessorDescriptor = true;
    }

    /** Sets the setter as present, with null meaning undefined. */
    public void setSetter(Callable setter) {
        this.setter = setter;
        hasSetter = true;
        accessorDescriptor = true;
    }

    public boolean isDataDescriptor() {
        return hasValue() || hasWritable();
    }

    public boolean isAccessorDescriptor() {
        return hasGetter() || hasSetter();
    }

    public boolean isGenericDescriptor() {
        return !isDataDescriptor() && !isAccessorDescriptor();
    }
}
