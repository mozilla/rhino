package org.mozilla.javascript;

import static org.mozilla.javascript.ScriptableObject.EMPTY;
import static org.mozilla.javascript.ScriptableObject.PERMANENT;
import static org.mozilla.javascript.ScriptableObject.READONLY;
import static org.mozilla.javascript.ScriptableObject.STRICTLY_READONLY;

import java.io.IOException;
import java.io.InvalidObjectException;
import java.io.ObjectInputStream;
import java.io.ObjectOutputStream;
import java.io.Serial;
import java.io.Serializable;

public class ScopeObject extends SlotMapOwner<VarScope> implements VarScope, Serializable {
    @Serial private static final long serialVersionUID = 2283542168979106620L;

    private final VarScope parentScope;

    public ScopeObject(VarScope parentScope) {
        this.parentScope = parentScope;
    }

    @Override
    public VarScope getParentScope() {
        return parentScope;
    }

    @Override
    public ScopeObject getThis() {
        return this;
    }

    /**
     * Sets the value of the named property, creating it if need be.
     *
     * <p>If the property was created using defineProperty, the appropriate setter method is called.
     *
     * <p>If the property's attributes include READONLY, no action is taken. This method will
     * actually set the property in the start object.
     *
     * @param name the name of the property
     * @param start the object whose property is being set
     * @param value value to set the property to
     */
    @Override
    public boolean put(String name, VarScope start, Object value) {
        if (putOwnProperty(name, start, value, Context.isCurrentContextStrict())) return true;

        if (start == this) throw Kit.codeBug();
        return start.put(name, start, value);
    }

    /**
     * Set the value of the named property, and return true if the property is actually defined and
     * can be set. Subclasses of ScriptableObject should override this method, and not "put," for
     * proper strict mode operation in the future.
     *
     * @param isThrow if true, throw an exception as if in strict mode
     */
    protected boolean putOwnProperty(String name, VarScope start, Object value, boolean isThrow) {
        return putImpl(name, 0, start, value, isThrow);
    }

    /**
     * Sets the value of the indexed property, creating it if need be.
     *
     * @param index the numeric index for the property
     * @param start the object whose property is being set
     * @param value value to set the property to
     */
    @SuppressWarnings("resource")
    @Override
    public boolean put(int index, VarScope start, Object value) {
        if (putOwnProperty(index, start, value, Context.isCurrentContextStrict())) return true;

        if (start == this) throw Kit.codeBug();
        return start.put(index, start, value);
    }

    /**
     * Set the value of the named property, and return true if the property is actually defined and
     * can be set. Subclasses of ScriptableObject should override this method, and not "put," for
     * proper strict mode operation in the future
     *
     * @param isThrow if true, throw an exception as if in strict mode
     */
    protected boolean putOwnProperty(int index, VarScope start, Object value, boolean isThrow) {
        return putImpl(null, index, start, value, isThrow);
    }

    /** Implementation of put required by SymbolScriptable objects. */
    @Override
    public boolean put(Symbol key, VarScope start, Object value) {
        if (putOwnProperty(key, start, value, Context.isCurrentContextStrict())) return true;

        if (start == this) throw Kit.codeBug();
        return start.put(key, start, value);
    }

    /**
     * Set the value of the named property, and return true if the property is actually defined and
     * can be set. Subclasses of ScriptableObject should override this method, and not "put," for
     * proper strict mode operation in the future
     *
     * @param isThrow if true, throw an exception as if in strict mode
     */
    protected boolean putOwnProperty(Symbol key, VarScope start, Object value, boolean isThrow) {
        return putImpl(key, 0, start, value, isThrow);
    }

    /**
     * @param key
     * @param index
     * @param start
     * @param value
     * @param isThrow
     * @return false if this != start and no slot was found. true if this == start or this != start
     *     and a READONLY slot was found.
     */
    private boolean putImpl(Object key, int index, VarScope start, Object value, boolean isThrow) {
        Slot<?, VarScope, ?> slot;
        if (this != start) {
            slot = getMap().query(key, index);
            if (slot == null) {
                return false;
            }
        } else {
            slot = getMap().modify(this, key, index, 0);
        }
        return slot.setValue(value, this, start, isThrow);
    }

    /**
     * Returns true if the named property is defined.
     *
     * @param name the name of the property
     * @param start the object in which the lookup began
     * @return true if and only if the property was found in the object
     */
    @Override
    public boolean has(String name, VarScope start) {
        return null != getMap().query(name, 0);
    }

    /**
     * Returns true if the property index is defined.
     *
     * @param index the numeric index for the property
     * @param start the object in which the lookup began
     * @return true if and only if the property was found in the object
     */
    @Override
    public boolean has(int index, VarScope start) {
        return null != getMap().query(null, index);
    }

    /** A version of "has" that supports symbols. */
    @Override
    public boolean has(Symbol key, VarScope start) {
        return null != getMap().query(key, 0);
    }

    /**
     * Returns the value of the named property or NOT_FOUND.
     *
     * <p>If the property was created using defineProperty, the appropriate getter method is called.
     *
     * @param name the name of the property
     * @param start the object in which the lookup began
     * @return the value of the property (may be null), or NOT_FOUND
     */
    @Override
    public Object get(String name, VarScope start) {
        return getMap().queryValue(this, name, 0);
    }

    /**
     * Returns the value of the indexed property or NOT_FOUND.
     *
     * @param index the numeric index for the property
     * @param start the object in which the lookup began
     * @return the value of the property (may be null), or NOT_FOUND
     */
    @Override
    public Object get(int index, VarScope start) {
        var slot = getMap().query(null, index);
        if (slot == null) {
            return Scriptable.NOT_FOUND;
        }
        return slot.getValue(start);
    }

    /** Another version of Get that supports Symbol keyed properties. */
    @Override
    public Object get(Symbol key, VarScope start) {
        var slot = getMap().query(key, 0);
        if (slot == null) {
            return Scriptable.NOT_FOUND;
        }
        return slot.getValue(start);
    }

    @Override
    public boolean delete(String name) {
        return null == getMap().compute(this, name, 0, ScriptableObject::checkSlotRemoval);
    }

    @Override
    public boolean delete(int index) {
        return null == getMap().compute(this, null, index, ScriptableObject::checkSlotRemoval);
    }

    @Override
    public boolean delete(Symbol key) {
        return null == getMap().compute(this, key, 0, ScriptableObject::checkSlotRemoval);
    }

    /**
     * Define a JavaScript property.
     *
     * <p>Creates the property with an initial value and sets its attributes.
     *
     * @param propertyName the name of the property to define.
     * @param value the initial value of the property
     * @param attributes the attributes of the JavaScript property
     * @see org.mozilla.javascript.Scriptable#put(String, Scriptable, Object)
     */
    @Override
    public void defineProperty(String propertyName, Object value, int attributes) {
        put(propertyName, this, value);
        setAttributes(propertyName, attributes);
    }

    /**
     * A version of defineProperty that uses a Symbol key.
     *
     * @param key symbol of the property to define.
     * @param value the initial value of the property
     * @param attributes the attributes of the JavaScript property
     */
    @Override
    public void defineProperty(Symbol key, Object value, int attributes) {
        put(key, this, value);
        setAttributes(key, attributes);
    }

    /**
     * Set the attributes of a named property.
     *
     * <p>The property is specified by <code>name</code> as defined for <code>has</code>.
     *
     * <p>The possible attributes are READONLY, DONTENUM, and PERMANENT. Combinations of attributes
     * are expressed by the bitwise OR of attributes. EMPTY is the state of no attributes set. Any
     * unused bits are reserved for future use.
     *
     * @param name the name of the property
     * @param attributes the bitset of attributes
     * @exception EvaluatorException if the named property is not found
     * @see org.mozilla.javascript.Scriptable#has(String, Scriptable)
     * @see org.mozilla.javascript.ScriptableObject#READONLY
     * @see org.mozilla.javascript.ScriptableObject#DONTENUM
     * @see org.mozilla.javascript.ScriptableObject#PERMANENT
     * @see org.mozilla.javascript.ScriptableObject#EMPTY
     */
    @Override
    public void setAttributes(String name, int attributes) {
        getMap().compute(
                        this,
                        name,
                        0,
                        (n, i, e, c, o) -> {
                            if (e == null) {
                                var desc =
                                        new SimpleDescriptor<VarScope, ScopeObject>(
                                                n, i, (short) attributes);
                                var newSlot = desc.createSlot(null, null, attributes);
                                return newSlot;
                            } else {
                                return e.setAttributes(this, attributes);
                            }
                        });
    }

    /** Set attributes of a Symbol-keyed property. */
    @Override
    public void setAttributes(Symbol key, int attributes) {
        getMap().compute(
                        this,
                        key,
                        0,
                        (n, i, e, c, o) -> {
                            if (e == null) {
                                var desc =
                                        new SimpleDescriptor<VarScope, ScopeObject>(
                                                n, i, (short) attributes);
                                var newSlot = desc.createSlot(null, null, attributes);
                                return newSlot;
                            } else {
                                return e.setAttributes(this, attributes);
                            }
                        });
    }

    /**
     * Sets the value of the named const property, creating it if need be.
     *
     * <p>If the property was created using defineProperty, the appropriate setter method is called.
     *
     * <p>If the property's attributes include READONLY, no action is taken. This method will
     * actually set the property in the start object.
     *
     * @param name the name of the property
     * @param start the object whose property is being set
     * @param value value to set the property to
     */
    @Override
    public void putConst(Context cx, String name, VarScope start, Object value) {
        if (putConstImpl(cx, name, 0, start, value, ScriptableObject.READONLY)) return;

        if (start == this) throw Kit.codeBug();
        start.putConst(cx, name, start, value);
    }

    @Override
    public void defineConst(Context cx, String name, VarScope start) {
        if (putConstImpl(cx, name, 0, start, VarScope.UNINITIALIZED, 0)) return;

        if (start == this) throw Kit.codeBug();
        start.defineConst(cx, name, start);
    }

    /**
     * Returns true if the named property is defined as a const on this object.
     *
     * @param name the name of the property
     * @return true if the named property is defined as a const, false otherwise.
     */
    @Override
    public boolean isConst(Context cx, String name) {
        var slot = getMap().query(name, 0);
        if (slot == null) {
            return false;
        }
        int flags =
                (cx.getLanguageVersion() >= Context.VERSION_ES6)
                        ? PERMANENT | READONLY | STRICTLY_READONLY
                        : PERMANENT | READONLY | READONLY;
        return (slot.getAttributes() & flags) == flags;
    }

    /**
     * @param name
     * @param index
     * @param start
     * @param value
     * @param constFlag EMPTY means normal put. UNINITIALIZED_CONST means defineConstProperty. An
     *     uninitialized const holds {@link UniqueTag#UNINITIALIZED}. READONLY means const
     *     initialization expression.
     * @return false if this != start and no slot was found. true if this == start or this != start
     *     and a READONLY slot was found.
     */
    private boolean putConstImpl(
            Context cx, String name, int index, VarScope start, Object value, int constFlag) {
        Slot<?, VarScope, ?> slot;
        if (this != start) {
            slot = getMap().query(name, index);
            if (slot == null) {
                return false;
            }
        } else {
            // either const hoisted declaration or initialization
            var flags =
                    cx.getLanguageVersion() >= Context.VERSION_ES6
                            ? ScriptableObject.CONST
                            : ScriptableObject.LEGACY_CONST;
            slot =
                    getMap().compute(
                                    this,
                                    name,
                                    index,
                                    (n, i, e, c, o) -> {
                                        if (e == null) {
                                            var newSlot =
                                                    new SimpleDescriptor<
                                                                    VarScope,
                                                                    SlotMapOwner<VarScope>>(
                                                                    n, i, (short) flags)
                                                            .createSlot(null, o, flags);
                                            newSlot.setRawValue(VarScope.UNINITIALIZED);
                                            return newSlot;
                                        } else {
                                            int attr = e.getAttributes();
                                            if ((attr & READONLY) == 0)
                                                throw Context.reportRuntimeErrorById(
                                                        "msg.var.redecl", name);
                                            if (e.getRawValue() == VarScope.UNINITIALIZED) {
                                                e.setRawValue(value);
                                            }
                                        }
                                        return e;
                                    });
            return true;
        }
        return slot.setValue(value, this, start);
    }

    @Override
    public boolean createMutableBinding(String name, boolean deletable) {
        var flags = deletable ? EMPTY : PERMANENT;
        var slot =
                getMap().compute(
                                this,
                                name,
                                0,
                                (n, i, e, c, o) -> {
                                    if (e == null) {
                                        var newSlot =
                                                new SimpleDescriptor<
                                                                VarScope, SlotMapOwner<VarScope>>(
                                                                n, i, (short) flags)
                                                        .createSlot(null, o, flags);
                                        newSlot.setRawValue(VarScope.UNINITIALIZED);
                                        return newSlot;
                                    }
                                    return e;
                                });
        return slot.getRawValue() == VarScope.UNINITIALIZED;
    }

    @Override
    public boolean createImmutableBinding(String name, boolean strict) {
        var flags = strict ? ScriptableObject.CONST : ScriptableObject.LEGACY_CONST;
        var slot =
                getMap().compute(
                                this,
                                name,
                                0,
                                (n, i, e, c, o) -> {
                                    if (e == null) {
                                        var newSlot =
                                                new SimpleDescriptor<
                                                                VarScope, SlotMapOwner<VarScope>>(
                                                                n, i, (short) flags)
                                                        .createSlot(null, o, flags);
                                        newSlot.setRawValue(VarScope.UNINITIALIZED);
                                        return newSlot;
                                    }
                                    return e;
                                });
        return slot.getRawValue() == VarScope.UNINITIALIZED;
    }

    @Override
    public boolean initializeBinding(String name, Object value) {
        var slot = getMap().query(name, 0);
        if (slot == null) {
            // Not created by createMutableBinding, as for a let in pre-ES6 eval code.
            return put(name, this, value);
        }
        if ((slot.getAttributes() & READONLY) != 0
                && slot.getRawValue() != VarScope.UNINITIALIZED) {
            return false;
        } else {
            slot.setRawValue(value);
        }
        return true;
    }

    @Override
    public boolean setMutableBinding(String name, Object value, boolean strict) {
        var current = getMap().query(name, 0);
        if ((strict && current == null) || current.getRawValue() == UNINITIALIZED) {
            String msg = ScriptRuntime.getMessageById("msg.is.not.defined", name);
            throw ScriptRuntime.referenceError(msg);
        }
        return current.setValue(value, getThis(), getThis());
    }

    @Serial
    private void writeObject(ObjectOutputStream out) throws IOException {
        Context.checkSerializationEnabled();
        out.defaultWriteObject();
        writeMaps(out);
    }

    @Serial
    private void readObject(ObjectInputStream in) throws IOException, ClassNotFoundException {
        Context.checkDeserializationEnabled();
        in.defaultReadObject();
        readMaps(in);
    }

    @Serial
    private void readObjectNoData() throws InvalidObjectException {
        throw new InvalidObjectException("Missing serialized ScopeObject data");
    }
}
