/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/. */

package org.mozilla.javascript.tests.es6;

import org.junit.jupiter.api.Test;
import org.mozilla.javascript.testutils.Utils;

/**
 * EnumerableOwnProperties (Object.entries, Object.values) and CopyDataProperties (Object.assign,
 * object spread, object rest, Object.defineProperties) check each key when they reach it: a getter
 * that changes the enumerability of a later key is seen, and a proxy's getOwnPropertyDescriptor and
 * get traps are called key by key.
 */
public class EnumerableOwnPropertiesTest {

    /** The getter of a makes b enumerable and c non-enumerable. */
    private static final String SOURCE =
            "function source(a, b, c) {\n"
                    + "  var o = {};\n"
                    + "  Object.defineProperty(o, 'a', { enumerable: true, configurable: true,\n"
                    + "    get: function () {\n"
                    + "      Object.defineProperty(o, 'b', { enumerable: true });\n"
                    + "      Object.defineProperty(o, 'c', { enumerable: false });\n"
                    + "      return a;\n"
                    + "    } });\n"
                    + "  Object.defineProperty(o, 'b', { value: b, enumerable: false, configurable: true });\n"
                    + "  Object.defineProperty(o, 'c', { value: c, enumerable: true, configurable: true });\n"
                    + "  return o;\n"
                    + "}\n";

    private static final String GROWING_SOURCE =
            "function source(change) {\n"
                    + "  var o = {};\n"
                    + "  Object.defineProperty(o, 'a', { enumerable: true, configurable: true,\n"
                    + "    get: function() {\n"
                    + "      // more than LARGE_HASH_SIZE (1536) slots: the object gets a new map\n"
                    + "      for (var i = 0; i < 2000; i++) o['p' + i] = i;\n"
                    + "      change(o);\n"
                    + "      return 1;\n"
                    + "    } });\n"
                    + "  o.b = 2;\n"
                    + "  return o;\n"
                    + "}\n"
                    + "function del(o) { delete o.b; }\n"
                    + "function hide(o) { Object.defineProperty(o, 'b', { enumerable: false }); }\n";

    @Test
    public void entriesAndValuesSeeEnumerabilityChanges() {
        Utils.assertWithAllModes_ES6(
                "[[\"a\",1],[\"b\",2]] [1,2]",
                SOURCE
                        + "JSON.stringify(Object.entries(source(1, 2, 3))) + ' '"
                        + " + JSON.stringify(Object.values(source(1, 2, 3)))");
    }

    @Test
    public void assignSpreadAndRestSeeEnumerabilityChanges() {
        Utils.assertWithAllModes_ES6(
                "{\"a\":1,\"b\":2} {\"x\":0,\"a\":1,\"b\":2,\"y\":4} {\"b\":2}",
                SOURCE
                        + "var { a, ...rest } = source(1, 2, 3);\n"
                        + "JSON.stringify(Object.assign({}, source(1, 2, 3))) + ' '"
                        + " + JSON.stringify({ x: 0, ...source(1, 2, 3), y: 4 }) + ' '"
                        + " + JSON.stringify(rest)");
    }

    @Test
    public void definePropertiesSeesEnumerabilityChanges() {
        Utils.assertWithAllModes_ES6(
                "{\"a\":1,\"b\":2} {\"a\":1,\"b\":2}",
                SOURCE
                        + "var d = source({ value: 1, enumerable: true }, { value: 2, enumerable: true },"
                        + " { value: 3, enumerable: true });\n"
                        + "var e = source({ value: 1, enumerable: true }, { value: 2, enumerable: true },"
                        + " { value: 3, enumerable: true });\n"
                        + "JSON.stringify(Object.defineProperties({}, d)) + ' '"
                        + " + JSON.stringify(Object.create(Object.prototype, e))");
    }

    @Test
    public void getterDeletingLaterKey() {
        Utils.assertWithAllModes_ES6(
                "[\"a\"] {\"a\":1} {\"a\":1}",
                "function src() {\n"
                        + "  var o = { get a() { delete o.b; return 1; }, b: 2 };\n"
                        + "  return o;\n"
                        + "}\n"
                        + "JSON.stringify(Object.keys(Object.fromEntries(Object.entries(src())))) + ' '"
                        + " + JSON.stringify(Object.assign({}, src())) + ' '"
                        + " + JSON.stringify({ ...src() })");
    }

    @Test
    public void symbolsAfterStrings() {
        Utils.assertWithAllModes_ES6(
                "b,a,Symbol(s) b,a,Symbol(s)",
                "var s = Symbol('s'), o = {};\n"
                        + "o.b = 1;\n"
                        + "o[s] = 2;\n"
                        + "o.a = 3;\n"
                        + "Reflect.ownKeys(Object.assign({}, o)).map(String).join() + ' '"
                        + " + Reflect.ownKeys({ ...o }).map(String).join()");
    }

    private static final String PROXY =
            "function proxy() {\n"
                    + "  return new Proxy({ a: 1, b: 2 }, {\n"
                    + "    getOwnPropertyDescriptor: function (t, k) {\n"
                    + "      var d = Reflect.getOwnPropertyDescriptor(t, k);\n"
                    + "      if (k === 'b') d.enumerable = false;\n"
                    + "      return d;\n"
                    + "    }\n"
                    + "  });\n"
                    + "}\n";

    @Test
    public void proxyWithoutOwnKeysTrapUsesGetOwnPropertyDescriptorTrap() {
        Utils.assertWithAllModes_ES6(
                "[\"a\"] [[\"a\",1]] {\"a\":1} {\"a\":1} {\"a\":1} a",
                PROXY
                        + "var keys = [];\n"
                        + "for (var k in proxy()) keys.push(k);\n"
                        + "[JSON.stringify(Object.keys(proxy())), JSON.stringify(Object.entries(proxy())),"
                        + " JSON.stringify(Object.assign({}, proxy())), JSON.stringify({ ...proxy() }),"
                        + " JSON.stringify(proxy()), keys.join()].join(' ')");
    }

    @Test
    public void proxyTrapsAreCalledKeyByKey() {
        Utils.assertWithAllModes_ES6(
                "gopd:a,get:a,gopd:b,get:b|gopd:a,get:a,gopd:b,get:b|get:a,gopd:b,get:b",
                "function logged(log) {\n"
                        + "  return new Proxy({ a: 1, b: 2 }, {\n"
                        + "    getOwnPropertyDescriptor: function (t, k) {"
                        + " log.push('gopd:' + k); return Reflect.getOwnPropertyDescriptor(t, k); },\n"
                        + "    get: function (t, k, r) { log.push('get:' + k); return Reflect.get(t, k, r); }\n"
                        + "  });\n"
                        + "}\n"
                        + "var l1 = [], l2 = [], l3 = [];\n"
                        + "Object.values(logged(l1));\n"
                        + "Object.assign({}, logged(l2));\n"
                        + "var { a, ...rest } = logged(l3);\n"
                        + "[l1.join(), l2.join(), l3.join()].join('|')");
    }

    @Test
    public void assignStopsAtGetOwnPropertyDescriptorError() {
        Utils.assertWithAllModes_ES6(
                "RangeError {\"a\":1}",
                "var r = {}, e;\n"
                        + "var p = new Proxy({ a: 1, b: 2 }, { getOwnPropertyDescriptor: function (t, k) {\n"
                        + "  if (k === 'b') throw new RangeError('b');\n"
                        + "  return Reflect.getOwnPropertyDescriptor(t, k); } });\n"
                        + "try { Object.assign(r, p); } catch (x) { e = x.name; }\n"
                        + "e + ' ' + JSON.stringify(r)");
    }

    @Test
    public void otherObjectsUnchanged() {
        Utils.assertWithAllModes_ES6(
                "{\"0\":1,\"1\":2} [1,2] {\"0\":\"x\",\"1\":\"y\"} [\"x\",\"y\"]",
                "JSON.stringify({ ...[1, 2] }) + ' ' + JSON.stringify(Object.values([1, 2])) + ' '"
                        + " + JSON.stringify(Object.assign({}, 'xy')) + ' '"
                        + " + JSON.stringify(Object.values(new String('xy')))");
    }

    @Test
    public void entriesGetterGrowsObjectAndDeletesLaterKey() {
        Utils.assertWithAllModes_ES6(
                "[[\"a\",1]]", GROWING_SOURCE + "JSON.stringify(Object.entries(source(del)))");
    }

    @Test
    public void valuesGetterGrowsObjectAndDeletesLaterKey() {
        Utils.assertWithAllModes_ES6(
                "[1]", GROWING_SOURCE + "JSON.stringify(Object.values(source(del)))");
    }

    @Test
    public void assignGetterGrowsObjectAndDeletesLaterKey() {
        Utils.assertWithAllModes_ES6(
                "{\"a\":1}", GROWING_SOURCE + "JSON.stringify(Object.assign({}, source(del)))");
    }

    @Test
    public void spreadGetterGrowsObjectAndDeletesLaterKey() {
        Utils.assertWithAllModes_ES6(
                "{\"a\":1}", GROWING_SOURCE + "JSON.stringify({ ...source(del) })");
    }

    @Test
    public void restGetterGrowsObjectAndDeletesLaterKey() {
        Utils.assertWithAllModes_ES6(
                "{\"a\":1}",
                GROWING_SOURCE + "var { x, ...rest } = source(del);\n" + "JSON.stringify(rest)");
    }

    @Test
    public void entriesGetterGrowsObjectAndHidesLaterKey() {
        Utils.assertWithAllModes_ES6(
                "[[\"a\",1]]", GROWING_SOURCE + "JSON.stringify(Object.entries(source(hide)))");
    }
}
