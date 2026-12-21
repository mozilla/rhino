/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/. */

package org.mozilla.javascript.tests.es5;

import org.junit.jupiter.api.Test;
import org.mozilla.javascript.testutils.Utils;

/**
 * The "length" property of an array is a non-configurable data property, so it can't be redefined
 * as an accessor: [[DefineOwnProperty]] returns false (Object.defineProperty throws a TypeError)
 * and the array stays unchanged.
 *
 * <p>Each assertion reports "errorName length elements" after the attempt.
 *
 * <p>See <a href="https://github.com/mozilla/rhino/issues/574">issue 574</a>.
 */
public class ArrayLengthAccessorTest {

    private static final String GETTER_11 =
            "Object.defineProperty(a, 'length', { get: function () { return 11; } });";

    private static String outcomeScript(String array, String definition) {
        return "var a = "
                + array
                + ";\n"
                + "var name;\n"
                + "try { "
                + definition
                + " name = 'no-error'; } catch (e) { name = e.name; }\n"
                + "name + ' ' + a.length + ' ' + JSON.stringify(a);";
    }

    private static void assertOutcome(String expected, String array, String definition) {
        Utils.assertWithAllModes_1_8(expected, outcomeScript(array, definition));
    }

    @Test
    public void getterThrows() {
        assertOutcome("TypeError 1 [1]", "[1]", GETTER_11);
    }

    @Test
    public void getterThrowsLegacyVersion() {
        Utils.assertWithAllModes_1_8("TypeError 1 [1]", outcomeScript("[1]", GETTER_11));
    }

    @Test
    public void setterThrows() {
        assertOutcome(
                "TypeError 2 [1,2]",
                "[1, 2]",
                "Object.defineProperty(a, 'length', { set: function () {} });");
    }

    @Test
    public void getterAndSetterThrows() {
        assertOutcome(
                "TypeError 2 [1,2]",
                "[1, 2]",
                "Object.defineProperty(a, 'length',"
                        + " { get: function () { return 0; }, set: function () {} });");
    }

    @Test
    public void getterOnEmptyArrayThrows() {
        assertOutcome(
                "TypeError 0 []",
                "[]",
                "Object.defineProperty(a, 'length', { get: function () { return 3; } });");
    }

    @Test
    public void getterOnSparseArrayThrows() {
        String script =
                "var a = [];\n"
                        + "a[100] = 1;\n"
                        + "var name;\n"
                        + "try {\n"
                        + "  "
                        + GETTER_11
                        + "\n"
                        + "  name = 'no-error';\n"
                        + "} catch (e) { name = e.name; }\n"
                        + "name + ' ' + a.length + ' ' + a[100] + ' ' + (99 in a);";
        Utils.assertWithAllModes_ES6("TypeError 101 1 false", script);
    }

    @Test
    public void getterOnNonWritableLengthThrows() {
        assertOutcome(
                "TypeError 2 [1,2]",
                "Object.defineProperty([1, 2], 'length', { writable: false })",
                GETTER_11);
    }

    @Test
    public void getterIsNeverCalled() {
        String script =
                "var a = [1], calls = 0;\n"
                        + "try {\n"
                        + "  Object.defineProperty(a, 'length',"
                        + " { get: function () { calls++; return 11; } });\n"
                        + "} catch (e) {}\n"
                        + "a.length + ' ' + a.push(2) + ' ' + calls;";
        Utils.assertWithAllModes_ES6("1 2 0", script);
    }

    @Test
    public void reflectDefinePropertyReturnsFalse() {
        String script =
                "var a = [1];\n"
                        + "var r = Reflect.defineProperty(a, 'length',"
                        + " { get: function () { return 11; } });\n"
                        + "r + ' ' + a.length + ' ' + JSON.stringify(a);";
        Utils.assertWithAllModes_ES6("false 1 [1]", script);
    }

    @Test
    public void definePropertiesThrows() {
        assertOutcome(
                "TypeError 1 [1]",
                "[1]",
                "Object.defineProperties(a, { length: { get: function () { return 11; } } });");
    }

    @Test
    public void descriptorStaysDataProperty() {
        String script =
                "var a = [1];\n"
                        + "try {\n"
                        + "  "
                        + GETTER_11
                        + "\n"
                        + "} catch (e) {}\n"
                        + "JSON.stringify(Object.getOwnPropertyDescriptor(a, 'length'));";
        Utils.assertWithAllModes_ES6(
                "{\"value\":1,\"writable\":true,\"enumerable\":false,\"configurable\":false}",
                script);
    }

    @Test
    public void valueStillShortensArray() {
        assertOutcome(
                "no-error 1 [1]", "[1, 2, 3]", "Object.defineProperty(a, 'length', { value: 1 });");
    }

    @Test
    public void valueStillExtendsArray() {
        assertOutcome(
                "no-error 3 [1,null,null]",
                "[1]",
                "Object.defineProperty(a, 'length', { value: 3 });");
    }
}
