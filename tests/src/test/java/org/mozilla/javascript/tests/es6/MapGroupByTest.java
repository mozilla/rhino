/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/. */

package org.mozilla.javascript.tests.es6;

import org.junit.jupiter.api.Test;
import org.mozilla.javascript.testutils.Utils;

/** Tests for Map.groupBy; the keys have to be compared using SameValueZero. */
public class MapGroupByTest {

    @Test
    public void symbolWrapperAndSymbolAreDifferentKeys() {
        Utils.assertWithAllModes_ES6(
                "2 true 1 2",
                "var s = Symbol('k'), w = Object(s);\n"
                        + "var m = Map.groupBy([1, 2], function (v) { return v === 1 ? w : s; });\n"
                        + "m.size + ' ' + (m.get(w) !== m.get(s)) + ' ' + m.get(w) + ' ' + m.get(s)");
    }

    @Test
    public void sameSymbol() {
        Utils.assertWithAllModes_ES6(
                "1 1,2",
                "var s = Symbol('k');\n"
                        + "var m = Map.groupBy([1, 2], function () { return s; });\n"
                        + "m.size + ' ' + m.get(s)");
    }

    @Test
    public void consStringAndStringAreSameKey() {
        Utils.assertWithAllModes_ES6(
                "1 1,2",
                "function cons(a, b) { return a + b; }\n"
                        + "var m = Map.groupBy([1, 2], function (v) {"
                        + " return v === 1 ? cons('a', 'b') : 'ab'; });\n"
                        + "m.size + ' ' + m.get('ab')");
    }

    @Test
    public void numbersOfDifferentJavaTypesAreSameKey() {
        Utils.assertWithAllModes_ES6(
                "1 1,2",
                "var m = Map.groupBy([1, 2], function (v, i) { return v === 1 ? [].length : i - 1; });\n"
                        + "m.size + ' ' + m.get(0)");
    }

    @Test
    public void minusZeroIsNormalized() {
        Utils.assertWithAllModes_ES6(
                "1 true 1,2",
                "var m = Map.groupBy([1, 2], function (v) { return v === 1 ? -0 : 0; });\n"
                        + "m.size + ' ' + Object.is(m.keys().next().value, 0) + ' ' + m.get(0)");
    }

    @Test
    public void bigIntZeroAndZeroAreDifferentKeys() {
        Utils.assertWithAllModes_ES6(
                "2 1 2",
                "var m = Map.groupBy([1, 2], function (v) { return v === 1 ? 0n : 0; });\n"
                        + "m.size + ' ' + m.get(0n) + ' ' + m.get(0)");
    }

    @Test
    public void nanIsSameKey() {
        Utils.assertWithAllModes_ES6(
                "1 1,2",
                "var m = Map.groupBy([1, 2], function (v) { return v === 1 ? NaN : 0 / 0; });\n"
                        + "m.size + ' ' + m.get(NaN)");
    }

    @Test
    public void differentTypesAreDifferentKeys() {
        Utils.assertWithAllModes_ES6(
                "2 2 2",
                "var a = Map.groupBy([1, 2], function (v) { return v === 1 ? 1n : 1; });\n"
                        + "var b = Map.groupBy([1, 2], function (v) { return v === 1 ? '1' : 1; });\n"
                        + "var c = Map.groupBy([1, 2], function (v) { return v === 1 ? null : undefined; });\n"
                        + "a.size + ' ' + b.size + ' ' + c.size");
    }

    @Test
    public void objectKeysUseIdentity() {
        Utils.assertWithAllModes_ES6(
                "2 1",
                "var k = {};\n"
                        + "Map.groupBy([1, 2], function () { return {}; }).size + ' '"
                        + " + Map.groupBy([1, 2], function () { return k; }).size");
    }

    @Test
    public void keyOrder() {
        Utils.assertWithAllModes_ES6(
                "b,a",
                "Array.from(Map.groupBy([1, 2, 3], function (v) {"
                        + " return v === 2 ? 'a' : 'b'; }).keys()).join()");
    }
}
