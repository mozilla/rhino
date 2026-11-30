package org.mozilla.javascript;

import static org.junit.jupiter.api.Assertions.*;
import static org.mozilla.javascript.BuiltInDescriptor.builtInDesc;
import static org.mozilla.javascript.ScriptableObject.DONTENUM;

import java.util.Collection;
import java.util.HashSet;
import java.util.List;
import java.util.Random;
import java.util.stream.Collectors;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

public class SlotMapTest {
    // Random number generator with fixed seed to ensure repeatable tests
    private static final Random rand = new Random(0);

    public interface MapSupplier {
        SlotMap<Scriptable> apply(ScriptableObject obj);
    }

    private static class TestScriptableObject extends ScriptableObject {

        public void initSlotMapTest() {}

        public String getClassName() {
            return "foo";
        }
    }

    private ScriptableObject obj;

    // `SingleSlotMaps` will always have a slot, so we need to record
    // the starting size of our slot map and take that into account
    // when testing with one of those as the initial map.
    private int startingSize;

    public void initSlotMapTest(MapSupplier mapSupplier) {
        this.obj = new TestScriptableObject();
        this.obj.setMap(mapSupplier.apply(obj));
        startingSize = this.obj.getMap().size();
    }

    public static Collection<Object[]> mapTypes() {
        @SuppressWarnings("unchecked")
        List<MapSupplier> suppliers =
                List.of(
                        (obj) -> (SlotMap<Scriptable>) SlotMapOwner.EMPTY_SLOT_MAP,
                        (obj) ->
                                new SlotMapOwner.SingleEntrySlotMap<Scriptable>(
                                        CompactSlot.newSlot(new Object(), 0, 0)),
                        (obj) -> new EmbeddedSlotMap<>(),
                        (obj) -> new HashSlotMap<>(),
                        (obj) -> {
                            var descs =
                                    CompactDescriptorMap.Builder.startingWith(
                                                    new SimpleDescriptor<
                                                            Scriptable, ScriptableObject>(
                                                            new Object(), 0, (short) 0))
                                            .build();
                            return new CompactSlotMap<>(null, descs, obj);
                        },
                        (obj) -> (SlotMap<Scriptable>) SlotMapOwner.THREAD_SAFE_EMPTY_SLOT_MAP,
                        (obj) ->
                                new SlotMapOwner.ThreadSafeSingleEntrySlotMap<Scriptable>(
                                        CompactSlot.newSlot(new Object(), 0, 0)),
                        (obj) -> new ThreadSafeEmbeddedSlotMap<>(),
                        (obj) -> new ThreadSafeHashSlotMap<>(),
                        (obj) -> {
                            var descs =
                                    CompactDescriptorMap.Builder.startingWith(
                                                    new SimpleDescriptor<
                                                            Scriptable, ScriptableObject>(
                                                            new Object(), 0, (short) 0))
                                            .build();
                            return new ThreadSafeCompactSlotMap<>(null, descs, obj);
                        });
        return suppliers.stream().map(i -> new Object[] {i}).collect(Collectors.toList());
    }

    @MethodSource("mapTypes")
    @ParameterizedTest
    public void empty(MapSupplier mapSupplier) {
        initSlotMapTest(mapSupplier);
        if (startingSize == 0) {
            assertEquals(0, obj.getMap().size());
            assertTrue(obj.getMap().isEmpty());
            assertNull(obj.getMap().query("notfound", 0));
            assertNull(obj.getMap().query(null, 123));
        } else {
            assertEquals(startingSize, obj.getMap().size());
            assertFalse(obj.getMap().isEmpty());
        }
    }

    @MethodSource("mapTypes")
    @ParameterizedTest
    public void crudOneString(MapSupplier mapSupplier) {
        initSlotMapTest(mapSupplier);
        assertNull(obj.getMap().query("foo", 0));
        var slot = obj.getMap().modify(obj, "foo", 0, 0);
        assertNotNull(slot);
        slot.setRawValue("Testing");
        assertEquals(1 + startingSize, obj.getMap().size());
        assertFalse(obj.getMap().isEmpty());
        var desc =
                new SimpleDescriptor<Scriptable, ScriptableObject>(
                        "foo", 0, (short) slot.getAttributes());
        var newSlot = desc.createSlot(null, obj, (short) slot.getAttributes());
        newSlot.setValue(slot.getValue(obj), obj, obj);
        obj.getMap().compute(obj, "foo", 0, (k, i, e, m, o) -> newSlot);
        assertEquals("Testing", obj.getMap().queryValue(obj, "foo", 0));
        var foundNewSlot = obj.getMap().query("foo", 0);
        assertEquals("Testing", foundNewSlot.getRawValue());
        obj.getMap().compute(obj, "foo", 0, (k, ii, e, m, o) -> null);
        assertNull(obj.getMap().query("foo", 0));
        assertEquals(0 + startingSize, obj.getMap().size());
        if (startingSize == 0) {
            assertTrue(obj.getMap().isEmpty());
        } else {
            assertFalse(obj.getMap().isEmpty());
        }
    }

    @MethodSource("mapTypes")
    @ParameterizedTest
    public void insertWithValue(MapSupplier mapSupplier) {
        initSlotMapTest(mapSupplier);
        obj.getMap().insert(obj, "foo", 0, DONTENUM, "Testing");
        obj.getMap().insert(obj, null, 11, 0, "Indexed");
        assertEquals(2 + startingSize, obj.getMap().size());
        var slot = obj.getMap().query("foo", 0);
        assertNotNull(slot);
        assertEquals(DONTENUM, slot.getAttributes());
        assertEquals("Testing", obj.getMap().queryValue(obj, "foo", 0));
        assertEquals("Indexed", obj.getMap().queryValue(obj, null, 11));
    }

    @MethodSource("mapTypes")
    @ParameterizedTest
    public void insertManyWithValue(MapSupplier mapSupplier) {
        initSlotMapTest(mapSupplier);
        final int count = SlotMapOwner.LARGE_HASH_SIZE * 2;
        for (int i = 0; i < count; i++) {
            obj.getMap().insert(obj, "k" + i, 0, 0, i);
        }
        assertEquals(count + startingSize, obj.getMap().size());
        for (int i = 0; i < count; i++) {
            assertEquals(i, obj.getMap().queryValue(obj, "k" + i, 0));
        }
    }

    @MethodSource("mapTypes")
    @ParameterizedTest
    public void oneBuiltIn(MapSupplier mapSupplier) {
        initSlotMapTest(mapSupplier);
        assertNull(obj.getMap().query("foo", 0));
        createBuiltInSlot(obj, "foo");
        assertEquals(1 + startingSize, obj.getMap().size());
        assertFalse(obj.getMap().isEmpty());
        var foundNewSlot = obj.getMap().query("foo", 0);
        assertNotNull(foundNewSlot);
        assertTrue(BuiltInDescriptor.isBuiltIn(foundNewSlot));
        assertEquals("foo_result", foundNewSlot.getValue(obj));
    }

    @MethodSource("mapTypes")
    @ParameterizedTest
    public void crudOneIndex(MapSupplier mapSupplier) {
        initSlotMapTest(mapSupplier);
        assertNull(obj.getMap().query(null, 11));
        var slot = obj.getMap().modify(obj, null, 11, 0);
        assertNotNull(slot);
        slot.setRawValue("Testing");
        assertEquals(1 + startingSize, obj.getMap().size());
        assertFalse(obj.getMap().isEmpty());
        var newSlot = new CompactSlot<>(slot);
        obj.getMap().compute(obj, null, 11, (k, i, e, m, o) -> newSlot);
        var foundNewSlot = obj.getMap().query(null, 11);
        assertEquals("Testing", foundNewSlot.getRawValue());
        obj.getMap().compute(obj, null, 11, (k, ii, e, m, o) -> null);
        assertNull(obj.getMap().query(null, 11));
        assertEquals(0 + startingSize, obj.getMap().size());
        if (startingSize == 0) {
            assertTrue(obj.getMap().isEmpty());
        } else {
            assertFalse(obj.getMap().isEmpty());
        }
    }

    @MethodSource("mapTypes")
    @ParameterizedTest
    public void computeReplaceSlot(MapSupplier mapSupplier) {
        initSlotMapTest(mapSupplier);
        var slot = obj.getMap().modify(obj, "one", 0, 0);
        slot.setRawValue("foo");
        Slot<?, Scriptable, ?> newSlot =
                obj.getMap()
                        .compute(
                                obj,
                                "one",
                                0,
                                (k, i, e, m, o) -> {
                                    assertEquals(k, "one");
                                    assertEquals(i, 0);
                                    assertNotNull(e);
                                    assertEquals(e.getRawValue(), "foo");
                                    var n = new CompactSlot<>(e);
                                    n.setRawValue("bar");
                                    return n;
                                });
        assertEquals(slot.getName(), newSlot.getName());
        assertEquals(slot.getIndexOrHash(), newSlot.getIndexOrHash());
        assertEquals(newSlot.getRawValue(), "bar");
        var queriedSlot = obj.getMap().query("one", 0);
        assertEquals(queriedSlot.getRawValue(), "bar");
        assertEquals(1 + startingSize, obj.getMap().size());
    }

    @MethodSource("mapTypes")
    @ParameterizedTest
    public void computeCreateNewSlot(MapSupplier mapSupplier) {
        initSlotMapTest(mapSupplier);
        Slot<?, Scriptable, ?> newSlot =
                obj.getMap()
                        .compute(
                                obj,
                                "one",
                                0,
                                (k, i, e, m, o) -> {
                                    assertEquals(k, "one");
                                    assertEquals(i, 0);
                                    assertNull(e);
                                    var desc =
                                            new SimpleDescriptor<Scriptable, ScriptableObject>(
                                                    k, i, (short) 0);
                                    var n = desc.createSlot(null, obj, 0);
                                    n.setRawValue("bar");
                                    return n;
                                });
        assertNotNull(newSlot);
        assertEquals(newSlot.getRawValue(), "bar");
        var slot = obj.getMap().query("one", 0);
        assertNotNull(slot);
        assertEquals(slot.getRawValue(), "bar");
        assertEquals(1 + startingSize, obj.getMap().size());

        // Writes through the returned slot must be visible in the map.
        newSlot.setRawValue("baz");
        assertEquals("baz", obj.getMap().query("one", 0).getRawValue());
    }

    @MethodSource("mapTypes")
    @ParameterizedTest
    public void computeRemoveSlot(MapSupplier mapSupplier) {
        initSlotMapTest(mapSupplier);
        var slot = obj.getMap().modify(obj, "one", 0, 0);
        slot.setRawValue("foo");
        var newSlot =
                obj.getMap()
                        .compute(
                                obj,
                                "one",
                                0,
                                (k, i, e, m, o) -> {
                                    assertEquals(k, "one");
                                    assertEquals(i, 0);
                                    assertNotNull(e);
                                    assertEquals(e.getRawValue(), "foo");
                                    return null;
                                });
        assertNull(newSlot);
        slot = obj.getMap().query("one", 0);
        assertNull(slot);
        assertEquals(0 + startingSize, obj.getMap().size());
    }

    private static final int NUM_INDICES = 67;

    @MethodSource("mapTypes")
    @ParameterizedTest
    public void manyKeysAndIndices(MapSupplier mapSupplier) {
        initSlotMapTest(mapSupplier);
        for (int i = 0; i < NUM_INDICES; i++) {
            var newSlot = obj.getMap().modify(obj, null, i, 0);
            newSlot.setRawValue(i);
        }
        for (String key : KEYS) {
            var newSlot = obj.getMap().modify(obj, key, 0, 0);
            newSlot.setRawValue(key);
        }
        assertEquals(KEYS.length + NUM_INDICES + startingSize, obj.getMap().size());
        assertFalse(obj.getMap().isEmpty());
        verifyIndicesAndKeys();

        // Randomly replace some slots
        for (int i = 0; i < 20; i++) {
            int ix = rand.nextInt(NUM_INDICES);
            var slot = obj.getMap().query(null, ix);
            assertNotNull(slot);
            obj.getMap().compute(obj, null, ix, (k, j, e, m, o) -> new CompactSlot<>(slot));
        }
        for (int i = 0; i < 20; i++) {
            int ix = rand.nextInt(KEYS.length);
            var slot = obj.getMap().query(KEYS[ix], 0);
            assertNotNull(slot);
            obj.getMap().compute(obj, KEYS[ix], 0, (k, j, e, m, o) -> new CompactSlot<>(slot));
        }
        verifyIndicesAndKeys();

        // Randomly remove slots -- which we do using compute because that's all
        // that ScriptableObject needs.
        HashSet<Integer> removedIds = new HashSet<>();
        for (int i = 0; i < 20; i++) {
            int ix = rand.nextInt(NUM_INDICES);
            obj.getMap().compute(obj, null, ix, (k, ii, e, m, o) -> null);
            removedIds.add(ix);
        }
        HashSet<String> removedKeys = new HashSet<>();
        for (int i = 0; i < 20; i++) {
            int ix = rand.nextInt(NUM_INDICES);
            obj.getMap().compute(obj, KEYS[ix], ix, (k, idx, e, m, o) -> null);
            removedKeys.add(KEYS[ix]);
        }

        for (int i = 0; i < NUM_INDICES; i++) {
            var slot = obj.getMap().query(null, i);
            if (removedIds.contains(i)) {
                assertNull(slot);
            } else {
                assertNotNull(slot);
                assertEquals(i, slot.getRawValue());
            }
        }
        for (String key : KEYS) {
            var slot = obj.getMap().query(key, 0);
            if (removedKeys.contains(key)) {
                assertNull(slot);
            } else {
                assertNotNull(slot);
                assertEquals(key, slot.getRawValue());
            }
        }
    }

    private void verifyIndicesAndKeys() {
        try (var map = obj.startCompoundOp(false)) {
            var it = map.iterator();
            for (int i = 0; i < startingSize; i++) {
                // Skip initial slots
                it.next();
            }
            for (int i = 0; i < NUM_INDICES; i++) {
                var slot = map.query(null, i);
                assertNotNull(slot);
                assertEquals(i, slot.getRawValue());
                assertTrue(it.hasNext());
                assertEquals(slot, it.next());
            }
            for (String key : KEYS) {
                var slot = map.query(key, 0);
                assertNotNull(slot);
                assertEquals(key, slot.getRawValue());
                assertTrue(it.hasNext());
                assertEquals(slot, it.next());
            }
            assertFalse(it.hasNext());
        }
    }

    private void createBuiltInSlot(ScriptableObject obj, String name) {
        ScriptableObject.defineBuiltInProperty(
                obj, DONTENUM, builtInDesc(name, (b, s) -> name + "_result", DONTENUM));
    }

    // These keys come from the hash collision test and may help ensure that we have a few
    // collisions for proper testing of the embedded slot obj.getMap().
    private static final String[] KEYS = {
        "AaAaAaAaAaAaAaAaAaAaAaAaAaAaAaAaAaAa",
        "AaAaAaAaAaAaAaAaAaAaAaAaAaAaAaAaAaBB",
        "AaAaAaAaAaAaAaAaAaAaAaAaAaAaAaAaBBAa",
        "AaAaAaAaAaAaAaAaAaAaAaAaAaAaAaAaBBBB",
        "AaAaAaAaAaAaAaAaAaAaAaAaAaAaAaBBAaAa",
        "AaAaAaAaAaAaAaAaAaAaAaAaAaAaAaBBAaBB",
        "AaAaAaAaAaAaAaAaAaAaAaAaAaAaAaBBBBAa",
        "AaAaAaAaAaAaAaAaAaAaAaAaAaAaAaBBBBBB",
        "AaAaAaAaAaAaAaAaAaAaAaAaAaAaBBAaAaAa",
        "AaAaAaAaAaAaAaAaAaAaAaAaAaAaBBAaAaBB",
        "AaAaAaAaAaAaAaAaAaAaAaAaAaAaBBAaBBAa",
        "AaAaAaAaAaAaAaAaAaAaAaAaAaAaBBAaBBBB",
        "AaAaAaAaAaAaAaAaAaAaAaAaAaAaBBBBAaAa",
        "AaAaAaAaAaAaAaAaAaAaAaAaAaAaBBBBAaBB",
        "AaAaAaAaAaAaAaAaAaAaAaAaAaAaBBBBBBAa",
        "AaAaAaAaAaAaAaAaAaAaAaAaAaAaBBBBBBBB",
        "AaAaAaAaAaAaAaAaAaAaAaAaAaBBAaAaAaAa",
        "AaAaAaAaAaAaAaAaAaAaAaAaAaBBAaAaAaBB",
        "AaAaAaAaAaAaAaAaAaAaAaAaAaBBAaAaBBAa",
        "AaAaAaAaAaAaAaAaAaAaAaAaAaBBAaAaBBBB",
        "AaAaAaAaAaAaAaAaAaAaAaAaAaBBAaBBAaAa",
        "AaAaAaAaAaAaAaAaAaAaAaAaAaBBAaBBAaBB",
        "AaAaAaAaAaAaAaAaAaAaAaAaAaBBAaBBBBAa",
        "AaAaAaAaAaAaAaAaAaAaAaAaAaBBAaBBBBBB",
        "AaAaAaAaAaAaAaAaAaAaAaAaAaBBBBAaAaAa",
        "AaAaAaAaAaAaAaAaAaAaAaAaAaBBBBAaAaBB",
        "AaAaAaAaAaAaAaAaAaAaAaAaAaBBBBAaBBAa",
        "AaAaAaAaAaAaAaAaAaAaAaAaAaBBBBAaBBBB",
        "AaAaAaAaAaAaAaAaAaAaAaAaAaBBBBBBAaAa",
        "AaAaAaAaAaAaAaAaAaAaAaAaAaBBBBBBAaBB",
        "AaAaAaAaAaAaAaAaAaAaAaAaAaBBBBBBBBAa",
        "AaAaAaAaAaAaAaAaAaAaAaAaAaBBBBBBBBBB",
        "AaAaAaAaAaAaAaAaAaAaAaAaBBAaAaAaAaAa",
        "AaAaAaAaAaAaAaAaAaAaAaAaBBAaAaAaAaBB",
        "AaAaAaAaAaAaAaAaAaAaAaAaBBAaAaAaBBAa",
        "AaAaAaAaAaAaAaAaAaAaAaAaBBAaAaAaBBBB",
        "AaAaAaAaAaAaAaAaAaAaAaAaBBAaAaBBAaAa",
        "AaAaAaAaAaAaAaAaAaAaAaAaBBAaAaBBAaBB",
        "AaAaAaAaAaAaAaAaAaAaAaAaBBAaAaBBBBAa",
        "AaAaAaAaAaAaAaAaAaAaAaAaBBAaAaBBBBBB",
        "AaAaAaAaAaAaAaAaAaAaAaAaBBAaBBAaAaAa",
        "AaAaAaAaAaAaAaAaAaAaAaAaBBAaBBAaAaBB",
        "AaAaAaAaAaAaAaAaAaAaAaAaBBAaBBAaBBAa",
        "AaAaAaAaAaAaAaAaAaAaAaAaBBAaBBAaBBBB",
        "AaAaAaAaAaAaAaAaAaAaAaAaBBAaBBBBAaAa",
        "AaAaAaAaAaAaAaAaAaAaAaAaBBAaBBBBAaBB",
        "AaAaAaAaAaAaAaAaAaAaAaAaBBAaBBBBBBAa",
        "AaAaAaAaAaAaAaAaAaAaAaAaBBAaBBBBBBBB",
        "AaAaAaAaAaAaAaAaAaAaAaAaBBBBAaAaAaAa",
        "AaAaAaAaAaAaAaAaAaAaAaAaBBBBAaAaAaBB",
        "AaAaAaAaAaAaAaAaAaAaAaAaBBBBAaAaBBAa",
        "AaAaAaAaAaAaAaAaAaAaAaAaBBBBAaAaBBBB",
        "AaAaAaAaAaAaAaAaAaAaAaAaBBBBAaBBAaAa",
        "AaAaAaAaAaAaAaAaAaAaAaAaBBBBAaBBAaBB",
        "AaAaAaAaAaAaAaAaAaAaAaAaBBBBAaBBBBAa",
        "AaAaAaAaAaAaAaAaAaAaAaAaBBBBAaBBBBBB",
        "AaAaAaAaAaAaAaAaAaAaAaAaBBBBBBAaAaAa",
        "AaAaAaAaAaAaAaAaAaAaAaAaBBBBBBAaAaBB",
        "AaAaAaAaAaAaAaAaAaAaAaAaBBBBBBAaBBAa",
        "AaAaAaAaAaAaAaAaAaAaAaAaBBBBBBAaBBBB",
        "AaAaAaAaAaAaAaAaAaAaAaAaBBBBBBBBAaAa",
        "AaAaAaAaAaAaAaAaAaAaAaAaBBBBBBBBAaBB",
        "AaAaAaAaAaAaAaAaAaAaAaAaBBBBBBBBBBAa",
        "AaAaAaAaAaAaAaAaAaAaAaAaBBBBBBBBBBBB",
        "AaAaAaAaAaAaAaAaAaAaAaBBAaAaAaAaAaAa",
        "AaAaAaAaAaAaAaAaAaAaAaBBAaAaAaAaAaBB",
        "AaAaAaAaAaAaAaAaAaAaAaBBAaAaAaAaBBAa",
        "AaAaAaAaAaAaAaAaAaAaAaBBAaAaAaAaBBBB",
        "AaAaAaAaAaAaAaAaAaAaAaBBAaAaAaBBAaAa",
        "AaAaAaAaAaAaAaAaAaAaAaBBAaAaAaBBAaBB",
        "AaAaAaAaAaAaAaAaAaAaAaBBAaAaAaBBBBAa",
        "AaAaAaAaAaAaAaAaAaAaAaBBAaAaAaBBBBBB",
        "AaAaAaAaAaAaAaAaAaAaAaBBAaAaBBAaAaAa",
        "AaAaAaAaAaAaAaAaAaAaAaBBAaAaBBAaAaBB",
        "AaAaAaAaAaAaAaAaAaAaAaBBAaAaBBAaBBAa",
        "AaAaAaAaAaAaAaAaAaAaAaBBAaAaBBAaBBBB",
        "AaAaAaAaAaAaAaAaAaAaAaBBAaAaBBBBAaAa",
        "AaAaAaAaAaAaAaAaAaAaAaBBAaAaBBBBAaBB",
        "AaAaAaAaAaAaAaAaAaAaAaBBAaAaBBBBBBAa",
        "AaAaAaAaAaAaAaAaAaAaAaBBAaAaBBBBBBBB",
        "AaAaAaAaAaAaAaAaAaAaAaBBAaBBAaAaAaAa",
        "AaAaAaAaAaAaAaAaAaAaAaBBAaBBAaAaAaBB",
        "AaAaAaAaAaAaAaAaAaAaAaBBAaBBAaAaBBAa",
        "AaAaAaAaAaAaAaAaAaAaAaBBAaBBAaAaBBBB",
        "AaAaAaAaAaAaAaAaAaAaAaBBAaBBAaBBAaAa",
        "AaAaAaAaAaAaAaAaAaAaAaBBAaBBAaBBAaBB",
        "AaAaAaAaAaAaAaAaAaAaAaBBAaBBAaBBBBAa",
        "AaAaAaAaAaAaAaAaAaAaAaBBAaBBAaBBBBBB",
        "AaAaAaAaAaAaAaAaAaAaAaBBAaBBBBAaAaAa",
        "AaAaAaAaAaAaAaAaAaAaAaBBAaBBBBAaAaBB",
        "AaAaAaAaAaAaAaAaAaAaAaBBAaBBBBAaBBAa",
        "AaAaAaAaAaAaAaAaAaAaAaBBAaBBBBAaBBBB",
        "AaAaAaAaAaAaAaAaAaAaAaBBAaBBBBBBAaAa",
        "AaAaAaAaAaAaAaAaAaAaAaBBAaBBBBBBAaBB",
        "AaAaAaAaAaAaAaAaAaAaAaBBAaBBBBBBBBAa",
        "AaAaAaAaAaAaAaAaAaAaAaBBAaBBBBBBBBBB",
        "AaAaAaAaAaAaAaAaAaAaAaBBBBAaAaAaAaAa",
        "AaAaAaAaAaAaAaAaAaAaAaBBBBAaAaAaAaBB",
        "AaAaAaAaAaAaAaAaAaAaAaBBBBAaAaAaBBAa",
    };
}
