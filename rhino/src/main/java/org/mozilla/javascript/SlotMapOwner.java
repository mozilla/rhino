package org.mozilla.javascript;

import static org.mozilla.javascript.ScriptableObject.DONTENUM;

import java.io.IOException;
import java.io.ObjectInputStream;
import java.io.ObjectOutputStream;
import java.lang.invoke.MethodHandles;
import java.lang.invoke.VarHandle;
import java.util.Arrays;
import java.util.HashMap;
import java.util.Map;

public abstract class SlotMapOwner<T extends PropHolder<T>> implements PropHolder<T> {

    static final SlotMap<?> EMPTY_SLOT_MAP = new CompactSlotMap.Empty<>();

    static final SlotMap<?> THREAD_SAFE_EMPTY_SLOT_MAP = new ThreadSafeCompactSlotMap.Empty<>();

    @SuppressWarnings("AndroidJdkLibsChecker")
    // https://developer.android.com/reference/java/lang/invoke/VarHandle added in API level 33
    // Note: Due presence of this class, dexing of rhino will not be possible for APIs < 26
    static final class ThreadedAccess {

        private static final VarHandle SLOT_MAP = getSlotMapHandle();

        private static VarHandle getSlotMapHandle() {
            try {
                return MethodHandles.lookup()
                        .findVarHandle(SlotMapOwner.class, "slotMap", SlotMap.class);
            } catch (NoSuchFieldException | IllegalAccessException e) {
                throw new Error(e);
            }
        }

        static <T extends PropHolder<T>> SlotMap<T> checkAndReplaceMap(
                SlotMapOwner<T> owner, SlotMap<T> oldMap, SlotMap<T> newMap) {
            return (SlotMap<T>) SLOT_MAP.compareAndExchange(owner, oldMap, newMap);
        }
    }

    /**
     * This holds all the slots. It may or may not be thread-safe, and is replaced whenever a slot
     * is added, removed, or changed.
     */
    private SlotMap<T> slotMap;

    protected SlotMapOwner() {
        slotMap = createSlotMap(this, 0);
    }

    protected SlotMapOwner(int capacity) {
        slotMap = createSlotMap(this, capacity);
    }

    protected SlotMapOwner(SlotMap<T> map) {
        slotMap = map;
    }

    /**
     * Create an empty slot map for owner. The capacity is the number of values the map can hold
     * before its storage has to grow.
     */
    protected static <T extends PropHolder<T>, O extends SlotMapOwner<T>> SlotMap<T> createSlotMap(
            O owner, int capacity) {
        Context cx = Context.getCurrentContext();
        boolean threadSafe = (cx != null) && cx.hasFeature(Context.FEATURE_THREAD_SAFE_OBJECTS);
        if (capacity == 0) {
            @SuppressWarnings("unchecked")
            var res = (SlotMap<T>) (threadSafe ? THREAD_SAFE_EMPTY_SLOT_MAP : EMPTY_SLOT_MAP);
            return res;
        } else if (threadSafe) {
            return new ThreadSafeCompactSlotMap<T, O>(owner, capacity);
        } else {
            return new CompactSlotMap<T, O>(owner, capacity);
        }
    }

    protected static <T extends PropHolder<T>, O extends SlotMapOwner<T>> SlotMap<T> createSlotMap(
            VarScope scope, CompactDescriptorMap<T, O> descriptors, O owner) {
        Context cx = Context.getCurrentContext();
        if ((cx != null) && cx.hasFeature(Context.FEATURE_THREAD_SAFE_OBJECTS)) {
            return new ThreadSafeCompactSlotMap<>(scope, descriptors, owner);
        } else {
            return new CompactSlotMap<>(scope, descriptors, owner);
        }
    }

    public SlotMap<T> getMap() {
        return slotMap;
    }

    public final void setMap(SlotMap<T> newMap) {
        slotMap = newMap;
    }

    /**
     * Returns an {@link AutoCloseable} map which can be used for compound operations. If the
     * underlying map is thread safe then this will perform any locking required to ensure that no
     * other operation will mutate the map during this. It is vital to either close the returned
     * {@link CompoundOperationMap} manually or to claim this in a try-with-resources block which
     * will do that for you. For example:
     *
     * <blockquote>
     *
     * <pre>
     *     try (var op = obj.startCompoundOp(true)) {
     *         var slot = op.compute(obj, "myKey", 0, this::complexOperation);
     *     }
     * </pre>
     *
     * </blockquote>
     *
     * <p>While the compound operation is in progress other threads will not be able to manipulate
     * the map and will block until the compound operation has been closed. It is important to note
     * that this compound operation only covers the map being manipulated, great care must be taken
     * if any other maps are being accessed as it is extremely easy to end up in a deadlock
     * situation.
     *
     * @param forWriting Indicates whether this compound operation should retrieve a read lock or a
     *     write lock. This needs to be claimed at the start of the operation because there is no
     *     good way for one thread to upgrade a lock from read to write without the possibility of
     *     deadlocks or other semantic issues.
     * @return the {@link CompoundOperationMap} which can be used for the operation.
     */
    final CompoundOperationMap<T> startCompoundOp(boolean forWriting) {
        return slotMap.startCompoundOp(this, forWriting);
    }

    /**
     * Returns true if the named property is defined.
     *
     * @param name the name of the property
     * @param start the object in which the lookup began
     * @return true if and only if the property was found in the object
     */
    @Override
    public boolean has(String name, T start) {
        var map = getMap();
        if (map instanceof CompactSlotMap csm) {
            return csm.has(name, 0);
        }
        return null != map.query(name, 0);
    }

    /**
     * Returns true if the property index is defined.
     *
     * @param index the numeric index for the property
     * @param start the object in which the lookup began
     * @return true if and only if the property was found in the object
     */
    @Override
    public boolean has(int index, T start) {
        var map = getMap();
        if (map instanceof CompactSlotMap csm) {
            return csm.has(null, index);
        }
        return null != map.query(null, index);
    }

    /** A version of "has" that supports symbols. */
    @Override
    public boolean has(Symbol key, T start) {
        var map = getMap();
        if (map instanceof CompactSlotMap csm) {
            return csm.has(key, 0);
        }
        return null != map.query(key, 0);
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
    public Object get(String name, T start) {
        return getMap().queryValue(start, name, 0);
    }

    /**
     * Returns the value of the indexed property or NOT_FOUND.
     *
     * @param index the numeric index for the property
     * @param start the object in which the lookup began
     * @return the value of the property (may be null), or NOT_FOUND
     */
    @Override
    public Object get(int index, T start) {
        return getMap().queryValue(start, null, index);
    }

    /** Another version of Get that supports Symbol keyed properties. */
    @Override
    public Object get(Symbol key, T start) {
        return getMap().queryValue(start, key, 0);
    }

    @Override
    public boolean put(String name, T start, Object value) {
        if (this != start) {
            return getMap().setValue(start, getThis(), name, 0, value);
        } else {
            return getMap().setValueOrCreate(start, getThis(), name, 0, value);
        }
    }

    @Override
    public boolean put(int index, T start, Object value) {
        if (this != start) {
            return getMap().setValue(start, getThis(), null, index, value);
        } else {
            return getMap().setValueOrCreate(start, getThis(), null, index, value);
        }
    }

    @Override
    public boolean put(Symbol name, T start, Object value) {
        if (this != start) {
            return getMap().setValue(start, getThis(), name, 0, value);
        } else {
            return getMap().setValueOrCreate(start, getThis(), name, 0, value);
        }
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
     * Get arbitrary application-specific value associated with this object.
     *
     * @param key key object to select particular value.
     * @see #associateValue(Object key, Object value)
     */
    public final Object getAssociatedValue(Object key) {
        Map<Object, Object> h = associatedValues;
        if (h == null) return null;
        return h.get(key);
    }

    protected void copyAssociatedValue(SlotMapOwner<T> other) {
        for (var e : other.associatedValues.entrySet()) {
            associateValue(e.getKey(), e.getValue());
        }
    }

    /**
     * Associate arbitrary application-specific value with this object. Value can only be associated
     * with the given object and key only once. The method ignores any subsequent attempts to change
     * the already associated value.
     *
     * <p>The associated values are not serialized.
     *
     * @param key key object to select particular value.
     * @param value the value to associate
     * @return the passed value if the method is called first time for the given key or old value
     *     for any subsequent calls.
     * @see #getAssociatedValue(Object key)
     */
    public final synchronized Object associateValue(Object key, Object value) {
        if (value == null) throw new IllegalArgumentException();
        Map<Object, Object> h = associatedValues;
        if (h == null) {
            h = new HashMap<>();
            associatedValues = h;
        }
        return Kit.initHash(h, key, value);
    }

    void addLazilyInitializedValue(
            String name, int index, LazilyLoadedCtor<T> init, int attributes) {
        if (name != null && index != 0) throw new IllegalArgumentException(name);
        checkNotSealed(name, index);
        getMap().compute(
                        this,
                        name,
                        index,
                        (n, i, e, c, o) -> {
                            var lslot = ScriptableObject.ensureLazySlot(n, i, e, c, o);
                            lslot = lslot.setAttributes(this, attributes);
                            lslot.setRawValue(init);
                            return lslot;
                        });
    }

    void addLazilyInitializedValue(
            Symbol key, int index, LazilyLoadedCtor<T> init, int attributes) {
        if (key != null && index != 0) throw new IllegalArgumentException(key.toString());
        checkNotSealed(key, index);
        getMap().compute(
                        this,
                        key,
                        index,
                        (n, i, e, c, o) -> {
                            var lslot = ScriptableObject.ensureLazySlot(n, i, e, c, o);
                            lslot = lslot.setAttributes(this, attributes);
                            lslot.setRawValue(init);
                            return lslot;
                        });
    }

    /**
     * Return true if this object is sealed.
     *
     * @return true if sealed, false otherwise.
     * @since 1.4R3
     * @see #sealObject()
     */
    public final boolean isSealed() {
        return isSealed;
    }

    public void sealObject() {
        isSealed = true;
    }

    protected void checkNotSealed(Object key, int index) {
        if (!isSealed()) return;

        String str = (key != null) ? key.toString() : Integer.toString(index);
        throw Context.reportRuntimeErrorById("msg.modify.sealed", str);
    }

    /**
     * @deprecated Use {@link #getAttributes(String name)}. The engine always ignored the start
     *     argument.
     */
    @Deprecated
    public final int getAttributes(String name, Scriptable start) {
        return getAttributes(name);
    }

    /**
     * @deprecated Use {@link #getAttributes(int index)}. The engine always ignored the start
     *     argument.
     */
    @Deprecated
    public final int getAttributes(int index, Scriptable start) {
        return getAttributes(index);
    }

    /**
     * @deprecated Use {@link #setAttributes(String name, int attributes)}. The engine always
     *     ignored the start argument.
     */
    @Deprecated
    public final void setAttributes(String name, Scriptable start, int attributes) {
        setAttributes(name, attributes);
    }

    /**
     * @deprecated Use {@link #setAttributes(int index, int attributes)}. The engine always ignored
     *     the start argument.
     */
    @Deprecated
    public void setAttributes(int index, Scriptable start, int attributes) {
        setAttributes(index, attributes);
    }

    /**
     * Get the attributes of a named property.
     *
     * <p>The property is specified by {@code name} as defined for {@code has}.
     *
     * @param name the identifier for the property
     * @return the bitset of attributes
     * @exception EvaluatorException if the named property is not found
     * @see org.mozilla.javascript.ScriptableObject#has(String, Scriptable)
     * @see org.mozilla.javascript.ScriptableObject#READONLY
     * @see org.mozilla.javascript.ScriptableObject#DONTENUM
     * @see org.mozilla.javascript.ScriptableObject#PERMANENT
     * @see org.mozilla.javascript.ScriptableObject#EMPTY
     */
    public int getAttributes(String name) {
        return getAttributeSlot(name, 0).getAttributes();
    }

    /**
     * Get the attributes of an indexed property.
     *
     * @param index the numeric index for the property
     * @exception EvaluatorException if the named property is not found is not found
     * @return the bitset of attributes
     * @see org.mozilla.javascript.ScriptableObject#has(String, Scriptable)
     * @see org.mozilla.javascript.ScriptableObject#READONLY
     * @see org.mozilla.javascript.ScriptableObject#DONTENUM
     * @see org.mozilla.javascript.ScriptableObject#PERMANENT
     * @see org.mozilla.javascript.ScriptableObject#EMPTY
     */
    public int getAttributes(int index) {
        return getAttributeSlot(null, index).getAttributes();
    }

    public int getAttributes(Symbol sym) {
        return getAttributeSlot(sym).getAttributes();
    }

    /**
     * Set the attributes of a named property.
     *
     * <p>The property is specified by {@code name} as defined for {@code has}.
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
    public void setAttributes(String name, int attributes) {
        checkNotSealed(name, 0);
        getMap().compute(
                        this,
                        name,
                        0,
                        (n, i, e, c, o) -> {
                            if (e == null) {
                                var desc =
                                        new SimpleDescriptor<T, SlotMapOwner<T>>(
                                                n, i, (short) attributes);
                                var newSlot = desc.createSlot(null, null, attributes);
                                return newSlot;
                            } else {
                                return e.setAttributes(this, attributes);
                            }
                        });
    }

    /**
     * Set the attributes of an indexed property.
     *
     * @param index the numeric index for the property
     * @param attributes the bitset of attributes
     * @exception EvaluatorException if the named property is not found
     * @see org.mozilla.javascript.Scriptable#has(String, Scriptable)
     * @see org.mozilla.javascript.ScriptableObject#READONLY
     * @see org.mozilla.javascript.ScriptableObject#DONTENUM
     * @see org.mozilla.javascript.ScriptableObject#PERMANENT
     * @see org.mozilla.javascript.ScriptableObject#EMPTY
     */
    public void setAttributes(int index, int attributes) {
        checkNotSealed(null, index);
        getMap().compute(
                        this,
                        null,
                        index,
                        (n, i, e, c, o) -> {
                            if (e == null) {
                                var desc =
                                        new SimpleDescriptor<T, SlotMapOwner<T>>(
                                                n, i, (short) attributes);
                                var newSlot = desc.createSlot(null, null, attributes);
                                return newSlot;
                            } else {
                                return e.setAttributes(this, attributes);
                            }
                        });
    }

    /** Set attributes of a Symbol-keyed property. */
    public void setAttributes(Symbol key, int attributes) {
        checkNotSealed(key, 0);
        getMap().compute(
                        this,
                        key,
                        0,
                        (n, i, e, c, o) -> {
                            if (e == null) {
                                var desc =
                                        new SimpleDescriptor<T, SlotMapOwner<T>>(
                                                n, i, (short) attributes);
                                var newSlot = desc.createSlot(null, null, attributes);
                                return newSlot;
                            } else {
                                return e.setAttributes(this, attributes);
                            }
                        });
    }

    private Slot<?, T, ?> getAttributeSlot(String name, int index) {
        var slot = getMap().query(name, index);
        if (slot == null) {
            String str = (name != null ? name : Integer.toString(index));
            throw Context.reportRuntimeErrorById("msg.prop.not.found", str);
        }
        return slot;
    }

    private Slot<?, T, ?> getAttributeSlot(Symbol key) {
        var slot = getMap().query(key, 0);
        if (slot == null) {
            throw Context.reportRuntimeErrorById("msg.prop.not.found", key);
        }
        return slot;
    }

    protected void writeMaps(ObjectOutputStream out) throws IOException {
        out.writeObject(associatedValues);
        try (var map = startCompoundOp(false)) {
            getMap().writeMap(out);
        }
    }

    protected void readMaps(ObjectInputStream in) throws IOException, ClassNotFoundException {
        @SuppressWarnings("unchecked")
        var map = (Map<Object, Object>) in.readObject();
        associatedValues = map;
        boolean compact = in.readBoolean();
        if (compact) {
            setMap(CompactSlotMap.readMap(in, this));
            return;
        }
        int tableSize = in.readInt();
        setMap(createSlotMap(this, tableSize));
        for (int i = 0; i < tableSize; i++) {
            @SuppressWarnings("unchecked")
            var slot = (Slot<?, T, ?>) in.readObject();
            getMap().add(this, slot);
        }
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
    public void defineProperty(String propertyName, Object value, int attributes) {
        checkNotSealed(propertyName, 0);
        put(propertyName, getThis(), value);
        setAttributes(propertyName, attributes);
    }

    /**
     * A version of defineProperty that uses a Symbol key.
     *
     * @param key symbol of the property to define.
     * @param value the initial value of the property
     * @param attributes the attributes of the JavaScript property
     */
    public void defineProperty(Symbol key, Object value, int attributes) {
        checkNotSealed(key, 0);
        put(key, getThis(), value);
        setAttributes(key, attributes);
    }

    /**
     * Returns an array of ids for the properties of the object.
     *
     * <p>Any properties with the attribute DONTENUM are not listed.
     *
     * @return an array of java.lang.Objects with an entry for every listed property. Properties
     *     accessed via an integer index will have a corresponding Integer entry in the returned
     *     array. Properties accessed by a String will have a String entry in the returned array.
     */
    @Override
    public Object[] getIds() {
        try (var map = startCompoundOp(false)) {
            return getIds(map, false, false);
        }
    }

    Object[] getIds(CompoundOperationMap<T> map, boolean getNonEnumerable, boolean getSymbols) {
        if (map.isEmpty()) {
            return ScriptRuntime.emptyArgs;
        }

        int c = 0;
        Object[] a = new Object[map.dirtySize()];

        for (var slot : map) {
            if ((getNonEnumerable || (slot.getAttributes() & DONTENUM) == 0)
                    && (getSymbols || !(slot.getName() instanceof Symbol))) {
                a[c++] = slot.getKey();
            }
        }

        Object[] result;
        if (c == a.length) {
            result = a;
        } else {
            result = new Object[c];
            System.arraycopy(a, 0, result, 0, c);
        }

        Context cx = Context.getCurrentContext();
        if ((cx != null) && cx.hasFeature(Context.FEATURE_ENUMERATE_IDS_FIRST)) {
            // Move all the numeric IDs to the front in numeric order
            Arrays.sort(result, ScriptableObject.KEY_COMPARATOR);
        }

        return result;
    }

    public abstract T getThis();

    private volatile Map<Object, Object> associatedValues;
    protected boolean isSealed = false;
}
