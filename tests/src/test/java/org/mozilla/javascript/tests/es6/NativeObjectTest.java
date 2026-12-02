/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/. */

/*
 * Tests for the Object.getOwnPropertyDescriptor(obj, prop), Object.keys, Object.values and Object.entries method
 */
package org.mozilla.javascript.tests.es6;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.HashMap;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.mozilla.javascript.Context;
import org.mozilla.javascript.TopLevel;
import org.mozilla.javascript.testutils.Utils;

/** Test for NativeObject. */
public class NativeObjectTest {

    @Test
    public void assignPropertyGetter() {
        assertWithAllModes_StrictAndNonStrict_ES6(
                "var obj = Object.defineProperty({}, 'propA', {\n"
                        + "                 enumerable: true,\n"
                        + "                 get: function () {\n"
                        + "                        Object.defineProperty(this, 'propB', {\n"
                        + "                                 value: 3,\n"
                        + "                                 enumerable: false\n"
                        + "                        });\n"
                        + "                      }\n"
                        + "          });\n"
                        + "Object.assign(obj, {propB: 2});\n"
                        + "Object.assign({propB: 1}, obj);\n"
                        + "'obj.propB = ' + obj.propB + ', enumerable = ' + Object.getOwnPropertyDescriptor(obj, 'propB').enumerable",
                "obj.propB = 3, enumerable = false");
    }

    @Test
    public void assignOneParameter() {
        assertWithAllModes_StrictAndNonStrict_ES6(
                "var obj = {};" + "res = Object.assign(obj);" + "res === obj;", Boolean.TRUE);
    }

    @Test
    public void assignMissingParameters() {
        assertWithAllModes_StrictAndNonStrict_ES6(
                "try { " + "  Object.assign();" + "} catch (e) { e.message }",
                "Cannot convert undefined to an object.");
    }

    @Test
    public void assignNumericPropertyGetter() {
        assertWithAllModes_StrictAndNonStrict_ES6(
                "var obj = Object.defineProperty({}, 1, {\n"
                        + "                 enumerable: true,\n"
                        + "                 get: function () {\n"
                        + "                        Object.defineProperty(this, 2, {\n"
                        + "                                 value: 3,\n"
                        + "                                 enumerable: false\n"
                        + "                        });\n"
                        + "                      }\n"
                        + "          });\n"
                        + "Object.assign(obj, {2: 2});\n"
                        + "Object.assign({2: 1}, obj);\n"
                        + "'obj[2] = ' + obj[2] + ', enumerable = ' + Object.getOwnPropertyDescriptor(obj, 2).enumerable",
                "obj[2] = 3, enumerable = false");
    }

    @Test
    public void assignUndefined() {
        assertWithAllModes_StrictAndNonStrict_ES6(
                "Object.keys(Object.assign({a:undefined}, {b:undefined})).join()", "a,b");
    }

    @Test
    public void assignInextensible() {
        assertWithAllModes_StrictAndNonStrict_ES6(
                "var obj = Object.freeze({});\n"
                        + "try {\n"
                        + "  Object.assign(obj, { a: 1 });\n"
                        + "  'success';\n"
                        + "} catch(e) {\n"
                        + "  'error';\n"
                        + "}",
                "error");
        assertWithAllModes_StrictAndNonStrict_ES6(
                "var obj = Object.freeze({});\n"
                        + "try {\n"
                        + "  Object.assign(obj, {});\n"
                        + "  'success';\n"
                        + "} catch(e) {\n"
                        + "  'error';\n"
                        + "}",
                "success");
    }

    @Test
    public void assignUnwritable() {
        assertWithAllModes_StrictAndNonStrict_ES6(
                "var src = Object.defineProperty({}, 1, {\n"
                        + "  enumerable: true,\n"
                        + "  value: 'v'\n"
                        + "});\n"
                        + "var dest = Object.defineProperty({}, 1, {\n"
                        + "  writable: false,\n"
                        + "  value: 'v'\n"
                        + "});\n"
                        + "try {\n"
                        + "  Object.assign(dest, src);\n"
                        + "  'success';\n"
                        + "} catch(e) {\n"
                        + "  'error';\n"
                        + "}",
                "error");
        assertWithAllModes_StrictAndNonStrict_ES6(
                "var src = Object.defineProperty({}, 1, {\n"
                        + "  enumerable: false,\n"
                        + "  value: 'v'\n"
                        + "});\n"
                        + "var dest = Object.defineProperty({}, 1, {\n"
                        + "  writable: false,\n"
                        + "  value: 'v'\n"
                        + "});\n"
                        + "try {\n"
                        + "  Object.assign(dest, src);\n"
                        + "  'success';\n"
                        + "} catch(e) {\n"
                        + "  'error';\n"
                        + "}",
                "success");
        assertWithAllModes_StrictAndNonStrict_ES6(
                "var src = Object.defineProperty({}, 1, {\n"
                        + "  enumerable: true,\n"
                        + "  value: 'v'\n"
                        + "});\n"
                        + "var destProto = Object.defineProperty({}, 1, {\n"
                        + "  writable: false,\n"
                        + "  value: 'v'\n"
                        + "});\n"
                        + "var dest = Object.create(destProto);\n"
                        + "try {\n"
                        + "  Object.assign(dest, src);\n"
                        + "  'success';\n"
                        + "} catch(e) {\n"
                        + "  'error';\n"
                        + "}",
                "error");
    }

    @Test
    public void assignVariousKeyTypes() {
        assertWithAllModes_StrictAndNonStrict_ES6(
                "var strKeys = Object.assign({}, {a: 1, b: 2});\n"
                        + "var arrayKeys = Object.assign({}, ['a', 'b']);\n"
                        + "var res = 'strKeys: ' + JSON.stringify(strKeys) + "
                        + "'  arrayKeys:' + JSON.stringify(arrayKeys);\n"
                        + "res",
                "strKeys: {\"a\":1,\"b\":2}  arrayKeys:{\"0\":\"a\",\"1\":\"b\"}");
    }

    @Test
    public void assignWithPrototypeStringKeys() {
        final String script =
                "var targetProto = { a: 1, b: 2 };\n"
                        + "var target = Object.create(targetProto);\n"
                        + "var source = { b: 4, c: 5 };\n"
                        + "var assigned = Object.assign(target, source);\n"
                        + "var res = 'targetProto: ' + JSON.stringify(targetProto) + "
                        + "'  target: ' + JSON.stringify(target) + "
                        + "'  assigned: ' + JSON.stringify(assigned);\n"
                        + "res";

        assertWithAllModes_StrictAndNonStrict_ES6(
                script,
                "targetProto: {\"a\":1,\"b\":2}  target: {\"b\":4,\"c\":5}  assigned: {\"b\":4,\"c\":5}");
    }

    @Test
    public void assignWithPrototypeNumericKeys() {
        final String script =
                "var targetProto = {0: 'a', 1: 'b'};\n"
                        + "var target = Object.create(targetProto);\n"
                        + "var source = {1: 'c', 2: 'd'};\n"
                        + "var assigned = Object.assign(target, source);\n"
                        + "var res = 'targetProto: ' + JSON.stringify(targetProto) + "
                        + "'  target: ' + JSON.stringify(target) + "
                        + "'  assigned: ' + JSON.stringify(assigned);\n"
                        + "res";

        assertWithAllModes_StrictAndNonStrict_ES6(
                script,
                "targetProto: {\"0\":\"a\",\"1\":\"b\"}  target: {\"1\":\"c\",\"2\":\"d\"}  assigned: {\"1\":\"c\",\"2\":\"d\"}");
    }

    @Test
    public void assignWithPrototypeWithGettersAndSetters() {
        final String script =
                "var targetProto = {"
                        + "_a: 1, get a() { return this._a }, set a(val) { this._a = val+10 },"
                        + " _b: 2, get b() { return this._b }, set b(val) { this._b = val+10 }"
                        + "};\n"
                        + "var target = Object.create(targetProto);\n"
                        + "var source = {"
                        + "_b: 4, get b() { return this._b * 4 }, set b(val) { this._b = val+10 },"
                        + " _c: 5, get c() { return this._c }, set c(val) { this._c = val+10 }};\n"
                        + "var assigned = Object.assign(target, source);\n"
                        + "var res = 'targetProto: ' + JSON.stringify(targetProto) + "
                        + "'  target: ' + JSON.stringify(target) + "
                        + "'  assigned: ' + JSON.stringify(assigned) + "
                        + "'  assigned.a: ' + assigned.a + "
                        + "'  assigned.b: ' + assigned.b + "
                        + "'  assigned.c: ' + assigned.c;\n"
                        + "res";

        assertWithAllModes_StrictAndNonStrict_ES6(
                script,
                "targetProto: {\"_a\":1,\"a\":1,\"_b\":2,\"b\":2}  target: {\"_b\":26,\"_c\":5,\"c\":5}  assigned: {\"_b\":26,\"_c\":5,\"c\":5}  assigned.a: 1  assigned.b: 26  assigned.c: 5");
    }

    @Test
    public void getOwnPropertyDescriptorSetPropertyIsAlwaysDefined() {
        assertWithAllModes_StrictAndNonStrict_ES6(
                "var obj = Object.defineProperty({}, 'prop', {\n"
                        + "                 get: function() {}\n"
                        + "          });\n"
                        + "var desc = Object.getOwnPropertyDescriptor(obj, 'prop');\n"
                        + "'' + obj.prop"
                        + "+ ' ' + desc.get"
                        + "+ ' ' + desc.set"
                        + "+ ' [' + Object.getOwnPropertyNames(desc) + ']'",
                "undefined function() {} undefined [get,set,enumerable,configurable]");
    }

    @Test
    public void setPrototypeOfNull() {
        assertWithAllModes_StrictAndNonStrict_ES6(
                "try { "
                        + "  Object.setPrototypeOf(null, new Object());"
                        + "} catch (e) { e.message }",
                "Object.prototype.setPrototypeOf method called on null or undefined");
    }

    @Test
    public void setPrototypeOfUndefined() {
        assertWithAllModes_StrictAndNonStrict_ES6(
                "try { "
                        + "  Object.setPrototypeOf(undefined, new Object());"
                        + "} catch (e) { e.message }",
                "Object.prototype.setPrototypeOf method called on null or undefined");
    }

    @Test
    public void setPrototypeOfMissingParameters() {
        assertWithAllModes_StrictAndNonStrict_ES6(
                "try { " + "  Object.setPrototypeOf();" + "} catch (e) { e.message }",
                "Object.setPrototypeOf: At least 2 arguments required, but only 0 passed");

        assertWithAllModes_StrictAndNonStrict_ES6(
                "try { " + "  Object.setPrototypeOf({});" + "} catch (e) { e.message }",
                "Object.setPrototypeOf: At least 2 arguments required, but only 1 passed");
    }

    @Test
    public void keysMissingParameter() {
        assertWithAllModes_StrictAndNonStrict_ES6(
                "try { " + "  Object.keys();" + "} catch (e) { e.message }",
                "Cannot convert undefined to an object.");
    }

    @Test
    public void keysOnObjectParameter() {
        assertWithAllModes_StrictAndNonStrict_ES6(
                "Object.keys({'foo':'bar', 2: 'y', 1: 'x'}).join()", "1,2,foo");
    }

    @Test
    public void keysOnArray() {
        assertWithAllModes_StrictAndNonStrict_ES6("Object.keys(['x','y','z']).join()", "0,1,2");
    }

    @Test
    public void keysOnArrayWithProp() {
        assertWithAllModes_StrictAndNonStrict_ES6(
                "var arr = ['x','y','z'];\n" + "arr['foo'] = 'bar';\n" + "Object.keys(arr).join()",
                "0,1,2,foo");
    }

    @Test
    public void valuesMissingParameter() {
        assertWithAllModes_StrictAndNonStrict_ES6(
                "try { " + "  Object.values();" + "} catch (e) { e.message }",
                "Cannot convert undefined to an object.");
    }

    @Test
    public void valuesOnObjectParameter() {
        assertWithAllModes_StrictAndNonStrict_ES6(
                "Object.values({'foo':'bar', 2: 'y', 1: 'x'}).join()", "x,y,bar");
    }

    @Test
    public void valuesOnArray() {
        assertWithAllModes_StrictAndNonStrict_ES6("Object.values(['x','y','z']).join()", "x,y,z");
    }

    @Test
    public void valuesOnArrayWithProp() {
        assertWithAllModes_StrictAndNonStrict_ES6(
                "var arr = [3,4,5];\n" + "arr['foo'] = 'bar';\n" + "Object.values(arr).join();",
                "3,4,5,bar");
    }

    @Test
    public void entriesMissingParameter() {
        assertWithAllModes_StrictAndNonStrict_ES6(
                "try { " + "  Object.entries();" + "} catch (e) { e.message }",
                "Cannot convert undefined to an object.");
    }

    @Test
    public void entriesOnObjectParameter() {
        assertWithAllModes_StrictAndNonStrict_ES6(
                "Object.entries({'foo':'bar', 2: 'y', 1: 'x'}).join()", "1,x,2,y,foo,bar");
    }

    @Test
    public void entriesOnArray() {
        assertWithAllModes_StrictAndNonStrict_ES6(
                "Object.entries(['x','y','z']).join()", "0,x,1,y,2,z");
    }

    @Test
    public void entriesOnArrayWithProp() {
        assertWithAllModes_StrictAndNonStrict_ES6(
                "var arr = [3,4,5];\n" + "arr['foo'] = 'bar';\n" + "Object.entries(arr).join()",
                "0,3,1,4,2,5,foo,bar");
    }

    @Test
    public void fromEntriesMissingParameter() {
        assertWithAllModes_StrictAndNonStrict_ES6(
                "try { " + "  Object.fromEntries();" + "} catch (e) { e.message }",
                "Cannot convert undefined to an object.");
    }

    @Test
    public void fromEntriesOnArray() {
        Map<Object, Object> map = new HashMap<>();
        map.put(0, "x");
        map.put(1, "y");
        map.put(2, "z");
        assertWithAllModes_StrictAndNonStrict_ES6(
                "Object.fromEntries(Object.entries(['x','y','z']))", map);
    }

    @Test
    public void fromEntriesIndexKeys() {
        assertWithAllModes_StrictAndNonStrict_ES6(
                "var o = Object.fromEntries([[6, 'a'], ['7', 'b']]);\n"
                        + "o[6] + o['6'] + o[7] + o['7'] + o.hasOwnProperty(6) + o.hasOwnProperty('7')",
                "aabbtruetrue");
    }

    @Test
    public void issue943() {
        assertWithAllModes_StrictAndNonStrict_ES6(
                "var foo = function e() {}\n"
                        + "var fooProto = foo.prototype;\n"
                        + "var descProp = Object.getOwnPropertyDescriptor(fooProto, 'constructor');"
                        + "descProp.hasOwnProperty('value');\n",
                Boolean.TRUE);
    }

    @Test
    public void hasOwnPropertyToPrimitiveReturningSymbol() {
        assertWithAllModes_StrictAndNonStrict_ES6(
                "var s = Symbol('k'), o = {};\n"
                        + "o[s] = 1;\n"
                        + "var key = { [Symbol.toPrimitive]: function () { return s; } };\n"
                        + "String(o.hasOwnProperty(key))",
                "true");
    }

    @Test
    public void hasOwnPropertyConvertsKeyBeforeThis() {
        assertWithAllModes_StrictAndNonStrict_ES6(
                "var log = [];\n"
                        + "var key = { toString: function () { log.push('key'); return 'a'; } };\n"
                        + "try {\n"
                        + "  Object.prototype.hasOwnProperty.call(null, key);\n"
                        + "} catch (e) {\n"
                        + "  log.push(e.name);\n"
                        + "}\n"
                        + "log.join(',')",
                "key,TypeError");
    }

    @Test
    public void hasOwnPropertyKeyErrorBeforeThis() {
        assertWithAllModes_StrictAndNonStrict_ES6(
                "var key = { toString: function () { throw new RangeError('key'); } };\n"
                        + "try {\n"
                        + "  Object.prototype.hasOwnProperty.call(undefined, key);\n"
                        + "} catch (e) {\n"
                        + "  e.name;\n"
                        + "}",
                "RangeError");
    }

    @Test
    public void hasOwnPropertyConvertsKeyOnce() {
        assertWithAllModes_StrictAndNonStrict_ES6(
                "var calls = 0;\n"
                        + "var key = { toString: function () { calls++; return 'a'; } };\n"
                        + "var r = ({ a: 1 }).hasOwnProperty(key);\n"
                        + "calls + ' ' + r",
                "1 true");
    }

    @Test
    public void hasOwnPropertyIndexUsingConsString() {
        assertWithAllModes_StrictAndNonStrict_ES6(
                "var index = 0;\n" + "String([1].hasOwnProperty(`${index}`))", "true");
    }

    @Test
    public void propertyIsEnumerableToPrimitiveReturningSymbol() {
        assertWithAllModes_StrictAndNonStrict_ES6(
                "var s = Symbol('k'), o = {};\n"
                        + "o[s] = 1;\n"
                        + "var key = { [Symbol.toPrimitive]: function () { return s; } };\n"
                        + "String(o.propertyIsEnumerable(key))",
                "true");
    }

    @Test
    public void propertyIsEnumerableConvertsKeyBeforeThis() {
        assertWithAllModes_StrictAndNonStrict_ES6(
                "var log = [];\n"
                        + "var key = { toString: function () { log.push('key'); return 'a'; } };\n"
                        + "try {\n"
                        + "  Object.prototype.propertyIsEnumerable.call(null, key);\n"
                        + "} catch (e) {\n"
                        + "  log.push(e.name);\n"
                        + "}\n"
                        + "log.join(',')",
                "key,TypeError");
    }

    @Test
    public void propertyIsEnumerableKeyErrorBeforeThis() {
        assertWithAllModes_StrictAndNonStrict_ES6(
                "var key = { toString: function () { throw new RangeError('key'); } };\n"
                        + "try {\n"
                        + "  Object.prototype.propertyIsEnumerable.call(undefined, key);\n"
                        + "} catch (e) {\n"
                        + "  e.name;\n"
                        + "}",
                "RangeError");
    }

    @Test
    public void propertyIsEnumerableConvertsKeyOnce() {
        assertWithAllModes_StrictAndNonStrict_ES6(
                "var calls = 0;\n"
                        + "var key = { toString: function () { calls++; return 'a'; } };\n"
                        + "var r = ({ a: 1 }).propertyIsEnumerable(key);\n"
                        + "calls + ' ' + r",
                "1 true");
    }

    @Test
    public void propertyIsEnumerableSymbolWrapperKey() {
        assertWithAllModes_StrictAndNonStrict_ES6(
                "var s = Symbol('k'), o = {};\n"
                        + "o[s] = 1;\n"
                        + "String(o.propertyIsEnumerable(Object(s)))",
                "true");
    }

    @Test
    public void propertyIsEnumerableNonEnumerableSymbol() {
        assertWithAllModes_StrictAndNonStrict_ES6(
                "var s = Symbol('k'), o = {};\n"
                        + "Object.defineProperty(o, s, { value: 1, enumerable: false });\n"
                        + "String(o.propertyIsEnumerable(s))",
                "false");
    }

    @Test
    public void propertyIsEnumerableSymbolOnPrimitiveThis() {
        assertWithAllModes_StrictAndNonStrict_ES6(
                "String(Object.prototype.propertyIsEnumerable.call('ab', Symbol.iterator))",
                "false");
    }

    @Test
    public void hasOwnToPrimitiveReturningSymbol() {
        final String code =
                "var s = Symbol('k'), o = {};\n"
                        + "o[s] = 1;\n"
                        + "var key = { [Symbol.toPrimitive]: function () { return s; } };\n"
                        + "'result = ' + Object.hasOwn(o, key);";
        Utils.assertWithAllModes_ES6("result = true", code);
    }

    @Test
    public void hasOwnSymbolWrapperKey() {
        final String code =
                "var s = Symbol('k'), o = {};\n"
                        + "o[s] = 1;\n"
                        + "'result = ' + Object.hasOwn(o, Object(s));";
        Utils.assertWithAllModes_ES6("result = true", code);
    }

    @Test
    public void hasOwnConvertsKeyOnce() {
        final String code =
                "var calls = 0;\n"
                        + "var key = { toString: function () { calls++; return 'a'; } };\n"
                        + "var result = Object.hasOwn({ a: 1 }, key);\n"
                        + "'result = ' + result + ', calls = ' + calls;";
        Utils.assertWithAllModes_ES6("result = true, calls = 1", code);
    }

    @Test
    public void hasOwnPrimitive() {
        final String code =
                "'result = ' + Object.hasOwn('ab', '0')\n"
                        + "  + ' ' + Object.hasOwn('ab', 'charAt')\n"
                        + "  + ' ' + Object.hasOwn('ab', 'length');";
        Utils.assertWithAllModes_ES6("result = true false true", code);
    }

    @Test
    public void hasOwnUndefinedThrows() {
        final String code =
                "try {\n"
                        + "  Object.hasOwn(undefined, 'a');\n"
                        + "  'no error';\n"
                        + "} catch (e) {\n"
                        + "  e.name;\n"
                        + "}";
        Utils.assertWithAllModes_ES6("TypeError", code);
    }

    @Test
    public void hasOwnLength() {
        Utils.assertWithAllModes_ES6("length = 2", "'length = ' + Object.hasOwn.length");
    }

    @Test
    public void defineGetterToPrimitiveReturningSymbol() {
        assertWithAllModes_StrictAndNonStrict_ES6(
                "var s = Symbol('k'), o = {};\n"
                        + "var key = { [Symbol.toPrimitive]: function () { return s; } };\n"
                        + "o.__defineGetter__(key, function () { return 9; });\n"
                        + "String(o[s])",
                "9");
    }

    @Test
    public void defineGetterSymbolWrapperKey() {
        assertWithAllModes_StrictAndNonStrict_ES6(
                "var s = Symbol('k'), o = {};\n"
                        + "o.__defineGetter__(Object(s), function () { return 9; });\n"
                        + "String(o[s])",
                "9");
    }

    @Test
    public void defineGetterArrayIndex() {
        assertWithAllModes_StrictAndNonStrict_ES6(
                "var a = [1];\n"
                        + "a.__defineGetter__(0, function () { return 9; });\n"
                        + "a[0] + ' ' + Object.keys(a) + ' ' + a.length",
                "9 0 1");
    }

    @Test
    public void defineGetterNonExtensible() {
        assertWithAllModes_StrictAndNonStrict_ES6(
                "try {\n"
                        + "  Object.preventExtensions({}).__defineGetter__('a', function () {});\n"
                        + "  'no error';\n"
                        + "} catch (e) {\n"
                        + "  e.name;\n"
                        + "}",
                "TypeError");
    }

    @Test
    public void defineGetterNonConfigurable() {
        assertWithAllModes_StrictAndNonStrict_ES6(
                "var o = {};\n"
                        + "Object.defineProperty(o, 'a', { value: 1 });\n"
                        + "try {\n"
                        + "  o.__defineGetter__('a', function () {});\n"
                        + "  'no error';\n"
                        + "} catch (e) {\n"
                        + "  e.name;\n"
                        + "}",
                "TypeError");
    }

    @Test
    public void defineGetterProxyReturnsFalse() {
        assertWithAllModes_StrictAndNonStrict_ES6(
                "var p = new Proxy({}, { defineProperty: function () { return false; } });\n"
                        + "try {\n"
                        + "  p.__defineGetter__('a', function () {});\n"
                        + "  'no error';\n"
                        + "} catch (e) {\n"
                        + "  e.name;\n"
                        + "}",
                "TypeError");
    }

    @Test
    public void defineSetterToPrimitiveReturningSymbol() {
        assertWithAllModes_StrictAndNonStrict_ES6(
                "var v, s = Symbol('k'), o = {};\n"
                        + "var key = { [Symbol.toPrimitive]: function () { return s; } };\n"
                        + "o.__defineSetter__(key, function (x) { v = x; });\n"
                        + "o[s] = 3;\n"
                        + "String(v)",
                "3");
    }

    @Test
    public void defineGetterLegacyVersionIgnoresNonExtensible() {
        Utils.assertWithAllModes_1_8(
                "undefined",
                "var o = Object.preventExtensions({});\n"
                        + "o.__defineGetter__('a', function () { return 1; });\n"
                        + "String(o.a)");
    }

    @Test
    public void lookupGetterToPrimitiveReturningSymbol() {
        assertWithAllModes_StrictAndNonStrict_ES6(
                "var s = Symbol('k'), g = function () {}, o = {};\n"
                        + "Object.defineProperty(o, s, { get: g });\n"
                        + "var key = { [Symbol.toPrimitive]: function () { return s; } };\n"
                        + "String(o.__lookupGetter__(key) === g)",
                "true");
    }

    @Test
    public void lookupGetterSymbolKey() {
        assertWithAllModes_StrictAndNonStrict_ES6(
                "var s = Symbol('k'), g = function () {}, o = {};\n"
                        + "Object.defineProperty(o, s, { get: g });\n"
                        + "String(o.__lookupGetter__(s) === g) + ' '"
                        + " + String(o.__lookupGetter__(Object(s)) === g)",
                "true true");
    }

    @Test
    public void lookupSetterToPrimitiveReturningSymbol() {
        assertWithAllModes_StrictAndNonStrict_ES6(
                "var s = Symbol('k'), f = function (v) {}, o = {};\n"
                        + "Object.defineProperty(o, s, { set: f });\n"
                        + "var key = { [Symbol.toPrimitive]: function () { return s; } };\n"
                        + "String(o.__lookupSetter__(key) === f)",
                "true");
    }

    @Test
    public void lookupGetterThisNotObjectCoercible() {
        assertWithAllModes_StrictAndNonStrict_ES6(
                "var n = 0, key = { toString: function () { n++; return 'a'; } };\n"
                        + "var r = [];\n"
                        + "try { Object.prototype.__lookupGetter__.call(undefined, key); }"
                        + " catch (e) { r.push(e.name); }\n"
                        + "try { Object.prototype.__lookupGetter__.call(null, key); }"
                        + " catch (e) { r.push(e.name); }\n"
                        + "r.join(',') + ' ' + n",
                "TypeError,TypeError 0");
    }

    @Test
    public void lookupGetterProxyTrapError() {
        assertWithAllModes_StrictAndNonStrict_ES6(
                "var p = new Proxy({}, { getOwnPropertyDescriptor: function () {"
                        + " throw new RangeError('x'); } });\n"
                        + "try { p.__lookupGetter__('a'); 'no error'; } catch (e) { e.name; }",
                "RangeError");
    }

    @Test
    public void lookupGetterThroughProxyInPrototypeChain() {
        assertWithAllModes_StrictAndNonStrict_ES6(
                "var g = function () {}, target = {};\n"
                        + "Object.defineProperty(target, 'a', { get: g, configurable: true });\n"
                        + "var o = Object.create(new Proxy(target, {}));\n"
                        + "String(o.__lookupGetter__('a') === g)",
                "true");
    }

    @Test
    public void lookupGetterBuiltInAccessor() {
        assertWithAllModes_StrictAndNonStrict_ES6(
                "var d = Object.getOwnPropertyDescriptor(Map.prototype, 'size');\n"
                        + "String(Map.prototype.__lookupGetter__('size') === d.get) + ' '"
                        + " + typeof ({}).__lookupGetter__('__proto__')",
                "true function");
    }

    @Test
    public void lookupGetterOwnDataPropertyStopsLookup() {
        assertWithAllModes_StrictAndNonStrict_ES6(
                "var p = {};\n"
                        + "Object.defineProperty(p, 'a', { get: function () { return 1; } });\n"
                        + "var o = Object.create(p);\n"
                        + "Object.defineProperty(o, 'a', { value: 2 });\n"
                        + "String(o.__lookupGetter__('a'))",
                "undefined");
    }

    @Test
    public void fromEntriesToPrimitiveReturningSymbol() {
        assertWithAllModes_StrictAndNonStrict_ES6(
                "var s = Symbol('k');\n"
                        + "var key = { [Symbol.toPrimitive]: function () { return s; } };\n"
                        + "var o = Object.fromEntries([[key, 1]]);\n"
                        + "String(Object.getOwnPropertySymbols(o)[0] === s) + ' ' + o[s]",
                "true 1");
    }

    @Test
    public void fromEntriesSymbolWrapperKey() {
        assertWithAllModes_StrictAndNonStrict_ES6(
                "var s = Symbol('k');\n"
                        + "var o = Object.fromEntries([[Object(s), 1]]);\n"
                        + "String(Object.getOwnPropertySymbols(o)[0] === s) + ' ' + o[s]"
                        + " + ' ' + Object.keys(o).length",
                "true 1 0");
    }

    @Test
    public void fromEntriesConvertsKeyOnceAfterReadingEntry() {
        assertWithAllModes_StrictAndNonStrict_ES6(
                "var log = [], e = {};\n"
                        + "Object.defineProperty(e, '0', { get: function () { log.push('get0');"
                        + " return { toString: function () { log.push('key'); return 'a'; } }; } });\n"
                        + "Object.defineProperty(e, '1', { get: function () { log.push('get1');"
                        + " return 1; } });\n"
                        + "var o = Object.fromEntries([e]);\n"
                        + "log.join() + ' ' + o.a",
                "get0,get1,key 1");
    }

    @Test
    public void fromEntriesKeyErrorClosesIterator() {
        assertWithAllModes_StrictAndNonStrict_ES6(
                "var closed = false;\n"
                        + "var it = { [Symbol.iterator]: function () { return {\n"
                        + "  next: function () { return { done: false,"
                        + " value: [{ toString: function () { throw new RangeError('x'); } }, 1] }; },\n"
                        + "  return: function () { closed = true; return {}; } }; } };\n"
                        + "var r;\n"
                        + "try { Object.fromEntries(it); r = 'no error'; } catch (e) { r = e.name; }\n"
                        + "r + ' ' + closed",
                "RangeError true");
    }

    @Test
    public void fromEntriesDefinesOwnDataProperties() {
        assertWithAllModes_StrictAndNonStrict_ES6(
                "var called = false;\n"
                        + "Object.defineProperty(Object.prototype, 'zz',"
                        + " { set: function (v) { called = true; }, configurable: true });\n"
                        + "try {\n"
                        + "  var o = Object.fromEntries([['zz', 1], ['__proto__', 2]]);\n"
                        + "  var r = called + ' ' + o.zz + ' '"
                        + " + Object.getOwnPropertyDescriptor(o, '__proto__').value + ' '"
                        + " + (Object.getPrototypeOf(o) === Object.prototype);\n"
                        + "} finally { delete Object.prototype.zz; }\n"
                        + "r",
                "false 1 2 true");
    }

    @Test
    public void groupByToPrimitiveReturningSymbol() {
        assertWithAllModes_StrictAndNonStrict_ES6(
                "var s = Symbol('k');\n"
                        + "var key = { [Symbol.toPrimitive]: function () { return s; } };\n"
                        + "var o = Object.groupBy([1, 2], function () { return key; });\n"
                        + "String(Object.getOwnPropertySymbols(o)[0] === s) + ' ' + o[s]",
                "true 1,2");
    }

    @Test
    public void groupBySymbolWrapperKey() {
        assertWithAllModes_StrictAndNonStrict_ES6(
                "var s = Symbol('k');\n"
                        + "var o = Object.groupBy([1, 2], function (v) { return v === 1 ? Object(s) : s; });\n"
                        + "String(Object.getOwnPropertySymbols(o)[0] === s) + ' ' + o[s]"
                        + " + ' ' + Object.getOwnPropertySymbols(o).length"
                        + " + ' ' + Object.keys(o).length",
                "true 1,2 1 0");
    }

    @Test
    public void groupByPropertiesAreWritable() {
        assertWithAllModes_StrictAndNonStrict_ES6(
                "var d = Object.getOwnPropertyDescriptor("
                        + "Object.groupBy([1], function () { return 'a'; }), 'a');\n"
                        + "[d.writable, d.enumerable, d.configurable].join(' ')",
                "true true true");
    }

    @Test
    public void groupByConvertsKeyOncePerElement() {
        assertWithAllModes_StrictAndNonStrict_ES6(
                "var n = 0, key = { toString: function () { n++; return 'a'; } };\n"
                        + "var o = Object.groupBy([1, 2], function () { return key; });\n"
                        + "n + ' ' + Object.keys(o) + ' ' + o.a",
                "2 a 1,2");
    }

    @Test
    public void groupByKeyErrorClosesIterator() {
        assertWithAllModes_StrictAndNonStrict_ES6(
                "var closed = false;\n"
                        + "var it = { [Symbol.iterator]: function () { return {\n"
                        + "  next: function () { return { done: false, value: 1 }; },\n"
                        + "  return: function () { closed = true; return {}; } }; } };\n"
                        + "var r;\n"
                        + "try {\n"
                        + "  Object.groupBy(it, function () {"
                        + " return { toString: function () { throw new RangeError('x'); } }; });\n"
                        + "  r = 'no error';\n"
                        + "} catch (e) { r = e.name; }\n"
                        + "r + ' ' + closed",
                "RangeError true");
    }

    @Test
    public void issue943Realm() {
        final String script =
                "realm.Object.getOwnPropertyDescriptor(realm.Object, 'getOwnPropertyDescriptor').__proto__ === ({}).__proto__;";

        String[] prefixes = {"", "'use strict;'\n"};
        for (final String prefix : prefixes) {
            Utils.runWithAllModes(
                    cx -> {
                        cx.setLanguageVersion(Context.VERSION_ES6);
                        TopLevel scope = cx.initStandardObjects();

                        TopLevel realm = cx.initStandardObjects();
                        scope.put("realm", scope, realm);

                        Object result = cx.evaluateString(scope, prefix + script, "test", 1, null);
                        assertEquals(Boolean.FALSE, result);
                        return null;
                    });
        }
    }

    private static void assertWithAllModes_StrictAndNonStrict_ES6(
            final String script, final Object expected) {
        String[] prefixes = {"", "'use strict;'\n"};
        for (final String prefix : prefixes) {
            Utils.assertWithAllModes_ES6(expected, prefix + script);
        }
    }

    /**
     * @throws Exception if the test fails
     */
    @Test
    public void definePropertyUsingConsString() throws Exception {
        final String script =
                "  'use strict';\n"
                        + "  var log = '';\n"
                        + "  var f = function () {};\n"
                        + "  var a1='proto';\n"
                        + "  var p = a1 + 'type';\n"
                        + "  log = log + 'before: ' + f.prototype;\n"
                        + "  Object.defineProperty(f, p, {});\n"
                        + "  log = log + ' / after: ' + f.prototype;\n"
                        + "  var p = new f();\n"
                        + "  log = log + ' / ' + (p instanceof f);";

        Utils.runWithAllModes(
                cx -> {
                    cx.setLanguageVersion(Context.VERSION_ES6);
                    TopLevel scope = cx.initStandardObjects();

                    TopLevel realm = cx.initStandardObjects();
                    scope.put("realm", scope, realm);

                    Object result = cx.evaluateString(scope, script, "test", 1, null);
                    assertEquals("before: [object Object] / after: [object Object] / true", result);
                    return null;
                });
    }

    private static final String REDEFINE_INDEX =
            "function redefine(key) {\n"
                    + "  var a = [1];\n"
                    + "  Object.defineProperty(a, key, { value: 2, enumerable: true });\n"
                    + "  return JSON.stringify([a[0], Object.keys(a)]);\n"
                    + "}\n"
                    + "var index = 0;\n";

    @Test
    public void definePropertyIndexUsingStringKey() {
        assertWithAllModes_StrictAndNonStrict_ES6(REDEFINE_INDEX + "redefine('0')", "[2,[\"0\"]]");
    }

    @Test
    public void definePropertyIndexUsingConsString() {
        assertWithAllModes_StrictAndNonStrict_ES6(
                REDEFINE_INDEX + "redefine(index + '')", "[2,[\"0\"]]");
    }

    @Test
    public void definePropertyIndexUsingTemplateLiteral() {
        assertWithAllModes_StrictAndNonStrict_ES6(
                REDEFINE_INDEX + "redefine(`${index}`)", "[2,[\"0\"]]");
    }

    @Test
    public void definePropertyIndexUsingObjectKey() {
        assertWithAllModes_StrictAndNonStrict_ES6(
                REDEFINE_INDEX + "redefine({ toString: function () { return '0'; } })",
                "[2,[\"0\"]]");
    }

    @Test
    public void definePropertyConvertsKeyBeforeReadingDescriptor() {
        assertWithAllModes_StrictAndNonStrict_ES6(
                "var log = [];\n"
                        + "var key = { toString: function () { log.push('key'); return 'k'; } };\n"
                        + "var desc = { get value() { log.push('desc'); return 1; } };\n"
                        + "Object.defineProperty({}, key, desc);\n"
                        + "log.join(',')",
                "key,desc");
    }

    @Test
    public void definePropertyProxyTrapGetsStringKeyConvertedOnce() {
        Utils.assertWithAllModes_ES6(
                "string 1",
                "var calls = 0, types = [];\n"
                        + "var key = { toString: function () { calls++; return 'a'; } };\n"
                        + "var p = new Proxy({}, { defineProperty: function (t, k, d) {\n"
                        + "  types.push(typeof k); return Reflect.defineProperty(t, k, d);\n"
                        + "} });\n"
                        + "Object.defineProperty(p, key, { value: 1 });\n"
                        + "types.join(',') + ' ' + calls");
    }

    @Test
    public void definePropertySymbolKey() {
        assertWithAllModes_StrictAndNonStrict_ES6(
                "var s = Symbol('k'), o = {};\n"
                        + "Object.defineProperty(o, s, { value: 2 });\n"
                        + "Object.getOwnPropertyDescriptor(o, s).value",
                2);
    }

    @Test
    public void definePropertyToPrimitiveReturningSymbol() {
        assertWithAllModes_StrictAndNonStrict_ES6(
                "var s = Symbol('k'), o = {};\n"
                        + "var key = { [Symbol.toPrimitive]: function () { return s; } };\n"
                        + "Object.defineProperty(o, key, { value: 3 });\n"
                        + "Object.getOwnPropertyDescriptor(o, key).value",
                3);
    }

    @Test
    public void definePropertySymbolWrapperKey() {
        assertWithAllModes_StrictAndNonStrict_ES6(
                "var s = Symbol('k'), o = {};\n"
                        + "Object.defineProperty(o, Object(s), { value: 7 });\n"
                        + "o[s] + ' ' + Object.getOwnPropertySymbols(o).length",
                "7 1");
    }

    @Test
    public void getOwnPropertyDescriptorSymbolWrapperKey() {
        assertWithAllModes_StrictAndNonStrict_ES6(
                "var s = Symbol('k'), o = {};\n"
                        + "o[s] = 8;\n"
                        + "String(Object.getOwnPropertyDescriptor(o, Object(s)).value)",
                "8");
    }

    @Test
    public void getOwnPropertyDescriptorIndexUsingConsString() {
        assertWithAllModes_StrictAndNonStrict_ES6(
                "var index = 0;\n"
                        + "JSON.stringify(Object.getOwnPropertyDescriptor([1], index + ''))",
                "{\"value\":1,\"writable\":true,\"enumerable\":true,\"configurable\":true}");
    }

    @Test
    public void symbolInObjectLiteral() {
        final String script = "var s = Symbol('foo'); var o = {[s]: 'bar'}; o[s];";
        assertWithAllModes_StrictAndNonStrict_ES6(script, "bar");
    }

    @Test
    public void addSymbolProperty() {
        final String script = "var s = Symbol('foo'); var o = {}; o[s] = 'bar'; o[s];";
        assertWithAllModes_StrictAndNonStrict_ES6(script, "bar");
    }

    @Test
    public void objectWrapperForSymbolAsKey() {
        final String script =
                "var s = Symbol('foo'); var o = Object(s); var obj = {[o]: 'bar'}; obj[s]";
        assertWithAllModes_StrictAndNonStrict_ES6(script, "bar");
    }

    @Test
    public void objectAssignCopiesSymbols() {
        final String script =
                "var s1 = Symbol('foo');"
                        + "var s2 = Symbol('bar');"
                        + "var source = { [s1]: 'val1', [Object(s2)]: 'val2' };"
                        + "var target = {};"
                        + "Object.assign(target, source);"
                        + "target[s1] + '-' + target[s2];";
        assertWithAllModes_StrictAndNonStrict_ES6(script, "val1-val2");
    }
}
