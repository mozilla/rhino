package org.mozilla.javascript;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.function.Supplier;
import org.junit.jupiter.api.Test;

/** Ensures that slot map promotion */
class SlotMapPromotionTest {
    @Test
    @SuppressWarnings("unchecked")
    public void promotionFromEmptyToCompact() {
        assertPromotes(
                () -> (SlotMap<Scriptable>) SlotMapOwner.EMPTY_SLOT_MAP, CompactSlotMap.class);
    }

    @Test
    @SuppressWarnings("unchecked")
    public void promotionFromThreadSafeEmptyToCompact() {
        assertPromotes(
                () -> (SlotMap<Scriptable>) SlotMapOwner.THREAD_SAFE_EMPTY_SLOT_MAP,
                ThreadSafeCompactSlotMap.class);
    }

    @Test
    @SuppressWarnings("unchecked")
    public void largeMapStaysCompact() {
        assertStaysCompact((SlotMap<Scriptable>) SlotMapOwner.EMPTY_SLOT_MAP, CompactSlotMap.class);
    }

    @Test
    @SuppressWarnings("unchecked")
    public void largeThreadSafeMapStaysCompact() {
        assertStaysCompact(
                (SlotMap<Scriptable>) SlotMapOwner.THREAD_SAFE_EMPTY_SLOT_MAP,
                ThreadSafeCompactSlotMap.class);
    }

    private void assertStaysCompact(SlotMap<Scriptable> initialMap, Class<?> expectedClass) {
        ScriptableObject obj = new TestScriptableObject();
        obj.setMap(initialMap);
        for (int i = 0; i <= CompactSlotMap.PRIVATE_DESCRIPTORS_SIZE; ++i) {
            obj.put("p" + i, obj, i);
        }

        assertEquals(expectedClass, obj.getMap().getClass());
        assertTrue(((CompactSlotMap<?, ?>) obj.getMap()).getDescriptors().isPrivate());
    }

    private void assertPromotes(
            Supplier<SlotMap<Scriptable>> slotMapSupplier, Class<?> expectedClass) {
        ScriptableObject obj = new TestScriptableObject();
        obj.setMap(slotMapSupplier.get());

        // Add one more slot to ensure the promotion
        obj.put("xxx", obj, "one more property");

        assertEquals(expectedClass, obj.getMap().getClass());
    }

    private static class TestScriptableObject extends ScriptableObject {
        public String getClassName() {
            return "foo";
        }
    }
}
