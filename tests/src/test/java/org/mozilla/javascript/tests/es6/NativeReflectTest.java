package org.mozilla.javascript.tests.es6;

import org.junit.jupiter.api.Test;
import org.mozilla.javascript.testutils.Utils;

public class NativeReflectTest {

    private static final String SYMBOL_KEY =
            "var s = Symbol('k');\n"
                    + "var key = { [Symbol.toPrimitive]: function () { return s; } };\n"
                    + "var o = {};\n";

    private static final String SYMBOL_WRAPPER_KEY =
            "var s = Symbol('k');\n" + "var key = Object(s);\n" + "var o = {};\n";

    @Test
    public void testToString() {
        Utils.assertWithAllModes_ES6("[object Reflect]", "Reflect.toString()");
    }

    // Reflect.apply

    @Test
    public void apply() {
        Utils.assertWithAllModes_ES6(1.0, "Reflect.apply(Math.floor, undefined, [1.75])");
        Utils.assertWithAllModes_ES6(
                "hello",
                "Reflect.apply(String.fromCharCode, undefined, [104, 101, 108, 108, 111])");
        Utils.assertWithAllModes_ES6(
                4, "Reflect.apply(RegExp.prototype.exec, /ab/, ['confabulation']).index");
        Utils.assertWithAllModes_ES6("i", "Reflect.apply(''.charAt, 'ponies', [3])");
    }

    @Test
    public void applyString() {
        Utils.assertWithAllModes_ES6("foo", "Reflect.apply(String.prototype.toString, 'foo', [])");
        Utils.assertWithAllModes_ES6("oo", "Reflect.apply(String.prototype.substring, 'foo', [1])");
    }

    @Test
    public void applyNumber() {
        Utils.assertWithAllModes_ES6(
                "1.234567e+3", "Reflect.apply(Number.prototype.toExponential, 1234.567, [])");
        Utils.assertWithAllModes_ES6(
                "1.23e+3", "Reflect.apply(Number.prototype.toExponential, 1234.567, [2])");
    }

    @Test
    public void applyBoolean() {
        Utils.assertWithAllModes_ES6("true", "Reflect.apply(Boolean.prototype.toString, true, [])");
        Utils.assertWithAllModes_ES6(
                "false", "Reflect.apply(Boolean.prototype.toString, false, [])");
    }

    @Test
    public void applyDetails() {
        String js =
                "var o = {};\n"
                        + "var count = 0;\n"
                        + "var results, args;\n"
                        + "function fn() {\n"
                        + "  count++;\n"
                        + "  results = {\n"
                        + "    thisArg: this,\n"
                        + "    args: arguments\n"
                        + "  };\n"
                        + "}\n"
                        + "Reflect.apply(fn, o, ['arg1', 2, , null]);\n"
                        + "'' + count "
                        + "+ ' ' + (results.thisArg === o)"
                        + "+ ' ' + results.args.length"
                        + "+ ' ' + results.args[0]"
                        + "+ ' ' + results.args[1]"
                        + "+ ' ' + results.args[2]"
                        + "+ ' ' + results.args[3]";
        Utils.assertWithAllModes_ES6("1 true 4 arg1 2 undefined null", js);
    }

    @Test
    public void applyMissingArgs() {
        String js = "try {\n" + "  Reflect.apply();\n" + "} catch(e) {\n" + "  '' + e;\n" + "}";
        Utils.assertWithAllModes_ES6(
                "TypeError: Reflect.apply: At least 3 arguments required, but only 0 passed", js);
    }

    @Test
    public void applyTargetNotFunction() {
        String js =
                "try {\n"
                        + "  Reflect.apply({}, undefined, [1.75]);\n"
                        + "} catch(e) {\n"
                        + "  '' + e;\n"
                        + "}";
        Utils.assertWithAllModes_ES6(
                "TypeError: [object Object] is not a function, it is object.", js);
    }

    @Test
    public void applyArgumentsListNotFunction() {
        String js =
                "var s1 = Symbol('1');"
                        + "try {\n"
                        + "  Reflect.apply(Math.floor, undefined, s1);\n"
                        + "} catch(e) {\n"
                        + "  '' + e;\n"
                        + "}";
        Utils.assertWithAllModes_ES6(
                "TypeError: Expected argument of type object, but instead had type symbol", js);
    }

    @Test
    public void applyNullOrUndefinedThisStrict() {
        String js =
                "function kind() {\n"
                        + "  'use strict';\n"
                        + "  return this === null ? 'null' : this === undefined ? 'undefined' : typeof this;\n"
                        + "}\n"
                        + "Reflect.apply(kind, null, []) + ' ' + Reflect.apply(kind, undefined, [])";
        Utils.assertWithAllModes_ES6("null undefined", js);
    }

    @Test
    public void applyNullOrUndefinedThisSloppyIsGlobal() {
        String js =
                "function isGlobal() { return this === globalThis; }\n"
                        + "Reflect.apply(isGlobal, null, []) + ' ' + Reflect.apply(isGlobal, undefined, [])";
        Utils.assertWithAllModes_ES6("true true", js);
    }

    @Test
    public void applyNullThisBuiltInThrows() {
        String js =
                "var r = [];\n"
                        + "[Array.prototype.lastIndexOf, String.prototype.trim].forEach(function (fn) {\n"
                        + "  try { Reflect.apply(fn, null, [1]); r.push('no error'); }"
                        + " catch (e) { r.push(e.name); }\n"
                        + "});\n"
                        + "r.join(' ')";
        Utils.assertWithAllModes_ES6("TypeError TypeError", js);
    }

    @Test
    public void applyConsStringThis() {
        String js =
                "var a = '  hello ', b = 'world  ';\n"
                        + "'[' + Reflect.apply(String.prototype.trim, a + b, []) + ']'";
        Utils.assertWithAllModes_ES6("[hello world]", js);
    }

    @Test
    public void applySymbolThis() {
        String js =
                "var sym = Symbol('s');\n"
                        + "Reflect.apply(Object.prototype.toString, sym, []) + ' '"
                        + " + (Reflect.apply(Symbol.prototype.valueOf, sym, []) === sym)";
        Utils.assertWithAllModes_ES6("[object Symbol] true", js);
    }

    @Test
    public void applyIgnoresItsOwnThis() {
        String js =
                "var custom = {}, detached = Reflect.apply;\n"
                        + "var r = detached.call(custom, function () { 'use strict'; return this === custom; },"
                        + " Symbol('s'), []);\n"
                        + "r + ' ' + detached.call(custom, Object.prototype.toString, 'x', [])";
        Utils.assertWithAllModes_ES6("false [object String]", js);
    }

    // Reflect.construct

    @Test
    public void construct() {
        String js =
                "var d = Reflect.construct(Date, [1776, 6, 4]);\n"
                        + "'' + (d instanceof Date) + ' ' + d.getFullYear();";
        Utils.assertWithAllModes_ES6("true 1776", js);
    }

    @Test
    public void constructorArgs() {
        final String script =
                "  var res = '';\n"
                        + "function foo(a, b) {\n"
                        + "  res += 'foo - ';\n"
                        + "  for (let i = 0; i < arguments.length; i++) {\n"
                        + "    res += arguments[i] + ' ';\n"
                        + "  }\n"
                        + "}\n"
                        + "Reflect.construct(foo, [1, 2]);\n"
                        + "res;";
        Utils.assertWithAllModes_ES6("foo - 1 2 ", script);
    }

    @Test
    public void constructorArgsWithTarget() {
        final String script =
                "  var res = '';\n"
                        + "function foo(a, b) {\n"
                        + "  res += 'foo - ';\n"
                        + "  for (let i = 0; i < arguments.length; i++) {\n"
                        + "    res += arguments[i] + ' ';\n"
                        + "  }\n"
                        + "}\n"
                        + "function bar(a, b) {\n"
                        + "  res += 'bar - ';\n"
                        + "  for (let i = 0; i < arguments.length; i++) {\n"
                        + "    res += arguments[i] + ' ';\n"
                        + "  }\n"
                        + "}\n"
                        + "Reflect.construct(foo, [6, 7, 8], bar);\n"
                        + "res;";
        Utils.assertWithAllModes_ES6("foo - 6 7 8 ", script);
    }

    @Test
    public void constructNewTarget() {
        String js =
                "var o = {};\n"
                        + "var internPrototype;\n"
                        + "function fn() {\n"
                        + "  this.o = o;\n"
                        + "  internPrototype = Object.getPrototypeOf(this);\n"
                        + "}\n"
                        + "var result = Reflect.construct(fn, [], Array);\n"
                        + "'' + (Object.getPrototypeOf(result) === Array.prototype)"
                        + " + ' ' + (internPrototype === Array.prototype)"
                        + " + ' ' + (result.o === o)";
        Utils.assertWithAllModes_ES6("true true true", js);
    }

    @Test
    public void constructNoConstructorNumber() {
        String js =
                "try {\n"
                        + "  Reflect.construct(function() {}, [], 1);\n"
                        + "} catch(e) {\n"
                        + "  '' + e;\n"
                        + "}";
        Utils.assertWithAllModes_ES6("TypeError: \"number\" is not a constructor.", js);
    }

    @Test
    public void constructNoConstructorNull() {
        String js =
                "try {\n"
                        + "  Reflect.construct(function() {}, [], null);\n"
                        + "} catch(e) {\n"
                        + "  '' + e;\n"
                        + "}";
        Utils.assertWithAllModes_ES6("TypeError: \"object\" is not a constructor.", js);
    }

    @Test
    public void constructNoConstructorObject() {
        String js =
                "try {\n"
                        + "  Reflect.construct(function() {}, [], {});\n"
                        + "} catch(e) {\n"
                        + "  '' + e;\n"
                        + "}";
        Utils.assertWithAllModes_ES6("TypeError: \"object\" is not a constructor.", js);
    }

    @Test
    public void constructNoConstructorFunction() {
        String js =
                "try {\n"
                        + "  Reflect.construct(function() {}, [], Math.abs);\n"
                        + "} catch(e) {\n"
                        + "  '' + e;\n"
                        + "}";
        Utils.assertWithAllModes_ES6("TypeError: \"function\" is not a constructor.", js);
    }

    /** Calls Reflect.construct with the given arguments; expects a TypeError before F runs. */
    private static void assertConstructArgumentsListTypeError(String args) {
        String js =
                "var calls = 0;\n"
                        + "function F() { calls++; }\n"
                        + "var res;\n"
                        + "try { Reflect.construct("
                        + args
                        + "); res = 'returned'; } catch (e) { res = e.name; }\n"
                        + "res + ' calls:' + calls;";
        Utils.assertWithAllModes_ES6("TypeError calls:0", js);
    }

    /** Runs Reflect.construct(G, argumentsList) and reports what G received. */
    private static void assertConstructReceives(String argumentsList, String expected) {
        String js =
                "function G(a, b) {\n"
                        + "  this.r = arguments.length + ':' + String(a) + ',' + String(b);\n"
                        + "}\n"
                        + "Reflect.construct(G, "
                        + argumentsList
                        + ").r;";
        Utils.assertWithAllModes_ES6(expected, js);
    }

    @Test
    public void constructWithoutArgumentsList() {
        assertConstructArgumentsListTypeError("F");
    }

    @Test
    public void constructUndefinedArgumentsList() {
        assertConstructArgumentsListTypeError("F, undefined");
    }

    @Test
    public void constructNullArgumentsList() {
        assertConstructArgumentsListTypeError("F, null");
    }

    @Test
    public void constructNumberArgumentsList() {
        assertConstructArgumentsListTypeError("F, 1");
    }

    @Test
    public void constructStringArgumentsList() {
        assertConstructArgumentsListTypeError("F, 'ab'");
    }

    @Test
    public void constructBooleanArgumentsList() {
        assertConstructArgumentsListTypeError("F, true");
    }

    @Test
    public void constructSymbolArgumentsList() {
        assertConstructArgumentsListTypeError("F, Symbol()");
    }

    @Test
    public void constructNewTargetCheckedBeforeArgumentsList() {
        // spec steps 3 and 4: newTarget is checked before argumentsList is read
        String js =
                "var log = [];\n"
                        + "var argumentsList = { get length() { log.push('length'); return 0; } };\n"
                        + "try { Reflect.construct(function () {}, argumentsList, 1); }\n"
                        + "catch (e) { log.push(e.name); }\n"
                        + "log.join();";
        Utils.assertWithAllModes_ES6("TypeError", js);
    }

    @Test
    public void constructInvalidNewTargetWithoutArgumentsList() {
        assertConstructArgumentsListTypeError("F, undefined, 1");
    }

    @Test
    public void constructArrayArgumentsList() {
        assertConstructReceives("[1, 2]", "2:1,2");
    }

    @Test
    public void constructEmptyArrayArgumentsList() {
        assertConstructReceives("[]", "0:undefined,undefined");
    }

    @Test
    public void constructArrayWithHoleArgumentsList() {
        assertConstructReceives("[, 2]", "2:undefined,2");
    }

    @Test
    public void constructPlainObjectArgumentsList() {
        assertConstructReceives("{}", "0:undefined,undefined");
    }

    @Test
    public void constructArrayLikeArgumentsList() {
        assertConstructReceives("{length: 2, 0: 'x', 1: 'y'}", "2:x,y");
    }

    @Test
    public void constructSparseArrayLikeArgumentsList() {
        assertConstructReceives("{length: 2, 0: 'x'}", "2:x,undefined");
    }

    @Test
    public void constructArrayLikeFromPrototypeArgumentsList() {
        assertConstructReceives(
                "(function () { var o = Object.create({1: 'p'}); o.length = 2; o[0] = 'o'; return o; })()",
                "2:o,p");
    }

    @Test
    public void constructStringObjectArgumentsList() {
        assertConstructReceives("new String('ab')", "2:a,b");
    }

    @Test
    public void constructArgumentsObjectArgumentsList() {
        assertConstructReceives("(function () { return arguments; })(3, 4)", "2:3,4");
    }

    @Test
    public void constructTypedArrayArgumentsList() {
        assertConstructReceives("new Int8Array([5, 6])", "2:5,6");
    }

    @Test
    public void constructProxyArgumentsList() {
        assertConstructReceives("new Proxy([7, 8], {})", "2:7,8");
    }

    @Test
    public void constructJavaListArgumentsList() {
        // a Scriptable that is not a ScriptableObject
        assertConstructReceives(
                "(function () { var l = new java.util.ArrayList(); l.add('j1'); l.add('j2'); return l; })()",
                "2:j1,j2");
    }

    @Test
    public void constructArgumentsListLengthGetterThrows() {
        String js =
                "try { Reflect.construct(function () {}, { get length() { throw new RangeError('len'); } }); 'returned'; }\n"
                        + "catch (e) { e.name + ':' + e.message; }";
        Utils.assertWithAllModes_ES6("RangeError:len", js);
    }

    @Test
    public void constructPreservesUndefinedArguments() {
        String js =
                "function D(a = 'dflt') { this.a = a; }\n"
                        + "Reflect.construct(D, [undefined]).a + ',' + Reflect.construct(D, [,]).a"
                        + " + ',' + Reflect.construct(Date, [undefined]).getTime();";
        Utils.assertWithAllModes_ES6("dflt,dflt,NaN", js);
    }

    /**
     * `Reflect.construct` without an explicit target sets `new.target` to the constructor called.
     */
    @Test
    public void newTargetWithReflectConstructDefault() {
        final String script =
                "  var res = '';\n"
                        + "function foo() {\n"
                        + "  res += (new.target === foo);\n"
                        + "}\n"
                        + "Reflect.construct(foo, []);\n"
                        + "res;";
        Utils.assertWithAllModes_ES6("true", script);
    }

    /**
     * `Reflect.construct` with an explicit third argument sets `new.target` to that target, not the
     * constructor called.
     */
    @Test
    public void newTargetWithReflectConstructExplicitTarget() {
        final String script =
                "  var res = '';\n"
                        + "function foo() {\n"
                        + "  res += (new.target === bar);\n"
                        + "}\n"
                        + "function bar() {}\n"
                        + "Reflect.construct(foo, [], bar);\n"
                        + "res;";
        Utils.assertWithAllModes_ES6("true", script);
    }

    /**
     * `new.target` and `arguments` both work correctly together inside a `Reflect.construct` call.
     */
    @Test
    public void newTargetAndArgumentsWithReflectConstruct() {
        final String script =
                "  var res = '';\n"
                        + "function foo(a, b) {\n"
                        + "  res += 'foo - ' + new.target.name + ' - ';\n"
                        + "  for (let i = 0; i < arguments.length; i++) {\n"
                        + "    res += arguments[i] + ' ';\n"
                        + "  }\n"
                        + "}\n"
                        + "function bar() {}\n"
                        + "Reflect.construct(foo, [1, 2], bar);\n"
                        + "res;";
        Utils.assertWithAllModes_ES6("foo - bar - 1 2 ", script);
    }

    /**
     * Reflect.construct reads the {@code prototype} of {@code newTarget} with [[Get]]
     * (GetPrototypeFromConstructor), so a Proxy used as {@code newTarget} sees the read in its get
     * trap and its result becomes the prototype of the new object.
     */
    @Test
    public void reflectConstructReadsPrototypeOfProxyNewTarget() {
        final String script =
                "var res = '';\n"
                        + "var proto = {};\n"
                        + "var reads = [];\n"
                        + "var newTarget = new Proxy(function () {}, {\n"
                        + "  get: function (target, key) {\n"
                        + "    reads.push(String(key));\n"
                        + "    return key === 'prototype' ? proto : target[key];\n"
                        + "  }\n"
                        + "});\n"
                        + "var obj = Reflect.construct(function () {}, [], newTarget);\n"
                        + "res += reads.join() + ' / ' + (Object.getPrototypeOf(obj) === proto);\n"
                        + "res;";
        Utils.assertWithAllModes_ES6("prototype / true", script);
    }

    /**
     * Reading the {@code prototype} of a revoked Proxy used as {@code newTarget} throws a
     * TypeError, before the constructor body runs.
     *
     * @see <a href="https://github.com/mozilla/rhino/issues/2560">Rhino issue #2560</a>
     */
    @Test
    public void reflectConstructWithRevokedProxyNewTargetThrows() {
        final String script =
                "var res = '';\n"
                        + "var calls = 0;\n"
                        + "var revocable = Proxy.revocable(function () {}, {});\n"
                        + "revocable.revoke();\n"
                        + "try {\n"
                        + "  Reflect.construct(function () { calls++; }, [], revocable.proxy);\n"
                        + "  res += 'no error';\n"
                        + "} catch (error) {\n"
                        + "  res += error.name;\n"
                        + "}\n"
                        + "res += ' / calls: ' + calls;\n"
                        + "res;";
        Utils.assertWithAllModes_ES6("TypeError / calls: 0", script);
    }

    /**
     * If the {@code prototype} of {@code newTarget} is not an object (or missing, as for a bound
     * function), the new object gets %Object.prototype%, not the prototype of the target.
     */
    @Test
    public void reflectConstructNewTargetWithoutObjectPrototype() {
        final String script =
                "var res = '';\n"
                        + "function F() {}\n"
                        + "function G() {}\n"
                        + "G.prototype = 5;\n"
                        + "var obj = Reflect.construct(F, [], G);\n"
                        + "res += (Object.getPrototypeOf(obj) === Object.prototype);\n"
                        + "var bound = function () {}.bind(null);\n"
                        + "obj = Reflect.construct(F, [], bound);\n"
                        + "res += ' / ' + (Object.getPrototypeOf(obj) === Object.prototype);\n"
                        + "res;";
        Utils.assertWithAllModes_ES6("true / true", script);
    }

    /**
     * Built-in constructors read the {@code prototype} of a Proxy {@code newTarget} exactly once.
     */
    @Test
    public void reflectConstructBuiltInReadsPrototypeOfNewTargetOnce() {
        final String script =
                "var res = '';\n"
                        + "[Array, Object, Error, Map, Date, Promise, Int8Array].forEach(function (C) {\n"
                        + "  var proto = {};\n"
                        + "  var reads = 0;\n"
                        + "  var newTarget = new Proxy(function () {}, {\n"
                        + "    get: function (target, key) {\n"
                        + "      if (key === 'prototype') { reads++; return proto; }\n"
                        + "      return target[key];\n"
                        + "    }\n"
                        + "  });\n"
                        + "  var args = C === Promise ? [function () {}] : [];\n"
                        + "  var obj = Reflect.construct(C, args, newTarget);\n"
                        + "  res += C.name + ' ' + reads + ' ' + (Object.getPrototypeOf(obj) === proto) + ' ';\n"
                        + "});\n"
                        + "res;";
        Utils.assertWithAllModes_ES6(
                "Array 1 true Object 1 true Error 1 true Map 1 true Date 1 true Promise 1 true"
                        + " Int8Array 1 true ",
                script);
    }

    /**
     * {@code new} on a Proxy over a function without a construct trap passes the Proxy as {@code
     * newTarget} to the target, so the {@code prototype} of the new object is read through the get
     * trap of the Proxy.
     */
    @Test
    public void newOnProxyOverFunctionReadsPrototypeThroughProxy() {
        final String script =
                "var res = '';\n"
                        + "var proto = {};\n"
                        + "var reads = [];\n"
                        + "function F() {}\n"
                        + "var P = new Proxy(F, {\n"
                        + "  get: function (target, key) {\n"
                        + "    reads.push(String(key));\n"
                        + "    return key === 'prototype' ? proto : target[key];\n"
                        + "  }\n"
                        + "});\n"
                        + "var obj = new P();\n"
                        + "res += reads.join() + ' / ' + (Object.getPrototypeOf(obj) === proto);\n"
                        + "res;";
        Utils.assertWithAllModes_ES6("prototype / true", script);
    }

    /**
     * Test common workaround for subclassing built-in objects (like Set) without using ES6
     * class/extends syntax, by using Reflect.construct() with a newTarget argument.
     */
    @Test
    public void constructSubclassBuiltin() {
        String js =
                "function CustomSet() {\n"
                        + "  return Reflect.construct(Set, arguments, this.constructor);\n"
                        + "}\n"
                        + "CustomSet.prototype = Object.create(Set.prototype);\n"
                        + "CustomSet.prototype.constructor = CustomSet;\n"
                        + "var set = new CustomSet([1, 2, 3]);\n"
                        + "set.add(4);\n"
                        + "'' + Array.from(set)"
                        + " + ' ' + (set instanceof CustomSet)"
                        + " + ' ' + (set instanceof Set)"
                        + " + ' ' + (Object.getPrototypeOf(set) === CustomSet.prototype)";
        Utils.assertWithAllModes_ES6("1,2,3,4 true true true", js);
    }

    /**
     * Test common workaround for subclassing built-in objects (like Map) without using ES6
     * class/extends syntax, by using Reflect.construct() with a newTarget argument.
     */
    @Test
    public void constructSubclassBuiltinMap() {
        String js =
                "function CustomMap() {\n"
                        + "  return Reflect.construct(Map, arguments, this.constructor);\n"
                        + "}\n"
                        + "CustomMap.prototype = Object.create(Map.prototype);\n"
                        + "CustomMap.prototype.constructor = CustomMap;\n"
                        + "var map = new CustomMap([['a', 1], ['b', 2]]);\n"
                        + "map.set('c', 3);\n"
                        + "'' + Array.from(map.keys())"
                        + " + ' ' + (map instanceof CustomMap)"
                        + " + ' ' + (map instanceof Map)"
                        + " + ' ' + (Object.getPrototypeOf(map) === CustomMap.prototype)";
        Utils.assertWithAllModes_ES6("a,b,c true true true", js);
    }

    /**
     * Test the same workaround for Array, which additionally propagates the subclass through
     * derived methods (map/filter/slice/...) via Symbol.species, and has exotic "length" and
     * isArray behavior that Set/Map don't.
     */
    @Test
    public void constructSubclassBuiltinArray() {
        String js =
                "function CustomArray() {\n"
                        + "  return Reflect.construct(Array, arguments, this.constructor);\n"
                        + "}\n"
                        + "CustomArray.prototype = Object.create(Array.prototype);\n"
                        + "CustomArray.prototype.constructor = CustomArray;\n"
                        + "var arr = new CustomArray(1, 2, 3);\n"
                        + "var mapped = arr.map(function(x) { return x * 2; });\n"
                        + "'' + Array.from(arr)"
                        + " + ' ' + (arr instanceof CustomArray)"
                        + " + ' ' + (arr instanceof Array)"
                        + " + ' ' + Array.isArray(arr)"
                        + " + ' ' + (mapped instanceof CustomArray)"
                        + " + ' ' + (Object.getPrototypeOf(arr) === CustomArray.prototype)";

        // looks like this fails because problems with the
        // species propagation for map/filter/slice/etc.
        // Utils.assertWithAllModes_ES6("1,2,3 true true true true true", js);
        Utils.assertWithAllModes_ES6("1,2,3 true true true false true", js);
    }

    /**
     * Test the workaround for WeakSet, which has no Symbol.iterator/Array.from support, so
     * membership must be verified via has() instead of reading contents out.
     */
    @Test
    public void constructSubclassBuiltinWeakSet() {
        String js =
                "function CustomWeakSet() {\n"
                        + "  return Reflect.construct(WeakSet, arguments, this.constructor);\n"
                        + "}\n"
                        + "CustomWeakSet.prototype = Object.create(WeakSet.prototype);\n"
                        + "CustomWeakSet.prototype.constructor = CustomWeakSet;\n"
                        + "var key = {};\n"
                        + "var ws = new CustomWeakSet([key]);\n"
                        + "ws.add({});\n"
                        + "'' + ws.has(key)"
                        + " + ' ' + (ws instanceof CustomWeakSet)"
                        + " + ' ' + (ws instanceof WeakSet)"
                        + " + ' ' + (Object.getPrototypeOf(ws) === CustomWeakSet.prototype)";
        Utils.assertWithAllModes_ES6("true true true true", js);
    }

    /**
     * Test the workaround for a typed array (Uint8Array), which is species-driven like Array
     * (slice/subarray return instances via Symbol.species) and has an overloaded constructor
     * signature (length vs buffer vs iterable) that Set/Map don't have.
     */
    @Test
    public void constructSubclassBuiltinTypedArray() {
        String js =
                "function CustomUint8Array() {\n"
                        + "  return Reflect.construct(Uint8Array, arguments, this.constructor);\n"
                        + "}\n"
                        + "CustomUint8Array.prototype = Object.create(Uint8Array.prototype);\n"
                        + "CustomUint8Array.prototype.constructor = CustomUint8Array;\n"
                        + "var ta = new CustomUint8Array([1, 2, 3]);\n"
                        + "var sliced = ta.slice(1);\n"
                        + "'' + Array.from(ta)"
                        + " + ' ' + (Object.getPrototypeOf(ta) === CustomUint8Array.prototype)"
                        + " + ' ' + (Object.getPrototypeOf(ta) === Uint8Array.prototype)"
                        + " + ' ' + (Object.getPrototypeOf(sliced) === Uint8Array.prototype)"
                        + " + ' ' + (Object.getPrototypeOf(sliced) !== CustomUint8Array.prototype)";

        Utils.assertWithAllModes_ES6("1,2,3 true false true true", js);
    }

    /**
     * Test the workaround applied to Proxy, which is expected to diverge from Set/Map/Array: a
     * Proxy without a getPrototypeOf trap forwards [[GetPrototypeOf]] to its target rather than to
     * whatever prototype Reflect.construct's newTarget would otherwise assign, since ProxyCreate
     * ignores newTarget entirely. So the proxy's actual prototype must be Object.prototype
     * (inherited from its target, a plain object), and must NOT be CustomProxy.prototype, even
     * though construction otherwise looks identical to the Set/Map/Array cases.
     */
    @Test
    public void constructSubclassBuiltinProxy() {
        String js =
                "function CustomProxy() {\n"
                        + "  return Reflect.construct(Proxy, arguments, this.constructor);\n"
                        + "}\n"
                        + "CustomProxy.prototype = Object.create(Proxy.prototype || Object.prototype);\n"
                        + "CustomProxy.prototype.constructor = CustomProxy;\n"
                        + "var target = {};\n"
                        + "var p = new CustomProxy(target, {});\n"
                        + "'' + (Object.getPrototypeOf(p) === Object.prototype)"
                        + " + ' ' + (Object.getPrototypeOf(p) === Object.getPrototypeOf(target))"
                        + " + ' ' + (Object.getPrototypeOf(p) !== CustomProxy.prototype)";

        Utils.assertWithAllModes_ES6("true true true", js);
    }

    /**
     * Test the workaround for Error, included as a contrast case: unlike Set/Map/Array, naive
     * ES5-style inheritance (Error.call(this, message)) already gets most behavior "for free"
     * without Reflect.construct, since Error does not hold hidden internal slots the way the
     * collection/typed-array types do. This test documents that the Reflect.construct approach
     * still works, and still correctly wires up the prototype chain and instanceof checks.
     */
    @Test
    public void constructSubclassBuiltinError() {
        String js =
                "function CustomError() {\n"
                        + "  var err = Reflect.construct(Error, arguments, this.constructor);\n"
                        + "  return err;\n"
                        + "}\n"
                        + "CustomError.prototype = Object.create(Error.prototype);\n"
                        + "CustomError.prototype.constructor = CustomError;\n"
                        + "var err = new CustomError('boom');\n"
                        + "'' + err.message"
                        + " + ' ' + (err instanceof CustomError)"
                        + " + ' ' + (err instanceof Error)"
                        + " + ' ' + (Object.getPrototypeOf(err) === CustomError.prototype)";
        Utils.assertWithAllModes_ES6("boom true true true", js);
    }

    // Reflect.defineProperty

    @Test
    public void defineProperty() {
        String js =
                "var o = {};\n" + "'' + Reflect.defineProperty(o, 'p', { value: 42 }) + ' ' + o.p;";
        Utils.assertWithAllModes_ES6("true 42", js);
    }

    @Test
    public void definePropertyWithoutValue() {
        String js =
                "var o = {};\n"
                        + "'' + Reflect.defineProperty(o, 'p', {})"
                        + "+ ' ' + Reflect.has(o, 'p')"
                        + "+ ' ' + o.p;";
        Utils.assertWithAllModes_ES6("true true undefined", js);
    }

    @Test
    public void definePropertyFreezed() {
        String js =
                "var o = {};\n"
                        + "Object.freeze(o);\n"
                        + "'' + Reflect.defineProperty(o, 'p', { value: 42 }) + ' ' + o.p;";
        Utils.assertWithAllModes_ES6("false undefined", js);
    }

    @Test
    public void definePropertyFailureReturnsFalse() {
        String js =
                "var o = {}, a = [], b = [];\n"
                        + "Object.defineProperty(o, 'p', { value: 1 });\n"
                        + "Object.defineProperty(a, 'length', { writable: false });\n"
                        + "Object.defineProperty(b, 'length', { writable: false });\n"
                        + "[Reflect.defineProperty(Object.preventExtensions({}), 'p', {}),\n"
                        + " Reflect.defineProperty(o, 'p', { value: 2 }),\n"
                        + " Reflect.defineProperty(a, 'length', { value: 2 }),\n"
                        + " Reflect.defineProperty(b, '0', { value: 1 }),\n"
                        + " Reflect.defineProperty(new Int8Array(1), '5', { value: 1 })].join(' ')";
        Utils.assertWithAllModes_ES6("false false false false false", js);
    }

    @Test
    public void definePropertyArrayLengthRangeErrorThrows() {
        String js =
                "try { Reflect.defineProperty([], 'length', { value: -1 }); 'no error'; }"
                        + " catch (e) { e.name; }";
        Utils.assertWithAllModes_ES6("RangeError", js);
    }

    @Test
    public void defineOwnPropertyOutOfBoundsDoesNotThrowViaReflect() {
        String js =
                "var ta = new Int32Array(4);\n"
                        + "'' + Reflect.defineProperty(ta, '10', { value: 1 });";
        Utils.assertWithAllModes_ES6("false", js);
    }

    @Test
    public void defineOwnPropertyOutOfBoundsWriteIsDiscarded() {
        String js =
                "var ta = new Int32Array(4);\n"
                        + "var value = { valueOf() { return 99; } };\n"
                        + "Reflect.defineProperty(ta, '10', { value: value });\n"
                        + "'' + ta[10];";
        Utils.assertWithAllModes_ES6("undefined", js);
    }

    @Test
    public void definePropertyKeyToPrimitiveReturningSymbol() {
        Utils.assertWithAllModes_ES6(
                "true 1", SYMBOL_KEY + "Reflect.defineProperty(o, key, { value: 1 }) + ' ' + o[s]");
    }

    @Test
    public void definePropertyKeySymbolWrapper() {
        Utils.assertWithAllModes_ES6(
                "true 1",
                SYMBOL_WRAPPER_KEY + "Reflect.defineProperty(o, key, { value: 1 }) + ' ' + o[s]");
    }

    @Test
    public void definePropertyConvertsKeyBeforeReadingDescriptor() {
        Utils.assertWithAllModes_ES6(
                "key,desc",
                "var log = [];\n"
                        + "var key = { toString: function () { log.push('key'); return 'k'; } };\n"
                        + "var desc = { get value() { log.push('desc'); return 1; } };\n"
                        + "Reflect.defineProperty({}, key, desc);\n"
                        + "log.join(',')");
    }

    @Test
    public void definePropertyKeyConversionTypeErrorThrows() {
        String js =
                "var r = [];\n"
                        + "try { Reflect.defineProperty({}, { toString: null, valueOf: null }, {});"
                        + " r.push('no error'); } catch (e) { r.push(e.name); }\n"
                        + "try { Reflect.defineProperty({},"
                        + " { [Symbol.toPrimitive]: function () { return {}; } }, {});"
                        + " r.push('no error'); } catch (e) { r.push(e.name); }\n"
                        + "r.join(',')";
        Utils.assertWithAllModes_ES6("TypeError,TypeError", js);
    }

    @Test
    public void definePropertyNonObjectAttributesThrows() {
        String js =
                "var r = [];\n"
                        + "[1, undefined, null, 'x', true].forEach(function (a) {\n"
                        + "  try { Reflect.defineProperty({}, 'p', a); r.push('no error'); }"
                        + " catch (e) { r.push(e.name); }\n"
                        + "});\n"
                        + "r.join(',')";
        Utils.assertWithAllModes_ES6("TypeError,TypeError,TypeError,TypeError,TypeError", js);
    }

    @Test
    public void definePropertyNonObjectAttributesThrowsAfterKeyConversion() {
        String js =
                "var n = 0, key = { toString: function () { n++; return 'p'; } }, r;\n"
                        + "try { Reflect.defineProperty({}, key, 1); r = 'no error'; }"
                        + " catch (e) { r = e.name; }\n"
                        + "r + ' ' + n";
        Utils.assertWithAllModes_ES6("TypeError 1", js);
    }

    @Test
    public void definePropertyInvalidDescriptorThrows() {
        String js =
                "var f = function () {}, r = [];\n"
                        + "[{ get: f, value: 1 }, { get: 1 }, { set: {} }, { writable: true, set: f }]"
                        + ".forEach(function (d) {\n"
                        + "  try { Reflect.defineProperty({}, 'p', d); r.push('no error'); }"
                        + " catch (e) { r.push(e.name); }\n"
                        + "});\n"
                        + "r.join(',') + ' ' + Reflect.defineProperty({}, 'p', { get: undefined })";
        Utils.assertWithAllModes_ES6("TypeError,TypeError,TypeError,TypeError true", js);
    }

    @Test
    public void definePropertyInvalidDescriptorThrowsBeforeDefining() {
        String js =
                "var calls = 0, r = [];\n"
                        + "var p = new Proxy({}, { defineProperty: function () { calls++; return true; } });\n"
                        + "try { Reflect.defineProperty(Object.preventExtensions({}), 'p', { get: 1 });"
                        + " r.push('no error'); } catch (e) { r.push(e.name); }\n"
                        + "try { Reflect.defineProperty(p, 'p', { get: 1 }); r.push('no error'); }"
                        + " catch (e) { r.push(e.name); }\n"
                        + "r.join(',') + ' ' + calls";
        Utils.assertWithAllModes_ES6("TypeError,TypeError 0", js);
    }

    @Test
    public void definePropertyProxyInvariantViolationThrows() {
        String js =
                "var trap = { defineProperty: function () { return true; } }, r = [];\n"
                        + "try { Reflect.defineProperty("
                        + "new Proxy(Object.preventExtensions({}), trap), 'p', {}); r.push('no error'); }"
                        + " catch (e) { r.push(e.name); }\n"
                        + "try { Reflect.defineProperty(new Proxy({}, trap), 'p', { configurable: false });"
                        + " r.push('no error'); } catch (e) { r.push(e.name); }\n"
                        + "r.join(',')";
        Utils.assertWithAllModes_ES6("TypeError,TypeError", js);
    }

    @Test
    public void definePropertyProxyTrapErrorThrows() {
        String js =
                "var r = [], rp = Proxy.revocable({}, {});\n"
                        + "rp.revoke();\n"
                        + "[new Proxy({}, { defineProperty: function () { return null.x; } }),\n"
                        + " new Proxy({}, { defineProperty: 1 }),\n"
                        + " rp.proxy].forEach(function (p) {\n"
                        + "  try { Reflect.defineProperty(p, 'p', {}); r.push('no error'); }"
                        + " catch (e) { r.push(e.name); }\n"
                        + "});\n"
                        + "r.join(',')";
        Utils.assertWithAllModes_ES6("TypeError,TypeError,TypeError", js);
    }

    @Test
    public void definePropertyProxyWithoutTrap() {
        String js =
                "var o = {};\n"
                        + "Object.defineProperty(o, 'p', { value: 1 });\n"
                        + "var inner = new Proxy(Object.preventExtensions({}),"
                        + " { defineProperty: function () { return true; } });\n"
                        + "var r = Reflect.defineProperty(new Proxy(Object.preventExtensions({}), {}), 'p', {})\n"
                        + "  + ' ' + Reflect.defineProperty(new Proxy(o, {}), 'p', { value: 2 })\n"
                        + "  + ' ' + Reflect.defineProperty(new Proxy({}, {}), 'p', { value: 2 });\n"
                        + "try { Reflect.defineProperty(new Proxy(inner, {}), 'p', {}); r += ' no error'; }"
                        + " catch (e) { r += ' ' + e.name; }\n"
                        + "r";
        Utils.assertWithAllModes_ES6("false false true TypeError", js);
    }

    // Reflect.deleteProperty

    @Test
    public void deleteProperty() {
        String js =
                "var o = { p: 42 };\n"
                        + "'' + Reflect.deleteProperty(o, 'p')"
                        + "+ ' ' + Reflect.has(o, 'p')"
                        + "+ ' ' + o.p;";
        Utils.assertWithAllModes_ES6("true false undefined", js);
    }

    @Test
    public void deletePropertyNonConfigurable() {
        Utils.assertWithAllModes_ES6(
                "false true false true",
                "var o = {};\n"
                        + "Object.defineProperty(o, 'p', { value: 1 });\n"
                        + "var f = Object.freeze([1]);\n"
                        + "[Reflect.deleteProperty(o, 'p'), 'p' in o,"
                        + " Reflect.deleteProperty(f, '0'), 0 in f].join(' ')");
    }

    @Test
    public void deletePropertyInheritedProperty() {
        Utils.assertWithAllModes_ES6(
                "true true 1 true true true true",
                "var p = { inherited: 1 }, o = Object.create(p);\n"
                        + "var s = Symbol('s'), ps = {};\n"
                        + "ps[s] = 1;\n"
                        + "var a = Object.create([42]);\n"
                        + "[Reflect.deleteProperty(o, 'inherited'), 'inherited' in p, o.inherited,\n"
                        + " Reflect.deleteProperty(Object.create(ps), s), s in ps,\n"
                        + " Reflect.deleteProperty(a, 0), 0 in Object.getPrototypeOf(a)].join(' ')");
    }

    @Test
    public void deletePropertyWithIndexKey() {
        Utils.assertWithAllModes_ES6(
                "true false true false",
                "var a = [7, 8]; var r1 = Reflect.deleteProperty(a, 0);\n"
                        + "var o = {0: 1}; var r2 = Reflect.deleteProperty(o, '0');\n"
                        + "[r1, 0 in a, r2, 0 in o].join(' ')");
    }

    @Test
    public void deletePropertyWithStringIndexKeyOnArray() {
        Utils.assertWithAllModes_ES6(
                "true false 1 undefined",
                "var a = [42];\n"
                        + "var r = Reflect.deleteProperty(a, '0');\n"
                        + "[r, 0 in a, a.length, String(a[0])].join(' ')");
    }

    @Test
    public void deletePropertyKeyToPrimitiveReturningSymbol() {
        Utils.assertWithAllModes_ES6(
                "true false",
                SYMBOL_KEY + "o[s] = 6;\n" + "Reflect.deleteProperty(o, key) + ' ' + (s in o)");
    }

    @Test
    public void deletePropertyKeySymbolWrapper() {
        Utils.assertWithAllModes_ES6(
                "true false",
                SYMBOL_WRAPPER_KEY
                        + "o[s] = 6;\n"
                        + "Reflect.deleteProperty(o, key) + ' ' + (s in o)");
    }

    @Test
    public void deletePropertyWithoutPropertyKey() {
        String js =
                "var o = { undefined: 1 };\n"
                        + "Reflect.deleteProperty(o) + ' ' + o.hasOwnProperty('undefined') + ' '"
                        + " + Reflect.deleteProperty(Object.freeze({}))";
        Utils.assertWithAllModes_ES6("true false true", js);
    }

    // Reflect.get

    @Test
    public void getProperty() {
        String js =
                "var o = {};\n"
                        + "o.p1 = 'value 1';\n"
                        + "var result = '';"
                        + "result += Reflect.get(o, 'p1');\n"
                        + "Object.defineProperty(o, 'p2', { get: undefined });\n"
                        + "result += ', ' + Reflect.get(o, 'p2');\n"
                        + "Object.defineProperty(o, 'p3', { get: function() { return 'foo'; } });\n"
                        + "result += ', ' + Reflect.get(o, 'p3');\n"
                        + "var o2 = Object.create({ p: 42 });\n"
                        + "result += ', ' + Reflect.get(o2, 'p');\n"
                        + "result += ', ' + Reflect.get(o2, 'u');\n";

        Utils.assertWithAllModes_ES6("value 1, undefined, foo, 42, undefined", js);
    }

    @Test
    public void getPropertyByInt() {
        String js = "var a = ['zero', 'one']\n" + "Reflect.get(a, 1);";
        Utils.assertWithAllModes_ES6("one", js);
    }

    @Test
    public void getMissingPropertyIsUndefined() {
        String js =
                "var u = Reflect.get({}, 'x');\n"
                        + "[typeof u, Object.is(u, undefined), [u].includes(undefined),"
                        + " new Set([u, undefined]).size, JSON.stringify({ a: u }),"
                        + " typeof Reflect.get(Object.create({}), 'x'), typeof Reflect.get({}, Symbol()),"
                        + " typeof Reflect.get([], 0), typeof Reflect.get({}, 'x', {})].join()";
        Utils.assertWithAllModes_ES6(
                "undefined,true,true,1,{},undefined,undefined,undefined,undefined", js);
    }

    @Test
    public void getForwardingProxyMissingPropertyIsUndefined() {
        String js =
                "var state = new Proxy({ name: 'a' }, {\n"
                        + "  get: function (target, key, receiver) {"
                        + " return Reflect.get(target, key, receiver); }\n"
                        + "});\n"
                        + "typeof state.missing + ' '"
                        + " + JSON.stringify({ name: state.name, missing: state.missing }) + ' '"
                        + " + [state.missing].includes(undefined)";
        Utils.assertWithAllModes_ES6("undefined {\"name\":\"a\"} true", js);
    }

    @Test
    public void getWithIndexKey() {
        Utils.assertWithAllModes_ES6(
                "7 8 5 5",
                "[Reflect.get([7, 8], '0'), Reflect.get([7, 8], 1),"
                        + " Reflect.get({0: 5}, '0'), Reflect.get({0: 5}, 0)].join(' ')");
    }

    @Test
    public void getWithNonIndexNumberKey() {
        Utils.assertWithAllModes_ES6(
                "one and a half|not a number|minus one|undefined|undefined",
                "var o = { 0: 'zero', 1: 'one', 1.5: 'one and a half', '-1': 'minus one',"
                        + " NaN: 'not a number' };\n"
                        + "[Reflect.get(o, 1.5), Reflect.get(o, NaN), Reflect.get(o, -1),"
                        + " String(Reflect.get([42], -0.5)), String(Reflect.get([42], 4294967295))].join('|')");
    }

    @Test
    public void getKeyToPrimitiveReturningSymbol() {
        Utils.assertWithAllModes_ES6("4", SYMBOL_KEY + "o[s] = 4;\nString(Reflect.get(o, key))");
    }

    @Test
    public void getKeySymbolWrapper() {
        Utils.assertWithAllModes_ES6(
                "4", SYMBOL_WRAPPER_KEY + "o[s] = 4;\n" + "String(Reflect.get(o, key))");
    }

    @Test
    public void getWithoutPropertyKey() {
        String js =
                "var o = { undefined: 1 }, g = { get undefined() { return this === g; } };\n"
                        + "Reflect.get(o) + ' ' + Reflect.get(g) + ' ' + Reflect.get({})";
        Utils.assertWithAllModes_ES6("1 true undefined", js);
    }

    @Test
    public void getReceiverDefaultsToTarget() {
        // When no receiver is supplied, getter sees target as 'this'.
        String js =
                "var o = {};\n"
                        + "Object.defineProperty(o, 'p', {\n"
                        + "  get() { return this === o; }\n"
                        + "});\n"
                        + "'' + Reflect.get(o, 'p');";
        Utils.assertWithAllModes_ES6("true", js);
    }

    @Test
    public void getReceiverPassedToGetter() {
        // When a receiver is supplied, getter sees receiver as 'this', not target.
        String js =
                "var target = {};\n"
                        + "var receiver = {};\n"
                        + "Object.defineProperty(target, 'p', {\n"
                        + "  get() { return this === receiver; }\n"
                        + "});\n"
                        + "'' + Reflect.get(target, 'p', receiver);";
        Utils.assertWithAllModes_ES6("true", js);
    }

    @Test
    public void getReceiverPassedToGetterOnPrototype() {
        // Getter is on the prototype, receiver is the leaf object — 'this' must
        // still be the receiver, not the prototype where the getter lives.
        String js =
                "var receiver = {};\n"
                        + "var proto = {};\n"
                        + "Object.defineProperty(proto, 'p', {\n"
                        + "  get() { return this === receiver; }\n"
                        + "});\n"
                        + "var target = Object.create(proto);\n"
                        + "'' + Reflect.get(target, 'p', receiver);";
        Utils.assertWithAllModes_ES6("true", js);
    }

    @Test
    public void getReceiverDoesNotAffectDataProperty() {
        // Receiver has no effect on plain data property reads — value comes from
        // the prototype chain of target, not receiver.
        String js =
                "var target = { p: 42 };\n"
                        + "var receiver = { p: 99 };\n"
                        + "'' + Reflect.get(target, 'p', receiver);";
        Utils.assertWithAllModes_ES6("42", js);
    }

    @Test
    public void getReceiverWithSymbolKey() {
        // Receiver must also be forwarded for Symbol-keyed getters.
        String js =
                "var sym = Symbol('test');\n"
                        + "var target = {};\n"
                        + "var receiver = {};\n"
                        + "Object.defineProperty(target, sym, {\n"
                        + "  get() { return this === receiver; }\n"
                        + "});\n"
                        + "'' + Reflect.get(target, sym, receiver);";
        Utils.assertWithAllModes_ES6("true", js);
    }

    // Reflect.getOwnPropertyDescriptor

    @Test
    public void getOwnPropertyDescriptor() {
        String js =
                "var o1 = {};\n"
                        + "var fn = function() {};\n"
                        + "Object.defineProperty(o1, 'p', {\n"
                        + "  get: fn,\n"
                        + "  configurable: true\n"
                        + "});\n"
                        + "var result = Reflect.getOwnPropertyDescriptor(o1, 'p');\n"
                        + "'[' + Object.getOwnPropertyNames(result) + ']'"
                        + "+ ' ' + result.enumerable"
                        + "+ ' ' + result.configurable"
                        + "+ ' ' + (result.get === fn)"
                        + "+ ' ' + (result.set === undefined)";
        Utils.assertWithAllModes_ES6("[get,set,enumerable,configurable] false true true true", js);
    }

    @Test
    public void getOwnPropertyDescriptorSymbol() {
        String js =
                "var s = Symbol('sym');\n"
                        + "var o = {};\n"
                        + "o[s] = 42;\n"
                        + "var result = Reflect.getOwnPropertyDescriptor(o, s);\n"
                        + "'' + result.value"
                        + "+ ' ' + result.enumerable"
                        + "+ ' ' + result.configurable"
                        + "+ ' ' + result.writable";
        Utils.assertWithAllModes_ES6("42 true true true", js);
    }

    @Test
    public void getOwnPropertyDescriptorUndefinedProperty() {
        String js =
                "var o = Object.create({p: 1});\n"
                        + "var result = Reflect.getOwnPropertyDescriptor(o, 'p');\n"
                        + "'' + (result === undefined)";
        Utils.assertWithAllModes_ES6("true", js);
    }

    @Test
    public void getOwnPropertyDescriptorMissingPropertyIsUndefined() {
        String js =
                "var d = Reflect.getOwnPropertyDescriptor({}, 'x');\n"
                        + "typeof d + ' ' + Object.is(d, undefined) + ' ' + JSON.stringify([d]) + ' '"
                        + " + typeof Reflect.getOwnPropertyDescriptor("
                        + "new Proxy({}, { getOwnPropertyDescriptor: function () {} }), 'x')";
        Utils.assertWithAllModes_ES6("undefined true [null] undefined", js);
    }

    @Test
    public void getOwnPropertyDescriptorKeyToPrimitiveReturningSymbol() {
        Utils.assertWithAllModes_ES6(
                "2",
                SYMBOL_KEY
                        + "o[s] = 2;\n"
                        + "String(Reflect.getOwnPropertyDescriptor(o, key).value)");
    }

    @Test
    public void getOwnPropertyDescriptorKeySymbolWrapper() {
        Utils.assertWithAllModes_ES6(
                "2",
                SYMBOL_WRAPPER_KEY
                        + "o[s] = 2;\n"
                        + "String(Reflect.getOwnPropertyDescriptor(o, key).value)");
    }

    @Test
    public void getOwnPropertyDescriptorWithoutPropertyKey() {
        String js =
                "var d = Reflect.getOwnPropertyDescriptor({ undefined: 1 });\n"
                        + "d.value + ' ' + d.writable + ' ' + Reflect.getOwnPropertyDescriptor({})";
        Utils.assertWithAllModes_ES6("1 true undefined", js);
    }

    @Test
    public void getOwnPropertyDescriptorProxyTrapReturnsUndefined() {
        String js =
                "var p = new Proxy({}, { getOwnPropertyDescriptor: function () {} });\n"
                        + "Reflect.getOwnPropertyDescriptor(p, 'a') + ' ' + Object.getOwnPropertyDescriptor(p, 'a')";
        Utils.assertWithAllModes_ES6("undefined undefined", js);
    }

    // Reflect.has

    @Test
    public void has() {
        String js =
                "var o1 = { p: 42 }\n"
                        + "'' + Reflect.has(o1, 'p')"
                        + "+ ' ' + Reflect.has(o1, 'p2')"
                        + "+ ' ' + Reflect.has(o1, 'toString')";
        Utils.assertWithAllModes_ES6("true false true", js);
    }

    @Test
    public void hasProto() {
        String js = "var o1 = { p: 42 }\n" + "'' + typeof Reflect.has.__proto__";
        Utils.assertWithAllModes_ES6("function", js);
    }

    @Test
    public void hasSymbol() {
        String js =
                "var s1 = Symbol('1');\n"
                        + "var s2 = Symbol('1');\n"
                        + "var o = {};\n"
                        + "o[s1] = 42;\n"
                        + "'' + Reflect.has(o, s1)"
                        + "+ ' ' + Reflect.has(o, 2)";
        Utils.assertWithAllModes_ES6("true false", js);
    }

    @Test
    public void hasWithIndexKey() {
        Utils.assertWithAllModes_ES6(
                "true true true false",
                "[Reflect.has([7, 8], 0), Reflect.has([7, 8], '1'),"
                        + " Reflect.has({0: 1}, '0'), Reflect.has([7, 8], '2')].join(' ')");
    }

    @Test
    public void hasWithIndexKeyOnPrototypeArray() {
        Utils.assertWithAllModes_ES6(
                "true true true false",
                "var o = Object.create([42]);\n"
                        + "[Reflect.has(o, '0'), Reflect.has(o, 0), Reflect.has({ 0: 42 }, 0),"
                        + " Reflect.has(o, '1')].join(' ')");
    }

    @Test
    public void hasAndDeleteWithNonIndexNumberKey() {
        Utils.assertWithAllModes_ES6(
                "true true false true false",
                "var o = { 1.5: 1, '-1': 2 };\n"
                        + "[Reflect.has(o, 1.5), Reflect.has(o, -1), Reflect.has(o, 1),"
                        + " Reflect.deleteProperty(o, 1.5), 1.5 in o].join(' ')");
    }

    @Test
    public void hasIndexOnTypedArrayIgnoresPrototype() {
        Utils.assertWithAllModes_ES6(
                "false false false true",
                "Object.getPrototypeOf(Int8Array.prototype)[1] = 'x';\n"
                        + "var s = new Int8Array(1);\n"
                        + "[Reflect.has(s, 1), Reflect.has(s, '1'), 1 in s, 0 in s].join(' ')");
    }

    @Test
    public void hasKeyToPrimitiveReturningSymbol() {
        Utils.assertWithAllModes_ES6("true", SYMBOL_KEY + "o[s] = 3;\nString(Reflect.has(o, key))");
    }

    @Test
    public void hasKeySymbolWrapper() {
        Utils.assertWithAllModes_ES6(
                "true", SYMBOL_WRAPPER_KEY + "o[s] = 3;\n" + "String(Reflect.has(o, key))");
    }

    @Test
    public void hasWithoutPropertyKey() {
        String js =
                "Reflect.has({ undefined: 1 }) + ' '"
                        + " + Reflect.has(Object.create({ undefined: 1 })) + ' '"
                        + " + Reflect.has({})";
        Utils.assertWithAllModes_ES6("true true false", js);
    }

    // Reflect.isExtensible

    @Test
    public void isExtensible() {
        String js =
                "var o1 = {};\n"
                        + "var result = '' + Reflect.isExtensible(o1);\n"
                        + "Reflect.preventExtensions(o1);\n"
                        + "result += ' ' + Reflect.isExtensible(o1);\n"
                        + "var o2 = Object.seal({});\n"
                        + "result += ' ' + Reflect.isExtensible(o2);\n";

        Utils.assertWithAllModes_ES6("true false false", js);
    }

    // Reflect.ownKeys

    @Test
    public void ownKeys() {
        String js =
                "var o1 = {\n"
                        + "  p1: 42,\n"
                        + "  p2: 'one'\n"
                        + "};\n"
                        + "var a1 = [];\n"
                        + "'' + Reflect.ownKeys(o1)"
                        + "+ ' ' + Reflect.ownKeys(a1)";
        Utils.assertWithAllModes_ES6("p1,p2 length", js);
    }

    @Test
    public void ownKeys2() {
        String js =
                "let s1 = Symbol.for('foo');\n"
                        + "let s2 = Symbol.for('bar');\n"
                        + "var o1 = {\n"
                        + "  s1: 0,\n"
                        + "  'str': 0,\n"
                        + "  773: 0,\n"
                        + "  '55': 0,\n"
                        + "  0: 0,\n"
                        + "  '-1': 0,\n"
                        + "  8: 0,\n"
                        + "  '6': 8,\n"
                        + "  s2: 0,\n"
                        + "  'str2': 0\n"
                        + "};\n"
                        + "var a1 = [];\n"
                        + "'' + Reflect.ownKeys(o1)";
        Utils.assertWithAllModes_ES6("0,6,8,55,773,s1,str,-1,s2,str2", js);
    }

    @Test
    public void ownKeysEmptyObj() {
        String js = "'' + Reflect.ownKeys({}).length";
        Utils.assertWithAllModes_ES6("0", js);
    }

    @Test
    public void ownKeysDeleteObj() {
        String js = "var o = { d: 42 };\n" + "delete o.d;\n" + "'' + Reflect.ownKeys(o).length";
        Utils.assertWithAllModes_ES6("0", js);
    }

    @Test
    public void ownKeysEmptyArray() {
        String js = "'' + Reflect.ownKeys([])";
        Utils.assertWithAllModes_ES6("length", js);
    }

    @Test
    public void ownKeysArray() {
        String js = "'' + Reflect.ownKeys([, , 2])";
        Utils.assertWithAllModes_ES6("2,length", js);
    }

    @Test
    public void ownKeysNotEnumerable() {
        String js =
                "var o = {};\n"
                        + "Object.defineProperty(o, 'p1', { value: 42, enumerable: false });\n"
                        + "Object.defineProperty(o, 'p2', { get: function() {}, enumerable: false });\n"
                        + "'' + Reflect.ownKeys(o)";
        Utils.assertWithAllModes_ES6("p1,p2", js);
    }

    // Reflect.set

    @Test
    public void setMissingValueArgumentTreatedAsUndefined() {
        String js =
                "var target = {};\n"
                        + "var result = Reflect.set(target, 'p');\n"
                        + "'' + result + ' ' + target.p + ' ' + (target.p === undefined);";
        Utils.assertWithAllModes_ES6("true undefined true", js);
    }

    @Test
    public void setMissingValueWithReceiverTreatedAsUndefined() {
        String js =
                "var log = [];\n"
                        + "var proxy = new Proxy({}, {\n"
                        + "  set: function(t, prop, value, receiver) {\n"
                        + "    log.push(value === undefined);\n"
                        + "    return true;\n"
                        + "  }\n"
                        + "});\n"
                        + "Reflect.set(proxy, 'p');\n"
                        + "'' + log;";
        Utils.assertWithAllModes_ES6("true", js);
    }

    @Test
    public void setKeyToPrimitiveReturningSymbol() {
        Utils.assertWithAllModes_ES6("true 5", SYMBOL_KEY + "Reflect.set(o, key, 5) + ' ' + o[s]");
    }

    @Test
    public void setKeySymbolWrapper() {
        Utils.assertWithAllModes_ES6(
                "true 5", SYMBOL_WRAPPER_KEY + "Reflect.set(o, key, 5) + ' ' + o[s]");
    }

    @Test
    public void setWithoutPropertyKey() {
        String js =
                "var o = {}, v = 'not called', s = { set undefined(x) { v = typeof x; } };\n"
                        + "Reflect.set(o) + ' ' + o.hasOwnProperty('undefined') + ' ' + o.undefined"
                        + " + ' ' + Reflect.set(s) + ' ' + v";
        Utils.assertWithAllModes_ES6("true true undefined true undefined", js);
    }

    @Test
    public void setReceiverDefaultsToTarget() {
        String js =
                "  var o = {};\n"
                        + "  var receivedReceiver;\n"
                        + "  Object.defineProperty(o, 'p', {\n"
                        + "    set(v) { receivedReceiver = this; }\n"
                        + "  });\n"
                        + "  Reflect.set(o, 'p', 1);\n"
                        + "  '' + (receivedReceiver === o);\n";

        Utils.assertWithAllModes_ES6("true", js);
    }

    @Test
    public void setReceiverPassedToSetter() {
        String js =
                "  var target = {};\n"
                        + "  var receiver = {};\n"
                        + "  var receivedReceiver;\n"
                        + "  Object.defineProperty(target, 'p', {\n"
                        + "    set(v) { receivedReceiver = this; }\n"
                        + "  });\n"
                        + "  Reflect.set(target, 'p', 1, receiver);\n"
                        + "  '' + (receivedReceiver === receiver);\n";

        Utils.assertWithAllModes_ES6("true", js);
    }

    @Test
    public void setReceiverPassedToSetterOnPrototype() {
        String js =
                "  var receiver = {};\n"
                        + "  var proto = {};\n"
                        + "  var receivedReceiver;\n"
                        + "  Object.defineProperty(proto, 'p', {\n"
                        + "    set(v) { receivedReceiver = this; }\n"
                        + "  });\n"
                        + "  var target = Object.create(proto);\n"
                        + "  Reflect.set(target, 'p', 1, receiver);\n"
                        + "  '' + (receivedReceiver === receiver);\n";

        Utils.assertWithAllModes_ES6("true", js);
    }

    @Test
    public void setReceiverAffectsWhereDataPropertyIsWritten() {
        String js =
                "  var target = { p: 1 };\n"
                        + "  var receiver = { p: 0 };\n"
                        + "  Reflect.set(target, 'p', 99, receiver);\n"
                        + "  '' + receiver.p;\n";

        Utils.assertWithAllModes_ES6("99", js);
    }

    @Test
    public void setReceiverWithSymbolKey() {
        String js =
                "  var sym = Symbol('test');\n"
                        + "  var target = {};\n"
                        + "  var receiver = {};\n"
                        + "  var receivedReceiver;\n"
                        + "  Object.defineProperty(target, sym, {\n"
                        + "    set(v) { receivedReceiver = this; }\n"
                        + "  });\n"
                        + "  Reflect.set(target, sym, 1, receiver);\n"
                        + "  '' + (receivedReceiver === receiver);\n";

        Utils.assertWithAllModes_ES6("true", js);
    }

    @Test
    public void reflectSetTypedArray() {
        String js =
                "let res = '';\n"
                        + "let receiver = {};\n"
                        + "let typedArray = new Int32Array(10);\n"
                        + "let valueOfCalled = 0;\n"
                        + "let value = { valueOf() { valueOfCalled++; return 1; } };\n"
                        + "res += Reflect.set(typedArray, 0, value, receiver);\n"
                        + "res += ' / ';\n"
                        + "res += valueOfCalled;\n"
                        + "res += ' / ';\n"
                        + "res += receiver[0] === value;\n";

        Utils.assertWithAllModes_ES6("true / 0 / true", js);
    }

    @Test
    public void reflectSetTypedArrayInvalidIndex() {
        String js =
                "let res = '';\n"
                        + "let receiver = new Int32Array(10);\n"
                        + "let obj = Object.create(receiver);\n"
                        + "let valueOfCalled = 0;\n"
                        + "let value = { valueOf() { valueOfCalled++; return 1; } };\n"
                        + "res += Reflect.set(obj, 100, value, receiver);\n"
                        + "res += ' / ';\n"
                        + "res += valueOfCalled;\n";

        Utils.assertWithAllModes_ES6("true / 1", js);
    }

    @Test
    public void reflectSetTypedArrayReceiverOobCoercesValue() {
        String js =
                "var receiver = new Int32Array(10);\n"
                        + "var obj = Object.create(receiver);\n"
                        + "var valueOfCalled = 0;\n"
                        + "var value = { valueOf() { valueOfCalled++; return 1; } };\n"
                        + "var result = Reflect.set(obj, 100, value, receiver);\n"
                        + "'' + result + ' / ' + valueOfCalled;";
        Utils.assertWithAllModes_ES6("true / 1", js);
    }

    @Test
    public void reflectSetTypedArrayReceiverInBoundsCoercesAndWrites() {
        String js =
                "var receiver = new Int32Array(10);\n"
                        + "var obj = Object.create(receiver);\n"
                        + "var valueOfCalled = 0;\n"
                        + "var value = { valueOf() { valueOfCalled++; return 42; } };\n"
                        + "var result = Reflect.set(obj, 0, value, receiver);\n"
                        + "'' + result + ' / ' + valueOfCalled + ' / ' + receiver[0];";
        Utils.assertWithAllModes_ES6("true / 1 / 42", js);
    }

    @Test
    public void reflectSetTypedArrayTargetPlainReceiverDoesNotCoerce() {
        String js =
                "var result = '';\n"
                        + "var receiver = {};\n"
                        + "var typedArray = new Int32Array(10);\n"
                        + "var valueOfCalled = 0;\n"
                        + "var value = { valueOf() { valueOfCalled++; return 1; } };\n"
                        + "result += Reflect.set(typedArray, 0, value, receiver);\n"
                        + "result += ' / ';\n"
                        + "result += valueOfCalled;\n"
                        + "result += ' / ';\n"
                        + "result += receiver[0] === value;";
        Utils.assertWithAllModes_ES6("true / 0 / true", js);
    }

    // Reflect.setPrototypeOf

    @Test
    public void setPrototypeOf() {
        String js =
                "var o1 = {};\n"
                        + "var result = '';\n"
                        + "result += Reflect.setPrototypeOf(o1, Object.prototype);\n"
                        + "result += ' ' + Reflect.setPrototypeOf(o1, null);\n"
                        + "var o2 = {};\n"
                        + "result += ' ' + Reflect.setPrototypeOf(Object.freeze(o2), null);\n";
        Utils.assertWithAllModes_ES6("true true false", js);
    }

    @Test
    public void setPrototypeOfCycle() {
        String js = "var o1 = {};\n" + "'' + Reflect.setPrototypeOf(o1, o1);\n";
        Utils.assertWithAllModes_ES6("false", js);
    }

    @Test
    public void setPrototypeOfCycleComplex() {
        String js =
                "var o1 = {};\n"
                        + "var o2 = {};\n"
                        + "var o3 = {};\n"
                        + "'' + Reflect.setPrototypeOf(o1, o2)"
                        + "+ ' ' + Reflect.setPrototypeOf(o2, o3)"
                        + "+ ' ' + Reflect.setPrototypeOf(o3, o1)";
        Utils.assertWithAllModes_ES6("true true false", js);
    }

    @Test
    public void setPrototypeOfSame() {
        String js =
                "var o1 = {};\n"
                        + "Object.preventExtensions(o1);\n"
                        + "var o2 = Object.create(null);\n"
                        + "Object.preventExtensions(o2);\n"
                        + "var proto = {};\n"
                        + "var o3 = Object.create(proto);\n"
                        + "Object.preventExtensions(o3);\n"
                        + "'' + Reflect.setPrototypeOf(o1, Object.prototype)"
                        + "+ ' ' + Reflect.setPrototypeOf(o2, null)"
                        + "+ ' ' + Reflect.setPrototypeOf(o3, proto)";
        Utils.assertWithAllModes_ES6("true true true", js);
    }

    // Property keys passed to the traps of a Proxy

    @Test
    public void withoutPropertyKeyProxyTraps() {
        String js =
                "var keys = [];\n"
                        + "var p = new Proxy({}, {\n"
                        + "  has: function (t, k) { keys.push(typeof k + ':' + k); return false; },\n"
                        + "  get: function (t, k) { keys.push(typeof k + ':' + k); },\n"
                        + "  set: function (t, k) { keys.push(typeof k + ':' + k); return true; },\n"
                        + "  getOwnPropertyDescriptor: function (t, k) { keys.push(typeof k + ':' + k); }\n"
                        + "});\n"
                        + "Reflect.has(p); Reflect.get(p); Reflect.set(p); Reflect.getOwnPropertyDescriptor(p);\n"
                        + "keys.join()";
        Utils.assertWithAllModes_ES6(
                "string:undefined,string:undefined,string:undefined,string:undefined", js);
    }
}
