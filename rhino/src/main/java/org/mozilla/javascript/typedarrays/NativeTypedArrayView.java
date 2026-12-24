/* -*- Mode: java; tab-width: 8; indent-tabs-mode: nil; c-basic-offset: 4 -*-
 *
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/. */

package org.mozilla.javascript.typedarrays;

import static org.mozilla.javascript.ClassDescriptor.Destination.CTOR;
import static org.mozilla.javascript.ClassDescriptor.Destination.PROTO;
import static org.mozilla.javascript.SymbolKey.Kind.REGULAR;

import java.io.Serial;
import java.lang.reflect.Array;
import java.nio.ByteBuffer;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.Comparator;
import java.util.Iterator;
import java.util.List;
import java.util.ListIterator;
import java.util.Optional;
import java.util.RandomAccess;
import org.mozilla.javascript.AbstractEcmaObjectOperations;
import org.mozilla.javascript.ArrayLikeAbstractOperations;
import org.mozilla.javascript.ArrayLikeAbstractOperations.IterativeOperation;
import org.mozilla.javascript.ArrayLikeAbstractOperations.ReduceOperation;
import org.mozilla.javascript.Callable;
import org.mozilla.javascript.ClassDescriptor;
import org.mozilla.javascript.Constructable;
import org.mozilla.javascript.Context;
import org.mozilla.javascript.ExternalArrayData;
import org.mozilla.javascript.Function;
import org.mozilla.javascript.IteratorLikeIterable;
import org.mozilla.javascript.JSFunction;
import org.mozilla.javascript.LambdaConstructor;
import org.mozilla.javascript.NativeArray;
import org.mozilla.javascript.NativeArrayIterator;
import org.mozilla.javascript.NativeArrayIterator.ARRAY_ITERATOR_TYPE;
import org.mozilla.javascript.NativeObject;
import org.mozilla.javascript.ScriptRuntime;
import org.mozilla.javascript.Scriptable;
import org.mozilla.javascript.ScriptableObject;
import org.mozilla.javascript.SymbolKey;
import org.mozilla.javascript.TopLevel;
import org.mozilla.javascript.Undefined;
import org.mozilla.javascript.VarScope;
import org.mozilla.javascript.Wrapper;

/**
 * This class is the abstract parent for all of the various typed arrays. Each one shows a view of a
 * specific NativeArrayBuffer, and modifications here will affect the rest.
 */
public abstract class NativeTypedArrayView<T> extends NativeArrayBufferView
        implements List<T>, RandomAccess, ExternalArrayData {
    @Serial private static final long serialVersionUID = -4963053773152251274L;

    private static final ClassDescriptor DESCRIPTOR;
    private static final String TYPED_ARRAY_TAG = "%TypedArray%";
    private static final SymbolKey TYPED_ARRAY = new SymbolKey(TYPED_ARRAY_TAG, REGULAR);

    static {
        DESCRIPTOR =
                new ClassDescriptor.Builder(
                                TYPED_ARRAY,
                                "TypedArray",
                                0,
                                NativeTypedArrayView::typeError,
                                NativeTypedArrayView::typeError)
                        .withProp(PROTO, "buffer", NativeTypedArrayView::js_buffer, null, DONTENUM)
                        .withProp(
                                PROTO,
                                "byteLength",
                                NativeTypedArrayView::js_byteLength,
                                null,
                                DONTENUM)
                        .withProp(
                                PROTO,
                                "byteOffset",
                                NativeTypedArrayView::js_byteOffset,
                                null,
                                DONTENUM)
                        .withProp(PROTO, "length", NativeTypedArrayView::js_length, null, DONTENUM)
                        .withProp(
                                PROTO,
                                SymbolKey.TO_STRING_TAG,
                                NativeTypedArrayView::js_toStringTag,
                                null,
                                DONTENUM)
                        .withMethod(PROTO, "at", 1, NativeTypedArrayView::js_at)
                        .withMethod(PROTO, "copyWithin", 2, NativeTypedArrayView::js_copyWithin)
                        .withMethod(PROTO, "entries", 0, NativeTypedArrayView::js_entries)
                        .withMethod(PROTO, "every", 1, NativeTypedArrayView::js_every)
                        .withMethod(PROTO, "fill", 1, NativeTypedArrayView::js_fill)
                        .withMethod(PROTO, "filter", 1, NativeTypedArrayView::js_filter)
                        .withMethod(PROTO, "find", 1, NativeTypedArrayView::js_find)
                        .withMethod(PROTO, "findIndex", 1, NativeTypedArrayView::js_findIndex)
                        .withMethod(PROTO, "findLast", 1, NativeTypedArrayView::js_findLast)
                        .withMethod(
                                PROTO, "findLastIndex", 1, NativeTypedArrayView::js_findLastIndex)
                        .withMethod(PROTO, "forEach", 1, NativeTypedArrayView::js_forEach)
                        .withMethod(PROTO, "includes", 1, NativeTypedArrayView::js_includes)
                        .withMethod(PROTO, "indexOf", 1, NativeTypedArrayView::js_indexOf)
                        .withMethod(PROTO, "join", 1, NativeTypedArrayView::js_join)
                        .withMethod(PROTO, "keys", 0, NativeTypedArrayView::js_keys)
                        .withMethod(PROTO, "lastIndexOf", 1, NativeTypedArrayView::js_lastIndexOf)
                        .withMethod(PROTO, "map", 1, NativeTypedArrayView::js_map)
                        .withMethod(PROTO, "reduce", 1, NativeTypedArrayView::js_reduce)
                        .withMethod(PROTO, "reduceRight", 1, NativeTypedArrayView::js_reduceRight)
                        .withMethod(PROTO, "reverse", 0, NativeTypedArrayView::js_reverse)
                        .withMethod(PROTO, "set", 1, NativeTypedArrayView::js_set)
                        .withMethod(PROTO, "slice", 2, NativeTypedArrayView::js_slice)
                        .withMethod(PROTO, "some", 1, NativeTypedArrayView::js_some)
                        .withMethod(PROTO, "sort", 1, NativeTypedArrayView::js_sort)
                        .withMethod(PROTO, "subarray", 2, NativeTypedArrayView::js_subarray)
                        .withMethod(
                                PROTO, "toLocaleString", 0, NativeTypedArrayView::js_toLocaleString)
                        .withMethod(PROTO, "toReversed", 0, NativeTypedArrayView::js_toReversed)
                        .withMethod(PROTO, "toSorted", 1, NativeTypedArrayView::js_toSorted)
                        .withMethod(PROTO, "toString", 0, NativeTypedArrayView::js_toString)
                        .withMethod(PROTO, "values", 0, NativeTypedArrayView::js_values)
                        .withMethod(PROTO, "with", 2, NativeTypedArrayView::js_with)
                        .withMethod(PROTO, SymbolKey.ITERATOR, 0, NativeTypedArrayView::js_iterator)
                        .withMethod(CTOR, "from", 1, NativeTypedArrayView::js_from)
                        .withMethod(CTOR, "of", 0, NativeTypedArrayView::js_of)
                        .build();
    }

    static Object typeError(
            Context cx, JSFunction f, Object nt, VarScope s, Object thisObj, Object[] args) {
        throw ScriptRuntime.typeError("Not callable as function");
    }

    /**
     * The length in elements of the array. For auto-length views (ES2025), this is not used but is
     * recalculated when the buffer changes size.
     */
    private final int length;

    /**
     * True if this is an auto-length view (ES2025). Auto-length views are created when a TypedArray
     * is constructed on a resizable ArrayBuffer without specifying a length.
     */
    private final boolean isAutoLength;

    protected NativeTypedArrayView() {
        super();
        length = 0;
        isAutoLength = false;
    }

    /**
     * Construct a TypedArray view over an ArrayBuffer. If len is negative, creates an auto-length
     * view (ES2025) that tracks the buffer's size dynamically.
     */
    protected NativeTypedArrayView(NativeArrayBuffer ab, int off, int len, int byteLen) {
        super(ab, off, byteLen);
        this.isAutoLength = (len < 0);
        this.length = len;
    }

    // Array properties implementation.
    // Typed array objects are "Integer-indexed exotic objects" in the ECMAScript spec.
    // Integer properties, and string properties that can be converted to integer indices,
    // behave differently than in other types of JavaScript objects, in that they are
    // silently ignored (and always valued as "undefined") when they are out of bounds.

    @Override
    public Object get(int index, Scriptable start) {
        return js_get(index);
    }

    @Override
    public Object get(String name, Scriptable start) {
        Optional<Double> num = ScriptRuntime.canonicalNumericIndexString(name);
        if (num.isPresent()) {
            // Now we had a valid number, so no matter what we try to return an array element
            int ix = toIndex(num.get());
            if (ix >= 0) {
                return js_get(ix);
            }
        }
        return super.get(name, start);
    }

    /** A typed array has an own indexed property for every element in its bounds. */
    @Override
    protected boolean mayHaveIndexedProperties() {
        return true;
    }

    @Override
    public boolean has(int index, Scriptable start) {
        return !checkIndex(index);
    }

    @Override
    public boolean has(String name, Scriptable start) {
        Optional<Double> num = ScriptRuntime.canonicalNumericIndexString(name);
        if (num.isPresent()) {
            int ix = toIndex(num.get());
            if (ix >= 0) {
                return !checkIndex(ix);
            }
        }
        return super.has(name, start);
    }

    @Override
    public void put(int index, Scriptable start, Object val) {
        js_set(index, val);
    }

    @Override
    public void put(String name, Scriptable start, Object val) {
        Optional<Double> num = ScriptRuntime.canonicalNumericIndexString(name);
        if (num.isPresent()) {
            int ix = toIndex(num.get());
            if (ix >= 0) {
                js_set(ix, val);
            }
        } else {
            super.put(name, start, val);
        }
    }

    @Override
    protected boolean putOwnProperty(int index, Scriptable start, Object val, boolean isThrow) {
        if (start != this) {
            return super.putOwnProperty(index, start, val, isThrow);
        }
        put(index, start, val);
        return true;
    }

    @Override
    protected boolean putOwnProperty(String name, Scriptable start, Object val, boolean isThrow) {
        if (start != this || !ScriptRuntime.canonicalNumericIndexString(name).isPresent()) {
            return super.putOwnProperty(name, start, val, isThrow);
        }
        put(name, start, val);
        return true;
    }

    @Override
    public boolean delete(int index) {
        return arrayBuffer.isDetached() || index < 0 || index >= getLength();
    }

    @Override
    public boolean delete(String name) {
        Optional<Double> num = ScriptRuntime.canonicalNumericIndexString(name);
        if (!num.isPresent()) {
            // No delete for indexed elements, so only delete if "name" is not a number
            return super.delete(name);
        }
        double index = num.get();
        return arrayBuffer.isDetached() || index < 0 || index >= getLength();
    }

    @Override
    protected int getExternalElementCount() {
        return isTypedArrayOutOfBounds() ? 0 : getLength();
    }

    @Override
    protected DescriptorInfo getOwnPropertyDescriptor(Context cx, Object id) {
        if (!ScriptRuntime.isSymbol(id)) {
            Optional<Double> num =
                    ScriptRuntime.canonicalNumericIndexString(ScriptRuntime.toString(id));
            if (num.isPresent()) {
                int idx = toIndex(num.get());
                return checkIndex(idx) ? null : buildDataDescriptor(js_get(idx), EMPTY);
            }
        }
        return super.getOwnPropertyDescriptor(cx, id);
    }

    private boolean isFixedLength() {
        return !isAutoLength && !arrayBuffer.isResizable();
    }

    @Override
    public boolean preventExtensions() {
        if (!isFixedLength()) {
            return false;
        }
        return super.preventExtensions();
    }

    @Override
    protected boolean defineOwnProperty(
            Context cx, Object id, DescriptorInfo desc, boolean checkValid) {
        if (id instanceof CharSequence) {
            // Definition of [[DefineOwnProperty]] for typed array from the spec
            Optional<Double> num = ScriptRuntime.canonicalNumericIndexString(id.toString());
            if (num.isPresent()) {
                int idx = num.get().intValue();
                if (checkIndex(idx)) {
                    if (checkValid) {
                        throw ScriptRuntime.typeErrorById(
                                "msg.typed.array.index.out.of.bounds", idx, 0, getLength());
                    }

                    // Out-of-bounds: coerce value then return false.
                    if (desc.hasValue()) {
                        toNumeric(desc.value);
                    }
                    return false;
                }
                if (desc.isConfigurable(false)) {
                    return false;
                }
                if (desc.isEnumerable(false)) {
                    return false;
                }
                if (desc.isAccessorDescriptor()) {
                    return false;
                }
                if (desc.isWritable(false)) {
                    return false;
                }
                if (desc.hasValue()) {
                    js_set(idx, desc.value);
                }
                return true;
            }
        }

        // Default implementation assumes we have a slot map -- we need to override
        // in this case.
        if (!ScriptRuntime.isSymbol(id)) {
            var s = ScriptRuntime.toStringIdOrIndex(id);
            if (s.getStringId() == null) {
                int idx = s.getIndex();
                if (checkIndex(idx)) {
                    if (checkValid) {
                        throw ScriptRuntime.typeErrorById(
                                "msg.typed.array.index.out.of.bounds", idx, 0, getLength());
                    }

                    // Out-of-bounds: coerce value then return false.
                    if (desc.hasValue()) {
                        toNumeric(desc.value);
                    }
                    return false;
                }
                if (desc.hasValue()) {
                    js_set(idx, desc.value);
                    return true;
                }
            }
        }

        return super.defineOwnProperty(cx, id, desc, checkValid);
    }

    /**
     * To aid in parsing: Return a positive (or zero) integer if the double is a valid array index,
     * and -1 if not.
     */
    private static int toIndex(double num) {
        int ix = (int) num;
        if (ix == num && ix >= 0) {
            return ix;
        }
        return -1;
    }

    // Actual functions

    static JSFunction init(Context cx, VarScope scope, boolean sealed) {
        var res = scope.get(TYPED_ARRAY, scope);
        if (res == NOT_FOUND) {
            res = DESCRIPTOR.buildConstructor(cx, scope, new NativeObject(), false);
        }
        return (JSFunction) res;
    }

    static JSFunction initSubClass(
            Context cx, VarScope scope, ClassDescriptor desc, boolean sealed) {
        var ta = init(cx, scope, sealed);
        var proto = new NativeObject();
        var ctor = desc.buildConstructor(cx, scope, proto, sealed);
        proto.setPrototype((Scriptable) ta.getPrototypeProperty());
        proto.setParentScope(scope);
        ctor.setPrototype(ta);
        return ctor;
    }

    // Detect incompatibility between BigInt and non-BigInt classes
    private static boolean isContentCompatible(
            NativeTypedArrayView<?> o1, NativeTypedArrayView<?> o2) {
        if (o1 instanceof NativeBigIntArrayView) {
            return o2 instanceof NativeBigIntArrayView;
        }
        return !(o2 instanceof NativeBigIntArrayView);
    }

    /**
     * Copies {@code count} elements as raw bytes, which keeps the bit pattern of every value (NaN
     * payloads included). Both views must have the same element type. Overlapping ranges in the
     * same buffer are copied byte by byte in the direction the spec's CopyWithin uses, so no
     * temporary copy of the data is made.
     */
    private static void copyElementBytes(
            NativeTypedArrayView<?> src,
            int srcIndex,
            NativeTypedArrayView<?> dst,
            int dstIndex,
            int count) {
        int bytesPerElement = src.getBytesPerElement();
        int countBytes = count * bytesPerElement;
        int fromByte = src.offset + srcIndex * bytesPerElement;
        int toByte = dst.offset + dstIndex * bytesPerElement;
        ByteBuffer from = src.arrayBuffer.buffer;
        ByteBuffer to = dst.arrayBuffer.buffer;
        if (src.arrayBuffer != dst.arrayBuffer) {
            ByteBuffer fromSlice = from.duplicate();
            fromSlice.clear();
            fromSlice.position(fromByte);
            fromSlice.limit(fromByte + countBytes);
            ByteBuffer toSlice = to.duplicate();
            toSlice.clear();
            toSlice.position(toByte);
            toSlice.put(fromSlice);
        } else if (fromByte < toByte && toByte < fromByte + countBytes) {
            for (int i = countBytes - 1; i >= 0; i--) {
                to.put(toByte + i, from.get(fromByte + i));
            }
        } else {
            for (int i = 0; i < countBytes; i++) {
                to.put(toByte + i, from.get(fromByte + i));
            }
        }
    }

    /** Returns {@code true}, if the index is wrong. */
    protected boolean checkIndex(int index) {
        return isTypedArrayOutOfBounds() || ((index < 0) || (index >= getLength()));
    }

    /**
     * Enusres that the index is in the given range
     *
     * @throws IndexOutOfBoundsException when index is out of range
     */
    protected void ensureIndex(int index) {
        if (checkIndex(index)) {
            throw new IndexOutOfBoundsException("Index: " + index + ", length: " + getLength());
        }
    }

    /**
     * Return the number of bytes represented by each element in the array. This can be useful when
     * wishing to manipulate the byte array directly from Java.
     */
    public abstract int getBytesPerElement();

    protected abstract Object js_get(int index);

    protected abstract Object js_set(int index, Object c);

    protected Object toNumeric(Object num) {
        return ScriptRuntime.toNumber(num);
    }

    private static NativeArrayBuffer makeArrayBuffer(
            Context cx, VarScope scope, int len, int bytesPerElement) {
        return (NativeArrayBuffer)
                cx.newObject(
                        scope,
                        NativeArrayBuffer.ARRAY_CLASS_NAME,
                        new Object[] {(double) len * bytesPerElement});
    }

    protected interface TypedArrayConstructable {
        NativeTypedArrayView<?> construct(NativeArrayBuffer ab, int off, int len);
    }

    protected interface RealThis {
        NativeTypedArrayView<?> realThis(Scriptable thisObj);
    }

    protected static NativeTypedArrayView<?> js_constructor(
            Context cx,
            JSFunction f,
            Object nt,
            VarScope s,
            Object thisObj,
            Object[] args,
            TypedArrayConstructable constructable,
            int bytesPerElement,
            TopLevel.Builtins type) {
        var array = js_constructor(cx, s, args, constructable, bytesPerElement);
        ScriptRuntime.setBuiltinProtoAndParent(array, f, nt, s, type);
        return array;
    }

    protected static NativeTypedArrayView<?> js_constructor(
            Context cx,
            VarScope scope,
            Object[] args,
            TypedArrayConstructable constructable,
            int bytesPerElement) {
        if (!isArg(args, 0)) {
            return constructable.construct(new NativeArrayBuffer(), 0, 0);
        }

        final Object arg0 = args[0];
        if (arg0 == null) {
            return constructable.construct(new NativeArrayBuffer(), 0, 0);
        }

        if ((arg0 instanceof Number) || (arg0 instanceof String)) {
            // Create a zeroed-out array of a certain length
            int length = ScriptRuntime.toInt32(arg0);
            NativeArrayBuffer buffer = makeArrayBuffer(cx, scope, length, bytesPerElement);
            return constructable.construct(buffer, 0, length);
        }

        if (arg0 instanceof NativeTypedArrayView) {
            // Copy elements from the old array and convert them into our own
            NativeTypedArrayView<?> src = (NativeTypedArrayView<?>) arg0;
            if (src.isTypedArrayOutOfBounds()) {
                throw ScriptRuntime.typeErrorById("msg.typed.array.out.of.bounds");
            }
            int srcLen = src.getLength();
            NativeArrayBuffer na = makeArrayBuffer(cx, scope, srcLen, bytesPerElement);
            NativeTypedArrayView<?> v = constructable.construct(na, 0, srcLen);
            if (!isContentCompatible(src, v)) {
                throw ScriptRuntime.typeErrorById("msg.typed.array.content.mismatch");
            }

            if (src.getClass() == v.getClass()) {
                copyElementBytes(src, 0, v, 0, srcLen);
            } else {
                for (int i = 0; i < srcLen; i++) {
                    v.js_set(i, src.js_get(i));
                }
            }
            return v;
        }

        if (arg0 instanceof NativeArrayBuffer) {
            // Make a slice of an existing buffer, with shared storage
            NativeArrayBuffer na = (NativeArrayBuffer) arg0;
            int byteOff = isArg(args, 1) ? ScriptRuntime.toIndex(args[1]) : 0;

            if ((byteOff % bytesPerElement) != 0) {
                throw ScriptRuntime.rangeErrorById(
                        "msg.typed.array.bad.offset.byte.size", byteOff, bytesPerElement);
            }

            int newLength = isArg(args, 2) ? ScriptRuntime.toIndex(args[2]) : -1;
            if (na.isDetached()) {
                throw ScriptRuntime.typeErrorById("msg.arraybuf.detached");
            }
            int bufferByteLength = na.getLength();

            if (newLength < 0 && na.isResizable()) {
                if (byteOff > bufferByteLength) {
                    throw ScriptRuntime.rangeErrorById("msg.typed.array.bad.offset", byteOff);
                }
                // Keep -1 as length to denote a resizable array
            } else {
                int newByteLength;
                if (newLength < 0) {
                    newByteLength = bufferByteLength - byteOff;
                    if ((bufferByteLength % bytesPerElement) != 0) {
                        throw ScriptRuntime.rangeErrorById(
                                "msg.typed.array.bad.buffer.length.byte.size",
                                newByteLength,
                                bytesPerElement);
                    }
                    if (newByteLength < 0) {
                        throw ScriptRuntime.rangeErrorById("msg.typed.array.bad.offset", byteOff);
                    }
                } else {
                    newByteLength = newLength * bytesPerElement;
                    if (byteOff + newByteLength > bufferByteLength) {
                        throw ScriptRuntime.rangeErrorById(
                                "msg.typed.array.bad.length", newByteLength);
                    }
                }
                newLength = newByteLength / bytesPerElement;
            }
            return constructable.construct(na, byteOff, newLength);
        }

        if (ScriptRuntime.isObject(arg0)) {
            Scriptable obj = (Scriptable) arg0;
            Object iter = ScriptableObject.getProperty(obj, SymbolKey.ITERATOR);

            if (iter instanceof JSFunction jsf) {
                if (jsf.getDescriptor() == NativeArray.ITERATOR_DESCRIPTOR) {
                    if (arg0 instanceof NativeArray) {
                        // Copy elements of the array and convert them to the correct type
                        NativeArray array = (NativeArray) arg0;

                        NativeArrayBuffer na =
                                makeArrayBuffer(cx, scope, array.size(), bytesPerElement);
                        NativeTypedArrayView<?> v = constructable.construct(na, 0, array.size());
                        for (int i = 0; i < array.size(); i++) {
                            // we have to call this here to get the raw value;
                            // null has to be forewoded as null
                            final Object value = array.get(i, array);
                            if (value == Scriptable.NOT_FOUND || value == Undefined.instance) {
                                v.js_set(i, ScriptRuntime.NaNobj);
                            } else if (value instanceof Wrapper) {
                                v.js_set(i, ((Wrapper) value).unwrap());
                            } else {
                                v.js_set(i, value);
                            }
                        }
                        return v;
                    }

                    if (ScriptRuntime.isArrayObject(arg0)) {
                        // Copy elements of the array and convert them to the correct type
                        Object[] arrayElements =
                                ScriptRuntime.getArrayElements(cx, (Scriptable) arg0);

                        NativeArrayBuffer na =
                                makeArrayBuffer(cx, scope, arrayElements.length, bytesPerElement);
                        NativeTypedArrayView<?> v =
                                constructable.construct(na, 0, arrayElements.length);
                        for (int i = 0; i < arrayElements.length; i++) {
                            v.js_set(i, arrayElements[i]);
                        }
                        return v;
                    }
                }
            }

            final Object[] arrayElements;

            if ((iter != Scriptable.NOT_FOUND) && !Undefined.isUndefined(iter)) {
                final Object iterator = ScriptRuntime.callIterator(obj, cx, scope);
                if (!Undefined.isUndefined(iterator)) {
                    final ArrayList<Object> elems = new ArrayList<>();
                    try (IteratorLikeIterable it = new IteratorLikeIterable(cx, scope, iterator)) {
                        for (Object temp : it) {
                            elems.add(temp);
                        }
                    }
                    arrayElements = elems.toArray();
                } else {
                    arrayElements = ScriptRuntime.getArrayElements(cx, obj);
                }
            } else {
                arrayElements = ScriptRuntime.getArrayElements(cx, obj);
            }

            NativeArrayBuffer na =
                    makeArrayBuffer(cx, scope, arrayElements.length, bytesPerElement);
            NativeTypedArrayView<?> v = constructable.construct(na, 0, arrayElements.length);
            for (int i = 0; i < arrayElements.length; i++) {
                v.js_set(i, arrayElements[i]);
            }
            return v;
        }

        throw ScriptRuntime.constructError("Error", "invalid argument");
    }

    private void setRange(NativeTypedArrayView<?> source, double dbloff) {
        if (isTypedArrayOutOfBounds()) {
            throw ScriptRuntime.typeErrorById("msg.typed.array.out.of.bounds");
        }
        int targetLength = getLength();

        if (source.isTypedArrayOutOfBounds()) {
            throw ScriptRuntime.typeErrorById("msg.typed.array.out.of.bounds");
        }

        int srcLength = source.getLength();

        if (dbloff > targetLength) {
            throw ScriptRuntime.rangeErrorById("msg.typed.array.bad.offset", dbloff);
        }

        if (srcLength + dbloff > targetLength) {
            throw ScriptRuntime.rangeErrorById("msg.typed.array.bad.source.array");
        }

        if ((this instanceof NativeBigIntArrayView) != (source instanceof NativeBigIntArrayView)) {
            throw ScriptRuntime.typeErrorById("msg.typed.array.type.mismatch");
        }

        int targetOffset = (int) dbloff;
        if (source.getClass() == getClass()) {
            copyElementBytes(source, 0, this, targetOffset, srcLength);
        } else if (source.arrayBuffer == arrayBuffer) {
            // Copy to temporary space first, as per spec, to avoid messing up overlapping copies
            Object[] tmp = new Object[srcLength];
            for (int i = 0; i < srcLength; i++) {
                tmp[i] = source.js_get(i);
            }
            for (int i = 0; i < srcLength; i++) {
                js_set(i + targetOffset, tmp[i]);
            }
        } else {
            for (int i = 0; i < srcLength; i++) {
                js_set(i + targetOffset, source.js_get(i));
            }
        }
    }

    private void setRange(Context cx, VarScope scope, Object source, double dbloff) {
        if (isTypedArrayOutOfBounds()) {
            throw ScriptRuntime.typeErrorById("msg.typed.array.out.of.bounds");
        }
        int targetLength = getLength();
        // ES6: a primitive source (string, number, boolean, symbol, bigint) is converted to an
        // object; only null and undefined throw a TypeError
        Scriptable src = ScriptRuntime.toObject(cx, scope, source);
        long srcLength = AbstractEcmaObjectOperations.lengthOfArrayLike(cx, src);

        if (dbloff > targetLength) {
            throw ScriptRuntime.rangeErrorById("msg.typed.array.bad.offset", dbloff);
        }

        if (srcLength + dbloff > targetLength) {
            throw ScriptRuntime.rangeErrorById("msg.typed.array.bad.source.array");
        }

        int targetOffset = (int) dbloff;

        for (int k = 0; k < srcLength; k++) {
            // Get(src, k) also finds elements inherited from the prototype chain
            Object value = ScriptableObject.getProperty(src, k);
            if (value == Scriptable.NOT_FOUND) {
                value = Undefined.instance;
            }
            js_set(k + targetOffset, value);
        }
    }

    /**
     * Check if this TypedArray view is out of bounds (ES2025). For auto-length views, updates the
     * length before checking. Returns true if the buffer is detached or the offset is out of range.
     */
    public boolean isTypedArrayOutOfBounds() {
        if (arrayBuffer.isDetached() || outOfRange) {
            return true;
        }
        int bufferByteLength = arrayBuffer.getLength();
        int offsetEnd =
                isAutoLength ? bufferByteLength : offset + (getLength() * getBytesPerElement());
        return offset > bufferByteLength || offsetEnd > bufferByteLength;
    }

    /**
     * Method to allow implementation of
     * https://tc39.es/ecma262/multipage/indexed-collections.html#sec-validatetypedarray, but only
     * return the actual length since we don't really need to create a witness record.
     */
    protected int validateAndGetLength() {
        if (isTypedArrayOutOfBounds()) {
            throw ScriptRuntime.typeErrorById("msg.typed.array.out.of.bounds");
        }

        // Check if the buffer is detached, and whether the length is
        // in range. DETACHED is valid value of length if the byte
        // buffer is detached, but should always result in this
        // operation throwing so we don't need to represent it as a
        // numerical value.
        return getLength();
    }

    private static NativeTypedArrayView realThis(Object thisObj) {
        return LambdaConstructor.convertThisObject(thisObj, NativeTypedArrayView.class);
    }

    private static Object js_buffer(Scriptable thisObj) {
        return realThis(thisObj).arrayBuffer;
    }

    private static Object js_toStringTag(Scriptable thisObj) {
        if (NativeTypedArrayView.class.isInstance(thisObj)) {
            return thisObj.getClassName();
        }
        return Undefined.instance;
    }

    private static Object js_byteLength(Scriptable thisObj) {
        NativeTypedArrayView<?> o = realThis(thisObj);
        if (o.isTypedArrayOutOfBounds()) {
            return 0;
        }
        if (!o.isAutoLength) {
            return o.byteLength;
        }
        return o.getLength() * o.getBytesPerElement();
    }

    private static Object js_byteOffset(Scriptable thisObj) {
        NativeTypedArrayView<?> o = realThis(thisObj);
        if (o.isTypedArrayOutOfBounds()) {
            return 0;
        }
        return o.getOffset();
    }

    private int getOffset() {
        return offset;
    }

    private static Object js_length(Scriptable thisObj) {
        NativeTypedArrayView<?> o = realThis(thisObj);
        if (o.isTypedArrayOutOfBounds()) {
            return 0;
        }
        return o.getLength();
    }

    int getLength() {
        if (!isAutoLength) {
            return length;
        }
        return (arrayBuffer.getLength() - offset) / getBytesPerElement();
    }

    private static String js_toString(
            Context cx, JSFunction f, Object nt, VarScope s, Object thisObj, Object[] args) {
        return js_toStringInternal(cx, s, thisObj, args, false);
    }

    private static String js_toLocaleString(
            Context cx, JSFunction f, Object nt, VarScope s, Object thisObj, Object[] args) {
        return js_toStringInternal(cx, s, thisObj, args, true);
    }

    private static String js_toStringInternal(
            Context cx, VarScope scope, Object thisObj, Object[] args, boolean useLocale) {
        NativeTypedArrayView<?> self = realThis(thisObj);
        if (self.isTypedArrayOutOfBounds()) {
            throw ScriptRuntime.typeErrorById("msg.typed.array.out.of.bounds");
        }

        StringBuilder builder = new StringBuilder();
        int len = self.getLength();
        if (len > 0) {
            Object elem = self.getElemForToString(cx, scope, 0, useLocale);
            builder.append(ScriptRuntime.toString(elem));
        }
        for (int i = 1; i < len; i++) {
            builder.append(',');
            Object elem = self.getElemForToString(cx, scope, i, useLocale);
            builder.append(ScriptRuntime.toString(elem));
        }
        return builder.toString();
    }

    private Object getElemForToString(Context cx, VarScope scope, int index, boolean useLocale) {
        var elem = js_get(index);
        if (useLocale) {
            var toLocaleString = ScriptRuntime.getPropAndThis(elem, "toLocaleString", cx, scope);
            return toLocaleString.call(cx, scope, ScriptRuntime.emptyArgs);
        } else {
            return elem;
        }
    }

    private static Object js_entries(
            Context cx, JSFunction f, Object nt, VarScope s, Object thisObj, Object[] args) {
        NativeTypedArrayView<?> self = realThis(thisObj);
        if (self.isTypedArrayOutOfBounds()) {
            throw ScriptRuntime.typeErrorById("msg.typed.array.out.of.bounds");
        }
        return new NativeArrayIterator(s, self, ARRAY_ITERATOR_TYPE.ENTRIES);
    }

    private static Object js_every(
            Context cx, JSFunction f, Object nt, VarScope s, Object thisObj, Object[] args) {
        NativeTypedArrayView<?> self = realThis(thisObj);
        return ArrayLikeAbstractOperations.coercibleIterativeMethod(
                cx, IterativeOperation.EVERY, s, self, args, self.validateAndGetLength());
    }

    private static Object js_filter(
            Context cx, JSFunction f, Object nt, VarScope s, Object thisObj, Object[] args) {
        NativeTypedArrayView<?> self = realThis(thisObj);
        Scriptable array =
                (Scriptable)
                        ArrayLikeAbstractOperations.coercibleIterativeMethod(
                                cx,
                                IterativeOperation.FILTER,
                                s,
                                self,
                                args,
                                self.validateAndGetLength());
        long newLen = NativeArray.getLengthProperty(cx, array);
        NativeTypedArrayView<?> newArray =
                self.typedArraySpeciesCreate(cx, s, new Object[] {newLen}, "filter");
        for (int i = 0; i < newLen; i++) {
            newArray.js_set(i, array.get(i, array));
        }
        return newArray;
    }

    private static Object js_find(
            Context cx, JSFunction f, Object nt, VarScope s, Object thisObj, Object[] args) {
        NativeTypedArrayView<?> self = realThis(thisObj);
        return ArrayLikeAbstractOperations.coercibleIterativeMethod(
                cx, IterativeOperation.FIND, s, self, args, self.validateAndGetLength());
    }

    private static Object js_findIndex(
            Context cx, JSFunction f, Object nt, VarScope s, Object thisObj, Object[] args) {
        NativeTypedArrayView<?> self = realThis(thisObj);
        return ArrayLikeAbstractOperations.coercibleIterativeMethod(
                cx, IterativeOperation.FIND_INDEX, s, self, args, self.validateAndGetLength());
    }

    private static Object js_findLast(
            Context cx, JSFunction f, Object nt, VarScope s, Object thisObj, Object[] args) {
        NativeTypedArrayView<?> self = realThis(thisObj);
        return ArrayLikeAbstractOperations.coercibleIterativeMethod(
                cx, IterativeOperation.FIND_LAST, s, self, args, self.validateAndGetLength());
    }

    private static Object js_findLastIndex(
            Context cx, JSFunction f, Object nt, VarScope s, Object thisObj, Object[] args) {
        NativeTypedArrayView<?> self = realThis(thisObj);
        return ArrayLikeAbstractOperations.coercibleIterativeMethod(
                cx, IterativeOperation.FIND_LAST_INDEX, s, self, args, self.validateAndGetLength());
    }

    private static Object js_forEach(
            Context cx, JSFunction f, Object nt, VarScope s, Object thisObj, Object[] args) {
        NativeTypedArrayView<?> self = realThis(thisObj);
        return ArrayLikeAbstractOperations.coercibleIterativeMethod(
                cx, IterativeOperation.FOR_EACH, s, self, args, self.validateAndGetLength());
    }

    private static Boolean js_includes(
            Context cx, JSFunction f, Object nt, VarScope s, Object thisObj, Object[] args) {
        NativeTypedArrayView<?> self = realThis(thisObj);
        long len = self.validateAndGetLength();

        Object compareTo = args.length > 0 ? args[0] : Undefined.instance;

        if (len == 0) return Boolean.FALSE;

        long start;
        if (args.length < 2) {
            start = 0;
        } else {
            start = (long) ScriptRuntime.toInteger(args[1]);
            if (start < 0) {
                start += len;
                if (start < 0) start = 0;
            }
            if (start > len - 1) return Boolean.FALSE;
        }
        for (int i = (int) start; i < len; i++) {
            Object val = self.js_get(i);
            if (ScriptRuntime.sameZero(val, compareTo)) {
                return Boolean.TRUE;
            }
        }
        return Boolean.FALSE;
    }

    private static Object js_indexOf(
            Context cx, JSFunction f, Object nt, VarScope s, Object thisObj, Object[] args) {
        NativeTypedArrayView<?> self = realThis(thisObj);
        long len = self.validateAndGetLength();

        Object compareTo = args.length > 0 ? args[0] : Undefined.instance;

        if (len == 0) return -1;

        long start;
        if (args.length < 2) {
            // default
            start = 0;
        } else {
            start = (long) ScriptRuntime.toInteger(args[1]);
            if (start < 0) {
                start += len;
                if (start < 0) start = 0;
            }
            if (start > len - 1) return -1;
        }
        for (int i = (int) start; i < len; i++) {
            if (self.has(i, self)) {
                Object val = self.js_get(i);
                if (val != NOT_FOUND && ScriptRuntime.shallowEq(val, compareTo)) {
                    return (long) i;
                }
            }
        }
        return -1;
    }

    private static Object js_iterator(
            Context cx, JSFunction f, Object nt, VarScope s, Object thisObj, Object[] args) {
        return js_values(cx, f, nt, s, thisObj, args);
    }

    private static Object js_keys(
            Context cx, JSFunction f, Object nt, VarScope s, Object thisObj, Object[] args) {
        NativeTypedArrayView<?> self = realThis(thisObj);
        if (self.isTypedArrayOutOfBounds()) {
            throw ScriptRuntime.typeErrorById("msg.typed.array.out.of.bounds");
        }
        return new NativeArrayIterator(s, self, ARRAY_ITERATOR_TYPE.KEYS);
    }

    private static Object js_lastIndexOf(
            Context cx, JSFunction f, Object nt, VarScope s, Object thisObj, Object[] args) {
        NativeTypedArrayView<?> self = realThis(thisObj);
        long len = self.validateAndGetLength();

        Object compareTo = args.length > 0 ? args[0] : Undefined.instance;

        if (len == 0) return -1;

        long start;
        if (args.length < 2) {
            // default
            start = len - 1L;
        } else {
            start = (long) ScriptRuntime.toInteger(args[1]);
            if (start >= len) start = len - 1L;
            else if (start < 0) start += len;
            if (start < 0) return -1;
        }
        for (int i = (int) start; i >= 0; i--) {
            if (self.has(i, self)) {
                Object val = self.js_get(i);
                if (val != NOT_FOUND && ScriptRuntime.shallowEq(val, compareTo)) {
                    return (long) i;
                }
            }
        }
        return -1;
    }

    private static Object js_map(
            Context cx, JSFunction f, Object nt, VarScope s, Object thisObj, Object[] args) {
        NativeTypedArrayView<?> self = realThis(thisObj);
        long len = self.validateAndGetLength();
        NativeTypedArrayView<?> newArray =
                self.typedArraySpeciesCreate(cx, s, new Object[] {len}, "map");
        Scriptable array =
                (Scriptable)
                        ArrayLikeAbstractOperations.coercibleIterativeMethod(
                                cx, IterativeOperation.MAP, s, thisObj, args, len);
        for (int i = 0; i < len; i++) {
            newArray.js_set(i, array.get(i, array));
        }
        return newArray;
    }

    private static Object js_reduce(
            Context cx, JSFunction f, Object nt, VarScope s, Object thisObj, Object[] args) {
        NativeTypedArrayView<?> self = realThis(thisObj);
        return ArrayLikeAbstractOperations.reduceMethodWithLength(
                cx, ReduceOperation.REDUCE, s, self, args, self.validateAndGetLength());
    }

    private static Object js_reduceRight(
            Context cx, JSFunction f, Object nt, VarScope s, Object thisObj, Object[] args) {
        NativeTypedArrayView<?> self = realThis(thisObj);
        return ArrayLikeAbstractOperations.reduceMethodWithLength(
                cx, ReduceOperation.REDUCE_RIGHT, s, self, args, self.validateAndGetLength());
    }

    private static Scriptable js_slice(
            Context cx, JSFunction f, Object nt, VarScope s, Object thisObj, Object[] args) {
        NativeTypedArrayView<?> self = realThis(thisObj);
        long srcLength = self.validateAndGetLength();

        long begin, end;
        if (args.length == 0) {
            begin = 0;
            end = srcLength;
        } else {
            begin =
                    ArrayLikeAbstractOperations.toSliceIndex(
                            ScriptRuntime.toInteger(args[0]), srcLength);
            if (args.length == 1 || args[1] == Undefined.instance) {
                end = srcLength;
            } else {
                end =
                        ArrayLikeAbstractOperations.toSliceIndex(
                                ScriptRuntime.toInteger(args[1]), srcLength);
            }
        }

        if (end - begin > Integer.MAX_VALUE) {
            String msg = ScriptRuntime.getMessageById("msg.arraylength.bad");
            throw ScriptRuntime.rangeError(msg);
        }

        long count = Math.max(end - begin, 0);

        var a = self.typedArraySpeciesCreate(cx, s, new Object[] {count}, "slice");

        if (count > 0) {
            if (self.isTypedArrayOutOfBounds()) {
                throw ScriptRuntime.typeErrorById("msg.typed.array.out.of.bounds");
            }

            end = Math.min(end, self.getLength());

            if (a.getClass() == self.getClass()) {
                int bytesPerElement = self.getBytesPerElement();
                ByteBuffer src = self.arrayBuffer.buffer;
                ByteBuffer dst = a.arrayBuffer.buffer;
                int srcByte = self.offset + (int) begin * bytesPerElement;
                int dstByte = a.offset;
                int limit = dstByte + (int) Math.max(end - begin, 0) * bytesPerElement;
                // Copy byte by byte in order, as the spec does, since the species may
                // return a view on the same buffer that overlaps the source.
                while (dstByte < limit) {
                    dst.put(dstByte++, src.get(srcByte++));
                }
            } else {
                int n = 0;
                for (int i = (int) begin; i < end; i++) {
                    Object val = self.js_get(i);
                    a.js_set(n, val);
                    n++;
                }
            }
        }

        return a;
    }

    private static Object js_some(
            Context cx, JSFunction f, Object nt, VarScope s, Object thisObj, Object[] args) {
        NativeTypedArrayView<?> self = realThis(thisObj);
        return ArrayLikeAbstractOperations.coercibleIterativeMethod(
                cx, IterativeOperation.SOME, s, self, args, self.validateAndGetLength());
    }

    private static Object js_values(
            Context cx, JSFunction f, Object nt, VarScope s, Object thisObj, Object[] args) {
        NativeTypedArrayView<?> self = realThis(thisObj);
        if (self.isTypedArrayOutOfBounds()) {
            throw ScriptRuntime.typeErrorById("msg.typed.array.out.of.bounds");
        }
        return new NativeArrayIterator(s, self, ARRAY_ITERATOR_TYPE.VALUES);
    }

    private static String js_join(
            Context cx, JSFunction f, Object nt, VarScope s, Object thisObj, Object[] args) {
        NativeTypedArrayView<?> self = realThis(thisObj);
        long len = self.validateAndGetLength();

        // if no args, use "," as separator
        String separator =
                (args.length < 1 || args[0] == Undefined.instance)
                        ? ","
                        : ScriptRuntime.toString(args[0]);
        if (len == 0) {
            return "";
        }
        String[] buf = new String[(int) len];
        int total_size = 0;
        for (int i = 0; i != len; i++) {
            Object temp = self.js_get(i);
            if (temp != null && temp != Undefined.instance) {
                String str = ScriptRuntime.toString(temp);
                total_size += str.length();
                buf[i] = str;
            }
        }
        total_size += ((int) len - 1) * separator.length();
        StringBuilder sb = new StringBuilder(total_size);
        for (int i = 0; i != len; i++) {
            if (i != 0) {
                sb.append(separator);
            }
            String str = buf[i];
            if (str != null) {
                // str == null for undefined or null
                sb.append(str);
            }
        }
        return sb.toString();
    }

    private static NativeTypedArrayView<?> js_reverse(
            Context cx, JSFunction f, Object nt, VarScope s, Object thisObj, Object[] args) {
        NativeTypedArrayView<?> self = realThis(thisObj);
        long len = self.validateAndGetLength();

        for (int i = 0, j = (int) len - 1; i < j; i++, j--) {
            Object temp = self.js_get(i);
            self.js_set(i, self.js_get(j));
            self.js_set(j, temp);
        }
        return self;
    }

    private static NativeTypedArrayView<?> js_fill(
            Context cx, JSFunction f, Object nt, VarScope s, Object thisObj, Object[] args) {
        NativeTypedArrayView<?> self = realThis(thisObj);
        long len = self.validateAndGetLength();

        Object value = self.toNumeric(args.length > 0 ? args[0] : Undefined.instance);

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
        if (args.length > 2 && !Undefined.isUndefined(args[2])) {
            relativeEnd = (long) ScriptRuntime.toInteger(args[2]);
        }
        final long fin;
        if (relativeEnd < 0) {
            fin = Math.max((len + relativeEnd), 0);
        } else {
            fin = Math.min(relativeEnd, len);
        }

        if (self.isTypedArrayOutOfBounds()) {
            throw ScriptRuntime.typeErrorById("msg.typed.array.out.of.bounds");
        }

        for (int i = (int) k; i < fin; i++) {
            self.js_set(i, value);
        }

        return self;
    }

    private static Scriptable js_sort(
            Context cx, JSFunction f, Object nt, VarScope s, Object thisObj, Object[] args) {
        if (isArg(args, 0) && !(args[0] instanceof Callable)) {
            throw ScriptRuntime.typeErrorById("msg.function.expected");
        }

        NativeTypedArrayView<?> self = realThis(thisObj);
        long len = self.validateAndGetLength();

        Object[] working = self.sortTemporaryArray(cx, s, args);
        for (int i = 0; i < len; ++i) {
            self.js_set(i, working[i]);
        }

        return self;
    }

    private Object[] sortTemporaryArray(Context cx, VarScope scope, Object[] args) {
        Comparator<Object> comparator;
        if (args.length > 0 && Undefined.instance != args[0]) {
            comparator = ArrayLikeAbstractOperations.getSortComparator(cx, scope, args);
        } else {
            comparator = Comparator.comparingDouble(e -> ((Number) e).doubleValue());
        }

        // Temporary array to rely on Java's built-in sort, which is stable.
        Object[] working = toArray();
        Arrays.sort(working, comparator);
        return working;
    }

    private static Object js_copyWithin(
            Context cx, JSFunction f, Object nt, VarScope s, Object thisObj, Object[] args) {
        NativeTypedArrayView<?> self = realThis(thisObj);
        long len = self.validateAndGetLength();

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
        if (isArg(args, 2)) {
            relativeEnd = (long) ScriptRuntime.toInteger(args[2]);
        }
        final long fin;
        if (relativeEnd < 0) {
            fin = Math.max((len + relativeEnd), 0);
        } else {
            fin = Math.min(relativeEnd, len);
        }

        long count = Math.min(fin - from, len - to);
        if (count > 0) {
            if (self.isTypedArrayOutOfBounds()) {
                throw ScriptRuntime.typeErrorById("msg.typed.array.out.of.bounds");
            }

            // Re-calculate length as it may have changed due to side effects above
            len = self.getLength();
            count = Math.min(Math.min(count, len - from), len - to);

            if (count > 0) {
                copyElementBytes(self, (int) from, self, (int) to, (int) count);
            }
        }

        return self;
    }

    private static Object js_set(
            Context cx, JSFunction f, Object nt, VarScope s, Object thisObj, Object[] args) {
        NativeTypedArrayView<?> self = realThis(thisObj);
        double offset = isArg(args, 1) ? ScriptRuntime.toIntegerOrInfinity(args[1]) : 0;
        if (offset < 0) {
            throw ScriptRuntime.rangeErrorById("msg.typed.array.bad.offset", offset);
        }
        Object source = args.length > 0 ? args[0] : Undefined.instance;
        if (source instanceof NativeTypedArrayView) {
            NativeTypedArrayView<?> nativeView = (NativeTypedArrayView<?>) source;
            self.setRange(nativeView, offset);
        } else {
            if (cx.getLanguageVersion() < Context.VERSION_ES6) {
                // before ES6 only objects are accepted, primitives throw a TypeError
                ScriptableObject.ensureScriptable(source);
            }
            self.setRange(cx, s, source, offset);
        }

        return Undefined.instance;
    }

    private static Object js_subarray(
            Context cx, JSFunction f, Object nt, VarScope s, Object thisObj, Object[] args) {
        if (args.length == 0 && cx.getLanguageVersion() < Context.VERSION_ES6) {
            throw ScriptRuntime.constructError("Error", "invalid arguments");
        }

        NativeTypedArrayView<?> self = realThis(thisObj);

        final int srcLength;
        if (self.isTypedArrayOutOfBounds()) {
            srcLength = 0;
        } else {
            srcLength = self.getLength();
        }

        int start =
                isArg(args, 0)
                        ? (int)
                                ArrayLikeAbstractOperations.toSliceIndex(
                                        ScriptRuntime.toInteger(args[0]), srcLength)
                        : 0;
        int beginOffset = self.getByteOffset() + (start * self.getBytesPerElement());

        Object[] constructorArgs;
        boolean hasEnd = isArg(args, 1);
        if (!hasEnd && self.isAutoLength) {
            constructorArgs = new Object[] {self.arrayBuffer, beginOffset};
        } else {
            int end =
                    hasEnd
                            ? (int)
                                    ArrayLikeAbstractOperations.toSliceIndex(
                                            ScriptRuntime.toInteger(args[1]), srcLength)
                            : srcLength;
            int newLen = Math.max(end - start, 0);
            constructorArgs = new Object[] {self.arrayBuffer, beginOffset, newLen};
        }

        return self.typedArraySpeciesCreate(cx, s, constructorArgs, "subarray");
    }

    private static Object js_at(
            Context cx, JSFunction f, Object nt, VarScope s, Object thisObj, Object[] args) {
        NativeTypedArrayView<?> self = realThis(thisObj);
        long len = self.validateAndGetLength();

        long relativeIndex = 0;
        if (args.length >= 1) {
            relativeIndex = (long) ScriptRuntime.toInteger(args[0]);
        }

        long k = (relativeIndex >= 0) ? relativeIndex : len + relativeIndex;

        if ((k < 0) || (k >= len)) {
            return Undefined.instance;
        }

        return getProperty((Scriptable) thisObj, (int) k);
    }

    private NativeTypedArrayView<?> typedArraySpeciesCreate(
            Context cx, VarScope scope, Object[] args, String methodName) {
        TopLevel topLevelScope = ScriptableObject.getTopLevelScope(scope);
        Function defaultConstructor =
                ScriptRuntime.getExistingCtor(cx, topLevelScope, getClassName());
        Constructable constructable =
                AbstractEcmaObjectOperations.speciesConstructor(cx, this, defaultConstructor);

        Scriptable newArray = constructable.construct(cx, scope, args);
        if (newArray instanceof NativeTypedArrayView) {
            long len = ((NativeTypedArrayView<?>) newArray).validateAndGetLength();
            if (args.length == 1 && args[0] instanceof Number) {
                if (len < ((Number) args[0]).longValue()) {
                    throw ScriptRuntime.typeErrorById("msg.typed.array.bad.length", len);
                }
            }
        } else {
            throw ScriptRuntime.typeErrorById(
                    "msg.typed.array.receiver.incompatible", "prototype." + methodName);
        }

        return (NativeTypedArrayView<?>) newArray;
    }

    private static Object js_toReversed(
            Context cx, JSFunction f, Object nt, VarScope s, Object thisObj, Object[] args) {
        NativeTypedArrayView<?> self = realThis(thisObj);
        int len = self.getLength();

        NativeArrayBuffer newBuffer = new NativeArrayBuffer(len * self.getBytesPerElement());
        Scriptable result =
                cx.newObject(
                        s,
                        self.getClassName(),
                        new Object[] {newBuffer, 0, len, self.getBytesPerElement()});

        for (int k = 0; k < len; ++k) {
            int from = len - k - 1;
            Object fromValue = self.js_get(from);
            result.put(k, result, fromValue);
        }

        return result;
    }

    private static Object js_toSorted(
            Context cx, JSFunction f, Object nt, VarScope s, Object thisObj, Object[] args) {
        NativeTypedArrayView<?> self = realThis(thisObj);
        int len = self.getLength();

        Object[] working = self.sortTemporaryArray(cx, s, args);

        // Move value in a new typed array of the same type
        NativeArrayBuffer newBuffer = new NativeArrayBuffer(len * self.getBytesPerElement());
        Scriptable result =
                cx.newObject(
                        s,
                        self.getClassName(),
                        new Object[] {newBuffer, 0, len, self.getBytesPerElement()});
        for (int k = 0; k < len; ++k) {
            result.put(k, result, working[k]);
        }

        return result;
    }

    private static Object js_with(
            Context cx, JSFunction f, Object nt, VarScope s, Object thisObj, Object[] args) {
        NativeTypedArrayView<?> self = realThis(thisObj);
        int len = self.getLength();

        long relativeIndex = args.length > 0 ? (int) ScriptRuntime.toInteger(args[0]) : 0;
        long actualIndex = relativeIndex >= 0 ? relativeIndex : len + relativeIndex;

        Object argsValue = self.toNumeric(args.length > 1 ? args[1] : Undefined.instance);

        int currentLen = self.getLength();
        if (actualIndex < 0 || actualIndex >= currentLen) {
            String msg =
                    ScriptRuntime.getMessageById(
                            "msg.typed.array.index.out.of.bounds",
                            relativeIndex,
                            currentLen * -1,
                            currentLen - 1);
            throw ScriptRuntime.rangeError(msg);
        }

        NativeArrayBuffer newBuffer = new NativeArrayBuffer(len * self.getBytesPerElement());
        Scriptable result =
                cx.newObject(
                        s,
                        self.getClassName(),
                        new Object[] {newBuffer, 0, len, self.getBytesPerElement()});

        for (int k = 0; k < len; ++k) {
            Object fromValue = (k == actualIndex) ? argsValue : self.js_get(k);
            result.put(k, result, fromValue);
        }

        return result;
    }

    private static Object js_from(
            Context cx, JSFunction f, Object nt, VarScope s, Object thisObj, Object[] args) {
        if (args.length < 1) {
            throw ScriptRuntime.typeErrorById("msg.missing.argument");
        }
        final Scriptable items = ScriptRuntime.toObject(s, args[0]);
        if (!AbstractEcmaObjectOperations.isConstructor(cx, thisObj)) {
            throw ScriptRuntime.typeErrorById("msg.constructor.expected");
        }
        Constructable constructable = (Constructable) thisObj;

        if (items instanceof NativeTypedArrayView) {
            NativeTypedArrayView<?> ta = (NativeTypedArrayView<?>) items;
            if (ta.isTypedArrayOutOfBounds()) {
                // The specs do not explicitly call out this check but the tests test it
                throw ScriptRuntime.typeErrorById("msg.typed.array.out.of.bounds");
            }
        }

        Function mapFn = null;
        Object mapArg = (args.length >= 2) ? args[1] : Undefined.instance;
        Scriptable mapFnThisArg = Undefined.SCRIPTABLE_UNDEFINED;
        if (!Undefined.isUndefined(mapArg)) {
            if (!(mapArg instanceof Function)) {
                throw ScriptRuntime.typeErrorById("msg.map.function.not");
            }
            mapFn = (Function) mapArg;
            if (args.length >= 3) {
                mapFnThisArg = ScriptableObject.ensureScriptable(args[2]);
            }
        }

        List<Object> listFromIterator = null;
        Object iteratorProp = ScriptableObject.getProperty(items, SymbolKey.ITERATOR);
        // Optimization: When items is an instance of java.util.List and also have an iterator,
        // we don't use the iterator to avoid copying the contents to determine the length.
        // However, with this the test262 test
        // built-ins/TypedArray/from/iterated-array-changed-by-tonumber.js
        // doesn't pass.
        if (!(iteratorProp == Scriptable.NOT_FOUND)
                && !(items instanceof List) // NativeArray and NativeTypedArrayView
                && !Undefined.isUndefined(iteratorProp)) {
            final Object iterator = ScriptRuntime.callIterator(items, cx, s);
            if (!Undefined.isUndefined(iterator)) {
                try (IteratorLikeIterable it = new IteratorLikeIterable(cx, s, iterator)) {
                    listFromIterator = new ArrayList<>();
                    for (Object temp : it) {
                        listFromIterator.add(temp);
                    }
                }
            }
        }

        int size;
        if (listFromIterator != null) {
            size = listFromIterator.size();
        } else {
            long sizeLong = AbstractEcmaObjectOperations.lengthOfArrayLike(cx, items);
            if (sizeLong > Integer.MAX_VALUE) {
                throw ScriptRuntime.rangeErrorById("msg.arraylength.bad");
            }

            size = (int) AbstractEcmaObjectOperations.lengthOfArrayLike(cx, items);
        }

        Scriptable result = constructable.construct(cx, s, new Object[] {size});
        if (!(result instanceof NativeTypedArrayView)) {
            throw ScriptRuntime.typeErrorById("msg.typed.array.receiver.incompatible", "from");
        }

        NativeTypedArrayView<?> typedArray = (NativeTypedArrayView<?>) result;
        if (typedArray.getLength() < size) {
            throw ScriptRuntime.typeErrorById("msg.typed.array.length.too.small");
        }
        if (items instanceof NativeTypedArrayView
                && !isContentCompatible((NativeTypedArrayView<?>) items, typedArray)) {
            throw ScriptRuntime.typeErrorById("msg.typed.array.content.mismatch");
        }

        for (int k = 0; k < size; k++) {
            Object temp;
            if (listFromIterator != null) {
                temp = listFromIterator.get(k);
            } else if (items instanceof List<?>) {
                try {
                    temp = ((List<?>) items).get(k);
                } catch (IndexOutOfBoundsException e) {
                    temp = Undefined.instance;
                }
            } else {
                temp = ScriptRuntime.getObjectIndex(items, k, cx, s);
            }

            if (mapFn != null) {
                temp = mapFn.call(cx, s, mapFnThisArg, new Object[] {temp, k});
            }

            typedArray.setArrayElement(k, temp);
        }

        return result;
    }

    private static Object js_of(
            Context cx, JSFunction f, Object nt, VarScope s, Object thisObj, Object[] args) {
        if (!AbstractEcmaObjectOperations.isConstructor(cx, thisObj)) {
            throw ScriptRuntime.typeErrorById("msg.constructor.expected");
        }
        Constructable constructable = (Constructable) thisObj;

        Scriptable result = constructable.construct(cx, s, new Object[] {args.length});

        if (!(result instanceof NativeTypedArrayView)) {
            throw ScriptRuntime.typeErrorById("msg.typed.array.receiver.incompatible", "of");
        }

        NativeTypedArrayView<?> typedArray = (NativeTypedArrayView<?>) result;
        if (typedArray.getLength() < args.length) {
            throw ScriptRuntime.typeErrorById("msg.typed.array.length.too.small");
        }

        for (int k = 0; k < args.length; k++) {
            typedArray.setArrayElement(k, args[k]);
        }

        return result;
    }

    // External Array implementation

    @Override
    public Object getArrayElement(int index) {
        return js_get(index);
    }

    @Override
    public void setArrayElement(int index, Object value) {
        js_set(index, value);
    }

    @Override
    public int getArrayLength() {
        return getLength();
    }

    // Abstract List implementation

    @SuppressWarnings("unused")
    @Override
    public boolean containsAll(Collection<?> objects) {
        for (Object o : objects) {
            if (!contains(o)) {
                return false;
            }
        }
        return true;
    }

    @SuppressWarnings("unused")
    @Override
    public int indexOf(Object o) {
        for (int i = 0; i < getLength(); i++) {
            if (o.equals(js_get(i))) {
                return i;
            }
        }
        return -1;
    }

    @SuppressWarnings("unused")
    @Override
    public int lastIndexOf(Object o) {
        for (int i = getLength() - 1; i >= 0; i--) {
            if (o.equals(js_get(i))) {
                return i;
            }
        }
        return -1;
    }

    @SuppressWarnings("unused")
    @Override
    public Object[] toArray() {
        Object[] a = new Object[getLength()];
        for (int i = 0; i < a.length; i++) {
            a[i] = js_get(i);
        }
        return a;
    }

    @SuppressWarnings({"unused", "unchecked"})
    @Override
    public <U> U[] toArray(U[] ts) {
        U[] a;

        if (ts.length >= getLength()) {
            a = ts;
        } else {
            a = (U[]) Array.newInstance(ts.getClass().getComponentType(), getLength());
        }

        for (int i = 0; i < getLength(); i++) {
            try {
                a[i] = (U) js_get(i);
            } catch (ClassCastException cce) {
                throw new ArrayStoreException();
            }
        }
        return a;
    }

    @SuppressWarnings("unused")
    @Override
    public int size() {
        return getLength();
    }

    @SuppressWarnings("unused")
    @Override
    public boolean isEmpty() {
        return (getLength() == 0);
    }

    @SuppressWarnings("unused")
    @Override
    public boolean contains(Object o) {
        return (indexOf(o) >= 0);
    }

    @SuppressWarnings("unchecked")
    @Override
    public boolean equals(Object o) {
        if (o == null) {
            return false;
        }
        if (!(o instanceof NativeTypedArrayView)) {
            return false;
        }
        NativeTypedArrayView<T> v = (NativeTypedArrayView<T>) o;
        if (getLength() != v.getLength()) {
            return false;
        }
        for (int i = 0; i < getLength(); i++) {
            if (!js_get(i).equals(v.js_get(i))) {
                return false;
            }
        }
        return true;
    }

    @Override
    public int hashCode() {
        int hc = 0;
        for (int i = 0; i < getLength(); i++) {
            hc += js_get(i).hashCode();
        }
        return hc;
    }

    @SuppressWarnings("unused")
    @Override
    public Iterator<T> iterator() {
        return new NativeTypedArrayIterator<>(this, 0);
    }

    @SuppressWarnings("unused")
    @Override
    public ListIterator<T> listIterator() {
        return new NativeTypedArrayIterator<>(this, 0);
    }

    @SuppressWarnings("unused")
    @Override
    public ListIterator<T> listIterator(int start) {
        ensureIndex(start);
        return new NativeTypedArrayIterator<>(this, start);
    }

    @SuppressWarnings("unused")
    @Override
    public List<T> subList(int i, int i2) {
        throw new UnsupportedOperationException();
    }

    @SuppressWarnings("unused")
    @Override
    public boolean add(T aByte) {
        throw new UnsupportedOperationException();
    }

    @SuppressWarnings("unused")
    @Override
    public void add(int i, T aByte) {
        throw new UnsupportedOperationException();
    }

    @SuppressWarnings("unused")
    @Override
    public boolean addAll(Collection<? extends T> bytes) {
        throw new UnsupportedOperationException();
    }

    @SuppressWarnings("unused")
    @Override
    public boolean addAll(int i, Collection<? extends T> bytes) {
        throw new UnsupportedOperationException();
    }

    @SuppressWarnings("unused")
    @Override
    public void clear() {
        throw new UnsupportedOperationException();
    }

    @SuppressWarnings("unused")
    @Override
    public T remove(int i) {
        throw new UnsupportedOperationException();
    }

    @SuppressWarnings("unused")
    @Override
    public boolean remove(Object o) {
        throw new UnsupportedOperationException();
    }

    @SuppressWarnings("unused")
    @Override
    public boolean removeAll(Collection<?> objects) {
        throw new UnsupportedOperationException();
    }

    @SuppressWarnings("unused")
    @Override
    public boolean retainAll(Collection<?> objects) {
        throw new UnsupportedOperationException();
    }
}
