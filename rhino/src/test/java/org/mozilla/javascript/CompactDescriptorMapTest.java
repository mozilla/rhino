package org.mozilla.javascript;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;

import org.junit.jupiter.api.Test;
import org.mozilla.javascript.testutils.Utils;

class CompactDescriptorMapTest {

    private static SimpleDescriptor<Scriptable, ScriptableObject> simple(String name) {
        return new SimpleDescriptor<>(name, 0, (short) 0);
    }

    private static AccessorDescriptor<ScriptableObject> accessor(String name) {
        return new AccessorDescriptor<>(name, 0, (short) 0);
    }

    @Test
    public void replacingWithLargerDescriptorMovesStorage() {
        var a = simple("a");
        var b = simple("b");
        var map =
                new CompactDescriptorMap.Builder<Scriptable, ScriptableObject>()
                        .withDescriptor(a)
                        .withDescriptor(b)
                        .build();
        assertEquals(2, map.getStorageSize());

        var newA = accessor("a");
        var replaced =
                CompactDescriptorMap.Builder.startingWith(map).replacingDescriptor(a, newA).build();

        assertEquals(5, replaced.getStorageSize());
        assertEquals(2, replaced.query("a", 0).getOffset());
        assertEquals(1, replaced.query("b", 0).getOffset());

        var it = replaced.iterator();
        assertEquals(newA, it.next());
        assertEquals(b, it.next());
    }

    @Test
    public void removingLastDescriptorReleasesStorage() {
        var a = simple("a");
        var b = simple("b");
        var map =
                new CompactDescriptorMap.Builder<Scriptable, ScriptableObject>()
                        .withDescriptor(a)
                        .withDescriptor(b)
                        .build();
        for (int i = 0; i < 10; i++) {
            map = CompactDescriptorMap.Builder.startingWith(map).excludingDescriptor(b).build();
            map = map.adding(b);
        }
        assertEquals(2, map.getStorageSize());
    }

    @Test
    public void removingSecondInChainKeepsLaterEntries() {
        // Indices 0, 4 and 8 share a bucket in the initial four-entry table.
        var d0 = new SimpleDescriptor<Scriptable, ScriptableObject>(null, 0, (short) 0);
        var d4 = new SimpleDescriptor<Scriptable, ScriptableObject>(null, 4, (short) 0);
        var d8 = new SimpleDescriptor<Scriptable, ScriptableObject>(null, 8, (short) 0);
        var map =
                new CompactDescriptorMap.Builder<Scriptable, ScriptableObject>()
                        .withDescriptor(d0)
                        .withDescriptor(d4)
                        .withDescriptor(d8)
                        .build();
        var removed =
                CompactDescriptorMap.Builder.startingWith(map).excludingDescriptor(d4).build();

        assertEquals(d0, removed.query(null, 0).getDescriptor());
        assertNull(removed.query(null, 4));
        assertEquals(d8, removed.query(null, 8).getDescriptor());
    }

    @Test
    public void deletingPropertiesKeepsOthers() {
        Utils.assertWithAllModes_ES6(
                "true,true,true,true,true",
                "var u = Array.prototype[Symbol.unscopables];\n"
                        + "['copyWithin', 'entries', 'fill', 'find', 'findIndex']"
                        + ".forEach(function(k) { delete u[k]; });\n"
                        + "[u.flat, u.flatMap, u.includes, u.keys, u.values].join()");
    }

    @Test
    public void failedArrayLengthReductionKeepsDeletions() {
        Utils.assertWithAllModes_ES6(
                "2 false",
                "var arr = [0, 1, 2];\n"
                        + "Object.defineProperty(arr, '1', {configurable: false});\n"
                        + "Object.defineProperty(arr, '2', {configurable: true});\n"
                        + "try { Object.defineProperty(arr, 'length', {value: 1}); } catch (e) {}\n"
                        + "arr.length + ' ' + arr.hasOwnProperty('2')");
    }

    @Test
    public void dataPropertyBecomesAccessor() {
        Utils.assertWithAllModes(
                "g2",
                "var o = {a: 1, b: 2};\n"
                        + "Object.defineProperty(o, 'a', {get: function() { return 'g'; },"
                        + " configurable: true});\n"
                        + "o.a + o.b");
        Utils.assertWithAllModes(
                "1g",
                "var o = {a: 1, b: 2};\n"
                        + "Object.defineProperty(o, 'b', {get: function() { return 'g'; },"
                        + " configurable: true});\n"
                        + "o.a + o.b");
    }

    @Test
    public void replacementIsSharedSuccessor() {
        var a = simple("a");
        var map =
                new CompactDescriptorMap.Builder<Scriptable, ScriptableObject>()
                        .withDescriptor(a)
                        .withDescriptor(simple("b"))
                        .build();
        var replaced = map.replacing(a, new SimpleDescriptor<>("a", 0, (short) 2));
        assertSame(replaced, map.replacing(a, new SimpleDescriptor<>("a", 0, (short) 2)));
        assertEquals(2, replaced.query("a", 0).getDescriptor().getAttributes());
        assertNotSame(replaced, map.replacing(a, new SimpleDescriptor<>("a", 0, (short) 4)));
    }

    @Test
    public void additionAndReplacementSuccessorsAreDistinct() {
        var a = simple("a");
        var map =
                new CompactDescriptorMap.Builder<Scriptable, ScriptableObject>()
                        .withDescriptor(a)
                        .build();
        var c = simple("c");
        var added = map.adding(c);
        var replaced = map.replacing(a, new SimpleDescriptor<>("a", 0, (short) 2));
        assertEquals(2, added.size());
        assertEquals(1, replaced.size());
        var addedAgain = map.adding(c);
        assertEquals(2, addedAgain.size());
    }

    @Test
    public void setAttributesSharesShape() {
        var first = new NativeObject();
        var second = new NativeObject();
        for (var obj : new NativeObject[] {first, second}) {
            obj.put("p", obj, 1);
            obj.put("q", obj, 2);
            obj.setAttributes("q", ScriptableObject.DONTENUM);
        }
        assertSame(shapeOf(first), shapeOf(second));
    }

    @Test
    public void isolateGlobalsShareShape() {
        try (var cx = Context.enter()) {
            var parent = (TopLevel) cx.initStandardObjects();
            var first = TopLevel.createIsolate(parent).getGlobalThis();
            var second = TopLevel.createIsolate(parent).getGlobalThis();
            assertSame(shapeOf(first), shapeOf(second));
        }
    }

    private static CompactDescriptorMap<?, ?> shapeOf(ScriptableObject obj) {
        return ((CompactSlotMap<?, ?>) obj.getMap()).getDescriptors();
    }
}
