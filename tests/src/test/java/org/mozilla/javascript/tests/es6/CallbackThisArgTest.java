/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/. */

package org.mozilla.javascript.tests.es6;

import org.junit.jupiter.api.Test;
import org.mozilla.javascript.testutils.Utils;

/**
 * The thisArg of the functions with a callback is passed to the callback as it is. Only non-strict
 * callbacks get an object, or the global object for null and undefined.
 */
public class CallbackThisArgTest {

    /** A strict callback has to see exactly the thisArg. */
    private static void strictThis(String call) {
        String script =
                "function check(value) {\n"
                        + "  var seen = [];\n"
                        + "  var callback = function() { 'use strict'; seen.push(this); };\n"
                        + "  (function(thisArg) { CALL; })(value);\n"
                        + "  return seen.length === 1 && Object.is(seen[0], value);\n"
                        + "}\n"
                        + "[1, 'x', true, 1n, Symbol.iterator, null, undefined, {}].map(function(v) {\n"
                        + "  return check(v);\n"
                        + "}).join();";
        Utils.assertWithAllModes_ES6(
                "true,true,true,true,true,true,true,true", script.replace("CALL", call));
    }

    /** A non-strict callback has to see an object. */
    private static void nonStrictThis(String call) {
        String script =
                "var global = this;\n"
                        + "function check(thisArg) {\n"
                        + "  var seen;\n"
                        + "  var callback = function() { seen = this; };\n"
                        + "  CALL;\n"
                        + "  return seen === global ? 'global' : typeof seen + ' ' + seen;\n"
                        + "}\n"
                        + "[check(1), check('x'), check(null), check(undefined)].join();";
        Utils.assertWithAllModes_ES6(
                "object 1,object x,global,global", script.replace("CALL", call));
    }

    /** Without a thisArg it is undefined for a strict callback. */
    private static void noThisArg(String call) {
        String script =
                "var seen = [];\n"
                        + "var callback = function() { 'use strict'; seen.push(this); };\n"
                        + "CALL;\n"
                        + "seen.length + ' ' + seen[0];";
        Utils.assertWithAllModes_ES6(
                "1 undefined", script.replace("CALL", call.replace(", thisArg", "")));
    }

    @Test
    public void arrayEveryStrict() {
        strictThis("[1].every(callback, thisArg)");
    }

    @Test
    public void arrayEveryNonStrict() {
        nonStrictThis("[1].every(callback, thisArg)");
    }

    @Test
    public void arrayEveryNoThisArg() {
        noThisArg("[1].every(callback, thisArg)");
    }

    @Test
    public void arraySomeStrict() {
        strictThis("[1].some(callback, thisArg)");
    }

    @Test
    public void arraySomeNonStrict() {
        nonStrictThis("[1].some(callback, thisArg)");
    }

    @Test
    public void arraySomeNoThisArg() {
        noThisArg("[1].some(callback, thisArg)");
    }

    @Test
    public void arrayForEachStrict() {
        strictThis("[1].forEach(callback, thisArg)");
    }

    @Test
    public void arrayForEachNonStrict() {
        nonStrictThis("[1].forEach(callback, thisArg)");
    }

    @Test
    public void arrayForEachNoThisArg() {
        noThisArg("[1].forEach(callback, thisArg)");
    }

    @Test
    public void arrayMapStrict() {
        strictThis("[1].map(callback, thisArg)");
    }

    @Test
    public void arrayMapNonStrict() {
        nonStrictThis("[1].map(callback, thisArg)");
    }

    @Test
    public void arrayMapNoThisArg() {
        noThisArg("[1].map(callback, thisArg)");
    }

    @Test
    public void arrayFilterStrict() {
        strictThis("[1].filter(callback, thisArg)");
    }

    @Test
    public void arrayFilterNonStrict() {
        nonStrictThis("[1].filter(callback, thisArg)");
    }

    @Test
    public void arrayFilterNoThisArg() {
        noThisArg("[1].filter(callback, thisArg)");
    }

    @Test
    public void arrayFindStrict() {
        strictThis("[1].find(callback, thisArg)");
    }

    @Test
    public void arrayFindNonStrict() {
        nonStrictThis("[1].find(callback, thisArg)");
    }

    @Test
    public void arrayFindNoThisArg() {
        noThisArg("[1].find(callback, thisArg)");
    }

    @Test
    public void arrayFindIndexStrict() {
        strictThis("[1].findIndex(callback, thisArg)");
    }

    @Test
    public void arrayFindIndexNonStrict() {
        nonStrictThis("[1].findIndex(callback, thisArg)");
    }

    @Test
    public void arrayFindIndexNoThisArg() {
        noThisArg("[1].findIndex(callback, thisArg)");
    }

    @Test
    public void arrayFindLastStrict() {
        strictThis("[1].findLast(callback, thisArg)");
    }

    @Test
    public void arrayFindLastNonStrict() {
        nonStrictThis("[1].findLast(callback, thisArg)");
    }

    @Test
    public void arrayFindLastNoThisArg() {
        noThisArg("[1].findLast(callback, thisArg)");
    }

    @Test
    public void arrayFindLastIndexStrict() {
        strictThis("[1].findLastIndex(callback, thisArg)");
    }

    @Test
    public void arrayFindLastIndexNonStrict() {
        nonStrictThis("[1].findLastIndex(callback, thisArg)");
    }

    @Test
    public void arrayFindLastIndexNoThisArg() {
        noThisArg("[1].findLastIndex(callback, thisArg)");
    }

    @Test
    public void arrayFlatMapStrict() {
        strictThis("[1].flatMap(callback, thisArg)");
    }

    @Test
    public void arrayFlatMapNonStrict() {
        nonStrictThis("[1].flatMap(callback, thisArg)");
    }

    @Test
    public void arrayFlatMapNoThisArg() {
        noThisArg("[1].flatMap(callback, thisArg)");
    }

    @Test
    public void arrayFromIterableStrict() {
        strictThis("Array.from([1], callback, thisArg)");
    }

    @Test
    public void arrayFromIterableNonStrict() {
        nonStrictThis("Array.from([1], callback, thisArg)");
    }

    @Test
    public void arrayFromIterableNoThisArg() {
        noThisArg("Array.from([1], callback, thisArg)");
    }

    @Test
    public void arrayFromArrayLikeStrict() {
        strictThis("Array.from({ length: 1 }, callback, thisArg)");
    }

    @Test
    public void arrayFromArrayLikeNonStrict() {
        nonStrictThis("Array.from({ length: 1 }, callback, thisArg)");
    }

    @Test
    public void arrayFromArrayLikeNoThisArg() {
        noThisArg("Array.from({ length: 1 }, callback, thisArg)");
    }

    @Test
    public void mapForEachStrict() {
        strictThis("new Map([[1, 2]]).forEach(callback, thisArg)");
    }

    @Test
    public void mapForEachNonStrict() {
        nonStrictThis("new Map([[1, 2]]).forEach(callback, thisArg)");
    }

    @Test
    public void mapForEachNoThisArg() {
        noThisArg("new Map([[1, 2]]).forEach(callback, thisArg)");
    }

    @Test
    public void setForEachStrict() {
        strictThis("new Set([1]).forEach(callback, thisArg)");
    }

    @Test
    public void setForEachNonStrict() {
        nonStrictThis("new Set([1]).forEach(callback, thisArg)");
    }

    @Test
    public void setForEachNoThisArg() {
        noThisArg("new Set([1]).forEach(callback, thisArg)");
    }

    @Test
    public void typedArrayEveryStrict() {
        strictThis("new Uint8Array(1).every(callback, thisArg)");
    }

    @Test
    public void typedArrayEveryNonStrict() {
        nonStrictThis("new Uint8Array(1).every(callback, thisArg)");
    }

    @Test
    public void typedArrayEveryNoThisArg() {
        noThisArg("new Uint8Array(1).every(callback, thisArg)");
    }

    @Test
    public void typedArraySomeStrict() {
        strictThis("new Uint8Array(1).some(callback, thisArg)");
    }

    @Test
    public void typedArraySomeNonStrict() {
        nonStrictThis("new Uint8Array(1).some(callback, thisArg)");
    }

    @Test
    public void typedArraySomeNoThisArg() {
        noThisArg("new Uint8Array(1).some(callback, thisArg)");
    }

    @Test
    public void typedArrayForEachStrict() {
        strictThis("new Uint8Array(1).forEach(callback, thisArg)");
    }

    @Test
    public void typedArrayForEachNonStrict() {
        nonStrictThis("new Uint8Array(1).forEach(callback, thisArg)");
    }

    @Test
    public void typedArrayForEachNoThisArg() {
        noThisArg("new Uint8Array(1).forEach(callback, thisArg)");
    }

    @Test
    public void typedArrayMapStrict() {
        strictThis("new Uint8Array(1).map(callback, thisArg)");
    }

    @Test
    public void typedArrayMapNonStrict() {
        nonStrictThis("new Uint8Array(1).map(callback, thisArg)");
    }

    @Test
    public void typedArrayMapNoThisArg() {
        noThisArg("new Uint8Array(1).map(callback, thisArg)");
    }

    @Test
    public void typedArrayFilterStrict() {
        strictThis("new Uint8Array(1).filter(callback, thisArg)");
    }

    @Test
    public void typedArrayFilterNonStrict() {
        nonStrictThis("new Uint8Array(1).filter(callback, thisArg)");
    }

    @Test
    public void typedArrayFilterNoThisArg() {
        noThisArg("new Uint8Array(1).filter(callback, thisArg)");
    }

    @Test
    public void typedArrayFindStrict() {
        strictThis("new Uint8Array(1).find(callback, thisArg)");
    }

    @Test
    public void typedArrayFindNonStrict() {
        nonStrictThis("new Uint8Array(1).find(callback, thisArg)");
    }

    @Test
    public void typedArrayFindNoThisArg() {
        noThisArg("new Uint8Array(1).find(callback, thisArg)");
    }

    @Test
    public void typedArrayFindIndexStrict() {
        strictThis("new Uint8Array(1).findIndex(callback, thisArg)");
    }

    @Test
    public void typedArrayFindIndexNonStrict() {
        nonStrictThis("new Uint8Array(1).findIndex(callback, thisArg)");
    }

    @Test
    public void typedArrayFindIndexNoThisArg() {
        noThisArg("new Uint8Array(1).findIndex(callback, thisArg)");
    }

    @Test
    public void typedArrayFindLastStrict() {
        strictThis("new Uint8Array(1).findLast(callback, thisArg)");
    }

    @Test
    public void typedArrayFindLastNonStrict() {
        nonStrictThis("new Uint8Array(1).findLast(callback, thisArg)");
    }

    @Test
    public void typedArrayFindLastNoThisArg() {
        noThisArg("new Uint8Array(1).findLast(callback, thisArg)");
    }

    @Test
    public void typedArrayFindLastIndexStrict() {
        strictThis("new Uint8Array(1).findLastIndex(callback, thisArg)");
    }

    @Test
    public void typedArrayFindLastIndexNonStrict() {
        nonStrictThis("new Uint8Array(1).findLastIndex(callback, thisArg)");
    }

    @Test
    public void typedArrayFindLastIndexNoThisArg() {
        noThisArg("new Uint8Array(1).findLastIndex(callback, thisArg)");
    }

    @Test
    public void typedArrayFromIterableStrict() {
        strictThis("Uint8Array.from([1], callback, thisArg)");
    }

    @Test
    public void typedArrayFromIterableNonStrict() {
        nonStrictThis("Uint8Array.from([1], callback, thisArg)");
    }

    @Test
    public void typedArrayFromIterableNoThisArg() {
        noThisArg("Uint8Array.from([1], callback, thisArg)");
    }

    @Test
    public void typedArrayFromArrayLikeStrict() {
        strictThis("Uint8Array.from({ length: 1 }, callback, thisArg)");
    }

    @Test
    public void typedArrayFromArrayLikeNonStrict() {
        nonStrictThis("Uint8Array.from({ length: 1 }, callback, thisArg)");
    }

    @Test
    public void typedArrayFromArrayLikeNoThisArg() {
        noThisArg("Uint8Array.from({ length: 1 }, callback, thisArg)");
    }

    /** Every call of a non-strict callback gets its own wrapper object. */
    @Test
    public void newWrapperForEveryCall() {
        Utils.assertWithAllModes_ES6(
                false,
                "var seen = [];\n"
                        + "[1, 2].forEach(function() { seen.push(this); }, 'x');\n"
                        + "seen[0] === seen[1];");
    }

    @Test
    public void sameObjectForEveryCall() {
        Utils.assertWithAllModes_ES6(
                true,
                "var o = {}, seen = [];\n"
                        + "[1, 2].forEach(function() { seen.push(this); }, o);\n"
                        + "seen[0] === o && seen[1] === o;");
    }

    @Test
    public void arrowFunctionIgnoresThisArg() {
        Utils.assertWithAllModes_ES6(
                true, "var global = this;\n" + "[1].map(() => this === global, 1)[0];");
    }

    @Test
    public void boundFunctionIgnoresThisArg() {
        Utils.assertWithAllModes_ES6(
                "bound", "[1].map(function() { 'use strict'; return this; }.bind('bound'), 1)[0];");
    }

    @Test
    public void builtInAsCallback() {
        Utils.assertWithAllModes_ES6("X", "[1].map(String.prototype.toUpperCase, 'x')[0];");
    }
}
