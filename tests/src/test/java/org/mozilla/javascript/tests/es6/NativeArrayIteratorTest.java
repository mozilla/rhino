/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/. */

package org.mozilla.javascript.tests.es6;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.ObjectInputStream;
import java.io.ObjectOutputStream;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mozilla.javascript.Context;
import org.mozilla.javascript.NativeArrayIterator;
import org.mozilla.javascript.NativeArrayIterator.ARRAY_ITERATOR_TYPE;
import org.mozilla.javascript.VarScope;
import org.mozilla.javascript.testutils.Utils;
import org.mozilla.javascript.tools.shell.Global;

public class NativeArrayIteratorTest {
    private Context cx;
    private VarScope root;

    @BeforeEach
    public void init() {
        cx = org.mozilla.javascript.testutils.SerializationTestContext.enter();
        cx.setLanguageVersion(Context.VERSION_ES6);
        cx.setGeneratingDebug(true);

        Global global = new Global(cx);
        root = cx.newVarEnv(global);
    }

    @AfterEach
    public void terminate() {
        Context.exit();
    }

    /** Test serialization of an empty object. */
    @Test
    public void serialization() throws IOException, ClassNotFoundException {

        NativeArrayIterator iter = new NativeArrayIterator(root, null, ARRAY_ITERATOR_TYPE.VALUES);

        try (ByteArrayOutputStream bos = new ByteArrayOutputStream();
                ObjectOutputStream oout = new ObjectOutputStream(bos)) {
            oout.writeObject(iter);

            try (ByteArrayInputStream bis = new ByteArrayInputStream(bos.toByteArray());
                    ObjectInputStream oin = new ObjectInputStream(bis)) {
                NativeArrayIterator result = (NativeArrayIterator) oin.readObject();
                assertEquals(0, result.getIds().length);
            }
        }
    }

    // The length getter calls next() on the same iterator before returning.
    private static final String REENTRANT_LENGTH =
            "function show(r) { return String(r.value) + '/' + r.done; }\n"
                    + "function run(method, len) {\n"
                    + "  var calls = 0, inner, it;\n"
                    + "  var o = { 0: 'a', 1: 'b', get length() {\n"
                    + "    if (++calls === 1) inner = it.next();\n"
                    + "    return len;\n"
                    + "  } };\n"
                    + "  it = Array.prototype[method].call(o);\n"
                    + "  var outer = it.next();\n"
                    + "  return [show(inner), show(outer), show(it.next())].join(' ');\n"
                    + "}\n";

    @Test
    public void valuesReentrantNextFromLengthGetter() {
        Utils.assertWithAllModes_ES6(
                "a/false a/false b/false | a/false a/false undefined/true",
                REENTRANT_LENGTH + "run('values', 2) + ' | ' + run('values', 1)");
    }

    @Test
    public void keysReentrantNextFromLengthGetter() {
        Utils.assertWithAllModes_ES6(
                "0/false 0/false 1/false | 0/false 0/false undefined/true",
                REENTRANT_LENGTH + "run('keys', 2) + ' | ' + run('keys', 1)");
    }

    @Test
    public void entriesReentrantNextFromLengthGetter() {
        Utils.assertWithAllModes_ES6(
                "0,a/false 0,a/false 1,b/false | 0,a/false 0,a/false undefined/true",
                REENTRANT_LENGTH + "run('entries', 2) + ' | ' + run('entries', 1)");
    }

    @Test
    public void valuesReentrantNextFromLengthValueOf() {
        String script =
                "function show(r) { return String(r.value) + '/' + r.done; }\n"
                        + "var calls = 0, inner, it;\n"
                        + "var o = { 0: 'a', 1: 'b', length: { valueOf: function () {\n"
                        + "  if (++calls === 1) inner = it.next();\n"
                        + "  return 2;\n"
                        + "} } };\n"
                        + "it = Array.prototype.values.call(o);\n"
                        + "var outer = it.next();\n"
                        + "[show(inner), show(outer), show(it.next())].join(' ')";
        Utils.assertWithAllModes_ES6("a/false a/false b/false", script);
    }

    @Test
    public void valuesNestedReentrantNext() {
        String script =
                "function show(r) { return String(r.value) + '/' + r.done; }\n"
                        + "var calls = 0, seen = [], it;\n"
                        + "var o = { 0: 'a', 1: 'b', get length() {\n"
                        + "  if (++calls <= 2) seen.push(show(it.next()));\n"
                        + "  return 2;\n"
                        + "} };\n"
                        + "it = Array.prototype.values.call(o);\n"
                        + "var outer = it.next();\n"
                        + "[seen.join(','), show(outer), show(it.next()), show(it.next())].join(' ')";
        Utils.assertWithAllModes_ES6("a/false,a/false a/false b/false undefined/true", script);
    }

    @Test
    public void valuesSequentialReentrantNext() {
        String script =
                "function show(r) { return String(r.value) + '/' + r.done; }\n"
                        + "var calls = 0, r1, r2, it;\n"
                        + "var o = { 0: 'a', 1: 'b', get length() {\n"
                        + "  if (++calls === 1) { r1 = it.next(); r2 = it.next(); }\n"
                        + "  return 2;\n"
                        + "} };\n"
                        + "it = Array.prototype.values.call(o);\n"
                        + "var outer = it.next();\n"
                        + "[show(r1), show(r2), show(outer), show(it.next()), show(it.next())].join(' ')";
        Utils.assertWithAllModes_ES6("a/false b/false a/false b/false undefined/true", script);
    }

    @Test
    public void valuesDoesNotReadLengthAfterExhausted() {
        String script =
                "function show(r) { return String(r.value) + '/' + r.done; }\n"
                        + "var reads = 0;\n"
                        + "var o = { 0: 'a', get length() { reads++; return 1; } };\n"
                        + "var it = Array.prototype.values.call(o);\n"
                        + "[show(it.next()), show(it.next()), show(it.next()), show(it.next()), reads]"
                        + ".join(' ')";
        Utils.assertWithAllModes_ES6(
                "a/false undefined/true undefined/true undefined/true 2", script);
    }

    @Test
    public void valuesOuterNextContinuesAfterReentrantCallExhausts() {
        // The inner call sees length 0 and exhausts the iterator; the outer call
        // already read its index and gets length 2, so it still returns 'a'.
        // The third call must not read length again.
        String script =
                "function show(r) { return String(r.value) + '/' + r.done; }\n"
                        + "var calls = 0, inner, it;\n"
                        + "var o = { 0: 'a', 1: 'b', get length() {\n"
                        + "  if (++calls === 1) { inner = it.next(); return 2; }\n"
                        + "  return 0;\n"
                        + "} };\n"
                        + "it = Array.prototype.values.call(o);\n"
                        + "var outer = it.next();\n"
                        + "[show(inner), show(outer), show(it.next()), calls].join(' ')";
        Utils.assertWithAllModes_ES6("undefined/true a/false undefined/true 2", script);
    }
}
