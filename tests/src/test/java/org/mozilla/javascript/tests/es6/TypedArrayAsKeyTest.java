/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/. */

package org.mozilla.javascript.tests.es6;

import org.junit.jupiter.api.Test;
import org.mozilla.javascript.Context;
import org.mozilla.javascript.testutils.Utils;

/**
 * Typed arrays are objects, so collections, cycle checks and the like must compare them by
 * identity, never by their contents. See https://github.com/mozilla/rhino/issues/2625
 */
public class TypedArrayAsKeyTest {

    private static void assertResult(String expected, String script) {
        Utils.assertWithAllModes(Context.VERSION_ECMASCRIPT, null, expected, script);
    }

    @Test
    public void mapKeySurvivesWrite() {
        assertResult(
                "true,v,1,true,1",
                "var ta = new Int8Array(2);\n"
                        + "var m = new Map();\n"
                        + "m.set(ta, 'v');\n"
                        + "ta[0] = 5;\n"
                        + "var r = [m.has(ta), m.get(ta)];\n"
                        + "m.set(ta, 'w');\n"
                        + "r.push(m.size, m.delete(ta), 1 - m.size);\n"
                        + "r.join()");
    }

    @Test
    public void mapDistinguishesEqualContents() {
        assertResult(
                "2,a,b,false",
                "var a = new Uint8Array([1, 2]);\n"
                        + "var b = new Uint8Array([1, 2]);\n"
                        + "var m = new Map([[a, 'a'], [b, 'b']]);\n"
                        + "[m.size, m.get(a), m.get(b), m.has(new Uint8Array([1, 2]))].join()");
    }

    @Test
    public void setKeySurvivesWrite() {
        assertResult(
                "true,1,2",
                "var ta = new Float64Array(1);\n"
                        + "var s = new Set([ta]);\n"
                        + "ta[0] = 1.5;\n"
                        + "var r = [s.has(ta)];\n"
                        + "s.add(ta);\n"
                        + "r.push(s.size);\n"
                        + "s.add(new Float64Array([1.5]));\n"
                        + "r.push(s.size);\n"
                        + "r.join()");
    }

    @Test
    public void weakMapDistinguishesEqualContents() {
        assertResult(
                "a,b,false,b",
                "var a = new Int16Array([7]);\n"
                        + "var b = new Int16Array([7]);\n"
                        + "var wm = new WeakMap();\n"
                        + "wm.set(a, 'a');\n"
                        + "wm.set(b, 'b');\n"
                        + "var r = [wm.get(a), wm.get(b), wm.has(new Int16Array([7]))];\n"
                        + "wm.delete(a);\n"
                        + "r.push(wm.get(b));\n"
                        + "r.join()");
    }

    @Test
    public void weakMapKeySurvivesWrite() {
        assertResult(
                "true,v",
                "var ta = new Int32Array(1);\n"
                        + "var wm = new WeakMap();\n"
                        + "wm.set(ta, 'v');\n"
                        + "ta[0] = 42;\n"
                        + "[wm.has(ta), wm.get(ta)].join()");
    }

    @Test
    public void weakSetDistinguishesEqualContents() {
        assertResult(
                "true,false,true",
                "var a = new Uint8Array(0);\n"
                        + "var ws = new WeakSet([a]);\n"
                        + "var b = new Uint8Array(0);\n"
                        + "var r = [ws.has(a), ws.has(b)];\n"
                        + "a.length;\n"
                        + "r.push(ws.has(a));\n"
                        + "r.join()");
    }

    @Test
    public void mapGroupByUsesIdentity() {
        assertResult(
                "2,1,1",
                "var a = new Int8Array(1);\n"
                        + "var b = new Int8Array(1);\n"
                        + "var g = Map.groupBy([1, 2], function (x) { return x === 1 ? a : b; });\n"
                        + "[g.size, g.get(a).length, g.get(b).length].join()");
    }

    @Test
    public void jsonStringifyNoFalseCycle() {
        assertResult(
                "{\"0\":{\"0\":0}}",
                "var a = new Int8Array(1);\n"
                        + "var b = new Int8Array(1);\n"
                        + "JSON.stringify(a, function (k, v) {\n"
                        + "  return this === a && k === '0' ? b : v;\n"
                        + "})");
    }
}
