/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/. */

package org.mozilla.javascript.engine;

import java.util.LinkedHashSet;
import javax.script.Bindings;
import org.mozilla.javascript.CompoundOperationMap;
import org.mozilla.javascript.Context;
import org.mozilla.javascript.ScriptRuntime;
import org.mozilla.javascript.Scriptable;
import org.mozilla.javascript.ScriptableObject;
import org.mozilla.javascript.VarScope;
import org.mozilla.javascript.Wrapper;

/**
 * This class makes the Bindings object into a Scriptable. That way, we can query and modify the
 * contents of the Bindings on demand.
 */
public class BindingsObject extends ScriptableObject {
    private final Bindings bindings;
    private final VarScope parentScope;

    BindingsObject(VarScope parentScope, Bindings bindings) {
        if (bindings == null) {
            throw new IllegalArgumentException("Bindings must not be null");
        }
        this.bindings = bindings;
        this.parentScope = parentScope;
    }

    @Override
    public String getClassName() {
        return "BindingsObject";
    }

    @Override
    public Object get(String name, Scriptable start) {
        if (!bindings.containsKey(name)) {
            return Scriptable.NOT_FOUND;
        }
        return Context.javaToJS(bindings.get(name), parentScope);
    }

    @Override
    public void put(String name, Scriptable start, Object value) {
        bindings.put(name, value instanceof Wrapper ? ((Wrapper) value).unwrap() : value);
    }

    @Override
    public boolean delete(String name) {
        return null != bindings.remove(name);
    }

    @Override
    public boolean has(String name, Scriptable start) {
        return bindings.containsKey(name);
    }

    @Override
    protected Object[] getIds(
            CompoundOperationMap<Scriptable> map, boolean getNonEnumerable, boolean getSymbols) {
        if (map.isEmpty()) {
            return bindings.keySet().toArray();
        }
        Object[] slots = super.getIds(map, getNonEnumerable, getSymbols);
        var result = new LinkedHashSet<Object>();
        for (Object id : slots) {
            if (id instanceof Integer) {
                result.add(id);
            }
        }
        // Keep the bindings' order even when a declaration also created a slot.
        for (String name : bindings.keySet()) {
            long index = ScriptRuntime.indexFromString(name);
            if (index >= 0 && map.query(null, (int) index) != null) {
                continue;
            }
            if (getNonEnumerable
                    || map.query(name, 0) == null
                    || (getAttributes(name) & DONTENUM) == 0) {
                result.add(name);
            }
        }
        // String slots alone are not visible through has(String, Scriptable).
        for (Object id : slots) {
            if (getNonEnumerable || !(id instanceof String)) {
                result.add(id);
            }
        }
        return result.toArray();
    }

    @Override
    protected DescriptorInfo getOwnPropertyDescriptor(Context cx, Object id) {
        var desc = super.getOwnPropertyDescriptor(cx, id);
        if (!(id instanceof String name) || name.isEmpty()) {
            return desc;
        }
        if (desc != null && (!desc.hasValue() || ScriptRuntime.indexFromString(name) >= 0)) {
            return desc;
        }
        Object value = get(name, this);
        if (value == NOT_FOUND) {
            return desc;
        }
        if (desc == null) {
            return buildDataDescriptor(value, EMPTY);
        }
        // A var declaration stores the attributes in the slot and the value in the binding.
        desc.value = value;
        return desc;
    }
}
