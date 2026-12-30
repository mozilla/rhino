/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/. */

package org.mozilla.javascript.tests.es6;

import org.junit.jupiter.api.Test;
import org.mozilla.javascript.Context;
import org.mozilla.javascript.testutils.Utils;

/**
 * %TypedArray%.prototype.set(source, offset) with a source that is not a typed array
 * (SetTypedArrayFromArrayLike): the source is converted with ToObject, so primitives are accepted
 * and only null and undefined throw; the elements are read with Get, so inherited elements are
 * copied as well.
 *
 * <p>Before ES6 (language version 1.8 and below) a primitive source still throws a TypeError.
 */
public class TypedArraySetTest {

    /** Runs the statement on ta and reports "errorName|contents" afterwards. */
    private static void assertSet(String expected, String typedArray, String statement) {
        String script =
                "var ta = "
                        + typedArray
                        + ";\n"
                        + "var res;\n"
                        + "try { "
                        + statement
                        + " res = 'ok'; } catch (e) { res = e.name; }\n"
                        + "res + '|' + Array.prototype.join.call(ta);";
        Utils.assertWithAllModes(Context.VERSION_ECMASCRIPT, null, expected, script);
    }

    // --- primitive sources are converted with ToObject

    @Test
    public void stringSource() {
        assertSet("ok|6,7,8", "new Uint8Array(3)", "ta.set('678');");
    }

    @Test
    public void stringSourceWithOffset() {
        assertSet("ok|1,6,7,8,5", "new Uint8Array([1, 2, 3, 4, 5])", "ta.set('678', 1);");
    }

    @Test
    public void stringSourceNonNumericCharacters() {
        assertSet("ok|NaN,1", "new Float64Array(2)", "ta.set('a1');");
    }

    @Test
    public void stringSourceTooLong() {
        assertSet("RangeError|0", "new Uint8Array(1)", "ta.set('12');");
    }

    @Test
    public void stringSourceTooLongWithOffset() {
        assertSet("RangeError|0,0", "new Uint8Array(2)", "ta.set('12', 1);");
    }

    @Test
    public void emptyStringSourceOffsetBeyondLength() {
        assertSet("RangeError|", "new Uint8Array(0)", "ta.set('', 1);");
    }

    @Test
    public void emptyStringSourceOffsetAtLength() {
        assertSet("ok|1", "new Uint8Array([1])", "ta.set('', 1);");
    }

    @Test
    public void numberSource() {
        assertSet("ok|1,2,3", "new Uint8Array([1, 2, 3])", "ta.set(0);");
    }

    @Test
    public void numberSourceWithOffset() {
        assertSet("ok|1,2,3", "new Uint8Array([1, 2, 3])", "ta.set(5, 3);");
    }

    @Test
    public void numberSourceOffsetBeyondLength() {
        assertSet("RangeError|1", "new Uint8Array([1])", "ta.set(5, 2);");
    }

    @Test
    public void booleanSource() {
        assertSet("ok|1,2,3", "new Uint8Array([1, 2, 3])", "ta.set(true, 2);");
    }

    @Test
    public void symbolSource() {
        assertSet("ok|1", "new Uint8Array([1])", "ta.set(Symbol());");
    }

    @Test
    public void bigIntSource() {
        assertSet("ok|0", "new BigInt64Array(1)", "ta.set(1n);");
    }

    @Test
    public void bigIntSourceIntoNumberArray() {
        assertSet("ok|7", "new Uint8Array([7])", "ta.set(1n);");
    }

    @Test
    public void stringSourceIntoBigIntArray() {
        assertSet("ok|5,6", "new BigInt64Array(2)", "ta.set('56');");
    }

    @Test
    public void stringObjectSource() {
        assertSet("ok|6,7", "new Uint8Array(2)", "ta.set(new String('67'));");
    }

    @Test
    public void numberObjectSource() {
        assertSet("ok|1", "new Uint8Array([1])", "ta.set(new Number(5));");
    }

    // --- null, undefined and a missing source still throw a TypeError

    @Test
    public void nullSource() {
        assertSet("TypeError|1", "new Uint8Array([1])", "ta.set(null);");
    }

    @Test
    public void undefinedSource() {
        assertSet("TypeError|1", "new Uint8Array([1])", "ta.set(undefined);");
    }

    @Test
    public void noArguments() {
        // used to fail with an ArrayIndexOutOfBoundsException
        assertSet("TypeError|1", "new Uint8Array([1])", "ta.set();");
    }

    @Test
    public void noArgumentsOnEmptyArray() {
        assertSet("TypeError|", "new Uint8Array(0)", "ta.set();");
    }

    @Test
    public void offsetIsConvertedBeforeSourceIsChecked() {
        String script =
                "var log = [];\n"
                        + "var ta = new Uint8Array(1);\n"
                        + "var offset = {\n"
                        + "  valueOf: function () { log.push('offset'); return 0; }\n"
                        + "};\n"
                        + "try { ta.set(null, offset); } catch (e) { log.push(e.name); }\n"
                        + "log.join();";
        Utils.assertWithAllModes_ES6("offset,TypeError", script);
    }

    @Test
    public void negativeOffsetIsCheckedBeforeSource() {
        assertSet("RangeError|1", "new Uint8Array([1])", "ta.set(null, -1);");
    }

    // --- elements are read with Get, including inherited ones

    @Test
    public void elementInheritedFromPrototype() {
        assertSet(
                "ok|4,5",
                "new Uint8Array(2)",
                "var o = Object.create({ 1: 5 }); o.length = 2; o[0] = 4; ta.set(o);");
    }

    @Test
    public void elementInheritedFromPrototypeWithOffset() {
        assertSet(
                "ok|0,4,5",
                "new Uint8Array(3)",
                "var o = Object.create({ 1: 5 }); o.length = 2; o[0] = 4; ta.set(o, 1);");
    }

    @Test
    public void lengthInheritedFromPrototype() {
        assertSet(
                "ok|4,5",
                "new Uint8Array(2)",
                "var o = Object.create({ length: 2 }); o[0] = 4; o[1] = 5; ta.set(o);");
    }

    @Test
    public void arrayHoleFilledFromArrayPrototype() {
        String script =
                "var ta = new Uint8Array(2);\n"
                        + "Array.prototype[1] = 9;\n"
                        + "try { ta.set([1, , ]); } finally { delete Array.prototype[1]; }\n"
                        + "Array.prototype.join.call(ta);";
        Utils.assertWithAllModes_ES6("1,9", script);
    }

    @Test
    public void inheritedGetterIsCalledWithSource() {
        String script =
                "var ta = new Uint8Array(1);\n"
                        + "var proto = { get 0() { return this.v; } };\n"
                        + "var o = Object.create(proto); o.length = 1; o.v = 7;\n"
                        + "ta.set(o);\n"
                        + "Array.prototype.join.call(ta);";
        Utils.assertWithAllModes_ES6("7", script);
    }

    @Test
    public void ownElementShadowsInheritedElement() {
        assertSet(
                "ok|3",
                "new Uint8Array(1)",
                "var o = Object.create({ 0: 9 }); o.length = 1; o[0] = 3; ta.set(o);");
    }

    // --- missing elements are undefined

    @Test
    public void missingElementIntegerArray() {
        assertSet("ok|1,0", "new Uint8Array([9, 9])", "ta.set({ length: 2, 0: 1 });");
    }

    @Test
    public void missingElementFloatArray() {
        assertSet("ok|1,NaN", "new Float64Array([9, 9])", "ta.set({ length: 2, 0: 1 });");
    }

    @Test
    public void arrayHoleFloatArray() {
        assertSet("ok|NaN,2", "new Float64Array([9, 9])", "ta.set([, 2]);");
    }

    @Test
    public void missingElementBigIntArray() {
        // ToBigInt(undefined) throws; the elements before it are already written
        assertSet("TypeError|1,0", "new BigInt64Array(2)", "ta.set({ length: 2, 0: 1n });");
    }

    // --- the order of the observable operations

    @Test
    public void proxySourceGetOrder() {
        String script =
                "var log = [];\n"
                        + "var p = new Proxy({ length: 2, 0: 1, 1: 2 }, {\n"
                        + "  get: function (t, k) { log.push(String(k)); return t[k]; }\n"
                        + "});\n"
                        + "var ta = new Uint8Array(2);\n"
                        + "ta.set(p);\n"
                        + "log.join() + '|' + Array.prototype.join.call(ta);";
        Utils.assertWithAllModes_ES6("length,0,1|1,2", script);
    }

    @Test
    public void elementsAreNotReadWhenOutOfRange() {
        String script =
                "var log = [];\n"
                        + "var o = { length: 2, get 0() { log.push('0'); return 1; } };\n"
                        + "var ta = new Uint8Array(1);\n"
                        + "try { ta.set(o); } catch (e) { log.push(e.name); }\n"
                        + "log.join();";
        Utils.assertWithAllModes_ES6("RangeError", script);
    }

    @Test
    public void elementConversionOrder() {
        String script =
                "var log = [];\n"
                        + "function v(n) {\n"
                        + "  return { valueOf: function () { log.push(n); return n; } };\n"
                        + "}\n"
                        + "var ta = new Uint8Array(3);\n"
                        + "ta.set([v(1), v(2), v(3)]);\n"
                        + "log.join() + '|' + Array.prototype.join.call(ta);";
        Utils.assertWithAllModes_ES6("1,2,3|1,2,3", script);
    }

    // --- typed array sources are unchanged

    @Test
    public void typedArraySource() {
        assertSet("ok|0,1,2", "new Uint8Array(3)", "ta.set(new Int16Array([1, 2]), 1);");
    }

    @Test
    public void typedArraySourceTooLong() {
        assertSet("RangeError|0", "new Uint8Array(1)", "ta.set(new Int16Array([1, 2]));");
    }

    // --- before ES6 primitive sources are rejected

    private static void assertSet18(String expected, String typedArray, String statement) {
        String script =
                "var ta = "
                        + typedArray
                        + ";\n"
                        + "var res;\n"
                        + "try { "
                        + statement
                        + " res = 'ok'; } catch (e) { res = e.name; }\n"
                        + "res + '|' + Array.prototype.join.call(ta);";
        Utils.assertWithAllModes_1_8(expected, script);
    }

    @Test
    public void numberSourceVersion18() {
        assertSet18("TypeError|1,2,3", "new Uint8Array([1, 2, 3])", "ta.set(0);");
    }

    @Test
    public void numberSourceWithOffsetVersion18() {
        assertSet18("TypeError|1,2,3", "new Uint8Array([1, 2, 3])", "ta.set(0, 1);");
    }

    @Test
    public void stringSourceVersion18() {
        assertSet18("TypeError|0,0", "new Uint8Array(2)", "ta.set('12');");
    }

    @Test
    public void booleanSourceVersion18() {
        assertSet18("TypeError|1", "new Uint8Array([1])", "ta.set(true);");
    }

    @Test
    public void stringObjectSourceVersion18() {
        assertSet18("ok|6,7", "new Uint8Array(2)", "ta.set(new String('67'));");
    }

    @Test
    public void nullSourceVersion18() {
        assertSet18("TypeError|1", "new Uint8Array([1])", "ta.set(null);");
    }

    @Test
    public void noArgumentsVersion18() {
        // used to fail with an ArrayIndexOutOfBoundsException
        assertSet18("TypeError|1", "new Uint8Array([1])", "ta.set();");
    }

    @Test
    public void elementInheritedFromPrototypeVersion18() {
        assertSet18(
                "ok|4,5",
                "new Uint8Array(2)",
                "var o = Object.create({ 1: 5 }); o.length = 2; o[0] = 4; ta.set(o);");
    }
}
