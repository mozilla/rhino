/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/. */

package org.mozilla.javascript.tests.es6;

import org.junit.jupiter.api.Test;
import org.mozilla.javascript.testutils.Utils;

/**
 * The home object of the methods in an object literal must not be changed by nested object
 * literals.
 */
public class ObjectLiteralSuperTest {

    @Test
    public void superAfterNestedLiteral() {
        String code =
                "var p = {x: 'px'};\n"
                        + "var o = {a: {}, m() { return super.x; }};\n"
                        + "Object.setPrototypeOf(o, p);\n"
                        + "String(o.m());";
        Utils.assertWithAllModes_ES6("px", code);
    }

    @Test
    public void superAfterNestedLiteralWithPrototype() {
        String code =
                "var p = {x: 'px'};\n"
                        + "var o = {a: {__proto__: {x: 'inner'}}, m() { return super.x; }};\n"
                        + "Object.setPrototypeOf(o, p);\n"
                        + "String(o.m());";
        Utils.assertWithAllModes_ES6("px", code);
    }

    @Test
    public void superInNestedAndOuterLiteral() {
        String code =
                "var i = {m() { return super.x; }};\n"
                        + "var o = {\n"
                        + "  a: {__proto__: {x: 'inner'}, k() { return super.x; }},\n"
                        + "  __proto__: {x: 'outer'},\n"
                        + "  m() { return super.x; }\n"
                        + "};\n"
                        + "o.a.k() + ' ' + o.m();";
        Utils.assertWithAllModes_ES6("inner outer", code);
    }

    @Test
    public void superInGetterAndSetterAfterNestedLiteral() {
        String code =
                "var o = {\n"
                        + "  a: {b: {}},\n"
                        + "  __proto__: {x: 'px'},\n"
                        + "  get g() { return super.x; },\n"
                        + "  set s(v) { this.r = super.x + v; }\n"
                        + "};\n"
                        + "o.s = 1;\n"
                        + "o.g + ' ' + o.r;";
        Utils.assertWithAllModes_ES6("px px1", code);
    }

    @Test
    public void superInFunctionAfterNestedLiteral() {
        String code =
                "function f() {\n"
                        + "  var o = {\n"
                        + "    a: {b: {c: 1}},\n"
                        + "    __proto__: {x: 'px'},\n"
                        + "    m() { return super.x; },\n"
                        + "    n: {},\n"
                        + "    k() { return super.x + 1; }\n"
                        + "  };\n"
                        + "  return o.m() + ' ' + o.k();\n"
                        + "}\n"
                        + "f();";
        Utils.assertWithAllModes_ES6("px px1", code);
    }

    @Test
    public void superMethodCallAfterNestedLiteral() {
        String code =
                "var o = {\n"
                        + "  a: {z: 1},\n"
                        + "  __proto__: {f(v) { return 'f' + v; }},\n"
                        + "  m() { return super.f(2); }\n"
                        + "};\n"
                        + "o.m();";
        Utils.assertWithAllModes_ES6("f2", code);
    }

    @Test
    public void superInGeneratorMethodAfterNestedLiteral() {
        String code =
                "var o = {\n"
                        + "  a: {z: 1},\n"
                        + "  __proto__: {x: 'px'},\n"
                        + "  *m() { yield 1; yield super.x; }\n"
                        + "};\n"
                        + "var it = o.m();\n"
                        + "it.next();\n"
                        + "it.next().value;";
        Utils.assertWithAllModes_ES6("px", code);
    }

    @Test
    public void superAfterYieldInNestedLiteral() {
        String code =
                "function* g() {\n"
                        + "  return {\n"
                        + "    a: {z: yield 1},\n"
                        + "    __proto__: {x: 'px'},\n"
                        + "    m() { return super.x; }\n"
                        + "  };\n"
                        + "}\n"
                        + "var it = g();\n"
                        + "it.next();\n"
                        + "it.next(5).value.m();";
        Utils.assertWithAllModes_ES6("px", code);
    }
}
