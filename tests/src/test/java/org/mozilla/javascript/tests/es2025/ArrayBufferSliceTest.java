/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/. */

package org.mozilla.javascript.tests.es2025;

import org.junit.jupiter.api.Test;
import org.mozilla.javascript.testutils.Utils;

/**
 * ArrayBuffer.prototype.slice runs user code while it works: the conversion of start and end, the
 * lookup of the constructor and of its species, and the species constructor. Any of them can detach
 * or resize the buffer being sliced, or return an unusable one.
 *
 * @see <a href="https://tc39.es/ecma262/2025/#sec-arraybuffer.prototype.slice">ECMAScript 2025,
 *     25.1.6.7 ArrayBuffer.prototype.slice</a>, steps 5, 18, 19, 22, 23, 26 and 27
 */
public class ArrayBufferSliceTest {

    private static final String HELPERS =
            "function attempt(f) {"
                    + "  try { return 'returned ' + f().byteLength; }"
                    + "  catch (e) { return e.name; }"
                    + "}"
                    + "function fill(b) {"
                    + "  var view = new Uint8Array(b);"
                    + "  for (var i = 0; i < view.length; i++) view[i] = i + 1;"
                    + "  return b;"
                    + "}"
                    + "function bytes(b) {"
                    + "  return b.byteLength + ':' + Array.prototype.join.call(new Uint8Array(b), ',');"
                    + "}";

    @Test
    public void detachDuringArgumentConversion() {
        final String script =
                HELPERS
                        + "var b1 = new ArrayBuffer(8);"
                        + "var r1 = attempt(function() {"
                        + "  return b1.slice({ valueOf: function() { b1.transfer(); return 0; } }, 4);"
                        + "});"
                        + "var b2 = new ArrayBuffer(8);"
                        + "var r2 = attempt(function() {"
                        + "  return b2.slice(0, { valueOf: function() { b2.transfer(); return 4; } });"
                        + "});"
                        + "var b3 = new ArrayBuffer(8);"
                        + "var r3 = attempt(function() {"
                        + "  return b3.slice({ valueOf: function() { b3.transfer(); return 4; } }, 2);"
                        + "});"
                        + "r1 + ',' + r2 + ',' + r3";
        Utils.assertWithAllModes_ES6("TypeError,TypeError,TypeError", script);
    }

    @Test
    public void detachDuringSpeciesLookupAndConstruction() {
        final String script =
                HELPERS
                        + "var b1 = new ArrayBuffer(8);"
                        + "Object.defineProperty(b1, 'constructor', {"
                        + "  get: function() { b1.transfer(); return ArrayBuffer; }"
                        + "});"
                        + "var r1 = attempt(function() { return b1.slice(0, 4); });"
                        + "var b2 = new ArrayBuffer(8);"
                        + "b2.constructor = {};"
                        + "Object.defineProperty(b2.constructor, Symbol.species, {"
                        + "  get: function() { b2.transfer(); return ArrayBuffer; }"
                        + "});"
                        + "var r2 = attempt(function() { return b2.slice(0, 4); });"
                        + "function detachInSpecies(start, end) {"
                        + "  var b = new ArrayBuffer(8);"
                        + "  b.constructor = {};"
                        + "  b.constructor[Symbol.species] = function(len) {"
                        + "    b.transfer();"
                        + "    return new ArrayBuffer(len);"
                        + "  };"
                        + "  return attempt(function() { return b.slice(start, end); });"
                        + "}"
                        + "r1 + ',' + r2 + ',' + detachInSpecies(0, 4) + ',' + detachInSpecies(0, 0)";
        Utils.assertWithAllModes_ES6("TypeError,TypeError,TypeError,TypeError", script);
    }

    @Test
    public void speciesGetsLengthComputedBeforeDetach() {
        final String script =
                HELPERS
                        + "var b = new ArrayBuffer(8);"
                        + "var seen;"
                        + "b.constructor = {};"
                        + "b.constructor[Symbol.species] = function(len) {"
                        + "  seen = len;"
                        + "  return new ArrayBuffer(len);"
                        + "};"
                        + "var r = attempt(function() {"
                        + "  return b.slice({ valueOf: function() { b.transfer(); return 0; } }, 4);"
                        + "});"
                        + "seen + ',' + r";
        Utils.assertWithAllModes_ES6("4,TypeError", script);
    }

    @Test
    public void speciesReturnsDetachedBuffer() {
        final String script =
                HELPERS
                        + "var b = new ArrayBuffer(8);"
                        + "b.constructor = {};"
                        + "b.constructor[Symbol.species] = function(len) {"
                        + "  var n = new ArrayBuffer(len);"
                        + "  n.transfer();"
                        + "  return n;"
                        + "};"
                        + "attempt(function() { return b.slice(0, 0); })"
                        + "  + ',' + attempt(function() { return b.slice(4, 2); })"
                        + "  + ',' + attempt(function() { return b.slice(0, 4); })";
        Utils.assertWithAllModes_ES6("TypeError,TypeError,TypeError", script);
    }

    @Test
    public void shrinkDuringSpecies() {
        final String script =
                HELPERS
                        + "function shrinkSlice(start, end, size) {"
                        + "  var b = fill(new ArrayBuffer(8, { maxByteLength: 16 }));"
                        + "  b.constructor = {};"
                        + "  b.constructor[Symbol.species] = function(len) {"
                        + "    b.resize(size);"
                        + "    return new ArrayBuffer(len);"
                        + "  };"
                        + "  return bytes(b.slice(start, end));"
                        + "}"
                        + "shrinkSlice(0, 8, 2) + ' ' + shrinkSlice(2, 8, 4)"
                        + "  + ' ' + shrinkSlice(4, 8, 2) + ' ' + shrinkSlice(6, 2, 1)";
        Utils.assertWithAllModes_ES6("8:1,2,0,0,0,0,0,0 6:3,4,0,0,0,0 4:0,0,0,0 0:", script);
    }

    @Test
    public void resizeDuringArgumentConversion() {
        final String script =
                HELPERS
                        + "var b1 = fill(new ArrayBuffer(8, { maxByteLength: 16 }));"
                        + "var r1 = bytes(b1.slice({ valueOf: function() { b1.resize(4); return 0; } }));"
                        + "var b2 = fill(new ArrayBuffer(4, { maxByteLength: 16 }));"
                        + "var r2 = bytes(b2.slice({ valueOf: function() { b2.resize(8); return 0; } }));"
                        + "var b3 = fill(new ArrayBuffer(4, { maxByteLength: 16 }));"
                        + "var r3 = bytes(b3.slice(-2, { valueOf: function() { b3.resize(8); return 4; } }));"
                        + "var s4 = fill(new SharedArrayBuffer(4, { maxByteLength: 8 }));"
                        + "var r4 = bytes(s4.slice({ valueOf: function() { s4.grow(8); return 0; } }));"
                        + "r1 + ' ' + r2 + ' ' + r3 + ' ' + r4";
        Utils.assertWithAllModes_ES6("8:1,2,3,4,0,0,0,0 4:1,2,3,4 2:3,4 4:1,2,3,4", script);
    }

    @Test
    public void speciesMustReturnSameBufferKind() {
        final String script =
                HELPERS
                        + "var ab = new ArrayBuffer(8);"
                        + "ab.constructor = {};"
                        + "ab.constructor[Symbol.species] = function(len) {"
                        + "  return new SharedArrayBuffer(len);"
                        + "};"
                        + "var sab = new SharedArrayBuffer(8);"
                        + "sab.constructor = {};"
                        + "sab.constructor[Symbol.species] = function(len) {"
                        + "  return new ArrayBuffer(len);"
                        + "};"
                        + "var sab2 = new SharedArrayBuffer(8);"
                        + "sab2.constructor = {};"
                        + "sab2.constructor[Symbol.species] = function(len) {"
                        + "  var n = new ArrayBuffer(len);"
                        + "  n.transfer();"
                        + "  return n;"
                        + "};"
                        + "attempt(function() { return ab.slice(0, 4); })"
                        + "  + ',' + attempt(function() { return sab.slice(0, 4); })"
                        + "  + ',' + attempt(function() { return sab2.slice(0, 0); })";
        Utils.assertWithAllModes_ES6("TypeError,TypeError,TypeError", script);
    }
}
