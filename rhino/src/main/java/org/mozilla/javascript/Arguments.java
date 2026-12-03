/* -*- Mode: java; tab-width: 8; indent-tabs-mode: nil; c-basic-offset: 4 -*-
 *
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/. */

package org.mozilla.javascript;

import java.io.Serial;
import java.util.concurrent.locks.StampedLock;

/**
 * This class implements the "arguments" object.
 *
 * <p>See ECMA 10.1.8
 *
 * @see org.mozilla.javascript.NativeCall
 * @author Norris Boyd
 */
class Arguments extends ScriptableObject {
    @Serial private static final long serialVersionUID = 4275508002492040609L;

    private static final String CLASS_NAME = "Arguments";

    // Fields to hold caller, callee and length properties,
    // where NOT_FOUND value tags deleted properties.
    // In addition, the 'caller' arguments is only available in JS <= 1.3 scripts
    private Object calleeObj;
    private Object lengthObj;

    private NativeCall activation;

    // Initially args holds activation.getOriginalArgs(), but any modification
    // of its elements triggers creation of a copy. If its element holds NOT_FOUND,
    // it indicates deleted index, in which case super class is queried.
    private Object[] args;

    private static final CompactDescriptorMap<Scriptable, Arguments> SLOPPY_MAP =
            buildMap(false, false);
    private static final CompactDescriptorMap<Scriptable, Arguments> STRICT_MAP =
            buildMap(true, false);
    // Strict mode for language versions up to 1.8 also poisons "caller".
    private static final CompactDescriptorMap<Scriptable, Arguments> LEGACY_STRICT_MAP =
            buildMap(true, true);

    private static final int ITERATOR_OFFSET = offset(SLOPPY_MAP, SymbolKey.ITERATOR);
    private static final int LENGTH_OFFSET = offset(SLOPPY_MAP, "length");
    private static final int SLOPPY_CALLEE_OFFSET = offset(SLOPPY_MAP, "callee");
    private static final int STRICT_CALLEE_OFFSET = offset(STRICT_MAP, "callee");
    private static final int LEGACY_STRICT_CALLER_OFFSET = offset(LEGACY_STRICT_MAP, "caller");
    private static final int LEGACY_STRICT_CALLEE_OFFSET = offset(LEGACY_STRICT_MAP, "callee");

    private static CompactDescriptorMap<Scriptable, Arguments> buildMap(
            boolean strict, boolean poisonCaller) {
        var builder = new CompactDescriptorMap.Builder<Scriptable, Arguments>();
        builder.withDescriptor(new SimpleDescriptor<>(SymbolKey.ITERATOR, 0, (short) DONTENUM));
        builder.withDescriptor(new SimpleDescriptor<>("length", 0, (short) DONTENUM));
        if (strict) {
            // ECMAScript2015
            // 9.4.4.6 CreateUnmappedArgumentsObject(argumentsList)
            //   8. Perform DefinePropertyOrThrow(obj, "caller", PropertyDescriptor {[[Get]]:
            // %ThrowTypeError%,
            //      [[Set]]: %ThrowTypeError%, [[Enumerable]]: false, [[Configurable]]: false}).
            //   9. Perform DefinePropertyOrThrow(obj, "callee", PropertyDescriptor {[[Get]]:
            // %ThrowTypeError%,
            //      [[Set]]: %ThrowTypeError%, [[Enumerable]]: false, [[Configurable]]: false}).
            if (poisonCaller) {
                builder.withDescriptor(
                        new AccessorDescriptor<>("caller", 0, (short) (DONTENUM | PERMANENT)));
            }
            builder.withDescriptor(
                    new AccessorDescriptor<>("callee", 0, (short) (DONTENUM | PERMANENT)));
        } else {
            builder.withDescriptor(new SimpleDescriptor<>("callee", 0, (short) DONTENUM));
        }
        return builder.build();
    }

    private static int offset(CompactDescriptorMap<Scriptable, Arguments> map, Object key) {
        return map.query(key, 0).getOffset();
    }

    public Arguments(NativeCall activation, Context cx) {
        this.activation = activation;

        VarScope parent = activation.getParentScope();
        setParentScope(parent);
        setPrototype(ScriptableObject.getObjectPrototype(parent));

        args = activation.originalArgs;
        lengthObj = Integer.valueOf(args.length);

        JSFunction f = activation.function;
        calleeObj = f;

        CompactDescriptorMap<Scriptable, Arguments> descriptors;
        Object[] values;
        if (f.isStrict()) {
            BaseFunction typeErrorThrower = ScriptRuntime.typeErrorThrower(cx);
            if (cx.getLanguageVersion() <= Context.VERSION_1_8) {
                descriptors = LEGACY_STRICT_MAP;
                values = new Object[descriptors.getStorageSize()];
                setThrowingAccessor(values, LEGACY_STRICT_CALLER_OFFSET, typeErrorThrower);
                setThrowingAccessor(values, LEGACY_STRICT_CALLEE_OFFSET, typeErrorThrower);
            } else {
                descriptors = STRICT_MAP;
                values = new Object[descriptors.getStorageSize()];
                setThrowingAccessor(values, STRICT_CALLEE_OFFSET, typeErrorThrower);
            }
            calleeObj = null;
        } else {
            descriptors = SLOPPY_MAP;
            values = new Object[descriptors.getStorageSize()];
            values[SLOPPY_CALLEE_OFFSET] = calleeObj;
        }

        var iter =
                TopLevel.getBuiltinPrototype(
                        ScriptableObject.getTopLevelScope(parent), TopLevel.Builtins.Array);
        values[ITERATOR_OFFSET] = iter.get("values", iter);
        values[LENGTH_OFFSET] = lengthObj;

        if (cx.hasFeature(Context.FEATURE_THREAD_SAFE_OBJECTS)) {
            setMap(new ThreadSafeCompactSlotMap<>(descriptors, this, values, new StampedLock()));
        } else {
            setMap(new CompactSlotMap<>(descriptors, this, values));
        }
    }

    private static void setThrowingAccessor(Object[] values, int offset, BaseFunction thrower) {
        values[offset] = Undefined.instance;
        values[offset + 1] = new FunctionGetter(thrower);
        values[offset + 2] = new FunctionSetter(thrower);
    }

    /** Arguments provides an own indexed property for every argument it holds. */
    @Override
    protected boolean mayHaveIndexedProperties() {
        return true;
    }

    @Override
    public String getClassName() {
        return CLASS_NAME;
    }

    private Object arg(int index) {
        if (index < 0 || args.length <= index) return NOT_FOUND;
        return args[index];
    }

    // the following helper methods assume that 0 < index < args.length

    private void putIntoActivation(int index, Object value) {
        String argName = activation.function.getParamOrVarName(index);
        activation.put(argName, activation, value);
    }

    private Object getFromActivation(int index) {
        String argName = activation.function.getParamOrVarName(index);
        return activation.get(argName, activation);
    }

    private boolean replaceArg(int index, Object value) {
        if (sharedWithActivation(index)) {
            putIntoActivation(index, value);
        }
        synchronized (this) {
            if (args == activation.originalArgs) {
                args = args.clone();
            }
            args[index] = value;
        }
        return true;
    }

    private void removeArg(int index) {
        synchronized (this) {
            if (args[index] != NOT_FOUND) {
                if (args == activation.originalArgs) {
                    args = args.clone();
                }
                args[index] = NOT_FOUND;
            }
        }
    }

    // end helpers

    @Override
    public boolean has(int index, Scriptable start) {
        if (arg(index) != NOT_FOUND) {
            return true;
        }
        return super.has(index, start);
    }

    @Override
    public Object get(int index, Scriptable start) {
        final Object value = arg(index);
        if (value == NOT_FOUND) {
            return super.get(index, start);
        }
        if (sharedWithActivation(index)) {
            return getFromActivation(index);
        }
        return value;
    }

    private boolean sharedWithActivation(int index) {
        JSFunction f = activation.function;
        if (f.isStrict()) {
            return false;
        }

        // Check if default arguments are present
        if (f == null || f.hasDefaultParameters()) {
            return false;
        }

        int definedCount = f.getParamCount();
        if (index < definedCount) {
            // Check if argument is not hidden by later argument with the same
            // name as hidden arguments are not shared with activation
            if (index < definedCount - 1) {
                String argName = f.getParamOrVarName(index);
                for (int i = index + 1; i < definedCount; i++) {
                    if (argName.equals(f.getParamOrVarName(i))) {
                        return false;
                    }
                }
            }
            return true;
        }
        return false;
    }

    @Override
    public boolean put(int index, Scriptable start, Object value) {
        if (arg(index) == NOT_FOUND) {
            return super.put(index, start, value);
        } else {
            return replaceArg(index, value);
        }
    }

    @Override
    public boolean put(String name, Scriptable start, Object value) {
        return super.put(name, start, value);
    }

    @Override
    public boolean put(Symbol key, Scriptable start, Object value) {
        return super.put(key, start, value);
    }

    @Override
    public boolean delete(int index) {
        if (0 <= index && index < args.length) {
            removeArg(index);
        }
        return super.delete(index);
    }

    @Override
    Object[] getIds(
            CompoundOperationMap<Scriptable> map, boolean getNonEnumerable, boolean getSymbols) {
        Object[] ids = super.getIds(map, getNonEnumerable, getSymbols);
        if (args.length != 0) {
            boolean[] present = new boolean[args.length];
            int extraCount = args.length;
            for (int i = 0; i != ids.length; ++i) {
                Object id = ids[i];
                if (id instanceof Integer) {
                    int index = ((Integer) id).intValue();
                    if (0 <= index && index < args.length) {
                        if (!present[index]) {
                            present[index] = true;
                            extraCount--;
                        }
                    }
                }
            }
            if (!getNonEnumerable) { // avoid adding args which were redefined to non-enumerable
                for (int i = 0; i < present.length; i++) {
                    if (!present[i] && super.has(i, this)) {
                        present[i] = true;
                        extraCount--;
                    }
                }
            }
            if (extraCount != 0) {
                Object[] tmp = new Object[extraCount + ids.length];
                System.arraycopy(ids, 0, tmp, extraCount, ids.length);
                ids = tmp;
                int offset = 0;
                for (int i = 0; i != args.length; ++i) {
                    if (!present[i]) {
                        ids[offset] = Integer.valueOf(i);
                        ++offset;
                    }
                }
                if (offset != extraCount) Kit.codeBug();
            }
        }
        return ids;
    }

    @Override
    public PropertyDescriptor getOwnPropertyDescriptor(Context cx, Object id) {
        if (ScriptRuntime.isSymbol(id) || id instanceof Scriptable) {
            return super.getOwnPropertyDescriptor(cx, id);
        }

        double d = ScriptRuntime.toNumber(id);
        int index = (int) d;
        if (d != index) {
            return super.getOwnPropertyDescriptor(cx, id);
        }
        Object value = arg(index);
        if (value == NOT_FOUND) {
            return super.getOwnPropertyDescriptor(cx, id);
        }
        if (sharedWithActivation(index)) {
            value = getFromActivation(index);
        }
        if (super.has(index, this)) { // the descriptor has been redefined
            PropertyDescriptor desc = super.getOwnPropertyDescriptor(cx, id);
            desc.value = value;
            return desc;
        }
        return buildDataDescriptor(value, EMPTY);
    }

    @Override
    public boolean defineOwnProperty(
            Context cx, Object id, PropertyDescriptor desc, boolean checkValid) {
        super.defineOwnProperty(cx, id, desc, checkValid);
        if (ScriptRuntime.isSymbol(id)) {
            return true;
        }

        double d = ScriptRuntime.toNumber(id);
        int index = (int) d;
        if (d != index) return true;

        Object value = arg(index);
        if (value == NOT_FOUND) return true;

        if (desc.isAccessorDescriptor()) {
            removeArg(index);
            return true;
        }

        Object newValue = desc.value;
        if (newValue == NOT_FOUND) return true;

        replaceArg(index, newValue);

        if (isFalse(desc.writable)) {
            removeArg(index);
        }
        return true;
    }

    static final class ReadonlyArguments extends Arguments {
        private boolean initialized;

        public ReadonlyArguments(Arguments arguments, Context cx) {
            super(arguments.activation, cx);
            initialized = true;
        }

        @Override
        public boolean put(int index, Scriptable start, Object value) {
            if (initialized) {
                return false;
            }
            return super.put(index, start, value);
        }

        @Override
        public boolean put(String name, Scriptable start, Object value) {
            if (initialized) {
                return false;
            }
            return super.put(name, start, value);
        }

        @Override
        public boolean put(Symbol key, Scriptable start, Object value) {
            if (initialized) {
                return false;
            }
            return super.put(key, start, value);
        }

        @Override
        public boolean delete(int index) {
            if (initialized) {
                return false;
            }
            return super.delete(index);
        }

        @Override
        public boolean delete(String name) {
            if (initialized) {
                return false;
            }
            return super.delete(name);
        }

        @Override
        public boolean delete(Symbol key) {
            if (initialized) {
                return false;
            }
            return super.delete(key);
        }
    }
}
