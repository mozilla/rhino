package org.mozilla.javascript.benchmarks;

import java.util.Random;
import java.util.concurrent.TimeUnit;

import org.mozilla.javascript.CompactDescriptorMap;
import org.mozilla.javascript.CompactSlotMap;
import org.mozilla.javascript.EmbeddedSlotMap;
import org.mozilla.javascript.HashSlotMap;
import org.mozilla.javascript.NativeObject;
import org.mozilla.javascript.PropHolder;
import org.mozilla.javascript.Scriptable;
import org.mozilla.javascript.ScriptableObject;
import org.mozilla.javascript.Slot;
import org.mozilla.javascript.SlotMap;
import org.mozilla.javascript.SlotMapOwner;
import org.openjdk.jmh.annotations.*;

@OutputTimeUnit(TimeUnit.NANOSECONDS)
public class SlotMapBenchmark {
    // Fixed seed for repeatability
    private static final Random rand = new Random(0);

    @State(Scope.Thread)
    public static class EmbeddedState {
        final NativeObject emptyOnwer = new NativeObject();
        final NativeObject size10Onwer = new NativeObject();
        final NativeObject size100Onwer = new NativeObject();
        final EmbeddedSlotMap<Scriptable> emptyMap = new EmbeddedSlotMap<>();
        final EmbeddedSlotMap<Scriptable> size10Map = new EmbeddedSlotMap<>();
        final EmbeddedSlotMap<Scriptable> size100Map = new EmbeddedSlotMap<>();
        final String[] randomKeys = new String[100];
        String size100LastKey;
        String size10LastKey;

        @Setup(Level.Trial)
        public void create() {
            String lastKey = null;
            for (int i = 0; i < 10; i++) {
                lastKey = insertRandomEntry(size10Onwer, size10Map);
            }
            size10LastKey = lastKey;
            for (int i = 0; i < 100; i++) {
                lastKey = insertRandomEntry(size100Onwer, size100Map);
            }
            size100LastKey = lastKey;
            for (int i = 0; i < 100; i++) {
                randomKeys[i] = makeRandomString();
            }
        }
    }

    @Benchmark
    @OperationsPerInvocation(100)
    public Object embeddedInsert1Key(EmbeddedState state) {
        var obj = new NativeObject();
        obj.setMap(new EmbeddedSlotMap<>());
        Slot<Scriptable> newSlot = null;
        for (int i = 0; i < 100; i++) {
            newSlot = obj.getMap().modify(obj, state.randomKeys[i], 0, 0);
        }
        if (newSlot == null) {
            throw new AssertionError();
        }
        return newSlot;
    }

    @Benchmark
    @OperationsPerInvocation(100)
    public Object embeddedQueryKey10Entries(EmbeddedState state) {
        Slot<Scriptable> slot = null;
        for (int i = 0; i < 100; i++) {
            slot = state.size10Map.query(state.size10LastKey, 0);
        }
        if (slot == null) {
            throw new AssertionError();
        }
        return slot;
    }

    @Benchmark
    @OperationsPerInvocation(100)
    public Object embeddedQueryKey100Entries(EmbeddedState state) {
        Slot<Scriptable> slot = null;
        for (int i = 0; i < 100; i++) {
            slot = state.size100Map.query(state.size100LastKey, 0);
        }
        if (slot == null) {
            throw new AssertionError();
        }
        return slot;
    }

    @Benchmark
    @OperationsPerInvocation(100)
    public Object embeddedQueryValue100Entries(EmbeddedState state) {
        Object value = null;
        for (int i = 0; i < 100; i++) {
            value = state.size100Map.queryValue(null, state.size100LastKey, 0);
        }
        if (value == null) {
            throw new AssertionError();
        }
        return value;
    }

    @State(Scope.Thread)
    public static class HashState {
        final NativeObject emptyOnwer = new NativeObject();
        final NativeObject size10Onwer = new NativeObject();
        final NativeObject size100Onwer = new NativeObject();
        final HashSlotMap<Scriptable> emptyMap = new HashSlotMap<>();
        final HashSlotMap<Scriptable> size10Map = new HashSlotMap<>();
        final HashSlotMap<Scriptable> size100Map = new HashSlotMap<>();
        final String[] randomKeys = new String[100];
        String size100LastKey;
        String size10LastKey;

        @Setup(Level.Trial)
        public void create() {
            String lastKey = null;
            for (int i = 0; i < 10; i++) {
                lastKey = insertRandomEntry(size10Onwer, size10Map);
            }
            size10LastKey = lastKey;
            for (int i = 0; i < 100; i++) {
                lastKey = insertRandomEntry(size100Onwer, size100Map);
            }
            size100LastKey = lastKey;
            for (int i = 0; i < 100; i++) {
                randomKeys[i] = makeRandomString();
            }
        }
    }

    @Benchmark
    @OperationsPerInvocation(100)
    public Object hashInsert1Key(HashState state) {
        var obj = new NativeObject();
        obj.setMap(new HashSlotMap<>());
        Slot<Scriptable> newSlot = null;
        for (int i = 0; i < 100; i++) {
            newSlot = obj.getMap().modify(obj, state.randomKeys[i], 0, 0);
        }
        if (newSlot == null) {
            throw new AssertionError();
        }
        return newSlot;
    }

    @Benchmark
    @OperationsPerInvocation(100)
    public Object hashQueryKey10Entries(HashState state) {
        Slot<Scriptable> slot = null;
        for (int i = 0; i < 100; i++) {
            slot = state.size10Map.query(state.size10LastKey, 0);
        }
        if (slot == null) {
            throw new AssertionError();
        }
        return slot;
    }

    @Benchmark
    @OperationsPerInvocation(100)
    public Object hashQueryKey100Entries(HashState state) {
        Slot<Scriptable> slot = null;
        for (int i = 0; i < 100; i++) {
            slot = state.size100Map.query(state.size100LastKey, 0);
        }
        if (slot == null) {
            throw new AssertionError();
        }
        return slot;
    }


    @Benchmark
    @OperationsPerInvocation(100)
    public Object hashQueryValue100Entries(HashState state) {
        Object value = null;
        for (int i = 0; i < 100; i++) {
            value = state.size100Map.queryValue(state.size100Onwer, state.size100LastKey, 0);
        }
        if (value == null) {
            throw new AssertionError();
        }
        return value;
    }

    /** Make a new string between 1 and 50 characters out of random lower-case letters. */
    private static String makeRandomString() {
        int len = rand.nextInt(49) + 1;
        char[] c = new char[len];
        for (int cc = 0; cc < len; cc++) {
            c[cc] = (char) ('a' + rand.nextInt(25));
        }
        return new String(c);
    }

    /** Insert a random key and value into the map */
    private static <T extends PropHolder<T>> String insertRandomEntry(SlotMapOwner<T> owner, SlotMap<T> map) {
        String key = makeRandomString();
        Slot<T> slot = map.modify(owner, key, 0, 0);
        slot.setValue(key, null, null);
        return key;
    }

    @State(Scope.Thread)
    public static class CompactState {
        final NativeObject emptyOnwer = new NativeObject();
        final NativeObject size10Onwer = new NativeObject();
        final NativeObject size100Onwer = new NativeObject();
        final CompactSlotMap<Scriptable, ScriptableObject> emptyMap = new CompactSlotMap<>(emptyOnwer);
        CompactSlotMap<Scriptable, ScriptableObject> size10Map = new CompactSlotMap<>(size10Onwer);
        CompactSlotMap<Scriptable, ScriptableObject> size100Map = new CompactSlotMap<>(size100Onwer);

        final String[] randomKeys = new String[100];
        String size100LastKey;
        String size10LastKey;

        @Setup(Level.Trial)
        public void create() {
            emptyOnwer.setMap(emptyMap);
            size10Onwer.setMap(size10Map);
            size100Onwer.setMap(size100Map);
            String lastKey = null;
            for (int i = 0; i < 10; i++) {
                lastKey = insertRandomEntry(size10Onwer, size10Onwer.getMap());
            }
            size10LastKey = lastKey;
            for (int i = 0; i < 100; i++) {
                lastKey = insertRandomEntry(size100Onwer, size100Onwer.getMap());
            }
            size100LastKey = lastKey;
            for (int i = 0; i < 100; i++) {
                randomKeys[i] = makeRandomString();
            }
            size10Map = (CompactSlotMap) size10Onwer.getMap();
            size100Map = (CompactSlotMap) size100Onwer.getMap();
        }
    }

    private static CompactDescriptorMap<Scriptable, ScriptableObject> EMPTY_DESCS =
            new CompactDescriptorMap.Builder<Scriptable, ScriptableObject>().build();

    @Benchmark
    @OperationsPerInvocation(100)
    public Object compactInsert1Key(CompactState state) {
        var obj = new NativeObject();
        obj.setMap(new CompactSlotMap<Scriptable,ScriptableObject>(null, EMPTY_DESCS, obj));
        Slot<Scriptable> newSlot = null;
        for (int i = 0; i < 100; i++) {
            newSlot = obj.getMap().modify(obj, state.randomKeys[i], 0, 0);
        }
        if (newSlot == null) {
            throw new AssertionError();
        }
        return newSlot;
    }

    @Benchmark
    @OperationsPerInvocation(100)
    public Object compctQueryKey10Entries(CompactState state) {
        Slot<Scriptable> slot = null;
        for (int i = 0; i < 100; i++) {
            slot = state.size10Map.query(state.size10LastKey, 0);
        }
        if (slot == null) {
            throw new AssertionError();
        }
        return slot;
    }

    @Benchmark
    @OperationsPerInvocation(100)
    public Object compactQueryKey100Entries(CompactState state) {
        Slot<Scriptable> slot = null;
        for (int i = 0; i < 100; i++) {
            slot = state.size100Map.query(state.size100LastKey, 0);
        }
        if (slot == null) {
            throw new AssertionError();
        }
        return slot;
    }

    @Benchmark
    @OperationsPerInvocation(100)
    public Object compactQueryValue100Entries(CompactState state) {
        Object value = null;
        for (int i = 0; i < 100; i++) {
            value = state.size100Map.queryValue(state.size100Onwer, state.size100LastKey, 0);
        }
        if (value == null) {
            throw new AssertionError();
        }
        return value;
    }
}
