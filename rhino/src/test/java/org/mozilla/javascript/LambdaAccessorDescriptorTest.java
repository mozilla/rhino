package org.mozilla.javascript;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertSame;

import org.junit.jupiter.api.Test;

class LambdaAccessorDescriptorTest {

    @Test
    public void populateValuesStoresGetterAndSetter() {
        try (Context cx = Context.enter()) {
            var scope = cx.initStandardObjects();
            var owner = new TestScriptableObject();
            var desc =
                    new LambdaAccessorDescriptor<TestScriptableObject>(
                            "x", 0, thisObj -> "value", (thisObj, value) -> {}, (short) 0);
            var descriptors =
                    new CompactDescriptorMap.Builder<Scriptable, TestScriptableObject>()
                            .withDescriptor(desc)
                            .build();
            var map = new CompactSlotMap<>(scope, descriptors, owner);

            var slot = (Slot3) map.query("x", 0);
            var getter = assertInstanceOf(LambdaFunction.class, slot.getRawValue2());
            var setter = assertInstanceOf(LambdaFunction.class, slot.getRawValue3());
            assertEquals("get x", getter.getFunctionName());
            assertEquals("set x", setter.getFunctionName());
        }
    }

    @Test
    public void copyValuesStoresGetterAndSetter() {
        try (Context cx = Context.enter()) {
            var scope = cx.initStandardObjects();
            var owner = new TestScriptableObject();
            var desc =
                    new LambdaAccessorDescriptor<TestScriptableObject>(
                            "x", 0, thisObj -> "value", (thisObj, value) -> {}, (short) 0);
            var newSlot = desc.createSlot(scope, owner, 0);
            var newSlot3 = (Slot3) newSlot;
            var map =
                    new CompactSlotMap<Scriptable, TestScriptableObject>(owner)
                            .adding(owner, newSlot);

            var slot = (Slot3) map.query("x", 0);
            assertSame(newSlot3.getRawValue2(), slot.getRawValue2());
            assertSame(newSlot3.getRawValue3(), slot.getRawValue3());
        }
    }

    private static class TestScriptableObject extends ScriptableObject {
        @Override
        public String getClassName() {
            return "foo";
        }
    }
}
