/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/. */

package org.mozilla.javascript.tests.es6;

import org.junit.jupiter.api.Test;
import org.mozilla.javascript.testutils.Utils;

/**
 * ArraySpeciesCreate falls back to a plain Array when an array has no {@code constructor}, for
 * example with a null prototype. See https://github.com/mozilla/rhino/issues/2786
 */
public class ArraySpeciesCreateNullPrototypeTest {

    private static final String CALL =
            "function call(name, args) {\n"
                    + "  var a = Object.setPrototypeOf([1, 2], null);\n"
                    + "  var r = Array.prototype[name].apply(a, args);\n"
                    + "  return Array.isArray(r) + ' ' + Array.prototype.join.call(r, ',');\n"
                    + "}\n";

    @Test
    public void concat() {
        Utils.assertWithAllModes_ES6("true 1,2", CALL + "call('concat', [])");
    }

    @Test
    public void slice() {
        Utils.assertWithAllModes_ES6("true 1,2", CALL + "call('slice', [])");
    }

    @Test
    public void map() {
        Utils.assertWithAllModes_ES6(
                "true 1,2", CALL + "call('map', [function (x) { return x; }])");
    }

    @Test
    public void filter() {
        Utils.assertWithAllModes_ES6(
                "true 1,2", CALL + "call('filter', [function () { return true; }])");
    }

    @Test
    public void flatMap() {
        Utils.assertWithAllModes_ES6(
                "true 1,2", CALL + "call('flatMap', [function (x) { return x; }])");
    }

    @Test
    public void flat() {
        Utils.assertWithAllModes_ES6("true 1,2", CALL + "call('flat', [])");
    }

    @Test
    public void splice() {
        Utils.assertWithAllModes_ES6("true 1", CALL + "call('splice', [0, 1])");
    }

    @Test
    public void nonConstructorStillThrows() {
        Utils.assertWithAllModes_ES6(
                "TypeError",
                "var a = [1, 2]; a.constructor = 1;\n"
                        + "try { a.slice(); 'no error'; } catch (e) { e.name; }");
    }
}
