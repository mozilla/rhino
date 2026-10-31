/* -*- Mode: java; tab-width: 8; indent-tabs-mode: nil; c-basic-offset: 4 -*-
 *
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/. */

import java.util.ArrayList;
import java.util.List;
import org.mozilla.javascript.Context;
import org.mozilla.javascript.Scriptable;
import org.mozilla.javascript.ScriptableObject;
import org.mozilla.javascript.SymbolKey;
import org.mozilla.javascript.TopLevel;
import org.mozilla.javascript.VarScope;

/**
 * Matrix: An example host object class that implements the Scriptable interface.
 *
 * <p>Built-in JavaScript arrays don't handle multiple dimensions gracefully: the script writer must
 * create every array in an array of arrays. The Matrix class takes care of that by automatically
 * allocating arrays for every index that is accessed. What's more, the Matrix constructor takes a
 * integer argument that specifies the dimension of the Matrix. If m is a Matrix with dimension 3,
 * then m[0] will be a Matrix with dimension 1, and m[0][0] will be an Array.
 *
 * <p>Here's a shell session showing the Matrix object in action:
 *
 * <pre>
 * js&gt; defineClass("Matrix")
 * js&gt; var m = new Matrix(2); // A constructor call, see "Matrix(int dimension)"
 * js&gt; m                      // Object.toString will call "Matrix.getClassName()"
 * [object Matrix]
 * js&gt; m[0][0] = 3;
 * 3
 * js&gt; uneval(m[0]);          // an array was created automatically!
 * [3]
 * js&gt; uneval(m[1]);          // array is created even if we don't set a value
 * []
 * js&gt; m.dim;                 // we can access the "dim" property
 * 2
 * js&gt; m.dim = 3;
 * 3
 * js&gt; m.dim;                 // but not modify the "dim" property
 * 2
 * </pre>
 *
 * @see org.mozilla.javascript.Context
 * @see org.mozilla.javascript.Scriptable
 * @author Norris Boyd
 */
public class Matrix implements Scriptable {

    /**
     * The zero-parameter constructor.
     *
     * <p>When ScriptableObject.defineClass is called with this class, it will construct
     * Matrix.prototype using this constructor.
     */
    public Matrix() {}

    /**
     * The Java constructor, also used to define the JavaScript constructor.
     *
     * @param dimension the number of dimensions
     */
    public Matrix(int dimension) {
        if (dimension <= 0) {
            throw Context.reportRuntimeError("Dimension of Matrix must be greater than zero");
        }
        dim = dimension;
        list = new ArrayList<Object>();
    }

    /** Returns the name of this JavaScript class, "Matrix". */
    @Override
    public String getClassName() {
        return "Matrix";
    }

    /**
     * Defines the "dim" property by returning true if name is equal to "dim".
     *
     * <p>Defines no other properties, i.e., returns false for all other names.
     *
     * @param name the name of the property
     * @param start the object where lookup began
     */
    @Override
    public boolean has(String name, Scriptable start) {
        return name.equals("dim");
    }

    /**
     * Defines all numeric properties by returning true.
     *
     * @param index the index of the property
     * @param start the object where lookup began
     */
    @Override
    public boolean has(int index, Scriptable start) {
        return true;
    }

    /**
     * Get the named property.
     *
     * <p>Handles the "dim" property and returns NOT_FOUND for all other names.
     *
     * @param name the property name
     * @param start the object where the lookup began
     */
    @Override
    public Object get(String name, Scriptable start) {
        if (name.equals("dim")) return Integer.valueOf(dim);

        return NOT_FOUND;
    }

    /**
     * Get the indexed property.
     *
     * <p>Look up the element in the associated list and return it if it exists. If it doesn't
     * exist, create it.
     *
     * @param index the index of the integral property
     * @param start the object where the lookup began
     */
    @Override
    public Object get(int index, Scriptable start) {
        while (index >= list.size()) {
            list.add(null);
        }
        Object result = list.get(index);
        if (result != null) return result;
        if (dim > 2) {
            Matrix m = new Matrix(dim - 1);
            m.setParentScope(getParentScope());
            m.setPrototype(getPrototype());
            result = m;
        } else {
            Context cx = Context.getCurrentContext();
            TopLevel scope = ScriptableObject.getTopLevelScope(parent);
            result = cx.newArray(scope, 0);
        }
        list.set(index, result);
        return result;
    }

    /**
     * Set a named property.
     *
     * <p>We do nothing here, so all properties are effectively read-only.
     */
    @Override
    public boolean put(String name, Scriptable start, Object value) {
        return false;
    }

    /**
     * Set an indexed property.
     *
     * <p>We do nothing here, so all properties are effectively read-only.
     */
    @Override
    public boolean put(int index, Scriptable start, Object value) {
        return false;
    }

    /**
     * Remove a named property.
     *
     * <p>This method shouldn't even be called since we define all properties as PERMANENT.
     */
    @Override
    public boolean delete(String id) {
        return false;
    }

    /**
     * Remove an indexed property.
     *
     * <p>This method shouldn't even be called since we define all properties as PERMANENT.
     */
    @Override
    public boolean delete(int index) {
        return false;
    }

    /**
     * Remove a named property.
     *
     * <p>This method shouldn't even be called since we define all properties as PERMANENT.
     */
    @Override
    public boolean delete(SymbolKey id) {
        return false;
    }

    /** Get prototype. */
    @Override
    public Scriptable getPrototype() {
        return prototype;
    }

    /** Set prototype. */
    @Override
    public boolean setPrototype(Scriptable prototype) {
        this.prototype = prototype;
        return true;
    }

    /** Get parent. */
    @Override
    public VarScope getParentScope() {
        return parent;
    }

    /** Set parent. */
    @Override
    public void setParentScope(VarScope parent) {
        this.parent = (VarScope) parent;
    }

    /**
     * Get properties.
     *
     * <p>We return an empty array since we define all properties to be DONTENUM.
     */
    @Override
    public Object[] getIds() {
        return new Object[0];
    }

    /**
     * Default value.
     *
     * <p>Use the convenience method from Context that takes care of calling toString, etc.
     */
    @Override
    public Object getDefaultValue(Class<?> typeHint) {
        return "[object Matrix]";
    }

    /**
     * instanceof operator.
     *
     * <p>We mimick the normal JavaScript instanceof semantics, returning true if <code>this</code>
     * appears in <code>value</code>'s prototype chain.
     */
    @Override
    public boolean hasInstance(Scriptable value) {
        Scriptable proto = value.getPrototype();
        while (proto != null) {
            if (proto.equals(this)) return true;
            proto = proto.getPrototype();
        }

        return false;
    }

    /** Some private data for this class. */
    private int dim;

    private List<Object> list;
    private Scriptable prototype;
    private VarScope parent;
}
