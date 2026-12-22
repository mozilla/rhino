/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/. */

package org.mozilla.javascript.tests.es6;

import org.junit.jupiter.api.Test;
import org.mozilla.javascript.testutils.Utils;

/**
 * Tests redefining the "length" property of functions. It is not writable but it is configurable,
 * so <a
 * href="https://tc39.es/ecma262/2025/#sec-validateandapplypropertydescriptor">ValidateAndApplyPropertyDescriptor</a>
 * accepts a new value.
 */
class FunctionLengthTest {

    private static final String DESCRIBE =
            "function describe(o) {"
                    + "  var d = Object.getOwnPropertyDescriptor(o, 'length');"
                    + "  return [d.value, d.writable, d.enumerable, d.configurable].join();"
                    + "}";

    @Test
    void redefineValue() {
        String script =
                DESCRIBE
                        + "function f(a, b) {}"
                        + "var before = describe(f);"
                        + "Object.defineProperty(f, 'length', {value: 7});"
                        + "[before, f.length, describe(f)].join('|')";
        String expected = "2,false,false,true|7|7,false,false,true";

        Utils.assertWithAllModes_ES6(expected, script);
        Utils.assertWithAllModes_1_8(expected, script);
    }

    @Test
    void redefineValueOnOtherFunctionKinds() {
        Utils.assertWithAllModes_ES6(
                "7,7,7,7,7",
                "var o = { method(a) {} };"
                        + "[(a, b) => {}, o.method, function* (a) {}, parseInt, o.method.bind(o)]"
                        + "  .map(f => Object.defineProperty(f, 'length', {value: 7}).length)"
                        + "  .join()");
    }

    @Test
    void redefineWithNonNumericValue() {
        Utils.assertWithAllModes_ES6(
                "seven,undefined,null",
                "['seven', undefined, null]"
                        + "  .map(v => Object.defineProperty(function (a, b) {}, 'length', {value: v}))"
                        + "  .map(f => String(f.length))"
                        + "  .join()");
    }

    @Test
    void redefineAttributesKeepsValue() {
        Utils.assertWithAllModes_ES6(
                "2,true,false,true",
                DESCRIBE
                        + "function f(a, b) {}"
                        + "Object.defineProperty(f, 'length', {writable: true});"
                        + "describe(f)");
    }

    @Test
    void assignmentIsStillRejected() {
        Utils.assertWithAllModes_ES6(
                "2,7,TypeError,7",
                "function f(a, b) {}"
                        + "var res = [];"
                        + "f.length = 5;"
                        + "res.push(f.length);"
                        + "Object.defineProperty(f, 'length', {value: 7});"
                        + "f.length = 5;"
                        + "res.push(f.length);"
                        + "(function () {"
                        + "  'use strict';"
                        + "  try { f.length = 5; } catch (e) { res.push(e.name); }"
                        + "})();"
                        + "res.push(f.length);"
                        + "res.join()");
    }

    @Test
    void assignmentWorksOnceWritable() {
        Utils.assertWithAllModes_ES6(
                5,
                "function f(a, b) {}"
                        + "Object.defineProperty(f, 'length', {writable: true});"
                        + "f.length = 5;"
                        + "f.length");
    }

    @Test
    void redefineNonConfigurableThrows() {
        Utils.assertWithAllModes_ES6(
                "TypeError,7",
                "function f(a, b) {}"
                        + "Object.defineProperty(f, 'length', {value: 7, configurable: false});"
                        + "Object.defineProperty(f, 'length', {value: 7});"
                        + "var res = [];"
                        + "try {"
                        + "  Object.defineProperty(f, 'length', {value: 8});"
                        + "} catch (e) { res.push(e.name); }"
                        + "res.push(f.length);"
                        + "res.join()");
    }

    @Test
    void deleteAfterRedefine() {
        Utils.assertWithAllModes_ES6(
                "true,false,0",
                "function f(a, b) {}"
                        + "Object.defineProperty(f, 'length', {value: 7});"
                        + "[delete f.length, f.hasOwnProperty('length'), f.length].join()");
    }
}
