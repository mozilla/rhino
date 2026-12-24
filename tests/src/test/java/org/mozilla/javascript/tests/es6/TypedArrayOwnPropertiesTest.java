/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/. */

package org.mozilla.javascript.tests.es6;

import org.junit.jupiter.api.Test;
import org.mozilla.javascript.testutils.Utils;

/** The elements of a typed array are own, enumerable data properties of it. */
public class TypedArrayOwnPropertiesTest {

    @Test
    public void objectSpread() {
        Utils.assertWithAllModes_ES6(
                "{\"0\":1,\"1\":2}", "JSON.stringify({...new Uint8Array([1, 2])})");
    }

    @Test
    public void objectRest() {
        Utils.assertWithAllModes_ES6(
                "{\"1\":5,\"2\":6}",
                "var {0: first, ...rest} = new Uint8Array([4, 5, 6]); JSON.stringify(rest)");
    }

    @Test
    public void objectAssign() {
        Utils.assertWithAllModes_ES6(
                "{\"0\":1.5,\"1\":2}",
                "JSON.stringify(Object.assign({}, new Float64Array([1.5, 2])))");
    }

    @Test
    public void objectAssignToTypedArray() {
        Utils.assertWithAllModes_ES6(
                "{\"0\":9,\"1\":2,\"foo\":3}",
                "JSON.stringify(Object.assign(\n"
                        + "  new Uint8Array([1, 2]), [9], {2: 5, '-0': 5, '1.5': 5, foo: 3}))");
    }

    @Test
    public void objectAssignToObjectWithTypedArrayPrototype() {
        Utils.assertWithAllModes_ES6(
                "1,9",
                "var ta = new Uint8Array([1, 2]);\n"
                        + "[ta[0], Object.assign(Object.create(ta), [9])[0]].join()");
    }

    @Test
    public void getOwnPropertyDescriptor() {
        Utils.assertWithAllModes_ES6(
                "{\"value\":7,\"writable\":true,\"enumerable\":true,\"configurable\":true}",
                "JSON.stringify(Object.getOwnPropertyDescriptor(new Uint8Array([7]), 0))");
    }

    @Test
    public void getOwnPropertyDescriptorInvalidIndex() {
        Utils.assertWithAllModes_ES6(
                "undefined,undefined,undefined,undefined",
                "var ta = new Uint8Array([7]);\n"
                        + "[1, -1, '-0', '0.5'].map(function(key) {\n"
                        + "  return String(Object.getOwnPropertyDescriptor(ta, key));\n"
                        + "}).join()");
    }

    @Test
    public void ownKeys() {
        Utils.assertWithAllModes_ES6(
                "0,1,foo,Symbol(bar)",
                "var ta = new Uint8Array(2);\n"
                        + "ta.foo = 1;\n"
                        + "ta[Symbol('bar')] = 2;\n"
                        + "Reflect.ownKeys(ta).map(String).join()");
    }

    @Test
    public void getOwnPropertyNames() {
        Utils.assertWithAllModes_ES6("0,1", "Object.getOwnPropertyNames(new Uint8Array(2)).join()");
    }

    @Test
    public void enumerableKeysIncludeOtherProperties() {
        Utils.assertWithAllModes_ES6(
                "0,1,foo|0,1,foo",
                "var ta = new Uint8Array(2);\n"
                        + "ta.foo = 1;\n"
                        + "var keys = [];\n"
                        + "for (var key in ta) keys.push(key);\n"
                        + "Object.keys(ta).join() + '|' + keys.join()");
    }

    @Test
    public void detachedAndOutOfBounds() {
        Utils.assertWithAllModes_ES6(
                "0|0",
                "var detached = new Uint8Array(2);\n"
                        + "detached.buffer.transfer();\n"
                        + "var buffer = new ArrayBuffer(4, {maxByteLength: 4});\n"
                        + "var outOfBounds = new Uint8Array(buffer, 2);\n"
                        + "buffer.resize(1);\n"
                        + "Object.keys(detached).length + '|' + Object.keys(outOfBounds).length");
    }
}
