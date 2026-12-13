/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/. */

package org.mozilla.javascript.tests.es6;

import org.junit.jupiter.api.Test;
import org.mozilla.javascript.testutils.Utils;

/**
 * Array.prototype.copyWithin on objects that don't take the dense fast path: a present source
 * property is copied with Set even if its value is undefined; only a missing one deletes the target
 * property.
 */
public class ArrayCopyWithinTest {

    private static final String RESULT =
            "var hasOwn = Object.prototype.hasOwnProperty;\n"
                    + "function result(o, i) { return hasOwn.call(o, i) + ' ' + o[i]; }\n";

    @Test
    public void ownUndefinedOnArrayLike() {
        Utils.assertWithAllModes_ES6(
                "true undefined",
                RESULT
                        + "var o = { 0: undefined, 1: 'x', length: 2 };\n"
                        + "Array.prototype.copyWithin.call(o, 1, 0, 1);\n"
                        + "result(o, 1)");
    }

    @Test
    public void targetDoesNotExposeInheritedProperty() {
        Utils.assertWithAllModes_ES6(
                "true undefined",
                RESULT
                        + "var o = Object.create({ 1: 'proto' });\n"
                        + "o[0] = undefined;\n"
                        + "o[1] = 'own';\n"
                        + "o.length = 2;\n"
                        + "Array.prototype.copyWithin.call(o, 1, 0, 1);\n"
                        + "result(o, 1)");
    }

    @Test
    public void inheritedUndefinedSource() {
        Utils.assertWithAllModes_ES6(
                "true undefined",
                RESULT
                        + "var o = Object.create({ 0: undefined, 1: 'proto' });\n"
                        + "o[1] = 'own';\n"
                        + "o.length = 2;\n"
                        + "Array.prototype.copyWithin.call(o, 1, 0, 1);\n"
                        + "result(o, 1)");
    }

    @Test
    public void getterReturningUndefined() {
        Utils.assertWithAllModes_ES6(
                "1 true undefined",
                RESULT
                        + "var calls = 0, o = { 1: 'x', length: 2 };\n"
                        + "Object.defineProperty(o, 0, {\n"
                        + "  get: function () { calls++; return undefined; }, configurable: true });\n"
                        + "Array.prototype.copyWithin.call(o, 1, 0, 1);\n"
                        + "calls + ' ' + result(o, 1)");
    }

    @Test
    public void nonDenseArrays() {
        Utils.assertWithAllModes_ES6(
                "true undefined|true undefined|true undefined",
                RESULT
                        + "var a1 = ['a', 'x'];\n"
                        + "Object.defineProperty(a1, 0, { value: undefined, writable: true,"
                        + " enumerable: true, configurable: true });\n"
                        + "a1.copyWithin(1, 0, 1);\n"
                        + "var a2 = Array.of(undefined, 'x');\n"
                        + "a2.copyWithin(1, 0, 1);\n"
                        + "var a3 = [];\n"
                        + "a3[100000] = 'z';\n"
                        + "a3[0] = undefined;\n"
                        + "a3[1] = 'x';\n"
                        + "a3.copyWithin(1, 0, 1);\n"
                        + "[result(a1, 1), result(a2, 1), result(a3, 1)].join('|')");
    }

    @Test
    public void overlappingRanges() {
        Utils.assertWithAllModes_ES6(
                "true true a|true true b",
                "var hasOwn = Object.prototype.hasOwnProperty;\n"
                        + "var o5 = { 0: undefined, 1: 'a', 2: 'b', length: 3 };\n"
                        + "Array.prototype.copyWithin.call(o5, 1, 0, 2);\n"
                        + "var o6 = { 0: 'a', 1: undefined, 2: 'b', length: 3 };\n"
                        + "Array.prototype.copyWithin.call(o6, 0, 1, 3);\n"
                        + "hasOwn.call(o5, 1) + ' ' + hasOwn.call(o5, 2) + ' ' + o5[2] + '|'"
                        + " + hasOwn.call(o6, 0) + ' ' + hasOwn.call(o6, 1) + ' ' + o6[1]");
    }

    @Test
    public void writableNonConfigurableTarget() {
        Utils.assertWithAllModes_ES6(
                "undefined undefined",
                "function make() {\n"
                        + "  var o = { 0: undefined, length: 2 };\n"
                        + "  Object.defineProperty(o, 1, { value: 'x', writable: true,"
                        + " enumerable: true, configurable: false });\n"
                        + "  return o;\n"
                        + "}\n"
                        + "var o7 = make(), o8 = make();\n"
                        + "Array.prototype.copyWithin.call(o7, 1, 0, 1);\n"
                        + "(function () { 'use strict'; Array.prototype.copyWithin.call(o8, 1, 0, 1); })();\n"
                        + "o7[1] + ' ' + o8[1]");
    }

    @Test
    public void strictNonWritableConfigurableTargetThrows() {
        Utils.assertWithAllModes_ES6(
                "TypeError true x",
                "var o = { 0: undefined, length: 2 };\n"
                        + "Object.defineProperty(o, 1, { value: 'x', writable: false,"
                        + " enumerable: true, configurable: true });\n"
                        + "var r;\n"
                        + "try {\n"
                        + "  (function () { 'use strict'; Array.prototype.copyWithin.call(o, 1, 0, 1); })();\n"
                        + "  r = 'no error';\n"
                        + "} catch (e) { r = e.name; }\n"
                        + "r + ' ' + o.hasOwnProperty(1) + ' ' + o[1]");
    }

    @Test
    public void missingSourceDeletesTarget() {
        Utils.assertWithAllModes_ES6(
                "false|true undefined|true null",
                RESULT
                        + "var c1 = { 1: 'x', length: 2 };\n"
                        + "Array.prototype.copyWithin.call(c1, 1, 0, 1);\n"
                        + "var c2 = [undefined, 'x'];\n"
                        + "c2.copyWithin(1, 0, 1);\n"
                        + "var c3 = { 0: null, 1: 'x', length: 2 };\n"
                        + "Array.prototype.copyWithin.call(c3, 1, 0, 1);\n"
                        + "[hasOwn.call(c1, 1), result(c2, 1), result(c3, 1)].join('|')");
    }

    @Test
    public void argumentsObject() {
        Utils.assertWithAllModes_ES6(
                "true true",
                "(function () {\n"
                        + "  Array.prototype.copyWithin.call(arguments, 1, 0, 1);\n"
                        + "  return (arguments[1] === undefined) + ' ' + (1 in arguments);\n"
                        + "})(undefined, 'x')");
    }
}
