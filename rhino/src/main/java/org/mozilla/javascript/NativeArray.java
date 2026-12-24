/* -*- Mode: java; tab-width: 8; indent-tabs-mode: nil; c-basic-offset: 4 -*-
 *
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/. */

package org.mozilla.javascript;

import static org.mozilla.javascript.ArrayLikeAbstractOperations.getRawElem;
import static org.mozilla.javascript.ClassDescriptor.Builder.alias;
import static org.mozilla.javascript.ClassDescriptor.Destination.CTOR;
import static org.mozilla.javascript.ClassDescriptor.Destination.PROTO;

import java.io.Serial;
import java.util.AbstractList;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.Comparator;
import java.util.ConcurrentModificationException;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.ListIterator;
import java.util.NoSuchElementException;
import java.util.concurrent.atomic.AtomicBoolean;
import org.mozilla.javascript.ArrayLikeAbstractOperations.IterativeOperation;
import org.mozilla.javascript.ArrayLikeAbstractOperations.ReduceOperation;
import org.mozilla.javascript.ClassDescriptor.BuiltInJSCodeExec;
import org.mozilla.javascript.xml.XMLObject;

/**
 * This class implements the Array native object.
 *
 * @author Norris Boyd
 * @author Mike McCabe
 */
public class NativeArray extends ScriptableObject implements List {
    @Serial private static final long serialVersionUID = 7331366857676127338L;

    /*
     * Optimization possibilities and open issues:
     * - Long vs. double schizophrenia. I suspect it might be better
     * to use double throughout.
     *
     * - Functions that need a new Array call "new Array" in the
     * current scope rather than using a hardwired constructor;
     * "Array" could be redefined. It turns out that js calls the
     * equivalent of "new Array" in the current scope, except that it
     * always gets at least an object back, even when Array == null.
     */

    static final long MAX_ARRAY_INDEX = 0xfffffffel;

    private static final Object ARRAY_TAG = "Array";
    private static final String CLASS_NAME = "Array";
    private static final Long NEGATIVE_ONE = Long.valueOf(-1);
    private static final String[] UNSCOPABLES = {
        "at",
        "copyWithin",
        "entries",
        "fill",
        "find",
        "findIndex",
        "findLast",
        "findLastIndex",
        "flat",
        "flatMap",
        "includes",
        "keys",
        "toReversed",
        "toSorted",
        "toSpliced",
        "values"
    };

    private static final ClassDescriptor DESCRIPTOR;
    public static final JSDescriptor<JSFunction> ITERATOR_DESCRIPTOR;
    private static final BuiltInSlot.Descriptor<NativeArray> LENGTH_DESCRIPTOR =
            new BuiltInSlot.Descriptor<>(
                    "length",
                    0,
                    NativeArray::lengthGetter,
                    NativeArray::lengthSetter,
                    NativeArray::lengthAttrSetter,
                    NativeArray::arraySetLength);

    static {
        DESCRIPTOR =
                new ClassDescriptor.Builder(
                                CLASS_NAME,
                                1,
                                NativeArray::jsConstructor,
                                NativeArray::jsConstructor)
                        .withMethod(CTOR, "of", 0, NativeArray::js_of)
                        .withMethod(CTOR, "from", 1, NativeArray::js_from)
                        .withMethod(CTOR, "isArray", 1, NativeArray::js_isArrayMethod)

                        // The following need to appear on the constructor for
                        // historical reasons even though they should not be there
                        // according to the spec.

                        .withMethod(CTOR, "join", 1, forCtor(NativeArray::js_join))
                        .withMethod(CTOR, "reverse", 0, forCtor(NativeArray::js_reverse))
                        .withMethod(CTOR, "sort", 1, forCtor(NativeArray::js_sort))
                        .withMethod(CTOR, "push", 1, forCtor(NativeArray::js_push))
                        .withMethod(CTOR, "pop", 0, forCtor(NativeArray::js_pop))
                        .withMethod(CTOR, "shift", 0, forCtor(NativeArray::js_shift))
                        .withMethod(CTOR, "unshift", 1, forCtor(NativeArray::js_unshift))
                        .withMethod(CTOR, "splice", 2, forCtor(NativeArray::js_splice))
                        .withMethod(CTOR, "concat", 1, forCtor(NativeArray::js_concat))
                        .withMethod(CTOR, "slice", 2, forCtor(NativeArray::js_slice))
                        .withMethod(CTOR, "indexOf", 1, forCtor(NativeArray::js_indexOf))
                        .withMethod(CTOR, "lastIndexOf", 1, forCtor(NativeArray::js_lastIndexOf))
                        .withMethod(CTOR, "every", 1, forCtor(NativeArray::js_every))
                        .withMethod(CTOR, "filter", 1, forCtor(NativeArray::js_filter))
                        .withMethod(CTOR, "forEach", 1, forCtor(NativeArray::js_forEach))
                        .withMethod(CTOR, "map", 1, forCtor(NativeArray::js_map))
                        .withMethod(CTOR, "some", 1, forCtor(NativeArray::js_some))
                        .withMethod(CTOR, "find", 1, forCtor(NativeArray::js_find))
                        .withMethod(CTOR, "findIndex", 1, forCtor(NativeArray::js_findIndex))
                        .withMethod(CTOR, "findLast", 1, forCtor(NativeArray::js_findLast))
                        .withMethod(
                                CTOR, "findLastIndex", 1, forCtor(NativeArray::js_findLastIndex))
                        .withMethod(CTOR, "reduce", 1, forCtor(NativeArray::js_reduce))
                        .withMethod(CTOR, "reduceRight", 1, forCtor(NativeArray::js_reduceRight))

                        // The following are all on the prototype in accordance with the spec.

                        .withMethod(PROTO, "toString", 0, NativeArray::js_toString)
                        .withMethod(PROTO, "toLocaleString", 0, NativeArray::js_toLocaleString)
                        .withMethod(PROTO, "toSource", 0, NativeArray::js_toSource)
                        .withMethod(PROTO, "join", 1, NativeArray::js_join)
                        .withMethod(PROTO, "reverse", 0, NativeArray::js_reverse)
                        .withMethod(PROTO, "sort", 1, NativeArray::js_sort)
                        .withMethod(PROTO, "push", 1, NativeArray::js_push)
                        .withMethod(PROTO, "pop", 0, NativeArray::js_pop)
                        .withMethod(PROTO, "shift", 0, NativeArray::js_shift)
                        .withMethod(PROTO, "unshift", 1, NativeArray::js_unshift)
                        .withMethod(PROTO, "splice", 2, NativeArray::js_splice)
                        .withMethod(PROTO, "concat", 1, NativeArray::js_concat)
                        .withMethod(PROTO, "slice", 2, NativeArray::js_slice)
                        .withMethod(PROTO, "indexOf", 1, NativeArray::js_indexOf)
                        .withMethod(PROTO, "lastIndexOf", 1, NativeArray::js_lastIndexOf)
                        .withMethod(PROTO, "includes", 1, NativeArray::js_includes)
                        .withMethod(PROTO, "fill", 1, NativeArray::js_fill)
                        .withMethod(PROTO, "copyWithin", 2, NativeArray::js_copyWithin)
                        .withMethod(PROTO, "at", 1, NativeArray::js_at)
                        .withMethod(PROTO, "flat", 0, NativeArray::js_flat)
                        .withMethod(PROTO, "flatMap", 1, NativeArray::js_flatMap)
                        .withMethod(PROTO, "every", 1, NativeArray::js_every)
                        .withMethod(PROTO, "filter", 1, NativeArray::js_filter)
                        .withMethod(PROTO, "forEach", 1, NativeArray::js_forEach)
                        .withMethod(PROTO, "map", 1, NativeArray::js_map)
                        .withMethod(PROTO, "some", 1, NativeArray::js_some)
                        .withMethod(PROTO, "find", 1, NativeArray::js_find)
                        .withMethod(PROTO, "findIndex", 1, NativeArray::js_findIndex)
                        .withMethod(PROTO, "findLast", 1, NativeArray::js_findLast)
                        .withMethod(PROTO, "findLastIndex", 1, NativeArray::js_findLastIndex)
                        .withMethod(PROTO, "reduce", 1, NativeArray::js_reduce)
                        .withMethod(PROTO, "reduceRight", 1, NativeArray::js_reduceRight)
                        .withMethod(PROTO, "keys", 0, NativeArray::js_keys)
                        .withMethod(PROTO, "entries", 0, NativeArray::js_entries)
                        .withMethod(PROTO, "values", 0, NativeArray::js_values)
                        .withMethod(PROTO, "toReversed", 0, NativeArray::js_toReversed)
                        .withMethod(PROTO, "toSorted", 1, NativeArray::js_toSorted)
                        .withMethod(PROTO, "toSpliced", 2, NativeArray::js_toSpliced)
                        .withMethod(PROTO, "with", 2, NativeArray::js_with)
                        .withProp(PROTO, SymbolKey.ITERATOR, alias("values", DONTENUM))
                        .withProp(CTOR, SymbolKey.SPECIES, ScriptRuntimeES6::symbolSpecies)
                        .withProp(PROTO, SymbolKey.UNSCOPABLES, NativeArray::makeUnscopables)
                        .build();
        ITERATOR_DESCRIPTOR = DESCRIPTOR.findProtoDesc(SymbolKey.ITERATOR);
    }

    private static BuiltInJSCodeExec<JSFunction> forCtor(BuiltInJSCodeExec<JSFunction> code) {
        return (cx, f, nt, s, thisObj, args) -> {
            var realThis = ScriptRuntime.toObject(cx, f.getDeclarationScope(), args[0]);
            var realArgs = Arrays.copyOfRange(args, 1, args.length);
            return code.execute(cx, f, nt, s, realThis, realArgs);
        };
    }

    static void init(Context cx, VarScope scope, boolean sealed) {
        DESCRIPTOR.buildConstructor(cx, scope, new NativeArray(0), sealed);
    }

    static int getMaximumInitialCapacity() {
        return maximumInitialCapacity;
    }

    static void setMaximumInitialCapacity(int maximumInitialCapacity) {
        NativeArray.maximumInitialCapacity = maximumInitialCapacity;
    }

    public NativeArray(long lengthArg) {
        denseOnly = lengthArg <= maximumInitialCapacity;
        if (denseOnly) {
            int intLength = (int) lengthArg;
            if (intLength < DEFAULT_INITIAL_CAPACITY) intLength = DEFAULT_INITIAL_CAPACITY;
            dense = new Object[intLength];
            Arrays.fill(dense, Scriptable.NOT_FOUND);
        }
        length = lengthArg;
        createLengthProp();
    }

    public NativeArray(Object[] array) {
        denseOnly = true;
        dense = array;
        length = array.length;
        createLengthProp();
    }

    @Override
    public String getClassName() {
        return "Array";
    }

    @Override
    public void setPrototype(Scriptable p) {
        super.setPrototype(p);
        if (!(p instanceof NativeArray)) {
            setDenseOnly(false);
        }
    }

    private static DescriptorInfo makeUnscopables(
            Context cx, VarScope scope, ScriptableObject obj) {
        NativeObject res;

        res = (NativeObject) cx.newObject(scope);

        var desc = ScriptableObject.buildDataDescriptor(true, EMPTY);
        for (var k : UNSCOPABLES) {
            res.defineOwnProperty(cx, k, desc);
        }
        res.setPrototype(null); // unscopables don't have any prototype
        return new DescriptorInfo(res, DONTENUM | READONLY, true);
    }

    @Override
    public Object get(int index, Scriptable start) {
        var slot = denseOnly ? null : getMap().query(null, index);
        if (!denseOnly && slot != null && slot.isSetterSlot()) return slot.getValue(start);
        if (dense != null && 0 <= index && index < dense.length) return dense[index];
        return slot == null ? NOT_FOUND : slot.getValue(start);
    }

    @Override
    public boolean has(int index, Scriptable start) {
        var slot = denseOnly ? null : getMap().query(null, index);
        if (slot != null) {
            return true;
        }
        if (dense != null && 0 <= index && index < dense.length) return dense[index] != NOT_FOUND;
        return false;
    }

    private static long toArrayIndex(Object id) {
        if (id instanceof String) {
            return toArrayIndex((String) id);
        } else if (id instanceof Number) {
            return toArrayIndex(((Number) id).doubleValue());
        }
        return -1;
    }

    // if id is an array index (ECMA 15.4.0), return the number,
    // otherwise return -1L
    private static long toArrayIndex(String id) {
        long index = toArrayIndex(ScriptRuntime.toNumber(id));
        // Assume that ScriptRuntime.toString(index) is the same
        // as java.lang.Long.toString(index) for long
        if (Long.toString(index).equals(id)) {
            return index;
        }
        return -1;
    }

    private static long toArrayIndex(double d) {
        if (!Double.isNaN(d)) {
            long index = ScriptRuntime.toUint32(d);
            if (index == d && index != 4294967295L) {
                return index;
            }
        }
        return -1;
    }

    private static int toDenseIndex(Object id) {
        long index = toArrayIndex(id);
        return 0 <= index && index < Integer.MAX_VALUE ? (int) index : -1;
    }

    @Override
    public void put(String id, Scriptable start, Object value) {
        if (start == this) {
            long index = toArrayIndex(id);
            if (index >= length && checkIndexBeyondLength(index, false)) {
                return;
            }
        }
        super.put(id, start, value);
        if (start == this) {
            // If the object is sealed, super will throw exception
            long index = toArrayIndex(id);
            if (index >= length && isLengthWritable()) {
                length = index + 1;
                modCount++;
                denseOnly = false;
            }
        }
    }

    /**
     * Implements the {@code [[DefineOwnProperty]]} behaviour of array exotic objects for an index
     * that is not less than the current {@code length}: the operation fails when the object is not
     * extensible or when {@code length} is not writable. Per {@code [[Set]]} such an assignment is
     * silently ignored in sloppy mode and throws a {@code TypeError} in strict mode, while a caller
     * that performs validity checks ({@code Object.defineProperty}) always expects a failure to be
     * reported by throwing. Returns true when the caller must not proceed with the assignment.
     */
    private boolean checkIndexBeyondLength(long index, boolean throwOnFailure) {
        if (index < length) {
            return false;
        }
        if (isLengthWritable() && isExtensible()) {
            return false;
        }
        if (throwOnFailure || Context.isCurrentContextStrict()) {
            if (!isExtensible()) {
                throw ScriptRuntime.typeErrorById("msg.not.extensible");
            }
            throw ScriptRuntime.typeErrorById("msg.change.value.with.writable.false", "length");
        }
        return true;
    }

    private boolean ensureCapacity(int capacity) {
        if (capacity > dense.length) {
            if (capacity > MAX_PRE_GROW_SIZE) {
                denseOnly = false;
                return false;
            }
            capacity = Math.max(capacity, (int) (dense.length * GROW_FACTOR));
            Object[] newDense = new Object[capacity];
            System.arraycopy(dense, 0, newDense, 0, dense.length);
            Arrays.fill(newDense, dense.length, newDense.length, Scriptable.NOT_FOUND);
            dense = newDense;
        }
        return true;
    }

    @Override
    public void put(int index, Scriptable start, Object value) {
        if (start == this
                && 0 <= index
                && this.length <= index
                && checkIndexBeyondLength(index, false)) {
            return;
        }
        var slot = denseOnly ? null : getMap().query(null, index);
        if (start == this
                && !isSealed()
                && dense != null
                && 0 <= index
                && (denseOnly || (slot == null || !slot.isSetterSlot()))) {
            if (!isExtensible() && this.length <= index) {
                return;
            } else if (index < dense.length) {
                dense[index] = value;
                if (this.length <= index) {
                    this.length = (long) index + 1;
                    this.modCount++;
                }
                return;
            } else if (denseOnly
                    && index < dense.length * GROW_FACTOR
                    && ensureCapacity(index + 1)) {
                dense[index] = value;
                this.length = (long) index + 1;
                this.modCount++;
                return;
            } else {
                denseOnly = false;
            }
        }
        super.put(index, start, value);
        if (start == this && (lengthAttr & READONLY) == 0) {
            // only set the array length if given an array index (ECMA 15.4.0)
            if (this.length <= index) {
                // avoid overflowing index!
                this.length = (long) index + 1;
                this.modCount++;
            }
        }
    }

    @Override
    public boolean delete(int index) {
        var slot = denseOnly ? null : getMap().query(null, index);
        if (dense != null
                && 0 <= index
                && index < dense.length
                && !isSealed()
                && (denseOnly || (slot == null || !slot.isSetterSlot()))) {
            dense[index] = NOT_FOUND;
            return true;
        } else {
            return super.delete(index);
        }
    }

    public void deleteInternal(CompoundOperationMap<Scriptable> compoundOp, String id) {
        compoundOp.compute(this, id, 0, ScriptableObject::checkSlotRemoval);
    }

    public boolean deleteInternal(CompoundOperationMap<Scriptable> compoundOp, int index) {
        var slot = denseOnly ? null : compoundOp.query(null, index);
        if (dense != null
                && 0 <= index
                && index < dense.length
                && !isSealed()
                && (denseOnly || (slot == null || !slot.isSetterSlot()))) {
            dense[index] = NOT_FOUND;
            return true;
        } else {
            return null
                    == compoundOp.compute(this, null, index, ScriptableObject::checkSlotRemoval);
        }
    }

    @Override
    public Object[] getIds(
            CompoundOperationMap<Scriptable> map, boolean nonEnumerable, boolean getSymbols) {
        Object[] superIds = super.getIds(map, nonEnumerable, getSymbols);
        if (dense == null) {
            return superIds;
        }
        int N = dense.length;
        long currentLength = length;
        if (N > currentLength) {
            N = (int) currentLength;
        }
        if (N == 0) {
            return superIds;
        }
        int superLength = superIds.length;
        Object[] ids = new Object[N + superLength];

        int presentCount = 0;
        for (int i = 0; i != N; ++i) {
            // Replace existing elements by their indexes
            if (dense[i] != NOT_FOUND) {
                ids[presentCount] = Integer.valueOf(i);
                ++presentCount;
            }
        }
        if (presentCount != N) {
            // dense contains deleted elems, need to shrink the result
            Object[] tmp = new Object[presentCount + superLength];
            System.arraycopy(ids, 0, tmp, 0, presentCount);
            ids = tmp;
        }
        System.arraycopy(superIds, 0, ids, presentCount, superLength);
        return ids;
    }

    public List<Integer> getIndexIds() {
        Object[] ids = getIds();
        List<Integer> indices = new ArrayList<>(ids.length);
        for (Object id : ids) {
            int int32Id = ScriptRuntime.toInt32(id);
            if (int32Id >= 0
                    && ScriptRuntime.toString(int32Id).equals(ScriptRuntime.toString(id))) {
                indices.add(Integer.valueOf(int32Id));
            }
        }
        return indices;
    }

    private DescriptorInfo defaultIndexPropertyDescriptor(Object value) {
        return new DescriptorInfo(true, true, true, NOT_FOUND, NOT_FOUND, value);
    }

    @Override
    public int getAttributes(int index) {
        if (dense != null && index >= 0 && index < dense.length && dense[index] != NOT_FOUND) {
            return EMPTY;
        }
        return super.getAttributes(index);
    }

    @Override
    protected DescriptorInfo getOwnPropertyDescriptor(Context cx, Object id) {
        if (dense != null) {
            int index = toDenseIndex(id);
            if (0 <= index && index < dense.length && dense[index] != NOT_FOUND) {
                Object value = dense[index];
                return defaultIndexPropertyDescriptor(value);
            }
        }
        return super.getOwnPropertyDescriptor(cx, id);
    }

    @Override
    protected boolean defineOwnProperty(
            Context cx, Object id, DescriptorInfo desc, boolean checkValid) {
        long index = toArrayIndex(id);
        if (index >= length && checkIndexBeyondLength(index, checkValid)) {
            return false;
        }

        if (index != -1 && dense != null) {
            Object[] values = dense;
            dense = null;
            denseOnly = false;
            for (int i = 0; i < values.length; i++) {
                if (values[i] != NOT_FOUND) {
                    if (!isExtensible()) {
                        // Force creating a slot, before calling .put(...) on the next line, which
                        // would otherwise fail on a array on which preventExtensions() has been
                        // called
                        setAttributes(i, 0);
                    }
                    put(i, this, values[i]);
                }
            }
        }

        boolean defined = super.defineOwnProperty(cx, id, desc, checkValid);

        if (defined && index >= length) {
            // The array exotic [[DefineOwnProperty]] only raises "length" after the new
            // element has been defined successfully.
            length = index + 1;
            modCount++;
        }

        if ("length".equals(id)) {
            lengthAttr =
                    getAttributes("length"); // Update cached attributes value for length property
        }
        return defined;
    }

    /** See ECMA 15.4.1,2 */
    static Scriptable jsConstructor(
            Context cx, JSFunction f, Object nt, VarScope s, Object thisObj, Object[] args) {
        NativeArray res;
        if (args.length == 0) {
            res = new NativeArray(0);
        } else {
            Object arg0 = args[0];
            if (args.length > 1 || !(arg0 instanceof Number)) {
                res = new NativeArray(args);
            } else {
                long len = ScriptRuntime.toUint32(arg0);
                if (len != ((Number) arg0).doubleValue()) {
                    String msg = ScriptRuntime.getMessageById("msg.arraylength.bad");
                    throw ScriptRuntime.rangeError(msg);
                }
                res = new NativeArray(len);
            }
        }

        ScriptRuntime.setBuiltinProtoAndParent(res, f, nt, s, TopLevel.Builtins.Array);

        return res;
    }

    private void createLengthProp() {
        ScriptableObject.defineBuiltInProperty(this, DONTENUM | PERMANENT, LENGTH_DESCRIPTOR);
    }

    private static Object lengthGetter(NativeArray array, Scriptable start) {
        return ScriptRuntime.wrapNumber((double) array.length);
    }

    private static boolean lengthSetter(
            NativeArray builtIn,
            Object value,
            Scriptable owner,
            Scriptable start,
            boolean isThrow) {
        double d = ScriptRuntime.toNumber(value);
        try (var map = builtIn.startCompoundOp(true)) {
            builtIn.setLength(map, d, isThrow);
        }
        return true;
    }

    private static void lengthAttrSetter(NativeArray builtIn, int attrs) {
        builtIn.lengthAttr = attrs;
    }

    private static Slot<Scriptable> lengthDescSetValue(
            ScriptableObject owner,
            DescriptorInfo info,
            Object key,
            Slot<Scriptable> existing,
            CompoundOperationMap<Scriptable> map,
            Slot<Scriptable> slot,
            AtomicBoolean booleanResult) {
        booleanResult.set(((NativeArray) owner).setLength(map, (Double) info.value));
        return slot;
    }

    protected static boolean arraySetLength(
            NativeArray builtIn,
            BuiltInSlot<NativeArray> current,
            Object id,
            DescriptorInfo info,
            boolean checkValid,
            Object key,
            int index) {
        PropDescValueSetter descSetter = NativeArray::lengthDescSetValue;
        // 10.2.4.2 Step 1.
        Object value = info.value;

        if (value == NOT_FOUND) {
            try (var map = builtIn.startCompoundOp(true)) {
                return ScriptableObject.defineOrdinaryProperty(
                        (o, i, k, e, m, s, br) -> {
                            br.set(true);
                            return s;
                        },
                        builtIn,
                        map,
                        id,
                        info,
                        checkValid,
                        key,
                        index);
            }
        }

        // 10.2.4.2 Steps 2 - 6
        long newLength = checkLength(value);
        info.value = (double) newLength;

        Object writable = info.writable;
        // 10.2.4.2 9 is true by definition

        try (var map = builtIn.startCompoundOp(true)) {
            // 10.2.4.2 10-11
            if (newLength >= builtIn.length) {
                return ScriptableObject.defineOrdinaryProperty(
                        descSetter, builtIn, map, id, info, checkValid, key, index);
            }

            boolean currentWritable = ((current.getAttributes() & READONLY) == 0);
            if (!currentWritable) {
                throw ScriptRuntime.typeErrorById("msg.change.value.with.writable.false", id);
            }
            boolean newWritable = true;
            if (writable != NOT_FOUND) {
                newWritable = isTrue(writable);
                info.writable = true;
            }

            // The standard set path that will be done by this call will
            // clear any elements as required.
            if (ScriptableObject.defineOrdinaryProperty(
                    descSetter, builtIn, map, id, info, checkValid, key, index)) {
                var currentAttrs = current.getAttributes();
                var newAttrs = newWritable ? (currentAttrs & ~READONLY) : (currentAttrs | READONLY);
                current.setAttributes(newAttrs);
                return true;
            }
        }
        return false;
    }

    private static Scriptable callConstructorOrCreateArray(
            Context cx, JSFunction f, VarScope s, Object arg, long length, boolean lengthAlways) {
        Scriptable result = null;

        if (arg instanceof Constructable) {
            try {
                final Object[] args =
                        (lengthAlways || (length > 0))
                                ? new Object[] {Long.valueOf(length)}
                                : ScriptRuntime.emptyArgs;
                result = ((Constructable) arg).construct(cx, s, args);
            } catch (EcmaError ee) {
                if (!"TypeError".equals(ee.getName())) {
                    throw ee;
                }
                // If we get here then it is likely that the function we called is not really
                // a constructor. Unfortunately there's no better way to tell in Rhino right now.
            }
        }

        if (result == null) {
            // "length" below is really a hint so don't worry if it's really large
            result = cx.newArray(s, (length > Integer.MAX_VALUE) ? 0 : (int) length);
        }

        return result;
    }

    private static Object js_from(
            Context cx, JSFunction f, Object nt, VarScope s, Object thisObj, Object[] args) {
        final Scriptable items =
                ScriptRuntime.toObject(s, (args.length >= 1) ? args[0] : Undefined.instance);
        Object mapArg = (args.length >= 2) ? args[1] : Undefined.instance;
        Object thisArg = null;
        final boolean mapping = !Undefined.isUndefined(mapArg);
        Function mapFn = null;

        if (mapping) {
            if (!(mapArg instanceof Function)) {
                throw ScriptRuntime.typeErrorById("msg.map.function.not");
            }
            mapFn = (Function) mapArg;

            Object callThisArg = args.length >= 3 ? args[2] : Undefined.SCRIPTABLE_UNDEFINED;
            thisArg = ScriptRuntime.getThisForScope(mapFn.getDeclarationScope(), callThisArg);
        }

        Object iteratorProp = ScriptableObject.getProperty(items, SymbolKey.ITERATOR);
        if ((iteratorProp != Scriptable.NOT_FOUND) && !Undefined.isUndefined(iteratorProp)) {
            final Object iterator = ScriptRuntime.callIterator(items, cx, s);
            if (!Undefined.isUndefined(iterator)) {
                final Scriptable result = callConstructorOrCreateArray(cx, f, s, thisObj, 0, false);
                long k = 0;
                try (IteratorLikeIterable it = new IteratorLikeIterable(cx, s, iterator)) {
                    for (Object temp : it) {
                        if (mapping) {
                            temp = mapFn.call(cx, s, thisArg, new Object[] {temp, Long.valueOf(k)});
                        }
                        ArrayLikeAbstractOperations.defineElem(cx, result, k, temp);
                        k++;
                    }
                }
                setLengthProperty(cx, result, k);
                return result;
            }
        }

        final long length = getLengthProperty(cx, items);
        final Scriptable result = callConstructorOrCreateArray(cx, f, s, thisObj, length, true);
        for (long k = 0; k < length; k++) {
            Object temp = getElem(cx, items, k);
            if (mapping) {
                temp = mapFn.call(cx, s, thisArg, new Object[] {temp, Long.valueOf(k)});
            }
            ArrayLikeAbstractOperations.defineElem(cx, result, k, temp);
        }

        setLengthProperty(cx, result, length);
        return result;
    }

    private static Object js_of(
            Context cx, JSFunction f, Object nt, VarScope s, Object thisObj, Object[] args) {
        final Scriptable result =
                callConstructorOrCreateArray(cx, f, s, thisObj, args.length, true);

        if (cx.getLanguageVersion() >= Context.VERSION_ES6 && result instanceof ScriptableObject) {
            var desc = ScriptableObject.buildDataDescriptor(null, EMPTY);
            for (int i = 0; i < args.length; i++) {
                desc.value = args[i];
                ((ScriptableObject) result).defineOwnProperty(cx, i, desc);
            }
        } else {
            for (int i = 0; i < args.length; i++) {
                ArrayLikeAbstractOperations.defineElem(cx, result, i, args[i]);
            }
        }
        setLengthProperty(cx, result, args.length);

        return result;
    }

    public long getLength() {
        return length;
    }

    /**
     * @deprecated Use {@link #getLength()} instead.
     */
    @Deprecated
    public long jsGet_length() {
        return getLength();
    }

    /**
     * Change the value of the internal flag that determines whether all storage is handed by a
     * dense backing array rather than an associative store.
     *
     * @param denseOnly new value for denseOnly flag
     * @throws IllegalArgumentException if an attempt is made to enable denseOnly after it was
     *     disabled; NativeArray code is not written to handle switching back to a dense
     *     representation
     */
    void setDenseOnly(boolean denseOnly) {
        if (denseOnly && !this.denseOnly) throw new IllegalArgumentException();
        this.denseOnly = denseOnly;
    }

    boolean getDenseOnly() {
        return denseOnly;
    }

    /** Returns true if the "length" property of this array is currently writable. */
    private boolean isLengthWritable() {
        return (lengthAttr & READONLY) == 0;
    }

    /**
     * Returns true if the dense storage holds an own element at {@code index}. Such an element is
     * an ordinary, writable data property and shadows the prototype chain for both [[Get]] and
     * [[Set]], so touching it directly cannot run any user code.
     */
    private boolean hasOwnDenseElement(long index) {
        return index >= 0
                && index < length
                && index < dense.length
                && dense[(int) index] != NOT_FOUND;
    }

    /**
     * Returns true if some object in this array's prototype chain might have an own property at
     * {@code index}. This is the HasProperty step of the ordinary [[Get]]/[[Set]] for an index that
     * is not an own element. Prototypes that are not {@link ScriptableObject}s (a Java object, a
     * Delegator) are always consulted, since there is no cheap way to rule them out.
     */
    private boolean prototypeHasIndex(long index) {
        if (index < 0 || index > Integer.MAX_VALUE) {
            return true;
        }
        int i = (int) index;
        for (Scriptable proto = getPrototype(); proto != null; proto = proto.getPrototype()) {
            if (proto instanceof ScriptableObject) {
                // Cheap and monotonic: skip the slot map lookup for objects that never had an
                // indexed property, which is the common case for e.g. the real Array.prototype.
                ScriptableObject so = (ScriptableObject) proto;
                if (!so.mayHaveIndexedProperties()) {
                    continue;
                }
            }
            if (proto.has(i, this)) {
                return true;
            }
        }
        return false;
    }

    /**
     * Returns true if reading or writing any index in {@code [from, to]} directly in the dense
     * storage could differ from the ordinary [[Get]]/[[Set]].
     *
     * <p>An own element behaves identically, so an all-own range never consults the prototype chain
     * and costs one array read per index. For a hole those operations continue on the prototype
     * chain, where a getter or setter would run (and may, for instance, make "length" non-writable
     * or freeze the array) and where a non-writable data property would veto the write. A dense
     * fast path that skipped such a property would not just miss the accessor: it would also go on
     * to modify an array whose "length" the spec says is not writable by then.
     */
    private boolean prototypeMayIntercept(long index) {
        return !hasOwnDenseElement(index)
                && !prototypeChainCannotShadowIndex()
                && prototypeHasIndex(index);
    }

    /**
     * Returns true if {@code [from, to]} contains a hole that the prototype chain defines. The
     * range is first scanned for a hole, which is a plain array read, and only then is the
     * prototype chain consulted; an all-own range therefore never touches it.
     */
    private boolean holeInPrototypeShadowRange(long from, long to) {
        if (from > to || prototypeChainCannotShadowIndex()) {
            return false;
        }
        for (long i = Math.max(from, 0); i <= to; i++) {
            if (!hasOwnDenseElement(i) && prototypeHasIndex(i)) {
                return true;
            }
        }
        return false;
    }

    /**
     * True when no object in the prototype chain can provide an indexed property, so no hole in any
     * range can be intercepted by it. This is the ordinary case for a real array and costs a walk
     * of the prototype chain that is a couple of array loads deep.
     */
    private boolean prototypeChainCannotShadowIndex() {
        for (Scriptable proto = getPrototype(); proto != null; proto = proto.getPrototype()) {
            if (!(proto instanceof ScriptableObject)
                    || ((ScriptableObject) proto).mayHaveIndexedProperties()) {
                return false;
            }
        }
        return true;
    }

    private boolean setLength(CompoundOperationMap<Scriptable> compoundOp, double d) {
        return setLength(compoundOp, d, false);
    }

    private boolean setLength(
            CompoundOperationMap<Scriptable> compoundOp, double d, boolean isThrow) {
        /* XXX do we satisfy this?
         * 15.4.5.1 [[Put]](P, V):
         * 1. Call the [[CanPut]] method of A with name P.
         * 2. If Result(1) is false, return.
         * ?
         */
        long longVal = ScriptRuntime.toUint32(d);

        if (longVal != d) {
            String msg = ScriptRuntime.getMessageById("msg.arraylength.bad");
            throw ScriptRuntime.rangeError(msg);
        }

        if (longVal == length) {
            return true;
        }

        if ((lengthAttr & READONLY) != 0) {
            return false;
        }

        if (denseOnly) {
            if (longVal < length) {
                // downcast okay because denseOnly
                Arrays.fill(dense, (int) longVal, dense.length, NOT_FOUND);
                length = longVal;
                modCount++;
                return true;
            } else if (longVal < MAX_PRE_GROW_SIZE
                    && longVal < (length * GROW_FACTOR)
                    && ensureCapacity((int) longVal)) {
                length = longVal;
                modCount++;
                return true;
            } else {
                denseOnly = false;
            }
        }
        long failedIndex = -1;
        if (longVal < length) {
            // remove all properties between longVal and length, in descending order, stopping at
            // the first one which cannot be deleted
            if (length - longVal > 0x1000) {
                // assume that the representation is sparse
                Object[] e = getIds(compoundOp, false, false); // will only find in object itself
                long[] indices = new long[e.length];
                int count = 0;
                for (Object id : e) {
                    long index = toArrayIndex(id);
                    if (index >= longVal) {
                        indices[count++] = index;
                    }
                }
                // Sort the indices we found which need to be removed.
                Arrays.sort(indices, 0, count);
                for (int i = count - 1; i >= 0; i--) {
                    if (!deleteElem(compoundOp, this, indices[i])) {
                        failedIndex = indices[i];
                        break;
                    }
                }
            } else {
                // assume a dense representation
                for (long i = length - 1; i >= longVal; i--) {
                    if (!deleteElem(compoundOp, this, i)) {
                        failedIndex = i;
                        break;
                    }
                }
            }
        }
        if (failedIndex >= 0) {
            longVal = failedIndex + 1;
        }
        length = longVal;
        modCount++;
        if (failedIndex >= 0) {
            if (isThrow) {
                throw ScriptRuntime.typeErrorById(
                        "msg.delete.property.with.configurable.false", Long.toString(failedIndex));
            }
            return false;
        }
        return true;
    }

    private static long checkLength(Object val) {
        double d = ScriptRuntime.toNumber(val);
        long longVal = ScriptRuntime.toUint32(val);
        if (longVal != d) {
            String msg = ScriptRuntime.getMessageById("msg.arraylength.bad");
            throw ScriptRuntime.rangeError(msg);
        }
        return longVal;
    }

    /* Support for generic Array-ish objects.  Most of the Array
     * functions try to be generic; anything that has a length
     * property is assumed to be an array.
     * getLengthProperty returns 0 if obj does not have the length property
     * or its value is not convertible to a number.
     */
    public static long getLengthProperty(Context cx, Scriptable obj) {
        // These will give numeric lengths within Uint32 range.
        if (obj instanceof NativeString) {
            return ((NativeString) obj).getLength();
        }
        if (obj instanceof NativeArray) {
            return ((NativeArray) obj).getLength();
        }
        if (obj instanceof XMLObject) {
            Callable lengthFunc = (Callable) obj.get("length", obj);
            return ((Number)
                            lengthFunc.call(cx, obj.getParentScope(), obj, ScriptRuntime.emptyArgs))
                    .longValue();
        }

        Object len = ScriptableObject.getProperty(obj, "length");
        if (len == Scriptable.NOT_FOUND) {
            // toUint32(undefined) == 0
            return 0;
        }

        double doubleLen = ScriptRuntime.toNumber(len);

        // ToLength
        if (doubleLen > NativeNumber.MAX_SAFE_INTEGER) {
            return (long) NativeNumber.MAX_SAFE_INTEGER;
        }
        if (doubleLen < 0) {
            return 0;
        }
        return (long) doubleLen;
    }

    private static Object setLengthProperty(Context cx, Scriptable target, long length) {
        Object len = ScriptRuntime.wrapNumber((double) length);
        // Set(O, "length", len, true): a failed write throws in non-strict code too
        boolean previousStrictness = cx.isStrictMode();
        cx.setIsStrictMode(true);
        try {
            ScriptableObject.putProperty(target, "length", len);
        } finally {
            cx.setIsStrictMode(previousStrictness);
        }
        return len;
    }

    /* Utility functions to encapsulate index > Integer.MAX_VALUE
     * handling.  Also avoids unnecessary object creation that would
     * be necessary to use the general ScriptRuntime.get/setElem
     * functions... though this is probably premature optimization.
     */
    /* Implements DeletePropertyOrThrow, which the array builtins use regardless of the caller's strictness. */
    private static void deleteElem(Scriptable target, long index) {
        int i = (int) index;
        boolean deleted;
        String id = null;
        if (i == index) {
            deleted = target.delete(i);
        } else {
            id = Long.toString(index);
            deleted = target.delete(id);
        }
        if (!deleted) {
            throw ScriptRuntime.typeErrorById(
                    "msg.delete.property.with.configurable.false",
                    id == null ? Integer.toString(i) : id);
        }
    }

    /* This version explicitly checks whether the target is  sealed. The other implementation which does not take a compound op does not do so explicitly, but it does rely on the underlying `delete` implementation doing that check. */
    private static boolean deleteElem(
            CompoundOperationMap<Scriptable> compoundOp, NativeArray target, long index) {
        int i = (int) index;
        if (i == index) {
            checkNotSealed(target, null, i);
            return target.deleteInternal(compoundOp, i);
        } else {
            var strIndex = Long.toString(index);
            checkNotSealed(target, strIndex, 0);
            return null
                    == compoundOp.compute(target, strIndex, 0, ScriptableObject::checkSlotRemoval);
        }
    }

    static Object getElem(Context cx, Scriptable target, long index) {
        Object elem = getRawElem(target, index);
        return (elem != Scriptable.NOT_FOUND ? elem : Undefined.instance);
    }

    private static void defineElemOrThrow(Context cx, Scriptable target, long index, Object value) {
        if (index > NativeNumber.MAX_SAFE_INTEGER) {
            throw ScriptRuntime.typeErrorById("msg.arraylength.too.big", String.valueOf(index));
        } else {
            ArrayLikeAbstractOperations.defineElem(cx, target, index, value);
        }
    }

    private static void setElem(Context cx, Scriptable target, long index, Object value) {
        if (index > Integer.MAX_VALUE) {
            String id = Long.toString(index);
            ScriptableObject.putProperty(target, id, value);
        } else {
            ScriptableObject.putProperty(target, (int) index, value);
        }
    }

    // Similar as setElem(), but triggers deleteElem() if value is NOT_FOUND
    private static void setRawElem(Context cx, Object target, long index, Object value) {
        if (value == NOT_FOUND) {
            deleteElem((Scriptable) target, index);
        } else {
            setElem(cx, (Scriptable) target, index, value);
        }
    }

    private static String js_toString(
            Context cx, JSFunction f, Object nt, VarScope s, Object thisObj, Object[] args) {
        return toStringHelper(cx, f, nt, s, thisObj, false, false);
    }

    private static String js_toLocaleString(
            Context cx, JSFunction f, Object nt, VarScope s, Object thisObj, Object[] args) {
        return toStringHelper(cx, f, nt, s, thisObj, false, true);
    }

    private static String js_toSource(
            Context cx, JSFunction f, Object nt, VarScope s, Object thisObj, Object[] args) {
        return toStringHelper(cx, f, nt, s, thisObj, true, false);
    }

    private static String toStringHelper(
            Context cx,
            JSFunction f,
            Object nt,
            VarScope s,
            Object thisObj,
            boolean toSource,
            boolean toLocale) {
        Scriptable o = ScriptRuntime.toObject(cx, f.getDeclarationScope(), thisObj);

        /* It's probably redundant to handle long lengths in this
         * function; StringBuilders are limited to 2^31 in java.
         */
        long length = getLengthProperty(cx, o);

        StringBuilder result = new StringBuilder(256);

        // whether to return '4,unquoted,5' or '[4, "quoted", 5]'
        String separator;

        if (toSource) {
            result.append('[');
            separator = ", ";
        } else {
            separator = ",";
        }

        boolean haslast = false;
        long i = 0;

        boolean toplevel, iterating;
        if (cx.iterating == null) {
            toplevel = true;
            iterating = false;
            cx.iterating = new HashSet<Object>();
        } else {
            toplevel = false;
            iterating = cx.iterating.contains(o);
        }

        // Make sure cx.iterating is set to null when done
        // so we don't leak memory
        try {
            if (!iterating) {
                // stop recursion
                cx.iterating.add(o);

                // make toSource print null and undefined values in recent versions
                boolean skipUndefinedAndNull =
                        !toSource || cx.getLanguageVersion() < Context.VERSION_1_5;
                for (i = 0; i < length; i++) {
                    if (i > 0) result.append(separator);
                    Object elem = getRawElem(o, i);
                    if (elem == NOT_FOUND
                            || (skipUndefinedAndNull
                                    && (elem == null || elem == Undefined.instance))) {
                        haslast = false;
                        continue;
                    }
                    haslast = true;

                    if (toSource) {
                        result.append(ScriptRuntime.uneval(cx, s, elem));

                    } else if (elem instanceof String) {
                        result.append((String) elem);

                    } else {
                        if (toLocale) {
                            var fun = ScriptRuntime.getPropAndThis(elem, "toLocaleString", cx, s);
                            elem = fun.call(cx, s, ScriptRuntime.emptyArgs);
                        }
                        result.append(ScriptRuntime.toString(elem));
                    }
                }

                // processing of thisObj done, remove it from the recursion detector
                // to allow thisObj to be again in the array later on
                cx.iterating.remove(o);
            }
        } finally {
            if (toplevel) {
                cx.iterating = null;
            }
        }

        if (toSource) {
            // for [,,].length behavior; we want toString to be symmetric.
            if (!haslast && i > 0) result.append(", ]");
            else result.append(']');
        }
        return result.toString();
    }

    /** See ECMA 15.4.4.3 */
    private static String js_join(
            Context cx, JSFunction f, Object nt, VarScope s, Object thisObj, Object[] args) {
        Scriptable o = ScriptRuntime.toObject(cx, f.getDeclarationScope(), thisObj);

        long llength = getLengthProperty(cx, o);
        int length = (int) llength;
        if (llength != length) {
            throw Context.reportRuntimeErrorById(
                    "msg.arraylength.too.big", String.valueOf(llength));
        }
        // if no args, use "," as separator
        String separator =
                (args.length < 1 || args[0] == Undefined.instance)
                        ? ","
                        : ScriptRuntime.toString(args[0]);
        StringBuilder sb = new StringBuilder();
        int i = 0;
        if (o instanceof NativeArray) {
            NativeArray na = (NativeArray) o;
            // A hole is looked up on the prototype chain, and toString of an element can change
            // the array, so stop at either and let the generic loop do the rest.
            for (; i < length && na.denseOnly && i < na.dense.length; i++) {
                Object temp = na.dense[i];
                if (temp == NOT_FOUND) {
                    break;
                }
                if (i != 0) {
                    sb.append(separator);
                }
                if (temp != null && temp != Undefined.instance) {
                    sb.append(ScriptRuntime.toString(temp));
                }
            }
        }
        for (; i < length; i++) {
            if (i != 0) {
                sb.append(separator);
            }
            Object temp = getElem(cx, o, i);
            if (temp != null && temp != Undefined.instance) {
                sb.append(ScriptRuntime.toString(temp));
            }
        }
        return sb.toString();
    }

    /** See ECMA 15.4.4.4 */
    private static Scriptable js_reverse(
            Context cx, JSFunction f, Object nt, VarScope s, Object thisObj, Object[] args) {
        Scriptable o = ScriptRuntime.toObject(cx, f.getDeclarationScope(), thisObj);

        if (o instanceof NativeArray) {
            NativeArray na = (NativeArray) o;
            if (na.denseOnly) {
                for (int i = 0, j = ((int) na.length) - 1; i < j; i++, j--) {
                    Object temp = na.dense[i];
                    na.dense[i] = na.dense[j];
                    na.dense[j] = temp;
                }
                return o;
            }
        }
        long len = getLengthProperty(cx, o);

        long half = len / 2;
        for (long i = 0; i < half; i++) {
            long j = len - i - 1;
            Object temp1 = getRawElem(o, i);
            Object temp2 = getRawElem(o, j);
            setRawElem(cx, o, i, temp2);
            setRawElem(cx, o, j, temp1);
        }
        return o;
    }

    /** See ECMA 15.4.4.5 */
    private static Scriptable js_sort(
            Context cx, JSFunction f, Object nt, VarScope s, Object thisObj, Object[] args) {
        Scriptable o = ScriptRuntime.toObject(cx, f.getDeclarationScope(), thisObj);
        Comparator<Object> comparator = ArrayLikeAbstractOperations.getSortComparator(cx, s, args);
        return sort(cx, o, comparator);
    }

    private static Scriptable sort(Context cx, Scriptable o, Comparator<Object> comparator) {
        long llength = getLengthProperty(cx, o);
        final int length = (int) llength;
        if (llength != length) {
            throw Context.reportRuntimeErrorById(
                    "msg.arraylength.too.big", String.valueOf(llength));
        }
        // copy the JS array into a working array, so it can be
        // sorted cheaply.
        final Object[] working = new Object[length];
        for (int i = 0; i != length; ++i) {
            working[i] = getRawElem(o, i);
        }

        // Java's 'Arrays.sort' is guaranteed to be stable so we can use it; however,
        // if the comparator is not consistent, it throws an IllegalArgumentException.
        // In case where the comparator is not consistent, the ECMAScript specification states
        // that sort order is implementation-defined, so we can just return the original array.
        try {
            Arrays.sort(working, comparator);
        } catch (IllegalArgumentException e) {
            return o;
        }

        // copy the working array back into thisObj
        for (int i = 0; i < length; ++i) {
            setRawElem(cx, o, i, working[i]);
        }

        return o;
    }

    private static Object js_push(
            Context cx, JSFunction f, Object nt, VarScope s, Object thisObj, Object[] args) {
        Scriptable o = ScriptRuntime.toObject(cx, f.getDeclarationScope(), thisObj);

        if (o instanceof NativeArray) {
            NativeArray na = (NativeArray) o;
            if (!na.isLengthWritable()) {
                // Array.prototype.push defines the new element at an index that is not less
                // than "length" and ends with Set(O, "length", ..., true); both fail for a
                // non-writable "length", so the call throws and the array is left unchanged.
                throw ScriptRuntime.typeErrorById("msg.change.value.with.writable.false", "length");
            }
            // Indices [length, length + args.length) are all holes, so the ordinary [[Set]] would
            // consult the prototype chain for each of them; a setter there may run. If one does,
            // the
            // generic path below must be used instead of writing into "dense" behind its back.
            if (na.denseOnly
                    && !na.holeInPrototypeShadowRange(na.length, (long) na.length + args.length - 1)
                    && na.ensureCapacity((int) na.length + args.length)) {
                for (Object arg : args) {
                    na.dense[(int) na.length++] = arg;
                    na.modCount++;
                }
                return ScriptRuntime.wrapNumber((double) na.length);
            }
        } else if (o instanceof CustomIndexObject cio) {
            return cio.push(args);
        }
        long length = getLengthProperty(cx, o);
        for (int i = 0; i < args.length; i++) {
            setElem(cx, o, length + i, args[i]);
        }

        length += args.length;
        if (o instanceof NativeArray && !((NativeArray) o).isLengthWritable()) {
            // The setters that just ran may have made "length" non-writable; Set(O, "length", ...,
            // true) then fails. The elements that were defined stay defined.
            throw ScriptRuntime.typeErrorById("msg.change.value.with.writable.false", "length");
        }
        return setLengthProperty(cx, o, length);
    }

    private static Object js_pop(
            Context cx, JSFunction f, Object nt, VarScope s, Object thisObj, Object[] args) {
        Scriptable o = ScriptRuntime.toObject(cx, f.getDeclarationScope(), thisObj);

        Object result;
        if (o instanceof NativeArray) {
            NativeArray na = (NativeArray) o;
            if (na.denseOnly
                    && na.isLengthWritable()
                    && na.length > 0
                    && !na.prototypeMayIntercept(na.length - 1)) {
                na.length--;
                na.modCount++;
                result = na.dense[(int) na.length];
                na.dense[(int) na.length] = NOT_FOUND;
                return result == NOT_FOUND ? Undefined.instance : result;
            }
        } else if (o instanceof CustomIndexObject cio) {
            return cio.pop(cx);
        }

        long length = getLengthProperty(cx, o);
        if (length > 0) {
            length--;

            // Get the to-be-deleted property's value.
            result = getElem(cx, o, length);

            // We need to delete the last property, because 'thisObj' may not
            // have setLength which does that for us.
            deleteElem(o, length);
        } else {
            result = Undefined.instance;
        }
        // necessary to match js even when length < 0; js pop will give a
        // length property to any target it is called on.
        if (o instanceof NativeArray && !((NativeArray) o).isLengthWritable()) {
            // Array.prototype.pop ends with Set(O, "length", ..., true), which throws when
            // "length" is not writable. The removed element stays removed.
            throw ScriptRuntime.typeErrorById("msg.change.value.with.writable.false", "length");
        }
        setLengthProperty(cx, o, length);

        return result;
    }

    private static Object js_shift(
            Context cx, JSFunction f, Object nt, VarScope s, Object thisObj, Object[] args) {
        Scriptable o = ScriptRuntime.toObject(cx, f.getDeclarationScope(), thisObj);

        if (o instanceof NativeArray) {
            NativeArray na = (NativeArray) o;
            // Shift reads every index in [0, length - 1] and writes [0, length - 2]; an accessor
            // for a hole anywhere in the read range may run and change the array underneath the
            // dense copy, so any such hole must be handled by the generic path.
            if (na.denseOnly
                    && na.isLengthWritable()
                    && na.length > 0
                    && !na.holeInPrototypeShadowRange(0, na.length - 1)) {
                na.length--;
                na.modCount++;
                Object result = na.dense[0];
                System.arraycopy(na.dense, 1, na.dense, 0, (int) na.length);
                na.dense[(int) na.length] = NOT_FOUND;
                return result == NOT_FOUND ? Undefined.instance : result;
            }
        } else if (o instanceof CustomIndexObject cio) {
            return cio.shift(cx);
        }
        Object result;
        long length = getLengthProperty(cx, o);
        if (length > 0) {
            long i = 0;
            length--;

            // Get the to-be-deleted property's value.
            result = getElem(cx, o, i);

            /*
             * Slide down the array above the first element.  Leave i
             * set to point to the last element.
             */
            if (length > 0) {
                for (i = 1; i <= length; i++) {
                    Object temp = getRawElem(o, i);
                    setRawElem(cx, o, i - 1, temp);
                }
            }
            // We need to delete the last property, because 'thisObj' may not
            // have setLength which does that for us.
            deleteElem(o, length);
        } else {
            result = Undefined.instance;
        }
        if (o instanceof NativeArray && !((NativeArray) o).isLengthWritable()) {
            // Array.prototype.shift ends with Set(O, "length", ..., true), which throws when
            // "length" is not writable. The removed element stays removed.
            throw ScriptRuntime.typeErrorById("msg.change.value.with.writable.false", "length");
        }
        setLengthProperty(cx, o, length);
        return result;
    }

    private static Object js_unshift(
            Context cx, JSFunction f, Object nt, VarScope s, Object thisObj, Object[] args) {
        Scriptable o = ScriptRuntime.toObject(cx, f.getDeclarationScope(), thisObj);

        if (o instanceof NativeArray) {
            NativeArray na = (NativeArray) o;
            if (!na.isLengthWritable()) {
                // Array.prototype.unshift creates the new elements at indices that are not
                // less than "length" (which fails first) and ends with Set(O, "length", ...,
                // true); both throw for a non-writable "length", so the call throws and the
                // array is left unchanged.
                throw ScriptRuntime.typeErrorById("msg.change.value.with.writable.false", "length");
            }
            // Unshift reads and writes every index in [0, length + argc), so an accessor anywhere
            // in
            // that range can run and must be observed before the dense storage is rearranged.
            if (na.denseOnly
                    && !na.holeInPrototypeShadowRange(0, (long) na.length + args.length - 1)
                    && na.ensureCapacity((int) na.length + args.length)) {
                System.arraycopy(na.dense, 0, na.dense, args.length, (int) na.length);
                System.arraycopy(args, 0, na.dense, 0, args.length);
                na.length += args.length;
                na.modCount++;
                return ScriptRuntime.wrapNumber((double) na.length);
            }
        } else if (o instanceof CustomIndexObject cio) {
            return cio.unshift(args);
        }
        long length = getLengthProperty(cx, o);
        int argc = args.length;

        if (argc > 0) {
            if (length + argc > NativeNumber.MAX_SAFE_INTEGER) {
                throw ScriptRuntime.typeErrorById("msg.arraylength.too.big", length + argc);
            }

            /*  Slide up the array to make room for args at the bottom */
            if (length > 0) {
                for (long last = length - 1; last >= 0; last--) {
                    Object temp = getRawElem(o, last);
                    setRawElem(cx, o, last + argc, temp);
                }
            }

            /* Copy from argv to the bottom of the array. */
            for (int i = 0; i < args.length; i++) {
                setElem(cx, o, i, args[i]);
            }
        }
        /* Follow Perl by returning the new array length. */
        length += argc;
        if (o instanceof NativeArray && !((NativeArray) o).isLengthWritable()) {
            // The getters and setters that just ran may have made "length" non-writable; the final
            // Set(O, "length", ..., true) then fails.
            throw ScriptRuntime.typeErrorById("msg.change.value.with.writable.false", "length");
        }
        return setLengthProperty(cx, o, length);
    }

    private static Object js_splice(
            Context cx, JSFunction f, Object nt, VarScope s, Object thisObj, Object[] args) {
        Scriptable o = ScriptRuntime.toObject(cx, f.getDeclarationScope(), thisObj);

        NativeArray na = null;
        Object result = ArrayLikeAbstractOperations.arraySpeciesCreate(cx, s, o, 0);
        NativeArray nar = null;
        boolean denseFrom = false;
        boolean denseRes = false;

        if (o instanceof NativeArray) {
            na = (NativeArray) o;
            denseFrom = na.denseOnly && na.isLengthWritable();
        }
        if (result instanceof NativeArray) {
            nar = (NativeArray) result;
            denseRes = nar.denseOnly;
        }

        int argc = args.length;
        long length = getLengthProperty(cx, o);

        /* Convert the first argument into a starting index. */
        long begin = 0;
        if (argc > 0) {
            begin =
                    ArrayLikeAbstractOperations.toSliceIndex(
                            ScriptRuntime.toInteger(args[0]), length);
            argc--;
        }

        /* Convert the second argument into count */
        long actualDeleteCount;
        if (args.length == 0) {
            actualDeleteCount = 0;
        } else if (args.length == 1) {
            actualDeleteCount = length - begin;
        } else {
            double dcount = ScriptRuntime.toInteger(args[1]);
            if (dcount < 0) {
                actualDeleteCount = 0;
            } else if (dcount > (length - begin)) {
                actualDeleteCount = length - begin;
            } else {
                actualDeleteCount = (long) dcount;
            }
            argc--;
        }

        long end = begin + actualDeleteCount;
        long delta = argc - actualDeleteCount;

        if (length + delta > NativeNumber.MAX_SAFE_INTEGER) {
            throw ScriptRuntime.typeErrorById("msg.arraylength.too.big", length + delta);
        }
        if (actualDeleteCount > Integer.MAX_VALUE) {
            String msg = ScriptRuntime.getMessageById("msg.arraylength.bad");
            throw ScriptRuntime.rangeError(msg);
        }

        if (o instanceof CustomIndexObject cio) {
            var deleted =
                    cio.splice(cx, (int) begin, (int) actualDeleteCount, args.length - argc, args);
            for (int i = 0; i < deleted.size(); i++) {
                ArrayLikeAbstractOperations.defineElem(
                        cx, (ScriptableObject) result, i, deleted.get(i));
            }
            return result;
        }

        /* If there are elements to remove, put them into the return value. */
        if (actualDeleteCount != 0) {
            if (denseFrom && denseRes) {
                int intLen = (int) (end - begin);
                Object[] copy = new Object[intLen];
                System.arraycopy(na.dense, (int) begin, copy, 0, intLen);
                nar.dense = copy;
                try (var map = nar.startCompoundOp(true)) {
                    nar.setLength(map, intLen);
                }
            } else {
                for (long last = begin; last != end; last++) {
                    Object temp = getRawElem(o, last);
                    if (temp != NOT_FOUND) {
                        ArrayLikeAbstractOperations.defineElem(
                                cx, (ScriptableObject) result, last - begin, temp);
                    }
                }
                // Need to set length for sparse result array
                setLengthProperty(cx, (ScriptableObject) result, end - begin);
            }
        } else {
            setLengthProperty(cx, (ScriptableObject) result, 0);
        }

        boolean lengthWritable = na == null || na.isLengthWritable();
        if (!lengthWritable && delta > 0) {
            // An expanding splice creates the new elements at indices that are not less than
            // "length", which throws for a non-writable "length" before anything is modified.
            throw ScriptRuntime.typeErrorById("msg.change.value.with.writable.false", "length");
        }

        /* Find the direction (up or down) to copy and make way for argv. */
        if (denseFrom
                && lengthWritable
                && length + delta < Integer.MAX_VALUE
                // Every index in [min(begin, end), max(length, begin + argc) - 1] is read, written
                // or deleted below; a hole there would make the ordinary operation consult the
                // prototype chain, whose accessor may run, so the generic path must be used instead
                // of rearranging the dense storage behind its back.
                && !na.holeInPrototypeShadowRange(
                        Math.min(begin, end), Math.max(length, (long) begin + argc) - 1)
                && na.ensureCapacity((int) (length + delta))) {
            System.arraycopy(
                    na.dense, (int) end, na.dense, (int) (begin + argc), (int) (length - end));
            if (argc > 0) {
                System.arraycopy(args, 2, na.dense, (int) begin, argc);
            }
            if (delta < 0) {
                Arrays.fill(na.dense, (int) (length + delta), (int) length, NOT_FOUND);
            }
            na.length = length + delta;
            na.modCount++;
            return result;
        }

        if (delta > 0) {
            for (long last = length - 1; last >= end; last--) {
                Object temp = getRawElem(o, last);
                setRawElem(cx, o, last + delta, temp);
            }
        } else if (delta < 0) {
            for (long last = end; last < length; last++) {
                Object temp = getRawElem(o, last);
                setRawElem(cx, o, last + delta, temp);
            }
            // Do this backwards because some implementations might use a
            // non-sparse array and therefore might not be able to handle
            // deleting elements "in the middle". This makes us compatible
            // with older Rhino releases.
            for (long k = length - 1; k >= length + delta; --k) {
                deleteElem(o, k);
            }
        }

        /* Copy from argv into the hole to complete the splice. */
        int argoffset = args.length - argc;
        for (int i = 0; i < argc; i++) {
            setElem(cx, o, begin + i, args[i + argoffset]);
        }

        if (!lengthWritable || (na != null && !na.isLengthWritable())) {
            // Array.prototype.splice ends with Set(O, "length", ..., true), which throws when
            // "length" is not writable. This can also have become true while the elements above
            // were copied through accessors in the prototype chain. The removal and insertion of
            // those elements stay applied.
            throw ScriptRuntime.typeErrorById("msg.change.value.with.writable.false", "length");
        }

        /* Update length in case we deleted elements from the end. */
        setLengthProperty(cx, o, length + delta);
        return result;
    }

    private static boolean isConcatSpreadable(Context cx, VarScope scope, Object val) {
        // First, look for the new @@isConcatSpreadable test as per ECMAScript 6 and up
        if (val instanceof Scriptable) {
            final Object spreadable =
                    ScriptableObject.getProperty((Scriptable) val, SymbolKey.IS_CONCAT_SPREADABLE);
            if ((spreadable != Scriptable.NOT_FOUND) && !Undefined.isUndefined(spreadable)) {
                // If @@isConcatSpreadable was undefined, we have to fall back to testing for an
                // array.
                // Otherwise, we found some value
                return ScriptRuntime.toBoolean(spreadable);
            }
        }

        if (cx.getLanguageVersion() < Context.VERSION_ES6) {
            // Otherwise, for older Rhino versions, fall back to the old algorithm, which treats
            // things with the Array constructor as arrays. However, this is contrary to ES6!
            final Constructable ctor = ScriptRuntime.getExistingCtor(cx, scope, "Array");
            if (ScriptRuntime.instanceOf(val, ctor, cx)) {
                return true;
            }
        }

        // Otherwise, it's only spreadable if it's a native array
        return js_isArray(val);
    }

    // Concat elements of "arg" into the destination, with optimizations for native,
    // dense arrays.
    private static long concatSpreadArg(
            Context cx, Scriptable result, Scriptable arg, long offset) {
        long srclen = getLengthProperty(cx, arg);
        long newlen = srclen + offset;

        if (newlen > NativeNumber.MAX_SAFE_INTEGER) {
            throw ScriptRuntime.typeErrorById("msg.arraylength.too.big", newlen);
        }

        // First, optimize for a pair of native, dense arrays
        if ((newlen <= Integer.MAX_VALUE) && (result instanceof NativeArray)) {
            final NativeArray denseResult = (NativeArray) result;
            if (denseResult.denseOnly && (arg instanceof NativeArray)) {
                final NativeArray denseArg = (NativeArray) arg;
                if (denseArg.denseOnly) {
                    // Now we can optimize
                    denseResult.ensureCapacity((int) newlen);
                    System.arraycopy(
                            denseArg.dense, 0, denseResult.dense, (int) offset, (int) srclen);
                    return newlen;
                }
                // We could also optimize here if we are copying to a dense target from a non-dense
                // native array. However, if the source array is very sparse then the result will be
                // very bad -- so don't.
            }
        }

        // If we get here then we have to do things the generic way
        long dstpos = offset;
        for (long srcpos = 0; srcpos < srclen; srcpos++, dstpos++) {
            final Object temp = getRawElem(arg, srcpos);
            if (temp != Scriptable.NOT_FOUND) {
                ArrayLikeAbstractOperations.defineElem(cx, result, dstpos, temp);
            }
        }
        return newlen;
    }

    private static long doConcat(
            Context cx, VarScope scope, Scriptable result, Object arg, long offset) {
        if (isConcatSpreadable(cx, scope, arg)) {
            return concatSpreadArg(cx, result, (Scriptable) arg, offset);
        }
        ArrayLikeAbstractOperations.defineElem(cx, result, offset, arg);
        return offset + 1;
    }

    /*
     * See Ecma 262v3 15.4.4.4
     */
    private static Scriptable js_concat(
            Context cx, JSFunction f, Object nt, VarScope s, Object thisObj, Object[] args) {
        Scriptable o = ScriptRuntime.toObject(cx, f.getDeclarationScope(), thisObj);

        // create an empty Array to return.
        s = getTopLevelScope(s);
        final Scriptable result = ArrayLikeAbstractOperations.arraySpeciesCreate(cx, s, o, 0);

        long length = doConcat(cx, s, result, o, 0);
        for (Object arg : args) {
            length = doConcat(cx, s, result, arg, length);
        }

        setLengthProperty(cx, result, length);
        return result;
    }

    private static Scriptable js_slice(
            Context cx, JSFunction f, Object nt, VarScope s, Object thisObj, Object[] args) {
        Scriptable o = ScriptRuntime.toObject(cx, s, thisObj);

        long len = getLengthProperty(cx, o);

        long begin, end;
        if (args.length == 0) {
            begin = 0;
            end = len;
        } else {
            begin = ArrayLikeAbstractOperations.toSliceIndex(ScriptRuntime.toInteger(args[0]), len);
            if (args.length == 1 || args[1] == Undefined.instance) {
                end = len;
            } else {
                end =
                        ArrayLikeAbstractOperations.toSliceIndex(
                                ScriptRuntime.toInteger(args[1]), len);
            }
        }

        if (end - begin > Integer.MAX_VALUE) {
            String msg = ScriptRuntime.getMessageById("msg.arraylength.bad");
            throw ScriptRuntime.rangeError(msg);
        }

        Scriptable result = ArrayLikeAbstractOperations.arraySpeciesCreate(cx, s, o, 0);
        for (long slot = begin; slot < end; slot++) {
            Object temp = getRawElem(o, slot);
            if (temp != NOT_FOUND) {
                ArrayLikeAbstractOperations.defineElem(cx, result, slot - begin, temp);
            }
        }
        setLengthProperty(cx, result, Math.max(0, end - begin));

        return result;
    }

    private static Object js_indexOf(
            Context cx, JSFunction f, Object nt, VarScope s, Object thisObj, Object[] args) {
        Object compareTo = args.length > 0 ? args[0] : Undefined.instance;

        Scriptable o = ScriptRuntime.toObject(cx, s, thisObj);
        long length = getLengthProperty(cx, o);
        if (length == 0) return NEGATIVE_ONE;
        /*
         * From http://developer.mozilla.org/en/docs/Core_JavaScript_1.5_Reference:Objects:Array:indexOf
         * The index at which to begin the search. Defaults to 0, i.e. the
         * whole array will be searched. If the index is greater than or
         * equal to the length of the array, -1 is returned, i.e. the array
         * will not be searched. If negative, it is taken as the offset from
         * the end of the array. Note that even when the index is negative,
         * the array is still searched from front to back. If the calculated
         * index is less than 0, the whole array will be searched.
         */
        long start;
        if (args.length < 2) {
            // default
            start = 0;
        } else {
            start = (long) ScriptRuntime.toInteger(args[1]);
            if (start < 0) {
                start += length;
                if (start < 0) start = 0;
            }
            if (start > length - 1) return NEGATIVE_ONE;
        }
        long i = start;
        if (o instanceof NativeArray) {
            NativeArray na = (NativeArray) o;
            if (na.denseOnly) {
                // A hole is looked up on the prototype chain, where a getter can change the
                // array, so stop at the first hole and let the generic loop do the rest.
                for (; i < length; i++) {
                    Object val = na.dense[(int) i];
                    if (val == NOT_FOUND) {
                        break;
                    }
                    if (ScriptRuntime.shallowEq(val, compareTo)) {
                        return Long.valueOf(i);
                    }
                }
            }
        }
        for (; i < length; i++) {
            Object val = getRawElem(o, i);
            if (val != NOT_FOUND && ScriptRuntime.shallowEq(val, compareTo)) {
                return Long.valueOf(i);
            }
        }
        return NEGATIVE_ONE;
    }

    private static Object js_lastIndexOf(
            Context cx, JSFunction f, Object nt, VarScope s, Object thisObj, Object[] args) {
        Object compareTo = args.length > 0 ? args[0] : Undefined.instance;

        Scriptable o = ScriptRuntime.toObject(cx, s, thisObj);
        long length = getLengthProperty(cx, o);
        if (length == 0) return NEGATIVE_ONE;
        /*
         * From http://developer.mozilla.org/en/docs/Core_JavaScript_1.5_Reference:Objects:Array:lastIndexOf
         * The index at which to start searching backwards. Defaults to the
         * array's length, i.e. the whole array will be searched. If the
         * index is greater than or equal to the length of the array, the
         * whole array will be searched. If negative, it is taken as the
         * offset from the end of the array. Note that even when the index
         * is negative, the array is still searched from back to front. If
         * the calculated index is less than 0, -1 is returned, i.e. the
         * array will not be searched.
         */
        long start;
        if (args.length < 2) {
            // default
            start = length - 1;
        } else {
            start = (long) ScriptRuntime.toInteger(args[1]);
            if (start >= length) start = length - 1;
            else if (start < 0) start += length;
            if (start < 0) return NEGATIVE_ONE;
        }
        long i = start;
        if (o instanceof NativeArray) {
            NativeArray na = (NativeArray) o;
            if (na.denseOnly) {
                // see js_indexOf
                for (; i >= 0; i--) {
                    Object val = na.dense[(int) i];
                    if (val == NOT_FOUND) {
                        break;
                    }
                    if (ScriptRuntime.shallowEq(val, compareTo)) {
                        return Long.valueOf(i);
                    }
                }
            }
        }
        for (; i >= 0; i--) {
            Object val = getRawElem(o, i);
            if (val != NOT_FOUND && ScriptRuntime.shallowEq(val, compareTo)) {
                return Long.valueOf(i);
            }
        }
        return NEGATIVE_ONE;
    }

    /*
       See ECMA-262 22.1.3.13
    */
    private static Boolean js_includes(
            Context cx, JSFunction f, Object nt, VarScope s, Object thisObj, Object[] args) {

        Scriptable o = ScriptRuntime.toObject(cx, s, thisObj);
        long len = getLengthProperty(cx, o);
        if (len == 0) return Boolean.FALSE;

        long k;
        if (args.length < 2) {
            k = 0;
        } else {
            k = (long) ScriptRuntime.toInteger(args[1]);
            if (k < 0) {
                k += len;
                if (k < 0) k = 0;
            }
            if (k > len - 1) return Boolean.FALSE;
        }

        Object compareTo = args.length > 0 ? args[0] : Undefined.instance;
        if (o instanceof NativeArray) {
            NativeArray na = (NativeArray) o;
            if (na.denseOnly) {
                // see js_indexOf
                for (; k < len; k++) {
                    Object elementK = na.dense[(int) k];
                    if (elementK == NOT_FOUND) {
                        break;
                    }
                    if (ScriptRuntime.sameZero(elementK, compareTo)) {
                        return Boolean.TRUE;
                    }
                }
            }
        }
        for (; k < len; k++) {
            Object elementK = getRawElem(o, k);
            if (elementK == NOT_FOUND) {
                elementK = Undefined.instance;
            }
            if (ScriptRuntime.sameZero(elementK, compareTo)) {
                return Boolean.TRUE;
            }
        }
        return Boolean.FALSE;
    }

    private static Object js_fill(
            Context cx, JSFunction f, Object nt, VarScope s, Object thisObj, Object[] args) {
        Scriptable o = ScriptRuntime.toObject(cx, s, thisObj);
        long len = getLengthProperty(cx, o);

        long relativeStart = 0;
        if (args.length >= 2) {
            relativeStart = (long) ScriptRuntime.toInteger(args[1]);
        }
        final long k;
        if (relativeStart < 0) {
            k = Math.max((len + relativeStart), 0);
        } else {
            k = Math.min(relativeStart, len);
        }

        long relativeEnd = len;
        if (args.length >= 3 && !Undefined.isUndefined(args[2])) {
            relativeEnd = (long) ScriptRuntime.toInteger(args[2]);
        }
        final long fin;
        if (relativeEnd < 0) {
            fin = Math.max((len + relativeEnd), 0);
        } else {
            fin = Math.min(relativeEnd, len);
        }

        Object value = args.length > 0 ? args[0] : Undefined.instance;
        for (long i = k; i < fin; i++) {
            setRawElem(cx, o, i, value);
        }

        return thisObj;
    }

    private static Object js_copyWithin(
            Context cx, JSFunction f, Object nt, VarScope s, Object thisObj, Object[] args) {
        Scriptable o = ScriptRuntime.toObject(cx, s, thisObj);
        long len = getLengthProperty(cx, o);

        Object targetArg = (args.length >= 1) ? args[0] : Undefined.instance;
        long relativeTarget = (long) ScriptRuntime.toInteger(targetArg);
        long to;
        if (relativeTarget < 0) {
            to = Math.max((len + relativeTarget), 0);
        } else {
            to = Math.min(relativeTarget, len);
        }

        Object startArg = (args.length >= 2) ? args[1] : Undefined.instance;
        long relativeStart = (long) ScriptRuntime.toInteger(startArg);
        long from;
        if (relativeStart < 0) {
            from = Math.max((len + relativeStart), 0);
        } else {
            from = Math.min(relativeStart, len);
        }

        long relativeEnd = len;
        if (args.length >= 3 && !Undefined.isUndefined(args[2])) {
            relativeEnd = (long) ScriptRuntime.toInteger(args[2]);
        }
        final long fin;
        if (relativeEnd < 0) {
            fin = Math.max((len + relativeEnd), 0);
        } else {
            fin = Math.min(relativeEnd, len);
        }

        long count = Math.min(fin - from, len - to);
        int direction = 1;
        if (from < to && to < from + count) {
            direction = -1;
            from = from + count - 1;
            to = to + count - 1;
        }

        // Optimize for a native array. If properties were overridden with setters
        // and other non-default options then we won't get here.
        if ((o instanceof NativeArray) && (count <= Integer.MAX_VALUE)) {
            NativeArray na = (NativeArray) o;
            if (na.denseOnly) {
                for (; count > 0; count--) {
                    na.dense[(int) to] = na.dense[(int) from];
                    from += direction;
                    to += direction;
                }

                return thisObj;
            }
        }

        for (; count > 0; count--) {
            // fromPresent = HasProperty(O, fromKey): getRawElem returns NOT_FOUND only for a
            // missing property; a present property may have the value undefined
            final Object temp = getRawElem(o, from);
            if (temp == Scriptable.NOT_FOUND) {
                deleteElem(o, to);
            } else {
                setElem(cx, o, to, temp);
            }

            from += direction;
            to += direction;
        }

        return thisObj;
    }

    private static Object js_at(
            Context cx, JSFunction f, Object nt, VarScope s, Object thisObj, Object[] args) {
        Scriptable o = ScriptRuntime.toObject(cx, s, thisObj);
        long len = getLengthProperty(cx, o);

        long relativeIndex = 0;
        if (args.length >= 1) {
            relativeIndex = (long) ScriptRuntime.toInteger(args[0]);
        }
        long k = (relativeIndex >= 0) ? relativeIndex : len + relativeIndex;
        if ((k < 0) || (k >= len)) {
            return Undefined.instance;
        }
        return getElem(cx, o, k);
    }

    private static Object js_flat(
            Context cx, JSFunction f, Object nt, VarScope s, Object thisObj, Object[] args) {
        Scriptable o = ScriptRuntime.toObject(cx, s, thisObj);
        long sourceLen = getLengthProperty(cx, o);
        double depth = 1;
        if (args.length > 0 && !Undefined.isUndefined(args[0])) {
            depth = ScriptRuntime.toInteger(args[0]);
            if (depth < 0) {
                depth = 0;
            }
        }

        Scriptable result = ArrayLikeAbstractOperations.arraySpeciesCreate(cx, s, o, 0);
        flattenIntoArray(cx, result, o, sourceLen, 0, depth, null, null, null);
        return result;
    }

    private static Object js_flatMap(
            Context cx, JSFunction f, Object nt, VarScope s, Object thisObj, Object[] args) {
        Scriptable o = ScriptRuntime.toObject(cx, s, thisObj);
        long sourceLen = getLengthProperty(cx, o);

        Object callbackArg = args.length > 0 ? args[0] : Undefined.instance;
        Function cbf = ArrayLikeAbstractOperations.getCallbackArg(cx, callbackArg);
        VarScope parent = ScriptableObject.getTopLevelScope(f.getDeclarationScope());
        Scriptable thisArg;
        if (args.length < 2 || args[1] == null || args[1] == Undefined.instance) {
            thisArg = Undefined.SCRIPTABLE_UNDEFINED;
        } else {
            thisArg = ScriptRuntime.toObject(cx, s, args[1]);
        }

        Scriptable result = ArrayLikeAbstractOperations.arraySpeciesCreate(cx, s, o, 0);
        flattenIntoArray(cx, result, o, sourceLen, 0, 1, cbf, parent, thisArg);
        return result;
    }

    /** FlattenIntoArray from the spec: returns the next target index. */
    private static long flattenIntoArray(
            Context cx,
            Scriptable target,
            Scriptable source,
            long sourceLen,
            long start,
            double depth,
            Function mapper,
            VarScope mapperScope,
            Scriptable thisArg) {
        long targetIndex = start;
        for (long sourceIndex = 0; sourceIndex < sourceLen; sourceIndex++) {
            boolean exists =
                    sourceIndex > Integer.MAX_VALUE
                            ? ScriptableObject.hasProperty(source, Long.toString(sourceIndex))
                            : ScriptableObject.hasProperty(source, (int) sourceIndex);
            if (!exists) {
                continue;
            }
            Object element = getElem(cx, source, sourceIndex);
            if (mapper != null) {
                element =
                        mapper.call(
                                cx,
                                mapperScope,
                                thisArg,
                                new Object[] {element, Long.valueOf(sourceIndex), source});
            }
            if (depth > 0 && js_isArray(element)) {
                Scriptable elementArr = (Scriptable) element;
                long elementLen = getLengthProperty(cx, elementArr);
                targetIndex =
                        flattenIntoArray(
                                cx,
                                target,
                                elementArr,
                                elementLen,
                                targetIndex,
                                depth - 1,
                                null,
                                null,
                                null);
            } else {
                defineElemOrThrow(cx, target, targetIndex++, element);
            }
        }
        return targetIndex;
    }

    private static Object js_every(
            Context cx, JSFunction f, Object nt, VarScope s, Object thisObj, Object[] args) {
        return ArrayLikeAbstractOperations.iterativeMethod(
                cx,
                ARRAY_TAG,
                "every",
                IterativeOperation.EVERY,
                s,
                thisObj,
                args,
                NativeArray::getLengthProperty);
    }

    private static Object js_filter(
            Context cx, JSFunction f, Object nt, VarScope s, Object thisObj, Object[] args) {
        return ArrayLikeAbstractOperations.iterativeMethod(
                cx,
                ARRAY_TAG,
                "filter",
                IterativeOperation.FILTER,
                s,
                thisObj,
                args,
                NativeArray::getLengthProperty);
    }

    private static Object js_forEach(
            Context cx, JSFunction f, Object nt, VarScope s, Object thisObj, Object[] args) {
        return ArrayLikeAbstractOperations.iterativeMethod(
                cx,
                ARRAY_TAG,
                "forEach",
                IterativeOperation.FOR_EACH,
                s,
                thisObj,
                args,
                NativeArray::getLengthProperty);
    }

    private static Object js_map(
            Context cx, JSFunction f, Object nt, VarScope s, Object thisObj, Object[] args) {
        return ArrayLikeAbstractOperations.iterativeMethod(
                cx,
                ARRAY_TAG,
                "map",
                IterativeOperation.MAP,
                s,
                thisObj,
                args,
                NativeArray::getLengthProperty);
    }

    private static Object js_some(
            Context cx, JSFunction f, Object nt, VarScope s, Object thisObj, Object[] args) {
        return ArrayLikeAbstractOperations.iterativeMethod(
                cx,
                ARRAY_TAG,
                "some",
                IterativeOperation.SOME,
                s,
                thisObj,
                args,
                NativeArray::getLengthProperty);
    }

    private static Object js_find(
            Context cx, JSFunction f, Object nt, VarScope s, Object thisObj, Object[] args) {
        return ArrayLikeAbstractOperations.iterativeMethod(
                cx,
                ARRAY_TAG,
                "find",
                IterativeOperation.FIND,
                s,
                thisObj,
                args,
                NativeArray::getLengthProperty);
    }

    private static Object js_findIndex(
            Context cx, JSFunction f, Object nt, VarScope s, Object thisObj, Object[] args) {
        return ArrayLikeAbstractOperations.iterativeMethod(
                cx,
                ARRAY_TAG,
                "findIndex",
                IterativeOperation.FIND_INDEX,
                s,
                thisObj,
                args,
                NativeArray::getLengthProperty);
    }

    private static Object js_findLast(
            Context cx, JSFunction f, Object nt, VarScope s, Object thisObj, Object[] args) {
        return ArrayLikeAbstractOperations.iterativeMethod(
                cx,
                ARRAY_TAG,
                "findLast",
                IterativeOperation.FIND_LAST,
                s,
                thisObj,
                args,
                NativeArray::getLengthProperty);
    }

    private static Object js_findLastIndex(
            Context cx, JSFunction f, Object nt, VarScope s, Object thisObj, Object[] args) {
        return ArrayLikeAbstractOperations.iterativeMethod(
                cx,
                ARRAY_TAG,
                "findLastIndex",
                IterativeOperation.FIND_LAST_INDEX,
                s,
                thisObj,
                args,
                NativeArray::getLengthProperty);
    }

    private static Object js_reduce(
            Context cx, JSFunction f, Object nt, VarScope s, Object thisObj, Object[] args) {
        return ArrayLikeAbstractOperations.reduceMethod(
                cx, ReduceOperation.REDUCE, s, thisObj, args);
    }

    private static Object js_reduceRight(
            Context cx, JSFunction f, Object nt, VarScope s, Object thisObj, Object[] args) {
        return ArrayLikeAbstractOperations.reduceMethod(
                cx, ReduceOperation.REDUCE_RIGHT, s, thisObj, args);
    }

    private static Object js_keys(
            Context cx, JSFunction f, Object nt, VarScope s, Object thisObj, Object[] args) {
        Scriptable o = ScriptRuntime.toObject(cx, s, thisObj);
        return new NativeArrayIterator(
                f.getDeclarationScope(), o, NativeArrayIterator.ARRAY_ITERATOR_TYPE.KEYS);
    }

    private static Object js_entries(
            Context cx, JSFunction f, Object nt, VarScope s, Object thisObj, Object[] args) {
        Scriptable o = ScriptRuntime.toObject(cx, s, thisObj);
        return new NativeArrayIterator(
                f.getDeclarationScope(), o, NativeArrayIterator.ARRAY_ITERATOR_TYPE.ENTRIES);
    }

    private static Object js_values(
            Context cx, JSFunction f, Object nt, VarScope s, Object thisObj, Object[] args) {
        Scriptable o = ScriptRuntime.toObject(cx, s, thisObj);
        return new NativeArrayIterator(
                f.getDeclarationScope(), o, NativeArrayIterator.ARRAY_ITERATOR_TYPE.VALUES);
    }

    private static Object js_isArrayMethod(
            Context cx, JSFunction f, Object nt, VarScope s, Object thisObj, Object[] args) {
        return Boolean.valueOf(args.length > 0 && js_isArray(args[0]));
    }

    static boolean js_isArray(Object o) {
        if (!(o instanceof Scriptable)) {
            return false;
        }
        if (o instanceof NativeProxy) {
            return js_isArray(((NativeProxy) o).getTargetThrowIfRevoked());
        }
        return "Array".equals(((Scriptable) o).getClassName());
    }

    private static Object js_toSorted(
            Context cx, JSFunction f, Object nt, VarScope s, Object thisObj, Object[] args) {
        Comparator<Object> comparator = ArrayLikeAbstractOperations.getSortComparator(cx, s, args);

        Scriptable source = ScriptRuntime.toObject(cx, s, thisObj);
        long len = getLengthProperty(cx, source);

        if (len > Integer.MAX_VALUE) {
            String msg = ScriptRuntime.getMessageById("msg.arraylength.bad");
            throw ScriptRuntime.rangeError(msg);
        }
        Scriptable result = cx.newArray(s, (int) len);

        for (int k = 0; k < len; ++k) {
            Object fromValue = getElem(cx, source, k);
            ArrayLikeAbstractOperations.defineElem(cx, result, k, fromValue);
        }

        sort(cx, result, comparator);
        return result;
    }

    private static Object js_toReversed(
            Context cx, JSFunction f, Object nt, VarScope s, Object thisObj, Object[] args) {
        Scriptable source = ScriptRuntime.toObject(cx, s, thisObj);
        long len = getLengthProperty(cx, source);

        if (len > Integer.MAX_VALUE) {
            String msg = ScriptRuntime.getMessageById("msg.arraylength.bad");
            throw ScriptRuntime.rangeError(msg);
        }
        Scriptable result = cx.newArray(s, (int) len);

        for (int k = 0; k < len; ++k) {
            int from = (int) len - k - 1;
            Object fromValue = getElem(cx, source, from);
            ArrayLikeAbstractOperations.defineElem(cx, result, k, fromValue);
        }

        return result;
    }

    private static Object js_toSpliced(
            Context cx, JSFunction f, Object nt, VarScope s, Object thisObj, Object[] args) {
        Scriptable source = ScriptRuntime.toObject(cx, s, thisObj);
        long len = getLengthProperty(cx, source);

        long actualStart = 0;
        if (args.length > 0) {
            actualStart =
                    ArrayLikeAbstractOperations.toSliceIndex(ScriptRuntime.toInteger(args[0]), len);
        }

        long insertCount = args.length > 2 ? args.length - 2 : 0;

        long actualSkipCount;
        if (args.length == 0) {
            actualSkipCount = 0;
        } else if (args.length == 1) {
            actualSkipCount = len - actualStart;
        } else {
            long sc = ScriptRuntime.toLength(args, 1);
            actualSkipCount = Math.max(0, Math.min(sc, len - actualStart));
        }

        long newLen = len + insertCount - actualSkipCount;
        if (newLen > NativeNumber.MAX_SAFE_INTEGER) {
            throw ScriptRuntime.typeErrorById("msg.arraylength.too.big", newLen);
        }
        if (newLen > Integer.MAX_VALUE) {
            String msg = ScriptRuntime.getMessageById("msg.arraylength.bad");
            throw ScriptRuntime.rangeError(msg);
        }

        Scriptable result = cx.newArray(s, (int) newLen);

        long i = 0;
        long r = actualStart + actualSkipCount;

        while (i < actualStart) {
            Object e = getElem(cx, source, i);
            ArrayLikeAbstractOperations.defineElem(cx, result, i, e);
            i++;
        }

        for (int j = 2; j < args.length; j++) {
            ArrayLikeAbstractOperations.defineElem(cx, result, i, args[j]);
            i++;
        }

        while (i < newLen) {
            Object e = getElem(cx, source, r);
            ArrayLikeAbstractOperations.defineElem(cx, result, i, e);
            i++;
            r++;
        }

        return result;
    }

    private static Object js_with(
            Context cx, JSFunction f, Object nt, VarScope s, Object thisObj, Object[] args) {
        Scriptable source = ScriptRuntime.toObject(cx, s, thisObj);

        long len = getLengthProperty(cx, source);
        long relativeIndex = args.length > 0 ? (int) ScriptRuntime.toInteger(args[0]) : 0;
        long actualIndex = relativeIndex >= 0 ? relativeIndex : len + relativeIndex;

        if (actualIndex < 0 || actualIndex >= len) {
            throw ScriptRuntime.rangeError("index out of range");
        }
        if (len > Integer.MAX_VALUE) {
            String msg = ScriptRuntime.getMessageById("msg.arraylength.bad");
            throw ScriptRuntime.rangeError(msg);
        }

        Scriptable result = cx.newArray(s, (int) len);
        for (long k = 0; k < len; ++k) {
            Object value;
            if (k == actualIndex) {
                value = args.length > 1 ? args[1] : Undefined.instance;
            } else {
                value = getElem(cx, source, k);
            }
            ArrayLikeAbstractOperations.defineElem(cx, result, k, value);
        }

        return result;
    }

    // methods to implement java.util.List

    @Override
    public boolean contains(Object o) {
        return indexOf(o) > -1;
    }

    @Override
    public Object[] toArray() {
        return toArray(ScriptRuntime.emptyArgs);
    }

    @Override
    public Object[] toArray(Object[] a) {
        int len = size();
        Object[] array =
                a.length >= len
                        ? a
                        : (Object[])
                                java.lang.reflect.Array.newInstance(
                                        a.getClass().getComponentType(), len);
        for (int i = 0; i < len; i++) {
            array[i] = get(i);
        }
        return array;
    }

    @Override
    public boolean containsAll(Collection c) {
        for (Object aC : c) if (!contains(aC)) return false;
        return true;
    }

    @Override
    public int size() {
        long longLen = length;
        if (longLen > Integer.MAX_VALUE) {
            throw new IllegalStateException(
                    "list.length (" + length + ") exceeds Integer.MAX_VALUE");
        }
        return (int) longLen;
    }

    @Override
    public boolean isEmpty() {
        return length == 0;
    }

    public Object get(long index) {
        if (index < 0 || index >= length) {
            throw new IndexOutOfBoundsException("Index: " + index + ", length: " + length);
        }
        Object value = getRawElem(this, index);
        if (value == Scriptable.NOT_FOUND || value == Undefined.instance) {
            return null;
        } else if (value instanceof Wrapper) {
            return ((Wrapper) value).unwrap();
        } else {
            return value;
        }
    }

    @Override
    public Object get(int index) {
        return get((long) index);
    }

    @Override
    public int indexOf(Object o) {
        int len = size();
        if (o == null) {
            for (int i = 0; i < len; i++) {
                if (get(i) == null) {
                    return i;
                }
            }
        } else {
            for (int i = 0; i < len; i++) {
                if (o.equals(get(i))) {
                    return i;
                }
            }
        }
        return -1;
    }

    @Override
    public int lastIndexOf(Object o) {
        int len = size();
        if (o == null) {
            for (int i = len - 1; i >= 0; i--) {
                if (get(i) == null) {
                    return i;
                }
            }
        } else {
            for (int i = len - 1; i >= 0; i--) {
                if (o.equals(get(i))) {
                    return i;
                }
            }
        }
        return -1;
    }

    @Override
    public Iterator iterator() {
        return listIterator(0);
    }

    @Override
    public ListIterator listIterator() {
        return listIterator(0);
    }

    @Override
    public ListIterator listIterator(final int start) {
        final int len = size();

        if (start < 0 || start > len) {
            throw new IndexOutOfBoundsException("Index: " + start + ", length: " + len);
        }

        return new ListIterator() {

            int cursor = start;
            int modCount = NativeArray.this.modCount;

            @Override
            public boolean hasNext() {
                return cursor < len;
            }

            @Override
            public Object next() {
                checkModCount(modCount);
                if (cursor == len) {
                    throw new NoSuchElementException();
                }
                return get(cursor++);
            }

            @Override
            public boolean hasPrevious() {
                return cursor > 0;
            }

            @Override
            public Object previous() {
                checkModCount(modCount);
                if (cursor == 0) {
                    throw new NoSuchElementException();
                }
                return get(--cursor);
            }

            @Override
            public int nextIndex() {
                return cursor;
            }

            @Override
            public int previousIndex() {
                return cursor - 1;
            }

            @Override
            public void remove() {
                throw new UnsupportedOperationException();
            }

            @Override
            public void add(Object o) {
                throw new UnsupportedOperationException();
            }

            @Override
            public void set(Object o) {
                throw new UnsupportedOperationException();
            }
        };
    }

    @Override
    public boolean add(Object o) {
        throw new UnsupportedOperationException();
    }

    @Override
    public boolean remove(Object o) {
        throw new UnsupportedOperationException();
    }

    @Override
    public boolean addAll(Collection c) {
        throw new UnsupportedOperationException();
    }

    @Override
    public boolean removeAll(Collection c) {
        throw new UnsupportedOperationException();
    }

    @Override
    public boolean retainAll(Collection c) {
        throw new UnsupportedOperationException();
    }

    @Override
    public void clear() {
        throw new UnsupportedOperationException();
    }

    @Override
    public void add(int index, Object element) {
        throw new UnsupportedOperationException();
    }

    @Override
    public boolean addAll(int index, Collection c) {
        throw new UnsupportedOperationException();
    }

    @Override
    public Object set(int index, Object element) {
        throw new UnsupportedOperationException();
    }

    @Override
    public Object remove(int index) {
        throw new UnsupportedOperationException();
    }

    @Override
    public List subList(int fromIndex, int toIndex) {
        if (fromIndex < 0) throw new IndexOutOfBoundsException("fromIndex = " + fromIndex);
        if (toIndex > size()) throw new IndexOutOfBoundsException("toIndex = " + toIndex);
        if (fromIndex > toIndex)
            throw new IllegalArgumentException(
                    "fromIndex(" + fromIndex + ") > toIndex(" + toIndex + ")");

        return new AbstractList() {
            private int mc = NativeArray.this.modCount;

            @Override
            public Object get(int index) {
                checkModCount(mc);
                return NativeArray.this.get(index + fromIndex);
            }

            @Override
            public int size() {
                checkModCount(mc);
                return toIndex - fromIndex;
            }
        };
    }

    private void checkModCount(int modCount) {
        if (this.modCount != modCount) {
            throw new ConcurrentModificationException();
        }
    }

    /** Internal representation of the JavaScript array's length property. */
    private long length;

    /** Attributes of the array's length property */
    private int lengthAttr = DONTENUM | PERMANENT;

    /** modCount required for subList/iterators */
    private transient int modCount;

    /**
     * Fast storage for dense arrays. Sparse arrays will use the superclass's hashtable storage
     * scheme.
     */
    private Object[] dense;

    /** True if all numeric properties are stored in {@code dense}. */
    private boolean denseOnly;

    /** The maximum size of {@code dense} that will be allocated initially. */
    private static int maximumInitialCapacity = 10000;

    /** The default capacity for {@code dense}. */
    private static final int DEFAULT_INITIAL_CAPACITY = 10;

    /** The factor to grow {@code dense} by. */
    private static final double GROW_FACTOR = 1.5;

    private static final int MAX_PRE_GROW_SIZE = (int) (Integer.MAX_VALUE / GROW_FACTOR);
}
