/* -*- Mode: java; tab-width: 8; indent-tabs-mode: nil; c-basic-offset: 4 -*-
 *
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/. */

package org.mozilla.javascript.typedarrays;

import static org.mozilla.javascript.ClassDescriptor.Builder.value;
import static org.mozilla.javascript.ClassDescriptor.Destination.CTOR;
import static org.mozilla.javascript.ClassDescriptor.Destination.PROTO;

import java.io.Serial;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import org.mozilla.javascript.AbstractEcmaObjectOperations;
import org.mozilla.javascript.ClassDescriptor;
import org.mozilla.javascript.Constructable;
import org.mozilla.javascript.Context;
import org.mozilla.javascript.JSFunction;
import org.mozilla.javascript.LambdaConstructor;
import org.mozilla.javascript.NativeObject;
import org.mozilla.javascript.ScriptRuntime;
import org.mozilla.javascript.ScriptRuntimeES6;
import org.mozilla.javascript.Scriptable;
import org.mozilla.javascript.ScriptableObject;
import org.mozilla.javascript.SymbolKey;
import org.mozilla.javascript.TopLevel;
import org.mozilla.javascript.Undefined;
import org.mozilla.javascript.VarScope;

/**
 * A NativeArrayBuffer is the backing buffer for a typed array. Used inside JavaScript code, it
 * implements the ArrayBuffer interface. Used directly from Java, it simply holds a byte array.
 * NativeArrayBuffer is the implementation class for both ArrayBuffer and SharedArrayBuffer. Both
 * classes have the same internal methods but different constructors and prototypes.
 *
 * <p><b>Design</b>
 *
 * <p>The data for an ArrayBuffer is stored in a ByteBuffer. A "heap" buffer is used for regular
 * ArrayBuffers and a direct buffer is used for shared buffers. A shared buffer may be accessed by
 * Rhino scripts running in different threads once Atomics is supported, and direct buffers are a
 * prerequisite for that (for example, VarHandle-based atomic access is only available for direct
 * buffers). Until then, no cross-thread synchronization or visibility is provided.
 *
 * <p>The position is normally set to zero and the limit is set to the allocated length of the
 * buffer.
 *
 * <p>Views of the buffer created by typed arrays and the "slice" method maintain their own offsets
 * and lengths on the underlying buffer. An alternative would be to actually "duplicate" the
 * original buffer and manipulate the position and limit. However, that would require extra
 * bookkeeping when the underlying buffer is resized while various views are attached.
 *
 * <p>Non-shared ArrayBuffers are detached by simply nulling out the buffer and letting it be GCed.
 *
 * <p>ArrayBuffers are resized by creating a new buffer of the appropriate size and copying the
 * contents.
 *
 * <p>Typed array buffers are all separate subclasses that reference the underlying view. These
 * classes, and the DataView class, use the native "put" and "get" methods on ByteBuffer. On modern
 * Java implementations these are efficiently implemented using intrinsics so that many operations
 * are just one instruction. This prevents "tearing" for non-atomic access in shared buffers.
 */
public class NativeArrayBuffer extends ScriptableObject {
    @Serial private static final long serialVersionUID = 3110411773054879549L;

    public static final String ARRAY_CLASS_NAME = "ArrayBuffer";
    public static final String SHARED_CLASS_NAME = "SharedArrayBuffer";

    private static final ClassDescriptor ARRAY_DESCRIPTOR;
    private static final ClassDescriptor SHARED_ARRAY_DESCRIPTOR;

    static {
        ARRAY_DESCRIPTOR =
                new ClassDescriptor.Builder(ARRAY_CLASS_NAME, 1, NativeArrayBuffer::js_constructor)
                        .withMethod(CTOR, "isView", 1, NativeArrayBuffer::js_isView)
                        .withMethod(PROTO, "slice", 2, NativeArrayBuffer::js_slice)
                        .withMethod(PROTO, "transfer", 0, NativeArrayBuffer::js_transfer)
                        .withMethod(PROTO, "resize", 1, NativeArrayBuffer::js_resize)
                        .withMethod(
                                PROTO,
                                "transferToFixedLength",
                                0,
                                NativeArrayBuffer::js_transferToFixedLength)
                        .withAccessor(
                                PROTO,
                                "byteLength",
                                NativeArrayBuffer::js_byteLength,
                                null,
                                DONTENUM)
                        .withAccessor(
                                PROTO, "detached", NativeArrayBuffer::js_detached, null, DONTENUM)
                        .withAccessor(
                                PROTO, "resizable", NativeArrayBuffer::js_resizable, null, DONTENUM)
                        .withAccessor(
                                PROTO,
                                "maxByteLength",
                                NativeArrayBuffer::js_maxByteLength,
                                null,
                                DONTENUM)
                        .withProp(
                                PROTO,
                                SymbolKey.TO_STRING_TAG,
                                value(ARRAY_CLASS_NAME, DONTENUM | READONLY))
                        .withProp(CTOR, SymbolKey.SPECIES, ScriptRuntimeES6::symbolSpecies)
                        .build();

        SHARED_ARRAY_DESCRIPTOR =
                new ClassDescriptor.Builder(
                                SHARED_CLASS_NAME, 1, NativeArrayBuffer::js_sharedConstructor)
                        .withMethod(CTOR, "isView", 1, NativeArrayBuffer::js_isView)
                        .withMethod(PROTO, "slice", 2, NativeArrayBuffer::js_sharedSlice)
                        .withMethod(PROTO, "grow", 1, NativeArrayBuffer::js_sharedGrow)
                        .withAccessor(
                                PROTO,
                                "byteLength",
                                NativeArrayBuffer::js_sharedByteLength,
                                null,
                                DONTENUM)
                        .withAccessor(
                                PROTO,
                                "maxByteLength",
                                NativeArrayBuffer::js_sharedMaxByteLength,
                                null,
                                DONTENUM)
                        .withAccessor(
                                PROTO,
                                "growable",
                                NativeArrayBuffer::js_sharedGrowable,
                                null,
                                DONTENUM)
                        .withProp(
                                PROTO,
                                SymbolKey.TO_STRING_TAG,
                                value(SHARED_CLASS_NAME, DONTENUM | READONLY))
                        .withProp(CTOR, SymbolKey.SPECIES, ScriptRuntimeES6::symbolSpecies)
                        .build();
    }

    /** The actual buffer, with limit set to the maximum allocated size. */
    ByteBuffer buffer;

    protected final ByteOrder byteOrder;
    // ES2024: maxByteLength for resizable buffers (-1 = fixed-length)
    private int maxByteLength = -1;
    private final boolean shared;

    @Override
    public String getClassName() {
        return shared ? SHARED_CLASS_NAME : ARRAY_CLASS_NAME;
    }

    public static Object init(Context cx, VarScope scope, boolean sealed) {
        return ARRAY_DESCRIPTOR.buildConstructor(cx, scope, new NativeObject(), sealed);
    }

    public static Object initShared(Context cx, VarScope scope, boolean sealed) {
        return SHARED_ARRAY_DESCRIPTOR.buildConstructor(cx, scope, new NativeObject(), sealed);
    }

    /** Create an empty buffer. */
    public NativeArrayBuffer() {
        this(false);
    }

    public NativeArrayBuffer(boolean shared) {
        byteOrder = defaultByteOrder();
        buffer = allocateBuffer(0, shared);
        this.shared = shared;
    }

    public NativeArrayBuffer(int len) {
        this(len, false);
    }

    /** Create a buffer of the specified length in bytes. */
    public NativeArrayBuffer(double len, boolean shared) {
        this(ScriptRuntime.toIndex(len), shared);
    }

    private NativeArrayBuffer(int len, boolean shared) {
        byteOrder = defaultByteOrder();
        this.shared = shared;
        try {
            buffer = allocateBuffer(len, shared);
        } catch (OutOfMemoryError e) {
            throw ScriptRuntime.rangeErrorById("msg.arraybuf.oom");
        }
    }

    private ByteBuffer allocateBuffer(int len, boolean allocateShared) {
        var buf = allocateShared ? ByteBuffer.allocateDirect(len) : ByteBuffer.allocate(len);
        buf.order(byteOrder);
        return buf;
    }

    private static ByteOrder defaultByteOrder(Context cx) {
        return cx.hasFeature(Context.FEATURE_LITTLE_ENDIAN)
                ? ByteOrder.LITTLE_ENDIAN
                : ByteOrder.BIG_ENDIAN;
    }

    private static ByteOrder defaultByteOrder() {
        Context cx = Context.getCurrentContext();
        return cx == null ? ByteOrder.BIG_ENDIAN : defaultByteOrder(cx);
    }

    protected void checkDetached() {
        if (isDetached()) {
            throw ScriptRuntime.typeErrorById("msg.arraybuf.detached");
        }
    }

    /** Get the number of bytes in the buffer. */
    public int getLength() {
        return buffer != null ? buffer.limit() : 0;
    }

    /**
     * Return the actual bytes that back the buffer. This is a reference to the real buffer, so
     * changes to bytes here will be reflected in the actual object and all its views.
     *
     * @deprecated This method returns null for shared buffers, which use a direct buffer without a
     *     backing array, and possibly for other buffers in the future. Callers should use {@link
     *     #getByteBuffer} instead.
     */
    @Deprecated
    @SuppressWarnings("ByteBufferBackingArray")
    public byte[] getBuffer() {
        return buffer != null && buffer.hasArray() ? buffer.array() : null;
    }

    /**
     * Return a buffer that points to the contents. The position will be zero and the limit will be
     * the length of the buffer. The buffer is returned using {@link java.nio.Buffer#duplicate}.
     */
    public ByteBuffer getByteBuffer() {
        return buffer != null ? buffer.duplicate() : null;
    }

    public void detach() {
        buffer = null;
    }

    public boolean isDetached() {
        return buffer == null;
    }

    public boolean isShared() {
        return shared;
    }

    private static NativeArrayBuffer getSelf(Object thisObj) {
        var self = LambdaConstructor.convertThisObject(thisObj, NativeArrayBuffer.class);
        if (self.shared) {
            throw ScriptRuntime.typeErrorById("msg.arraybuf.notarraybuf");
        }
        return self;
    }

    private static NativeArrayBuffer getSharedSelf(Object thisObj) {
        var self = LambdaConstructor.convertThisObject(thisObj, NativeArrayBuffer.class);
        if (!self.shared) {
            throw ScriptRuntime.typeErrorById("msg.arraybuf.notsharedarraybuf");
        }
        return self;
    }

    private static NativeArrayBuffer js_constructor(
            Context cx, JSFunction f, Object nt, VarScope s, Object thisObj, Object[] args) {
        double length = isArg(args, 0) ? toIndexBounded(args[0]) : 0;
        int maxByteLength = getMaxByteLength(args, length);
        NativeArrayBuffer buffer = new NativeArrayBuffer(length, false);
        buffer.maxByteLength = maxByteLength;
        ScriptRuntime.setBuiltinProtoAndParent(buffer, f, nt, s, TopLevel.Builtins.ArrayBuffer);
        return buffer;
    }

    private static NativeArrayBuffer js_sharedConstructor(
            Context cx, JSFunction f, Object nt, VarScope s, Object thisObj, Object[] args) {
        double length = isArg(args, 0) ? toIndexBounded(args[0]) : 0;
        int maxByteLength = getMaxByteLength(args, length);
        NativeArrayBuffer buffer = new NativeArrayBuffer(length, true);
        buffer.maxByteLength = maxByteLength;
        ScriptRuntime.setBuiltinProtoAndParent(
                buffer, f, nt, s, TopLevel.Builtins.SharedArrayBuffer);
        return buffer;
    }

    /**
     * Convert a byte length argument to an index, rejecting values that exceed the largest buffer
     * this implementation can hold. Without the check, {@link ScriptRuntime#toIndex} would silently
     * clamp such values to {@link Integer#MAX_VALUE}.
     */
    private static int toIndexBounded(Object val) {
        double length = ScriptRuntime.toNumber(val);
        if (length > (double) Integer.MAX_VALUE) {
            throw ScriptRuntime.rangeErrorById("msg.arraybuf.range.toobig");
        }
        return ScriptRuntime.toIndex(length);
    }

    private static int getMaxByteLength(Object[] args, double length) {
        int maxLen = -1;
        if (isArg(args, 1) && args[1] instanceof Scriptable) {
            Scriptable options = (Scriptable) args[1];
            Object maxByteLengthValue = ScriptableObject.getProperty(options, "maxByteLength");
            if (maxByteLengthValue != Scriptable.NOT_FOUND
                    && !Undefined.isUndefined(maxByteLengthValue)) {
                maxLen = toIndexBounded(maxByteLengthValue);
                if (length > maxLen) {
                    throw ScriptRuntime.rangeErrorById("msg.arraybuf.range.mismatch");
                }
                if (maxLen > Runtime.getRuntime().maxMemory()) {
                    // Sanity check (in the 262 tests) to avoid an impossibly-large maximum
                    throw ScriptRuntime.rangeErrorById("msg.arraybuf.range.toobig");
                }
            }
        }
        return maxLen;
    }

    private static Boolean js_isView(
            Context cx, JSFunction f, Object nt, VarScope s, Object thisObj, Object[] args) {
        return isArg(args, 0) && (args[0] instanceof NativeArrayBufferView);
    }

    private static NativeArrayBuffer js_slice(
            Context cx, JSFunction f, Object nt, VarScope s, Object thisObj, Object[] args) {
        NativeArrayBuffer self = getSelf(thisObj);
        return self.sliceImpl(cx, s, args);
    }

    private static NativeArrayBuffer js_sharedSlice(
            Context cx, JSFunction f, Object nt, VarScope s, Object thisObj, Object[] args) {
        NativeArrayBuffer self = getSharedSelf(thisObj);
        return self.sliceImpl(cx, s, args);
    }

    /**
     * Implements ArrayBuffer.prototype.slice and SharedArrayBuffer.prototype.slice. The step
     * numbers in the comments below are those of the first section.
     *
     * @see <a href="https://tc39.es/ecma262/2025/#sec-arraybuffer.prototype.slice">ECMAScript 2025,
     *     25.1.6.7 ArrayBuffer.prototype.slice</a>
     * @see <a href="https://tc39.es/ecma262/2025/#sec-sharedarraybuffer.prototype.slice">ECMAScript
     *     2025, 25.2.5.6 SharedArrayBuffer.prototype.slice</a>
     */
    private NativeArrayBuffer sliceImpl(Context cx, VarScope s, Object[] args) {
        checkDetached();
        // Step 5: the length is read once, before start and end are converted. Converting them
        // can run code that detaches or resizes this buffer.
        int length = getLength();
        double relativeStart = isArg(args, 0) ? ScriptRuntime.toIntegerOrInfinity(args[0]) : 0;
        boolean hasEnd = isArg(args, 1);
        double relativeEnd = hasEnd ? ScriptRuntime.toIntegerOrInfinity(args[1]) : 0;
        int startI = relativeIndex(relativeStart, length);
        int endI = hasEnd ? relativeIndex(relativeEnd, length) : length;
        int len = Math.max(endI - startI, 0);

        var species = shared ? TopLevel.Builtins.SharedArrayBuffer : TopLevel.Builtins.ArrayBuffer;
        Constructable constructor =
                AbstractEcmaObjectOperations.speciesConstructor(
                        cx,
                        this,
                        TopLevel.getBuiltinCtor(cx, ScriptableObject.getTopLevelScope(s), species));
        Scriptable newBuf = constructor.construct(cx, s, new Object[] {len});
        if (!(newBuf instanceof NativeArrayBuffer)) {
            throw ScriptRuntime.typeErrorById("msg.species.invalid.ctor");
        }
        NativeArrayBuffer buf = (NativeArrayBuffer) newBuf;
        // Steps 18 and 19, and step 17 of 25.2.5.6: the species constructor has to return a
        // buffer of the same kind, and one that is not detached.
        if (buf.shared != shared) {
            throw ScriptRuntime.typeErrorById("msg.species.invalid.ctor");
        }
        buf.checkDetached();

        if (buf == this) {
            throw ScriptRuntime.typeErrorById("msg.arraybuf.same");
        }

        int actualLength = buf.getLength();
        if (actualLength < len) {
            throw ScriptRuntime.typeErrorById("msg.arraybuf.smaller.len", len, actualLength);
        }

        // Steps 22 and 23: the argument conversions and the species constructor may have detached
        // or resized this buffer.
        checkDetached();
        // Steps 26 and 27: only the bytes this buffer still holds from start are copied.
        int count = Math.min(len, getLength() - startI);
        if (count > 0) {
            var tmp = buffer.duplicate();
            tmp.limit(startI + count);
            tmp.position(startI);
            buf.buffer.duplicate().put(tmp);
        }
        return buf;
    }

    private static int relativeIndex(double relative, int length) {
        if (relative < 0) {
            return (int) Math.max(length + relative, 0);
        }
        return (int) Math.min(relative, length);
    }

    private static Object js_byteLength(
            Context cx, JSFunction f, Object nt, VarScope s, Object thisObj, Object[] args) {
        return getSelf(thisObj).getLength();
    }

    private static Object js_sharedByteLength(
            Context cx, JSFunction f, Object nt, VarScope s, Object thisObj, Object[] args) {
        return getSharedSelf(thisObj).getLength();
    }

    private static Object js_detached(
            Context cx, JSFunction f, Object nt, VarScope s, Object thisObj, Object[] args) {
        return getSelf(thisObj).isDetached();
    }

    private NativeArrayBuffer copyAndDetach(
            Context cx, VarScope scope, Object lenObj, boolean preserveResizability) {
        assert !shared;
        int newLength;
        if (Undefined.isUndefined(lenObj)) {
            newLength = getLength();
        } else {
            newLength = ScriptRuntime.toIndex(lenObj);
        }
        checkDetached();

        int newMaxByteLength = preserveResizability ? maxByteLength : -1;
        if (newMaxByteLength >= 0 && newLength > newMaxByteLength) {
            throw ScriptRuntime.rangeErrorById("msg.arraybuf.range.mismatch");
        }
        var newBuffer = new NativeArrayBuffer(newLength);
        newBuffer.maxByteLength = newMaxByteLength;
        ScriptRuntime.setBuiltinProtoAndParent(newBuffer, scope, TopLevel.Builtins.ArrayBuffer);
        int copyLength = Math.min(newLength, getLength());
        if (copyLength > 0) {
            var tmp = buffer.duplicate();
            tmp.limit(copyLength);
            newBuffer.buffer.put(tmp);
            newBuffer.buffer.rewind();
        }
        detach();
        return newBuffer;
    }

    // ES2025 ArrayBuffer.prototype.transfer
    private static Scriptable js_transfer(
            Context cx, JSFunction f, Object nt, VarScope s, Object thisObj, Object[] args) {
        var self = getSelf(thisObj);
        var arg1 = args.length > 0 ? args[0] : Undefined.instance;
        return self.copyAndDetach(cx, s, arg1, true);
    }

    // ES2025 ArrayBuffer.prototype.transferToFixedLength
    private static Scriptable js_transferToFixedLength(
            Context cx, JSFunction f, Object nt, VarScope s, Object thisObj, Object[] args) {
        var self = getSelf(thisObj);
        var arg1 = args.length > 0 ? args[0] : Undefined.instance;
        return self.copyAndDetach(cx, s, arg1, false);
    }

    private static boolean isArg(Object[] args, int i) {
        return ((args.length > i) && !Undefined.instance.equals(args[i]));
    }

    // ES2024 ArrayBuffer.prototype.resize
    private static Object js_resize(
            Context cx, JSFunction f, Object nt, VarScope s, Object thisObj, Object[] args) {
        NativeArrayBuffer self = getSelf(thisObj);
        if (!self.isResizable()) {
            throw ScriptRuntime.typeErrorById("msg.arraybuf.notresizeable");
        }
        var arg1 = args.length > 0 ? args[0] : Undefined.instance;
        int newLength = ScriptRuntime.toIndex(arg1);
        self.checkDetached();
        if (newLength > self.maxByteLength) {
            throw ScriptRuntime.rangeErrorById("msg.arraybuf.range.exceedsmax", self.maxByteLength);
        }
        if (newLength == self.getLength()) {
            // No resize needed
            return Undefined.instance;
        }

        self.replaceBuffer(newLength);
        return Undefined.instance;
    }

    // ES2024 SharedArrayBuffer.prototype.grow
    private static Object js_sharedGrow(
            Context cx, JSFunction f, Object nt, VarScope s, Object thisObj, Object[] args) {
        NativeArrayBuffer self = getSharedSelf(thisObj);
        if (!self.isGrowable()) {
            throw ScriptRuntime.typeErrorById("msg.arraybuf.notresizeable");
        }
        var arg1 = args.length > 0 ? args[0] : Undefined.instance;
        int newLength = ScriptRuntime.toIndex(arg1);
        if (newLength > self.maxByteLength) {
            throw ScriptRuntime.rangeErrorById("msg.arraybuf.range.exceedsmax", self.maxByteLength);
        }
        if (newLength <= self.getLength()) {
            // A shared buffer can only grow, never shrink
            return Undefined.instance;
        }

        self.replaceBuffer(newLength);
        return Undefined.instance;
    }

    /**
     * Replace the underlying buffer with a new one of the given length, preserving the existing
     * contents. Views of this buffer keep referencing the {@link NativeArrayBuffer} object, so they
     * transparently pick up the new buffer. New bytes are automatically initialized to 0 in Java.
     */
    private void replaceBuffer(int newLength) {
        var newBuffer = allocateBuffer(newLength, shared);
        int copyLength = Math.min(newLength, getLength());

        if (copyLength > 0) {
            var tmp = buffer.duplicate();
            tmp.limit(copyLength);
            newBuffer.put(tmp);
            newBuffer.rewind();
        }

        buffer = newBuffer;
    }

    public boolean isResizable() {
        return maxByteLength >= 0;
    }

    public boolean isGrowable() {
        return isResizable();
    }

    // ES2024 ArrayBuffer.prototype.resizable getter
    private static Object js_resizable(
            Context cx, JSFunction f, Object nt, VarScope s, Object thisObj, Object[] args) {
        NativeArrayBuffer self = getSelf(thisObj);
        // A buffer is resizable if maxByteLength was specified in constructor
        return self.isResizable();
    }

    private static Object js_sharedGrowable(
            Context cx, JSFunction f, Object nt, VarScope s, Object thisObj, Object[] args) {
        NativeArrayBuffer self = getSharedSelf(thisObj);
        // A buffer is resizable if maxByteLength was specified in constructor
        return self.isGrowable();
    }

    // ES2024 ArrayBuffer.prototype.maxByteLength getter
    private static Object js_maxByteLength(
            Context cx, JSFunction f, Object nt, VarScope s, Object thisObj, Object[] args) {
        NativeArrayBuffer self = getSelf(thisObj);
        // For fixed-length buffers, maxByteLength = byteLength
        // For resizable buffers, return the maxByteLength
        if (self.maxByteLength >= 0) {
            return self.maxByteLength;
        } else {
            return self.getLength();
        }
    }

    private static Object js_sharedMaxByteLength(
            Context cx, JSFunction f, Object nt, VarScope s, Object thisObj, Object[] args) {
        NativeArrayBuffer self = getSharedSelf(thisObj);
        // For fixed-length buffers, maxByteLength = byteLength
        // For resizable buffers, return the maxByteLength
        if (self.maxByteLength >= 0) {
            return self.maxByteLength;
        } else {
            return self.getLength();
        }
    }
}
