/* -*- Mode: java; tab-width: 8; indent-tabs-mode: nil; c-basic-offset: 4 -*-
 *
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/. */

// API class

package org.mozilla.javascript;

/**
 * Interface the common route of JS objects and environment records, i.e. a thing that has
 * properties and some form of ancestor. Although environment records do not hold user accessible
 * keys which are symbols or numbers, it is useful to include these as it makes the concrete map
 * implementations simpler and they may be useful for internally maintained vbalues.
 */
public interface PropHolder<T extends PropHolder<T>> {

    public Object get(Symbol key, T start);

    public Object get(String name, T start);

    public Object get(int index, T start);

    public boolean has(Symbol name, T start);

    public boolean has(String name, T start);

    public boolean has(int index, T start);

    public boolean put(Symbol name, T start, Object value);

    public boolean put(String name, T start, Object value);

    public boolean put(int index, T start, Object value);

    /**
     * Removes a property from this object or scope. This operation corresponds to the ECMA
     * [[Delete]] method on objects and the DeleteBinding method on environment records, and should
     * return and should return a boolean indicating that the property is not present the operation
     * (i.e. false indicates that the property both existed and could not be removed).
     *
     * <p>A property can be made permanent by ignoring calls to remove it.
     *
     * <p>The property is specified by a String name as defined for {@code get}.
     *
     * <p>To delete properties defined in a prototype chain, see deleteProperty in ScriptableObject.
     *
     * @param name the identifier for the property
     * @return whether the property does not exist after the operation.
     * @see org.mozilla.javascript.Scriptable#get(String, Scriptable)
     * @see org.mozilla.javascript.ScriptableObject#deleteProperty(Scriptable, String)
     */
    public boolean delete(Symbol name);

    /**
     * Get the value of the named property, which the caller knows is held at {@code offset} in this
     * object's storage. Implementations which do not have a fixed layout simply look up the name.
     */
    default Object getAtOffset(int offset, String name, T start) {
        return get(name, start);
    }

    /**
     * Set the value of the named property, which the caller knows is held at {@code offset} in this
     * object's storage. Implementations which do not have a fixed layout simply look up the name.
     */
    default void putAtOffset(int offset, String name, T start, Object value) {
        put(name, start, value);
    }

    /**
     * Removes a property from this object or scope. This operation corresponds to the ECMA
     * [[Delete]] method on objects and the DeleteBinding method on environment records, and should
     * return and should return a boolean indicating that the property is not present the operation
     * (i.e. false indicates that the property both existed and could not be removed).
     *
     * <p>A property can be made permanent by ignoring calls to remove it.
     *
     * <p>The property is specified by a String name as defined for {@code get}.
     *
     * <p>To delete properties defined in a prototype chain, see deleteProperty in ScriptableObject.
     *
     * @param name the identifier for the property
     * @return whether the property does not exist after the operation.
     * @see org.mozilla.javascript.Scriptable#get(String, Scriptable)
     * @see org.mozilla.javascript.ScriptableObject#deleteProperty(Scriptable, String)
     */
    public boolean delete(String name);

    /**
     * Removes a property from this object or scope. This operation corresponds to the ECMA
     * [[Delete]] method on objects and the DeleteBinding method on environment records, and should
     * return and should return a boolean indicating that the property is not present the operation
     * (i.e. false indicates that the property both existed and could not be removed).
     *
     * <p>A property can be made permanent by ignoring calls to remove it.
     *
     * <p>The property is specified by a String name as defined for {@code get}.
     *
     * <p>To delete properties defined in a prototype chain, see deleteProperty in ScriptableObject.
     *
     * @param index the identifier for the property
     * @return whether the property does not exist after the operation.
     * @see org.mozilla.javascript.Scriptable#get(String, Scriptable)
     * @see org.mozilla.javascript.ScriptableObject#deleteProperty(Scriptable, String)
     */
    public boolean delete(int index);

    /**
     * Get the parent scope of the object.
     *
     * @return the parent scope
     */
    public T getAncestor();

    /**
     * Get an array of property ids.
     *
     * <p>Not all property ids need be returned. Those properties whose ids are not returned are
     * considered non-enumerable.
     *
     * @return an array of Objects. Each entry in the array is either a java.lang.String or a
     *     java.lang.Number
     */
    public Object[] getIds();
}
