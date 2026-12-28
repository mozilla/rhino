package org.mozilla.javascript.tests.es6;

import org.junit.jupiter.api.Test;
import org.mozilla.javascript.testutils.Utils;

class BuiltInAccessorTest {
    @Test
    void getterOnlyDescriptor() {
        Utils.assertWithAllModes_ES6(
                "function|get size|0|undefined|false|true",
                "var d = Object.getOwnPropertyDescriptor(Map.prototype, 'size');\n"
                        + "[typeof d.get, d.get.name, d.get.length, String(d.set), d.enumerable,"
                        + " d.configurable].join('|')");
    }

    @Test
    void accessorFunctionsAreStable() {
        Utils.assertWithAllModes_ES6(
                true,
                "var d1 = Object.getOwnPropertyDescriptor(Set.prototype, 'size');\n"
                        + "var d2 = Object.getOwnPropertyDescriptor(Set.prototype, 'size');\n"
                        + "var p1 = Object.getOwnPropertyDescriptor(Object.prototype, '__proto__');\n"
                        + "var p2 = Object.getOwnPropertyDescriptor(Object.prototype, '__proto__');\n"
                        + "d1.get === d2.get && p1.get === p2.get && p1.set === p2.set");
    }

    @Test
    void setterDescriptor() {
        Utils.assertWithAllModes_ES6(
                "get __proto__|0|set __proto__|1|false|true",
                "var d = Object.getOwnPropertyDescriptor(Object.prototype, '__proto__');\n"
                        + "[d.get.name, d.get.length, d.set.name, d.set.length, d.enumerable,"
                        + " d.configurable].join('|')");
    }

    @Test
    void regExpStaticSetter() {
        Utils.assertWithAllModes_ES6(
                "set input|1|true|false|abc",
                "var d = Object.getOwnPropertyDescriptor(RegExp, 'input');\n"
                        + "RegExp.input = 'abc';\n"
                        + "[d.set.name, d.set.length, d.enumerable, d.configurable,"
                        + " RegExp.$_].join('|')");
    }

    @Test
    void protoGetterOnNumberPrimitive() {
        Utils.assertWithAllModes_ES6(
                true,
                "Object.getOwnPropertyDescriptor(Object.prototype, '__proto__').get.call(1)"
                        + " === Number.prototype");
    }

    @Test
    void protoGetterOnStringPrimitive() {
        Utils.assertWithAllModes_ES6(
                true,
                "Object.getOwnPropertyDescriptor(Object.prototype, '__proto__').get.call('s')"
                        + " === String.prototype");
    }

    @Test
    void protoGetterOnUndefinedThrows() {
        Utils.assertEcmaErrorES6(
                "TypeError: Cannot convert undefined to an object.",
                "Object.getOwnPropertyDescriptor(Object.prototype, '__proto__').get.call(undefined)");
    }
}
