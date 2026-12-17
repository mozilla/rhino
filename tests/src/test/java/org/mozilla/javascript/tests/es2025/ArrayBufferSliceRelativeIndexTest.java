/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/. */

package org.mozilla.javascript.tests.es2025;

import org.junit.jupiter.api.Test;
import org.mozilla.javascript.testutils.Utils;

/**
 * ArrayBuffer.prototype.slice and SharedArrayBuffer.prototype.slice convert start and end with
 * ToIntegerOrInfinity, which truncates toward zero, before a negative value is counted back from
 * the length (https://github.com/mozilla/rhino/issues/2684).
 */
public class ArrayBufferSliceRelativeIndexTest {

    private static final String SETUP =
            "function bytes(buf) { return Array.prototype.join.call(new Uint8Array(buf), ','); }"
                    + "var buf = new ArrayBuffer(8);"
                    + "var view = new Uint8Array(buf);"
                    + "for (var i = 0; i < 8; i++) view[i] = i;";

    @Test
    public void negativeFractionalStart() {
        Utils.assertWithAllModes_ES6("7", SETUP + "bytes(buf.slice(-1.5))");
        Utils.assertWithAllModes_ES6("6,7", SETUP + "bytes(buf.slice(-2.9))");
        Utils.assertWithAllModes_ES6("0,1,2,3,4,5,6,7", SETUP + "bytes(buf.slice(-0.5))");
    }

    @Test
    public void negativeFractionalEnd() {
        Utils.assertWithAllModes_ES6("0,1,2,3,4,5,6", SETUP + "bytes(buf.slice(0, -1.5))");
        Utils.assertWithAllModes_ES6("0,1,2,3,4,5", SETUP + "bytes(buf.slice(0, -2.9))");
        Utils.assertWithAllModes_ES6("", SETUP + "bytes(buf.slice(0, -0.5))");
    }

    @Test
    public void positiveFractionalValues() {
        Utils.assertWithAllModes_ES6("1,2", SETUP + "bytes(buf.slice(1.9, 3.9))");
    }

    @Test
    public void infinitiesAndNaN() {
        Utils.assertWithAllModes_ES6(
                "0,1,2,3,4,5,6,7", SETUP + "bytes(buf.slice(-Infinity, Infinity))");
        Utils.assertWithAllModes_ES6("", SETUP + "bytes(buf.slice(Infinity))");
        Utils.assertWithAllModes_ES6("", SETUP + "bytes(buf.slice(0, -Infinity))");
        Utils.assertWithAllModes_ES6("0,1,2", SETUP + "bytes(buf.slice(NaN, 3))");
        Utils.assertWithAllModes_ES6("", SETUP + "bytes(buf.slice(0, NaN))");
    }

    @Test
    public void startAfterEndGivesEmptyBuffer() {
        Utils.assertWithAllModes_ES6(0, SETUP + "buf.slice(5, 2).byteLength");
        Utils.assertWithAllModes_ES6(0, SETUP + "buf.slice(-1.5, -2.5).byteLength");
    }

    @Test
    public void sharedArrayBufferNegativeFractionalValues() {
        Utils.assertWithAllModes_ES6(
                "7|0,1,2,3,4,5,6",
                "function bytes(buf) { return Array.prototype.join.call(new Uint8Array(buf), ','); }"
                        + "var buf = new SharedArrayBuffer(8);"
                        + "var view = new Uint8Array(buf);"
                        + "for (var i = 0; i < 8; i++) view[i] = i;"
                        + "bytes(buf.slice(-1.5)) + '|' + bytes(buf.slice(0, -1.5))");
    }
}
