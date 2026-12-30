/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/. */

package org.mozilla.javascript.tests.es6;

import org.junit.jupiter.api.Test;
import org.mozilla.javascript.testutils.Utils;

/**
 * Array builtins remove elements with DeletePropertyOrThrow, so a failed delete throws a TypeError
 * whatever the strictness of the caller. Setting an array's length follows ArraySetLength: elements
 * are deleted in descending order, stopping at the first one which cannot be deleted, and the
 * failure only throws in strict code.
 */
public class ArrayDeletePropertyOrThrowTest {

    private static final String TRY =
            "function t(f) { try { f(); return 'no error'; } catch (e) { return e.name; } }\n"
                    + "function nc(o, i) {\n"
                    + "  Object.defineProperty(o, i, { configurable: false, writable: true });\n"
                    + "  return o;\n"
                    + "}\n";

    private static void assertBothStrictness(String expected, String body) {
        Utils.assertWithAllModes_ES6(expected, TRY + body);
        Utils.assertWithAllModes_ES6(expected, "'use strict';\n" + TRY + body);
    }

    @Test
    public void pop() {
        assertBothStrictness(
                "TypeError 1 TypeError 1",
                "var a = nc([5], 0);\n"
                        + "var o = nc({ length: 1, 0: 5 }, 0);\n"
                        + "[t(function () { a.pop(); }), a.length,"
                        + " t(function () { Array.prototype.pop.call(o); }), o.length].join(' ')");
    }

    @Test
    public void shift() {
        assertBothStrictness(
                "TypeError TypeError",
                "var a = nc([7, 8], 1);\n"
                        + "var o = nc({ length: 2, 0: 7, 1: 8 }, 1);\n"
                        + "[t(function () { a.shift(); }),"
                        + " t(function () { Array.prototype.shift.call(o); })].join(' ')");
    }

    @Test
    public void splice() {
        assertBothStrictness(
                "TypeError TypeError",
                "var a = nc([7, 8], 1);\n"
                        + "var o = nc({ length: 2, 0: 7, 1: 8 }, 1);\n"
                        + "[t(function () { a.splice(0, 2); }),"
                        + " t(function () { Array.prototype.splice.call(o, 0, 2); })].join(' ')");
    }

    @Test
    public void reverse() {
        assertBothStrictness(
                "TypeError",
                "var o = nc({ length: 2, 0: 1 }, 0);\n"
                        + "t(function () { Array.prototype.reverse.call(o); })");
    }

    @Test
    public void unshift() {
        assertBothStrictness(
                "TypeError",
                "var o = nc({ length: 2, 0: 'a' }, 2);\n"
                        + "t(function () { Array.prototype.unshift.call(o, 'x'); })");
    }

    @Test
    public void sort() {
        assertBothStrictness(
                "TypeError",
                "var p = new Proxy({ length: 2, 0: 1 }, { deleteProperty: function () { return false; } });\n"
                        + "t(function () { Array.prototype.sort.call(p); })");
    }

    @Test
    public void copyWithin() {
        assertBothStrictness(
                "TypeError",
                "var o = nc({ length: 43 }, 42);\n"
                        + "t(function () { Array.prototype.copyWithin.call(o, 42, 0); })");
    }

    @Test
    public void sealedArray() {
        assertBothStrictness(
                "TypeError 3 TypeError 3",
                "var a = Object.seal([1, 2, 3]);\n"
                        + "var b = Object.seal([1, 2, 3]);\n"
                        + "[t(function () { a.pop(); }), a.length,"
                        + " t(function () { b.splice(0, 1); }), b.length].join(' ')");
    }

    @Test
    public void proxyDeleteTrapReturningFalse() {
        assertBothStrictness(
                "TypeError",
                "var p = new Proxy([1], { deleteProperty: function () { return false; } });\n"
                        + "t(function () { Array.prototype.pop.call(p); })");
    }

    @Test
    public void lengthShrinkSloppy() {
        Utils.assertWithAllModes_ES6(
                "2 true false",
                TRY
                        + "var a = nc([1, 2, 3], 1);\n"
                        + "a.length = 0;\n"
                        + "[a.length, a.hasOwnProperty(1), a.hasOwnProperty(2)].join(' ')");
    }

    @Test
    public void lengthShrinkStrictThrows() {
        Utils.assertWithAllModes_ES6(
                "TypeError 2 true false",
                "'use strict';\n"
                        + TRY
                        + "var a = nc([1, 2, 3], 1);\n"
                        + "[t(function () { a.length = 0; }),"
                        + " a.length, a.hasOwnProperty(1), a.hasOwnProperty(2)].join(' ')");
    }

    @Test
    public void lengthShrinkSealed() {
        Utils.assertWithAllModes_ES6(
                "3 3",
                "var a = Object.seal([1, 2, 3]);\n" + "a.length = 1;\n" + "a.length + ' ' + a[2]");
        Utils.assertWithAllModes_ES6(
                "TypeError 3",
                "'use strict';\n"
                        + TRY
                        + "var a = Object.seal([1, 2, 3]);\n"
                        + "t(function () { a.length = 1; }) + ' ' + a.length");
    }

    @Test
    public void lengthShrinkSparse() {
        assertBothStrictness(
                "1 true false",
                "var a = [];\n"
                        + "a[0] = 1;\n"
                        + "nc(a, 0);\n"
                        + "a[10000] = 2;\n"
                        + "t(function () { a.length = 0; });\n"
                        + "[a.length, a.hasOwnProperty(0), a.hasOwnProperty(10000)].join(' ')");
    }

    @Test
    public void lengthShrinkSparseDeletesInDescendingOrder() {
        assertBothStrictness(
                "5001 7 false",
                "var a = [];\n"
                        + "a[1] = 7;\n"
                        + "a[5000] = 1;\n"
                        + "nc(a, 5000);\n"
                        + "a[10000] = 2;\n"
                        + "t(function () { a.length = 0; });\n"
                        + "[a.length, a[1], a.hasOwnProperty(10000)].join(' ')");
    }

    @Test
    public void lengthShrinkAboveIntRange() {
        assertBothStrictness(
                "4294967285 false",
                "var a = [];\n"
                        + "a[4294967290] = 1;\n"
                        + "a.length = 4294967285;\n"
                        + "[a.length, a.hasOwnProperty(4294967290)].join(' ')");
    }

    @Test
    public void lengthShrinkAboveIntRangeNonConfigurable() {
        Utils.assertWithAllModes_ES6(
                "4294967291 TypeError 4294967291",
                TRY
                        + "var a = [];\n"
                        + "a[4294967290] = 1;\n"
                        + "nc(a, '4294967290');\n"
                        + "a.length = 4294967285;\n"
                        + "var r = a.length;\n"
                        + "[r, t(function () { 'use strict'; a.length = 4294967280; }),"
                        + " a.length].join(' ')");
    }

    @Test
    public void definePropertyLengthOverNonConfigurable() {
        Utils.assertWithAllModes_ES6(
                "TypeError 2 false 2",
                TRY
                        + "var a = nc([1, 2, 3], 1);\n"
                        + "var b = nc([1, 2, 3], 1);\n"
                        + "[t(function () { Object.defineProperty(a, 'length', { value: 0 }); }),"
                        + " a.length, Reflect.defineProperty(b, 'length', { value: 0 }),"
                        + " b.length].join(' ')");
    }
}
