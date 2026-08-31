/* -*- Mode: java; tab-width: 8; indent-tabs-mode: nil; c-basic-offset: 4 -*-
 *
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/. */

package org.mozilla.javascript;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.mozilla.javascript.CompactDescriptorMap.Builder;

class CompactDescriptorMapTest {

    private static SimpleDescriptor<Scriptable, ScriptableObject> named(String name) {
        return new SimpleDescriptor<>(name, 0, (short) 0);
    }

    private static SimpleDescriptor<Scriptable, ScriptableObject> indexed(int index) {
        return new SimpleDescriptor<>(null, index, (short) 0);
    }

    private static List<Object> namesInOrder(
            CompactDescriptorMap<Scriptable, ScriptableObject> map) {
        List<Object> names = new ArrayList<>();
        Iterator<SlotDescriptor<?, Scriptable, ScriptableObject>> it = map.iterator();
        while (it.hasNext()) {
            var d = it.next();
            names.add(d.getName() != null ? d.getName() : d.getIndexOrHash());
        }
        return names;
    }

    // ---- empty map / builder ----

    @Test
    void emptyBuilderProducesEmptyMap() {
        var map = new Builder<Scriptable, ScriptableObject>().build();

        assertEquals(0, map.size());
        assertTrue(map.isEmpty());
        assertNull(map.getFirst());
        assertFalse(map.iterator().hasNext());
        assertNull(map.query("missing", 0));
        assertNull(map.query(null, 5));
    }

    // ---- withDescriptor ----

    @Test
    void withDescriptorAddsASingleDescriptor() {
        var d = named("foo");
        var map = new Builder<Scriptable, ScriptableObject>().withDescriptor(d).build();

        assertEquals(1, map.size());
        assertFalse(map.isEmpty());

        var holder = map.query("foo", 0);
        assertSame(d, holder.getDescriptor());
        assertSame(holder, map.getFirst());

        var it = map.iterator();
        assertTrue(it.hasNext());
        assertSame(d, it.next());
        assertFalse(it.hasNext());
    }

    @Test
    void withDescriptorPreservesDefinitionOrderAcrossResize() {
        // INITIAL_SLOT_SIZE is 4, so 5 inserts forces the hash table (and flat array) to grow.
        var names = List.of("a", "b", "c", "d", "e");
        var builder = new Builder<Scriptable, ScriptableObject>();
        for (String n : names) {
            builder.withDescriptor(named(n));
        }
        var map = builder.build();

        assertEquals(5, map.size());
        assertEquals(names, namesInOrder(map));
        for (String n : names) {
            var holder = map.query(n, 0);
            assertEquals(n, holder.getDescriptor().getName());
        }
    }

    @Test
    void withDescriptorSupportsIndexDescriptors() {
        var map =
                new Builder<Scriptable, ScriptableObject>()
                        .withDescriptor(indexed(0))
                        .withDescriptor(indexed(1))
                        .build();

        assertEquals(2, map.size());
        assertNull(map.query("0", 0));
        assertEquals(0, map.query(null, 0).getDescriptor().getIndexOrHash());
        assertEquals(1, map.query(null, 1).getDescriptor().getIndexOrHash());
        assertNull(map.query(null, 2));
    }

    @Test
    void builderStartingWithMapLeavesOriginalMapUntouched() {
        var original =
                new Builder<Scriptable, ScriptableObject>().withDescriptor(named("a")).build();

        var extended = Builder.startingWith(original).withDescriptor(named("b")).build();

        assertEquals(1, original.size());
        assertEquals(List.of("a"), namesInOrder(original));
        assertNull(original.query("b", 0));

        assertEquals(2, extended.size());
        assertEquals(List.of("a", "b"), namesInOrder(extended));
    }

    // ---- excludingDescriptor ----

    @Test
    void excludingDescriptorRemovesTheOnlyDescriptor() {
        var d = named("solo");
        var original = new Builder<Scriptable, ScriptableObject>().withDescriptor(d).build();

        var map = Builder.startingWith(original).excludingDescriptor(d).build();

        assertEquals(0, map.size());
        assertTrue(map.isEmpty());
        assertNull(map.getFirst());
        assertFalse(map.iterator().hasNext());
        assertNull(map.query("solo", 0));
    }

    @Test
    void excludingDescriptorRemovesTheFirstDescriptor() {
        var first = named("a");
        var middle = named("b");
        var last = named("c");
        var original =
                new Builder<Scriptable, ScriptableObject>()
                        .withDescriptor(first)
                        .withDescriptor(middle)
                        .withDescriptor(last)
                        .build();

        var map = Builder.startingWith(original).excludingDescriptor(first).build();

        assertEquals(2, map.size());
        assertEquals(List.of("b", "c"), namesInOrder(map));
        assertNull(map.query("a", 0));
        assertSame(middle, map.getFirst().getDescriptor());
    }

    @Test
    void excludingDescriptorRemovesTheLastDescriptor() {
        var first = named("a");
        var middle = named("b");
        var last = named("c");
        var original =
                new Builder<Scriptable, ScriptableObject>()
                        .withDescriptor(first)
                        .withDescriptor(middle)
                        .withDescriptor(last)
                        .build();

        var map = Builder.startingWith(original).excludingDescriptor(last).build();

        assertEquals(2, map.size());
        assertEquals(List.of("a", "b"), namesInOrder(map));
        assertNull(map.query("c", 0));

        // The map must still be usable for further insertion after trimming the high water mark.
        var extra = named("d");
        var extended = Builder.startingWith(map).withDescriptor(extra).build();
        assertEquals(List.of("a", "b", "d"), namesInOrder(extended));
    }

    @Test
    void excludingDescriptorRemovesAMiddleDescriptor() {
        var first = named("a");
        var middle = named("b");
        var last = named("c");
        var original =
                new Builder<Scriptable, ScriptableObject>()
                        .withDescriptor(first)
                        .withDescriptor(middle)
                        .withDescriptor(last)
                        .build();

        var map = Builder.startingWith(original).excludingDescriptor(middle).build();

        assertEquals(2, map.size());
        assertEquals(List.of("a", "c"), namesInOrder(map));
        assertNull(map.query("b", 0));
    }

    @Test
    void excludingDescriptorHandlesFirstAndLastCollidingInTheSameBucket() {
        // With the initial table size of 4, indices 0 and 4 hash to the same bucket, so the
        // descriptor inserted last also becomes the head of that bucket's chain.
        var first = indexed(0);
        var middle = indexed(1);
        var last = indexed(4);
        var original =
                new Builder<Scriptable, ScriptableObject>()
                        .withDescriptor(first)
                        .withDescriptor(middle)
                        .withDescriptor(last)
                        .build();

        var withoutFirst = Builder.startingWith(original).excludingDescriptor(first).build();
        assertEquals(2, withoutFirst.size());
        assertNull(withoutFirst.query(null, 0));
        assertEquals(4, withoutFirst.query(null, 4).getDescriptor().getIndexOrHash());
        assertEquals(1, withoutFirst.query(null, 1).getDescriptor().getIndexOrHash());

        var withoutLast = Builder.startingWith(original).excludingDescriptor(last).build();
        assertEquals(2, withoutLast.size());
        assertNull(withoutLast.query(null, 4));
        assertEquals(0, withoutLast.query(null, 0).getDescriptor().getIndexOrHash());
        assertEquals(1, withoutLast.query(null, 1).getDescriptor().getIndexOrHash());
    }

    // ---- replacingDescriptor ----

    @Test
    void replacingDescriptorReplacesTheOnlyDescriptor() {
        var oldDesc = named("solo");
        var original = new Builder<Scriptable, ScriptableObject>().withDescriptor(oldDesc).build();

        var newDesc = named("solo");
        var map = Builder.startingWith(original).replacingDescriptor(oldDesc, newDesc).build();

        assertEquals(1, map.size());
        assertSame(newDesc, map.query("solo", 0).getDescriptor());
        assertSame(newDesc, map.getFirst().getDescriptor());
    }

    @Test
    void replacingDescriptorReplacesTheFirstDescriptor() {
        var first = named("a");
        var middle = named("b");
        var last = named("c");
        var original =
                new Builder<Scriptable, ScriptableObject>()
                        .withDescriptor(first)
                        .withDescriptor(middle)
                        .withDescriptor(last)
                        .build();

        var newFirst = named("a");
        var map = Builder.startingWith(original).replacingDescriptor(first, newFirst).build();

        assertEquals(3, map.size());
        assertSame(newFirst, map.query("a", 0).getDescriptor());
        assertSame(newFirst, map.getFirst().getDescriptor());
        assertEquals(List.of("a", "b", "c"), namesInOrder(map));
    }

    @Test
    void replacingDescriptorReplacesTheLastDescriptor() {
        var first = named("a");
        var middle = named("b");
        var last = named("c");
        var original =
                new Builder<Scriptable, ScriptableObject>()
                        .withDescriptor(first)
                        .withDescriptor(middle)
                        .withDescriptor(last)
                        .build();

        var newLast = named("c");
        var map = Builder.startingWith(original).replacingDescriptor(last, newLast).build();

        assertEquals(3, map.size());
        assertSame(newLast, map.query("c", 0).getDescriptor());
        assertEquals(List.of("a", "b", "c"), namesInOrder(map));

        var it = map.iterator();
        SlotDescriptor<?, Scriptable, ScriptableObject> lastSeen = null;
        while (it.hasNext()) {
            lastSeen = it.next();
        }
        assertSame(newLast, lastSeen);
    }

    @Test
    void replacingDescriptorHandlesFirstAndLastCollidingInTheSameBucket() {
        var first = indexed(0);
        var middle = indexed(1);
        var last = indexed(4);
        var original =
                new Builder<Scriptable, ScriptableObject>()
                        .withDescriptor(first)
                        .withDescriptor(middle)
                        .withDescriptor(last)
                        .build();

        var newFirst = indexed(0);
        var replacedFirst =
                Builder.startingWith(original).replacingDescriptor(first, newFirst).build();
        assertEquals(3, replacedFirst.size());
        assertSame(newFirst, replacedFirst.query(null, 0).getDescriptor());

        var newLast = indexed(4);
        var replacedLast =
                Builder.startingWith(original).replacingDescriptor(last, newLast).build();
        assertEquals(3, replacedLast.size());
        assertSame(newLast, replacedLast.query(null, 4).getDescriptor());
    }
}
