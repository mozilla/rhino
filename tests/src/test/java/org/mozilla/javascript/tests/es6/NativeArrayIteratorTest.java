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

    private static final String THROWING_ARRAY_LIKE =
            "var hits = 0;\n"
                    + "var o = { length: 2, 1: 'b' };\n"
                    + "Object.defineProperty(o, 0, {\n"
                    + "  get: function () { hits++; throw new RangeError('boom'); }\n"
                    + "});\n"
                    + "function step(it) {\n"
                    + "  try {\n"
                    + "    var r = it.next();\n"
                    + "    return String(r.value) + '/' + r.done;\n"
                    + "  } catch (e) {\n"
                    + "    return e.name;\n"
                    + "  }\n"
                    + "}\n";

    @Test
    public void valuesMovesPastThrowingGetter() {
        String script =
                THROWING_ARRAY_LIKE
                        + "var it = Array.prototype.values.call(o);\n"
                        + "[step(it), step(it), step(it), hits].join(' ')";
        Utils.assertWithAllModes_ES6("RangeError b/false undefined/true 1", script);
    }

    @Test
    public void entriesMovesPastThrowingGetter() {
        String script =
                THROWING_ARRAY_LIKE
                        + "var it = Array.prototype.entries.call(o);\n"
                        + "[step(it), step(it), hits].join(' ')";
        Utils.assertWithAllModes_ES6("RangeError 1,b/false 1", script);
    }

    @Test
    public void valuesReadsInheritedElements() {
        String script =
                "var o = Object.create({ 0: 'p0', 2: 'p2' });\n"
                        + "o.length = 3;\n"
                        + "o[1] = 'own1';\n"
                        + "Array.from(Array.prototype.values.call(o)).join()";
        Utils.assertWithAllModes_ES6("p0,own1,p2", script);
    }

    @Test
    public void entriesReadsInheritedElements() {
        String script =
                "var o = Object.create({ 0: 'p0', 2: 'p2' });\n"
                        + "o.length = 3;\n"
                        + "o[1] = 'own1';\n"
                        + "Array.from(Array.prototype.entries.call(o)).join(';')";
        Utils.assertWithAllModes_ES6("0,p0;1,own1;2,p2", script);
    }

    @Test
    public void valuesReadsHoleFromPrototype() {
        String script =
                "var a = [, 'b'];\n"
                        + "Object.setPrototypeOf(a, { 0: 'proto0' });\n"
                        + "Array.from(Array.prototype.values.call(a)).join()";
        Utils.assertWithAllModes_ES6("proto0,b", script);
    }

    @Test
    public void inheritedGetterSeesArrayLikeAsThis() {
        String script =
                "var proto = {};\n"
                        + "Object.defineProperty(proto, 0, { get: function () { return this.tag; } });\n"
                        + "var o = Object.create(proto);\n"
                        + "o.length = 1;\n"
                        + "o.tag = 'self';\n"
                        + "Array.from(Array.prototype.values.call(o)).join()";
        Utils.assertWithAllModes_ES6("self", script);
    }

    @Test
    public void proxyWithoutGetTrapDoesNotAskForPrototype() {
        String script =
                "var calls = 0;\n"
                        + "var p = new Proxy({ length: 1 }, {\n"
                        + "  getPrototypeOf: function () { calls++; return { 0: 'fake' }; }\n"
                        + "});\n"
                        + "var v = Array.from(Array.prototype.values.call(p));\n"
                        + "String(v[0]) + ' ' + calls";
        Utils.assertWithAllModes_ES6("undefined 0", script);
    }
}
