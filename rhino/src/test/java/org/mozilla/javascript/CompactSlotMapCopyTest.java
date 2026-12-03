package org.mozilla.javascript;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.junit.jupiter.api.Assertions.assertSame;

import java.util.function.Function;
import org.junit.jupiter.api.Test;

class CompactSlotMapCopyTest {

    @Test
    public void copyIsIndependentOfOriginal() {
        assertCopyIsIndependent(CompactSlotMap::new, CompactSlotMap.class);
    }

    @Test
    public void threadSafeCopyIsIndependentOfOriginal() {
        assertCopyIsIndependent(ThreadSafeCompactSlotMap::new, ThreadSafeCompactSlotMap.class);
    }

    private static void assertCopyIsIndependent(
            Function<ScriptableObject, SlotMap<Scriptable>> mapFactory, Class<?> expectedClass) {
        var original = new TestScriptableObject();
        original.setMap(mapFactory.apply(original));
        original.put("a", original, 1);
        original.put("b", original, 2);

        var copy = new TestScriptableObject();
        copy.setMap(original.getMap().copyMap(copy));
        assertInstanceOf(expectedClass, copy.getMap());

        var originalMap = original.getMap();
        copy.put("a", copy, 10);
        copy.put("c", copy, 3);
        copy.delete("b");

        assertSame(originalMap, original.getMap());
        assertNotSame(originalMap, copy.getMap());
        assertEquals(1, original.get("a", original));
        assertEquals(2, original.get("b", original));
        assertFalse(original.has("c", original));

        assertEquals(10, copy.get("a", copy));
        assertFalse(copy.has("b", copy));
        assertEquals(3, copy.get("c", copy));
    }

    private static class TestScriptableObject extends ScriptableObject {
        @Override
        public String getClassName() {
            return "foo";
        }
    }
}
