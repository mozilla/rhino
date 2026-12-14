/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/. */

package org.mozilla.javascript.tests.es6;

import org.junit.jupiter.api.Test;
import org.mozilla.javascript.testutils.Utils;

/**
 * {@code indexOf}, {@code lastIndexOf} and {@code includes} look up a hole on the prototype chain.
 * A getter there can change the array while the search runs. See
 * https://github.com/mozilla/rhino/issues/2678
 */
public class ArraySearchHoleGetterTest {

    // The getter redefines a[0], which moves the array out of its dense storage.
    private static final String SETUP =
            "var a = [1, , 3];\n"
                    + "Object.defineProperty(Array.prototype, '1', {\n"
                    + "  configurable: true,\n"
                    + "  get: function () {\n"
                    + "    Object.defineProperty(a, '0', {\n"
                    + "      value: 1, writable: true, enumerable: true, configurable: true\n"
                    + "    });\n"
                    + "    return 'x';\n"
                    + "  }\n"
                    + "});\n";

    private static final String CLEANUP = "delete Array.prototype[1];\n";

    @Test
    public void indexOfGetterRedefinesElement() {
        Utils.assertWithAllModes_ES6(
                "2", SETUP + "var r = String(a.indexOf(3));\n" + CLEANUP + "r");
    }

    @Test
    public void lastIndexOfGetterRedefinesElement() {
        Utils.assertWithAllModes_ES6(
                "0", SETUP + "var r = String(a.lastIndexOf(1));\n" + CLEANUP + "r");
    }

    @Test
    public void includesGetterRedefinesElement() {
        Utils.assertWithAllModes_ES6(
                "true", SETUP + "var r = String(a.includes(3));\n" + CLEANUP + "r");
    }

    @Test
    public void getterOnPrototypeGetsTheArrayAsThis() {
        Utils.assertWithAllModes_ES6(
                "1,1,true aaa",
                "var a = [1, , 3];\n"
                        + "var seen = '';\n"
                        + "Object.defineProperty(Array.prototype, '1', {\n"
                        + "  configurable: true,\n"
                        + "  get: function () { seen += this === a ? 'a' : 'p'; return 2; }\n"
                        + "});\n"
                        + "var r = [a.indexOf(2), a.lastIndexOf(2), a.includes(2)].join()\n"
                        + "    + ' ' + seen;\n"
                        + CLEANUP
                        + "r");
    }
}
