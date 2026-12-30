/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/. */

package org.mozilla.javascript.tests.es6;

import static org.junit.jupiter.api.Assertions.*;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.ObjectInputStream;
import java.io.ObjectOutputStream;
import java.util.Iterator;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mozilla.javascript.Context;
import org.mozilla.javascript.Hashtable;
import org.mozilla.javascript.Hashtable.Entry;
import org.mozilla.javascript.Undefined;

/**
 * These are some tests for the Hashtable implementation that's used by the collection classes in
 * Rhino.
 */
@SuppressWarnings("deprecation")
public class CollectionHashtableTest {
    private Hashtable ht;

    @BeforeEach
    public void init() {
        ht = new Hashtable();
    }

    /** Sanity test on empty table. */
    @Test
    public void empty() {
        assertEquals(0, ht.size());
        assertNull(ht.getEntry("one"));
        assertFalse(ht.has("one"));
        assertNull(ht.delete("one"));
        assertFalse(ht.deleteEntry("one"));
        ht.clear();
        assertEquals(0, ht.size());
        for (Hashtable.Entry e : ht) {
            fail("Should be no entries in the hash table");
        }
    }

    /** Just a sanity test for the basic functionality. */
    @Test
    public void crud() {
        ht.put("one", 1);
        assertEquals(1, ht.size());
        assertEquals(1, ht.getEntry("one").value());
        assertTrue(ht.has("one"));
        ht.put("two", 2);
        assertEquals(2, ht.size());
        assertEquals(2, ht.getEntry("two").value());
        assertTrue(ht.has("two"));
        ht.clear();
        assertEquals(0, ht.size());
        assertNull(ht.getEntry("one"));
        assertFalse(ht.has("one"));
    }

    /** Basic iteration test */
    @Test
    public void basicIteration() {
        ht.put("one", 1);
        ht.put("two", 2);

        Iterator<Entry> i = ht.iterator();
        assertTrue(i.hasNext());
        Hashtable.Entry e = i.next();
        assertEquals("one", e.key());
        assertEquals(1, e.value());

        assertTrue(i.hasNext());
        e = i.next();
        assertEquals("two", e.key());
        assertEquals(2, e.value());

        assertFalse(i.hasNext());
    }

    /** Test that elements appear in insertion order. */
    @Test
    public void insertionOrder() {
        ht.put("a", 1);
        ht.put("e", 2);
        ht.put("b", 3);

        Iterator<Entry> i = ht.iterator();
        Hashtable.Entry e = i.next();
        assertEquals("a", e.key());
        e = i.next();
        assertEquals("e", e.key());
        e = i.next();
        assertEquals("b", e.key());
        assertFalse(i.hasNext());
    }

    /** Test that they appear in insertion order even if they are modified. */
    @Test
    public void insertionOrderModified() {
        ht.put("a", 1);
        ht.put("e", 2);
        ht.put("b", 3);
        ht.put("e", 4);

        Iterator<Entry> i = ht.iterator();
        Hashtable.Entry e = i.next();
        assertEquals("a", e.key());
        e = i.next();
        assertEquals("e", e.key());
        e = i.next();
        assertEquals("b", e.key());
        assertFalse(i.hasNext());
    }

    /** Test that they appear in insertion order when deleted and recreated. */
    @Test
    public void insertionOrderDeleted() {
        ht.put("a", 1);
        ht.put("e", 2);
        ht.put("b", 3);
        assertTrue(ht.deleteEntry("e"));
        ht.put("e", 5);

        Iterator<Entry> i = ht.iterator();
        Hashtable.Entry e = i.next();
        assertEquals("a", e.key());
        e = i.next();
        assertEquals("b", e.key());
        e = i.next();
        assertEquals("e", e.key());
        assertFalse(i.hasNext());
    }

    /**
     * Test that they appear in insertion order when deleted and recreated. This versions used the
     * deprecated delete method instead of deleteEntry
     */
    @Test
    public void insertionOrderDeletedDeprecated() {
        ht.put("a", 1);
        ht.put("e", 2);
        ht.put("b", 3);
        assertNotNull(ht.delete("e"));
        ht.put("e", 5);

        Iterator<Entry> i = ht.iterator();
        Hashtable.Entry e = i.next();
        assertEquals("a", e.key());
        e = i.next();
        assertEquals("b", e.key());
        e = i.next();
        assertEquals("e", e.key());
        assertFalse(i.hasNext());
    }

    /** Test that we can add elements while an iterator exists and see the newer elements. */
    @Test
    public void insertionOrderAfterIterating() {
        ht.put("a", 1);
        ht.put("e", 2);

        Iterator<Entry> i = ht.iterator();
        Hashtable.Entry e = i.next();
        assertEquals("a", e.key());
        e = i.next();
        assertEquals("e", e.key());

        ht.put("b", 3);
        e = i.next();
        assertEquals("b", e.key());
        assertFalse(i.hasNext());
    }

    /** Test "clear" operation and iteration. */
    @Test
    public void insertionOrderAfterClear() {
        ht.put("a", 1);
        ht.put("e", 2);
        ht.put("b", 3);

        Iterator<Entry> i = ht.iterator();
        Hashtable.Entry e = i.next();
        assertEquals("a", e.key());
        e = i.next();
        assertEquals("e", e.key());
        e = i.next();
        assertEquals("b", e.key());

        ht.clear();
        ht.put("b", 4);

        e = i.next();
        assertEquals("b", e.key());
        assertFalse(i.hasNext());
    }

    /** Test that we can delete elements while iterating. */
    @Test
    public void insertionOrderWithDelete() {
        ht.put("a", 1);
        ht.put("e", 2);
        ht.put("b", 3);

        Iterator<Entry> i = ht.iterator();
        Hashtable.Entry e = i.next();
        assertEquals("a", e.key());

        assertTrue(ht.deleteEntry("e"));

        e = i.next();
        assertEquals("b", e.key());
        assertFalse(i.hasNext());
    }

    /** Test that we can delete elements while iterating. */
    @Test
    public void insertionOrderWithDeleteDeprecated() {
        ht.put("a", 1);
        ht.put("e", 2);
        ht.put("b", 3);

        Iterator<Entry> i = ht.iterator();
        Hashtable.Entry e = i.next();
        assertEquals("a", e.key());

        assertNotNull(ht.delete("e"));

        e = i.next();
        assertEquals("b", e.key());
        assertFalse(i.hasNext());
    }

    /**
     * Worst-case scenario -- delete everything the "hard way" and re-create while iterator exists.
     */
    @Test
    public void deleteAllWhileIterating() {
        ht.put("a", 1);
        ht.put("e", 2);
        ht.put("b", 3);

        Iterator<Entry> i = ht.iterator();

        assertTrue(ht.deleteEntry("a"));
        assertTrue(ht.deleteEntry("e"));
        assertTrue(ht.deleteEntry("b"));

        ht.put("aa", 10);
        ht.put("ee", 20);
        ht.put("bb", 30);

        Hashtable.Entry e = i.next();
        assertEquals("aa", e.key());
        e = i.next();
        assertEquals("ee", e.key());
        e = i.next();
        assertEquals("bb", e.key());
        assertFalse(i.hasNext());
    }

    /**
     * Worst-case scenario -- delete everything the "hard way" and re-create while iterator exists.
     */
    @Test
    public void deleteAllWhileIteratingDeprecated() {
        ht.put("a", 1);
        ht.put("e", 2);
        ht.put("b", 3);

        Iterator<Entry> i = ht.iterator();

        assertNotNull(ht.delete("a"));
        assertNotNull(ht.delete("e"));
        assertNotNull(ht.delete("b"));

        ht.put("aa", 10);
        ht.put("ee", 20);
        ht.put("bb", 30);

        Hashtable.Entry e = i.next();
        assertEquals("aa", e.key());
        e = i.next();
        assertEquals("ee", e.key());
        e = i.next();
        assertEquals("bb", e.key());
        assertFalse(i.hasNext());
    }

    /** Iterator positioned on the last entry, which is deleted; entries added later are visited. */
    @Test
    public void deleteLastWhileIteratingThenAdd() {
        ht.put("a", 1);
        ht.put("b", 2);

        Iterator<Entry> i = ht.iterator();
        assertEquals("a", i.next().key());
        assertEquals("b", i.next().key());

        assertTrue(ht.deleteEntry("b"));
        ht.put("c", 3);

        assertTrue(i.hasNext());
        assertEquals("c", i.next().key());
        assertFalse(i.hasNext());
    }

    /** Same as above, using the deprecated delete method. */
    @Test
    public void deleteLastWhileIteratingThenAddDeprecated() {
        ht.put("a", 1);
        ht.put("b", 2);

        Iterator<Entry> i = ht.iterator();
        assertEquals("a", i.next().key());
        assertEquals("b", i.next().key());

        assertNotNull(ht.delete("b"));
        ht.put("c", 3);

        assertTrue(i.hasNext());
        assertEquals("c", i.next().key());
        assertFalse(i.hasNext());
    }

    /** The entry before the deleted last entry is deleted as well, before adding. */
    @Test
    public void deleteLastAndPreviousWhileIteratingThenAdd() {
        ht.put("a", 1);
        ht.put("b", 2);
        ht.put("c", 3);

        Iterator<Entry> i = ht.iterator();
        assertEquals("a", i.next().key());
        assertEquals("b", i.next().key());
        assertEquals("c", i.next().key());

        assertTrue(ht.deleteEntry("c"));
        assertTrue(ht.deleteEntry("b"));
        ht.put("d", 4);

        assertEquals("d", i.next().key());
        assertFalse(i.hasNext());
        assertEquals("a,d", keys());
    }

    /** All entries are deleted while the iterator is on the last one. */
    @Test
    public void deleteAllWhileIteratingOnLastThenAdd() {
        ht.put("a", 1);
        ht.put("b", 2);

        Iterator<Entry> i = ht.iterator();
        assertEquals("a", i.next().key());
        assertEquals("b", i.next().key());

        assertTrue(ht.deleteEntry("b"));
        assertTrue(ht.deleteEntry("a"));
        assertEquals(0, ht.size());
        ht.put("c", 3);

        assertEquals("c", i.next().key());
        assertFalse(i.hasNext());
        assertEquals("c", keys());
    }

    /** Re-adding the deleted last key puts it at the end again. */
    @Test
    public void deleteLastWhileIteratingThenReAdd() {
        ht.put("a", 1);
        ht.put("b", 2);

        Iterator<Entry> i = ht.iterator();
        assertEquals("a", i.next().key());
        Entry b = i.next();
        assertEquals("b", b.key());

        assertTrue(ht.deleteEntry("b"));
        ht.put("b", 3);

        Entry readded = i.next();
        assertEquals("b", readded.key());
        assertEquals(3, readded.value());
        assertNotSame(b, readded);
        assertFalse(i.hasNext());
    }

    /**
     * The Java iterator sees entries added after it reached the end, also when the last entry was
     * deleted in between (the JS iterators remember that they are done themselves).
     */
    @Test
    public void deleteLastAfterIteratingThenAdd() {
        ht.put("a", 1);

        Iterator<Entry> i = ht.iterator();
        assertEquals("a", i.next().key());
        assertFalse(i.hasNext());

        assertTrue(ht.deleteEntry("a"));
        ht.put("b", 2);

        assertEquals("b", i.next().key());
        assertFalse(i.hasNext());
    }

    /** A new iterator does not see the deleted last entry. */
    @Test
    public void deleteLastThenAddNewIterator() {
        ht.put("a", 1);
        ht.put("b", 2);
        assertTrue(ht.deleteEntry("b"));
        assertEquals("a", keys());
        ht.put("c", 3);
        assertEquals("a,c", keys());
        assertEquals(2, ht.size());
    }

    /** Deleting the last entry and adding a new one must not leave the deleted one in the list. */
    @Test
    public void deleteLastThenAddDoesNotGrowList() throws ReflectiveOperationException {
        ht.put(0, 0);
        for (int i = 0; i < 100; i++) {
            assertTrue(ht.deleteEntry(i));
            ht.put(i + 1, i + 1);
        }
        assertEquals(1, ht.size());
        assertEquals(1, listLength());
    }

    /** Same for the dummy entry left by clear(). */
    @Test
    public void clearThenAddDoesNotGrowList() throws ReflectiveOperationException {
        for (int i = 0; i < 100; i++) {
            ht.put(i, i);
            ht.clear();
        }
        ht.put("a", 1);
        assertEquals(1, listLength());
    }

    /** An iterator created before the first entry was ever added sees the entries added later. */
    @Test
    public void iterateNeverFilledThenAdd() throws ReflectiveOperationException {
        Iterator<Entry> i = ht.iterator();
        Iterator<Entry> j = ht.iterator();
        assertFalse(i.hasNext());

        ht.put("a", 1);
        ht.put("b", 2);

        assertEquals("a", i.next().key());
        assertEquals("b", i.next().key());
        assertFalse(i.hasNext());
        assertEquals("a", j.next().key());
        assertEquals("a,b", keys());
        assertEquals(2, listLength());
    }

    private String keys() {
        StringBuilder sb = new StringBuilder();
        for (Entry e : ht) {
            if (sb.length() > 0) {
                sb.append(',');
            }
            sb.append(e.key());
        }
        return sb.toString();
    }

    /** Number of nodes in the linked list, including deleted placeholders. */
    private int listLength() throws ReflectiveOperationException {
        java.lang.reflect.Field firstField = Hashtable.class.getDeclaredField("first");
        firstField.setAccessible(true);
        java.lang.reflect.Field nextField = Entry.class.getDeclaredField("next");
        nextField.setAccessible(true);
        int n = 0;
        for (Object e = firstField.get(ht); e != null; e = nextField.get(e)) {
            n++;
        }
        return n;
    }

    /** Test serialization of an empty object. */
    @Test
    public void emptySerialization() throws IOException, ClassNotFoundException {
        try (Context cx = org.mozilla.javascript.testutils.SerializationTestContext.enter()) {

            ByteArrayOutputStream bos = new ByteArrayOutputStream();
            try (ObjectOutputStream oout = new ObjectOutputStream(bos)) {
                oout.writeObject(ht);
                oout.close();
            }
            ByteArrayInputStream bis = new ByteArrayInputStream(bos.toByteArray());
            ObjectInputStream oin = new ObjectInputStream(bis);
            Hashtable sht = (Hashtable) oin.readObject();
            assertEquals(0, sht.size());
        }
    }

    /**
     * Test serialization of a non-empty object with a bunch of different data types, including the
     * iteration order.
     */
    @Test
    public void serialization() throws IOException, ClassNotFoundException {
        try (Context cx = org.mozilla.javascript.testutils.SerializationTestContext.enter()) {

            ht.put("one", 1);
            ht.put("two", 2);
            ht.put("three", 3);
            ht.put(Undefined.instance, "undefined");
            ht.put("undefined", Undefined.instance);
            ht.put(null, "null");
            ht.put("null", null);

            ByteArrayOutputStream bos = new ByteArrayOutputStream();
            try (ObjectOutputStream oout = new ObjectOutputStream(bos)) {
                oout.writeObject(ht);
                oout.close();
            }
            ByteArrayInputStream bis = new ByteArrayInputStream(bos.toByteArray());
            ObjectInputStream oin = new ObjectInputStream(bis);
            Hashtable sht = (Hashtable) oin.readObject();

            assertEquals(1, sht.getEntry("one").value());
            assertEquals(2, sht.getEntry("two").value());
            assertEquals(3, sht.getEntry("three").value());
            assertEquals(Undefined.instance, sht.getEntry("undefined").value());
            assertEquals("undefined", sht.getEntry(Undefined.instance).value());
            assertNull(sht.getEntry("null").value());
            assertEquals("null", sht.getEntry(null).value());

            Iterator<Entry> i = ht.iterator();
            Hashtable.Entry e = i.next();
            assertEquals("one", e.key());
            e = i.next();
            assertEquals("two", e.key());
            e = i.next();
            assertEquals("three", e.key());
            e = i.next();
            assertEquals(Undefined.instance, e.key());
            e = i.next();
            assertEquals("undefined", e.key());
            e = i.next();
            assertNull(e.key());
            e = i.next();
            assertEquals("null", e.key());
            assertFalse(i.hasNext());
        }
    }
}
