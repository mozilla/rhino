/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/. */

package org.mozilla.javascript.tests.es6;

import org.junit.jupiter.api.Test;
import org.mozilla.javascript.testutils.Utils;

/**
 * Computed keys in object literals are converted with ToPropertyKey.
 *
 * <p>NewLiteralStorage.pushKey() keeps strings and symbols, converts numbers with toString and all
 * other values (null, undefined, booleans, objects) with ToPropertyKey; the tests cover each of
 * these cases.
 */
public class ComputedPropertyKeyTest {

    // strings

    @Test
    public void stringKey() {
        Utils.assertWithAllModes_ES6(
                "a 1", "var o = { ['a']: 1 };\n" + "Object.keys(o) + ' ' + o.a");
    }

    @Test
    public void concatenatedStringKey() {
        // a concatenation may be a ConsString, not a java.lang.String
        String script =
                "var x = 'b';\n"
                        + "var o = { ['a' + x + x + x]: 1 };\n"
                        + "Object.keys(o) + ' ' + o.abbb";
        Utils.assertWithAllModes_ES6("abbb 1", script);
    }

    @Test
    public void templateStringKey() {
        Utils.assertWithAllModes_ES6("k1", "var x = 1;\n" + "Object.keys({ [`k${x}`]: 1 }).join()");
    }

    // symbols

    @Test
    public void symbolKey() {
        String script =
                "var s = Symbol('s');\n"
                        + "var o = { [s]: 1 };\n"
                        + "o[s] + ' ' + Object.keys(o).length"
                        + " + ' ' + Object.getOwnPropertySymbols(o).length";
        Utils.assertWithAllModes_ES6("1 0 1", script);
    }

    @Test
    public void symbolWrapperKey() {
        String script =
                "var s = Symbol('s');\n"
                        + "var o = { [Object(s)]: 1 };\n"
                        + "'' + o[s] + ' ' + Object.getOwnPropertySymbols(o).length"
                        + " + ' ' + Object.keys(o).length";
        Utils.assertWithAllModes_ES6("1 1 0", script);
    }

    @Test
    public void toPrimitiveReturningSymbol() {
        String script =
                "var s = Symbol('s');\n"
                        + "var k = { [Symbol.toPrimitive]() { return s; } };\n"
                        + "var o = { [k]: 2 };\n"
                        + "'' + o[s] + ' ' + Object.keys(o).length";
        Utils.assertWithAllModes_ES6("2 0", script);
    }

    @Test
    public void symbolWrapperKeyWithSpread() {
        String script =
                "var s = Symbol('s');\n"
                        + "var c = { ...{ [Object(s)]: 1, a: 2 } };\n"
                        + "'' + c[s] + ' ' + c.a + ' ' + Object.keys(c)";
        Utils.assertWithAllModes_ES6("1 2 a", script);
    }

    @Test
    public void symbolWrapperKeyIgnoredByForInAndJson() {
        String script =
                "var s = Symbol('s');\n"
                        + "var o = { [Object(s)]: 1, b: 2 };\n"
                        + "var k = [];\n"
                        + "for (var x in o) k.push(x);\n"
                        + "k.join() + ' ' + JSON.stringify(o)";
        Utils.assertWithAllModes_ES6("b {\"b\":2}", script);
    }

    @Test
    public void symbolWrapperGetterAndMethod() {
        String script =
                "var s = Symbol('s'), t = Symbol('t');\n"
                        + "var o = {\n"
                        + "  get [Object(s)]() { return 2; },\n"
                        + "  [Object(t)]() { return 3; }\n"
                        + "};\n"
                        + "o[s] + ' ' + o[t]()";
        Utils.assertWithAllModes_ES6("2 3", script);
    }

    // numbers

    @Test
    public void integerKeys() {
        Utils.assertWithAllModes_ES6(
                "0,2 a", "var o = { [2]: 'a', [0]: 'b' };\n" + "Object.keys(o) + ' ' + o['2']");
    }

    @Test
    public void numberKeys() {
        Utils.assertWithAllModes_ES6(
                "0,-1,1.5", "Object.keys({ [-1]: 1, [-0]: 2, [1.5]: 3 }).join()");
    }

    @Test
    public void specialNumberKeys() {
        Utils.assertWithAllModes_ES6(
                "NaN,Infinity,-Infinity",
                "Object.keys({ [NaN]: 1, [Infinity]: 2, [-Infinity]: 3 }).join()");
    }

    @Test
    public void largeNumberKeys() {
        // 4294967295 (2^32 - 1) is no array index, so it is ordered like a string key
        Utils.assertWithAllModes_ES6(
                "9007199254740992,1e+21,4294967295",
                "Object.keys({ [Math.pow(2, 53)]: 1, [1e21]: 2, [4294967295]: 3 }).join()");
    }

    @Test
    public void bigIntKey() {
        Utils.assertWithAllModes_ES6(
                "10 1", "var o = { [BigInt(10)]: 1 };\n" + "Object.keys(o) + ' ' + o[10]");
    }

    @Test
    public void numberAndStringAreTheSameKey() {
        Utils.assertWithAllModes_ES6(
                "1 c",
                "var o = { [1]: 'a', ['1']: 'b', 1: 'c' };\n"
                        + "Object.keys(o).length + ' ' + o[1]");
    }

    @Test
    public void numberVariableKeyInFunction() {
        // inside a function the optimizer keeps i in a double register
        String script =
                "function f() {\n"
                        + "  var i = 3;\n"
                        + "  return { [i]: 'a', [i + 1]: 'b' };\n"
                        + "}\n"
                        + "Object.keys(f()).join()";
        Utils.assertWithAllModes_ES6("3,4", script);
    }

    @Test
    public void numberVariableInKeyExpressionInFunction() {
        String script =
                "function f() {\n"
                        + "  var x = 1;\n"
                        + "  return { ['k' + x]: 1, [`t${x}`]: 2 };\n"
                        + "}\n"
                        + "Object.keys(f()).join()";
        Utils.assertWithAllModes_ES6("k1,t1", script);
    }

    // other values: null, undefined, booleans, objects

    @Test
    public void primitiveKeys() {
        String script =
                "var o = { [1.5]: 1, [2]: 2, [true]: 3, [null]: 4, [undefined]: 5, ['x']: 6 };\n"
                        + "Object.keys(o).join()";
        Utils.assertWithAllModes_ES6("2,1.5,true,null,undefined,x", script);
    }

    @Test
    public void objectToString() {
        Utils.assertWithAllModes_ES6(
                "ts",
                "Object.keys({ [{ toString: function() { return 'ts'; },"
                        + " valueOf: function() { return 'vo'; } }]: 1 }).join()");
    }

    @Test
    public void toPrimitiveHintIsString() {
        String script =
                "var hint;\n"
                        + "var k = {};\n"
                        + "k[Symbol.toPrimitive] = function(h) { hint = h; return 3; };\n"
                        + "Object.keys({ [k]: 1 }) + ' ' + hint";
        Utils.assertWithAllModes_ES6("3 string", script);
    }

    @Test
    public void wrapperAndArrayKeys() {
        Utils.assertWithAllModes_ES6(
                "5,w,1,2",
                "Object.keys({ [new String('w')]: 1, [new Number(5)]: 2, [[1, 2]]: 3 }).join()");
    }

    @Test
    public void toStringCalledOnce() {
        String script =
                "var n = 0;\n"
                        + "var k = { toString() { n++; return 'k'; } };\n"
                        + "var o = { [k]: 1 };\n"
                        + "'' + o.k + ' ' + n";
        Utils.assertWithAllModes_ES6("1 1", script);
    }

    @Test
    public void keyIsConvertedBeforeValue() {
        String script =
                "var log = [];\n"
                        + "function key(n) {\n"
                        + "  return { toString: function() { log.push(n); return n; } };\n"
                        + "}\n"
                        + "var o = { [key('a')]: log.push('va'), [key('b')]: log.push('vb') };\n"
                        + "log.join()";
        Utils.assertWithAllModes_ES6("a,va,b,vb", script);
    }

    @Test
    public void toPrimitiveErrorIsThrown() {
        String script =
                "var k = {};\n"
                        + "k[Symbol.toPrimitive] = function() { throw new RangeError('x'); };\n"
                        + "try { ({ [k]: 1 }); 'no error'; } catch (e) { e.name; }";
        Utils.assertWithAllModes_ES6("RangeError", script);
    }

    @Test
    public void toPrimitiveReturningObjectThrows() {
        String script =
                "var k = {};\n"
                        + "k[Symbol.toPrimitive] = function() { return {}; };\n"
                        + "try { ({ [k]: 1 }); 'no error'; } catch (e) { e.name; }";
        Utils.assertWithAllModes_ES6("TypeError", script);
    }

    // spread: the keys from getIds() are Strings and Integers

    @Test
    public void spreadArrayAndString() {
        Utils.assertWithAllModes_ES6(
                "0,1 b|0,1 x",
                "var a = { ...['a', 'b'] }, s = { ...'xy' };\n"
                        + "Object.keys(a) + ' ' + a[1] + '|' + Object.keys(s) + ' ' + s[0]");
    }

    @Test
    public void spreadInFunction() {
        // spread entries are in OBJECT_IDS_PROP and children of the literal
        Utils.assertWithAllModes_ES6(
                "p", "function f() { return Object.keys({ ...{ p: 1 } }).join(); }\n" + "f()");
    }

    @Test
    public void spreadAndNumberVariableKeysInFunction() {
        String script =
                "function f() {\n"
                        + "  var i = 2;\n"
                        + "  return Object.keys({ ...{ p: 1 }, [i]: 'x', ...[i], q: i }).join();\n"
                        + "}\n"
                        + "f()";
        Utils.assertWithAllModes_ES6("0,2,p,q", script);
    }

    @Test
    public void spreadIndexKeysThenComputedKey() {
        Utils.assertWithAllModes_ES6(
                "1,x b",
                "var o = { ...{ 1: 'a' }, [1]: 'b', ['x']: 'c' };\n"
                        + "Object.keys(o) + ' ' + o[1]");
    }
}
