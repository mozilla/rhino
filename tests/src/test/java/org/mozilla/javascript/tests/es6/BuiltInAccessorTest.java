package org.mozilla.javascript.tests.es6;

import org.junit.jupiter.api.Test;
import org.mozilla.javascript.Context;
import org.mozilla.javascript.testutils.Utils;

class BuiltInAccessorTest {
    private static void assertLatest(Object expected, String script) {
        Utils.assertWithAllModes(Context.VERSION_ECMASCRIPT, null, expected, script);
    }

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
    void protoGetterOnBooleanPrimitive() {
        Utils.assertWithAllModes_ES6(
                true,
                "Object.getOwnPropertyDescriptor(Object.prototype, '__proto__').get.call(true)"
                        + " === Boolean.prototype");
    }

    @Test
    void protoGetterOnUndefinedThrows() {
        Utils.assertEcmaErrorES6(
                "TypeError: Cannot convert undefined to an object.",
                "Object.getOwnPropertyDescriptor(Object.prototype, '__proto__').get.call(undefined)");
    }

    @Test
    void iteratorPrototypeConstructorDescriptor() {
        assertLatest(
                "get constructor|0|set constructor|1|false|true|true",
                "var d = Object.getOwnPropertyDescriptor(Iterator.prototype, 'constructor');\n"
                        + "[d.get.name, d.get.length, d.set.name, d.set.length, d.enumerable,"
                        + " d.configurable, Iterator.prototype.constructor === Iterator].join('|')");
    }

    @Test
    void iteratorPrototypeToStringTagDescriptor() {
        assertLatest(
                "get [Symbol.toStringTag]|0|set [Symbol.toStringTag]|1|false|true|Iterator",
                "var d = Object.getOwnPropertyDescriptor(Iterator.prototype,"
                        + " Symbol.toStringTag);\n"
                        + "[d.get.name, d.get.length, d.set.name, d.set.length, d.enumerable,"
                        + " d.configurable, Iterator.prototype[Symbol.toStringTag]].join('|')");
    }

    @Test
    void iteratorPrototypeConstructorGetterIgnoresGlobalBinding() {
        assertLatest(
                true, "var I = Iterator;\n" + "Iterator = 1;\n" + "I.prototype.constructor === I");
    }

    @Test
    void iteratorPrototypeSetterRejectsPrimitiveAndHome() {
        assertLatest(
                "TypeError|TypeError|TypeError|TypeError",
                "var r = [];\n"
                        + "var c = Object.getOwnPropertyDescriptor(Iterator.prototype,"
                        + " 'constructor').set;\n"
                        + "var t = Object.getOwnPropertyDescriptor(Iterator.prototype,"
                        + " Symbol.toStringTag).set;\n"
                        + "try { c.call(1, 2); } catch (e) { r.push(e.name); }\n"
                        + "try { t.call('s', 2); } catch (e) { r.push(e.name); }\n"
                        + "try { c.call(Iterator.prototype, 2); } catch (e) { r.push(e.name); }\n"
                        + "try { t.call(Iterator.prototype, 2); } catch (e) { r.push(e.name); }\n"
                        + "r.join('|')");
    }

    @Test
    void iteratorPrototypeSetterCreatesOwnDataProperty() {
        assertLatest(
                "1|true|true|true|x|true|Iterator",
                "var o = Object.create(Iterator.prototype);\n"
                        + "o.constructor = 1;\n"
                        + "o[Symbol.toStringTag] = 'x';\n"
                        + "var d = Object.getOwnPropertyDescriptor(o, 'constructor');\n"
                        + "var t = Object.getOwnPropertyDescriptor(o, Symbol.toStringTag);\n"
                        + "[d.value, d.writable, d.enumerable, d.configurable, t.value,"
                        + " Iterator.prototype.constructor === Iterator,"
                        + " Iterator.prototype[Symbol.toStringTag]].join('|')");
    }

    @Test
    void symbolDescriptionDescriptor() {
        Utils.assertWithAllModes_ES6(
                "function|get description|0|undefined|false|true",
                "var d = Object.getOwnPropertyDescriptor(Symbol.prototype, 'description');\n"
                        + "[typeof d.get, d.get.name, d.get.length, String(d.set), d.enumerable,"
                        + " d.configurable].join('|')");
    }

    @Test
    void symbolDescriptionValues() {
        Utils.assertWithAllModes_ES6(
                "x|y|true|TypeError",
                "var g = Object.getOwnPropertyDescriptor(Symbol.prototype, 'description').get;\n"
                        + "var r = [Symbol('x').description, Object(Symbol('y')).description,"
                        + " Symbol().description === undefined];\n"
                        + "try { g.call({}); } catch (e) { r.push(e.name); }\n"
                        + "r.join('|')");
    }
}
