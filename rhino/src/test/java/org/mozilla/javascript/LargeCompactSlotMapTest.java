package org.mozilla.javascript;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mozilla.javascript.ScriptableObject.DONTENUM;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.ObjectInputStream;
import java.io.ObjectOutputStream;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class LargeCompactSlotMapTest {
    private static final int SIZE = CompactSlotMap.PRIVATE_DESCRIPTORS_SIZE * 2;

    @ParameterizedTest
    @ValueSource(booleans = {false, true})
    void smallMapsShareDescriptors(boolean threadSafe) {
        var a = newObject(threadSafe);
        var b = newObject(threadSafe);
        for (int i = 0; i < 10; i++) {
            a.put("p" + i, a, i);
            b.put("p" + i, b, i);
        }
        assertFalse(descriptors(a).isPrivate());
        assertTrue(descriptors(a) == descriptors(b));
    }

    @ParameterizedTest
    @ValueSource(booleans = {false, true})
    void largeMapUsesPrivateDescriptors(boolean threadSafe) {
        var obj = filled(threadSafe, SIZE);
        assertTrue(descriptors(obj).isPrivate());
        assertEquals(SIZE, obj.getMap().size());
        for (int i = 0; i < SIZE; i++) {
            assertEquals(i, obj.get("p" + i, obj));
        }
        assertArrayEquals(names(0, SIZE, 1), obj.getIds());
    }

    @ParameterizedTest
    @ValueSource(booleans = {false, true})
    void deletesKeepOrderAndCompact(boolean threadSafe) {
        var obj = filled(threadSafe, SIZE);
        for (int i = 0; i < SIZE; i += 2) {
            obj.delete("p" + i);
        }
        var descs = descriptors(obj);
        assertFalse(descs.isFragmented());
        assertTrue(descs.getStorageSize() <= 2 * (SIZE / 2) + 8);
        assertEquals(SIZE / 2, obj.getMap().size());
        for (int i = 1; i < SIZE; i += 2) {
            assertEquals(i, obj.get("p" + i, obj));
        }
        assertFalse(obj.has("p0", obj));
        assertArrayEquals(names(1, SIZE, 2), obj.getIds());
    }

    @ParameterizedTest
    @ValueSource(booleans = {false, true})
    void repeatedAddAndDeleteDoesNotGrow(boolean threadSafe) {
        var obj = filled(threadSafe, SIZE);
        for (int i = 0; i < SIZE * 4; i++) {
            obj.put("tmp" + i, obj, i);
            obj.delete("tmp" + i);
        }
        var descs = descriptors(obj);
        assertFalse(descs.isFragmented());
        assertEquals(SIZE, obj.getMap().size());
        assertEquals(SIZE - 1, obj.get("p" + (SIZE - 1), obj));
    }

    @ParameterizedTest
    @ValueSource(booleans = {false, true})
    void changingAttributesKeepsValues(boolean threadSafe) {
        var obj = filled(threadSafe, SIZE);
        for (int i = 0; i < SIZE; i++) {
            obj.setAttributes("p" + i, DONTENUM);
        }
        obj.defineProperty("visible", "v", 0);
        assertTrue(descriptors(obj).isPrivate());
        for (int i = 0; i < SIZE; i++) {
            assertEquals(i, obj.get("p" + i, obj));
            assertEquals(DONTENUM, obj.getAttributes("p" + i));
        }
        assertArrayEquals(new Object[] {"visible"}, obj.getIds());
    }

    @ParameterizedTest
    @ValueSource(booleans = {false, true})
    void copiesDoNotSharePrivateDescriptors(boolean threadSafe) {
        var obj = filled(threadSafe, SIZE);
        var copy = newObject(threadSafe);
        copy.setMap(obj.getMap().copyMap(copy));
        assertNotSame(descriptors(obj), descriptors(copy));

        copy.put("extra", copy, "copy");
        copy.delete("p0");
        assertFalse(obj.has("extra", obj));
        assertEquals(0, obj.get("p0", obj));
        assertEquals(SIZE, obj.getMap().size());
    }

    @ParameterizedTest
    @ValueSource(booleans = {false, true})
    void addsSlotsFromOtherMaps(boolean threadSafe) {
        var source = newObject(threadSafe);
        source.put("x", source, "fromSource");
        var slot = source.getMap().query("x", 0);
        assertTrue(slot instanceof EphemeralSlot);

        var obj = filled(threadSafe, SIZE);
        obj.getMap().add(obj, slot);
        assertEquals("fromSource", obj.get("x", obj));
        assertEquals(SIZE + 1, obj.getMap().size());
    }

    @ParameterizedTest
    @ValueSource(booleans = {false, true})
    void serializesLargeMaps(boolean threadSafe) throws Exception {
        var factory =
                new ContextFactory() {
                    @Override
                    protected boolean hasFeature(Context cx, int featureIndex) {
                        if (featureIndex == Context.FEATURE_JAVA_SERIALIZATION) {
                            return true;
                        } else if (featureIndex == Context.FEATURE_THREAD_SAFE_OBJECTS) {
                            return threadSafe;
                        }
                        return super.hasFeature(cx, featureIndex);
                    }
                };
        try (var cx = factory.enterContext()) {
            var obj = filled(threadSafe, SIZE);
            var bytes = new ByteArrayOutputStream();
            try (var out = new ObjectOutputStream(bytes)) {
                out.writeObject(obj);
            }
            TestScriptableObject read;
            try (var in = new ObjectInputStream(new ByteArrayInputStream(bytes.toByteArray()))) {
                read = (TestScriptableObject) in.readObject();
            }
            assertEquals(obj.getMap().getClass(), read.getMap().getClass());
            assertTrue(descriptors(read).isPrivate());
            assertEquals(SIZE, read.getMap().size());
            for (int i = 0; i < SIZE; i++) {
                assertEquals(i, read.get("p" + i, read));
            }
        }
    }

    @SuppressWarnings("unchecked")
    private static TestScriptableObject newObject(boolean threadSafe) {
        var obj = new TestScriptableObject();
        obj.setMap(
                (SlotMap<Scriptable>)
                        (threadSafe
                                ? SlotMapOwner.THREAD_SAFE_EMPTY_SLOT_MAP
                                : SlotMapOwner.EMPTY_SLOT_MAP));
        return obj;
    }

    private static TestScriptableObject filled(boolean threadSafe, int size) {
        var obj = newObject(threadSafe);
        for (int i = 0; i < size; i++) {
            obj.put("p" + i, obj, i);
        }
        return obj;
    }

    private static CompactDescriptorMap<?, ?> descriptors(ScriptableObject obj) {
        return ((CompactSlotMap<?, ?>) obj.getMap()).getDescriptors();
    }

    private static Object[] names(int start, int end, int step) {
        List<Object> names = new ArrayList<>();
        for (int i = start; i < end; i += step) {
            names.add("p" + i);
        }
        return names.toArray();
    }

    private static class TestScriptableObject extends ScriptableObject {
        private static final long serialVersionUID = 1L;

        @Override
        public String getClassName() {
            return "foo";
        }
    }
}
