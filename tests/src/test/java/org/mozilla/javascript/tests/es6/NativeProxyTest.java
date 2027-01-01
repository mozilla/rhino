package org.mozilla.javascript.tests.es6;

import org.junit.jupiter.api.Test;
import org.mozilla.javascript.testutils.Utils;

public class NativeProxyTest {

    @Test
    public void testToString() {
        Utils.assertWithAllModes_ES6("function Proxy() {\n\t[native code]\n}", "Proxy.toString()");

        Utils.assertWithAllModes_ES6(
                "[object Object]", "Object.prototype.toString.call(new Proxy({}, {}))");
        Utils.assertWithAllModes_ES6(
                "[object Array]", "Object.prototype.toString.call(new Proxy([], {}))");
        Utils.assertWithAllModes_ES6(
                "[object Array]",
                "Object.prototype.toString.call(new Proxy(new Proxy([], {}), {}))");
    }

    @Test
    public void testToStringRevoke() {
        String js =
                "var rev = Proxy.revocable(%s, {});\n"
                        + "rev.revoke();\n"
                        + "try {"
                        + "  Object.prototype.toString.call(%s);\n"
                        + "} catch(e) {\n"
                        + "  '' + e;\n"
                        + "}";

        Utils.assertWithAllModes_ES6(
                "TypeError: Illegal operation attempted on a revoked proxy",
                String.format(js, "{}", "rev.proxy"));
        Utils.assertWithAllModes_ES6(
                "TypeError: Illegal operation attempted on a revoked proxy",
                String.format(js, "[]", "rev.proxy"));
    }

    @Test
    public void prototype() {
        Utils.assertWithAllModes_ES6(
                "false", "'' + Object.hasOwnProperty.call(Proxy, 'prototype')");

        Utils.assertWithAllModes_ES6("2", "'' + Proxy.length");
    }

    @Test
    public void ctorMissingArgs() {
        Utils.assertWithAllModes_ES6(
                "TypeError: Proxy.ctor: At least 2 arguments required, but only 0 passed",
                "try { new Proxy() } catch(e) { '' + e }");
        Utils.assertWithAllModes_ES6(
                "TypeError: Proxy.ctor: At least 2 arguments required, but only 1 passed",
                "try { new Proxy({}) } catch(e) { '' + e }");

        Utils.assertWithAllModes_ES6(
                "TypeError: Expected argument of type object, but instead had type undefined",
                "try { new Proxy(undefined, {}) } catch(e) { '' + e }");
        Utils.assertWithAllModes_ES6(
                "TypeError: Expected argument of type object, but instead had type object",
                "try { new Proxy(null, {}) } catch(e) { '' + e }");
    }

    @Test
    public void ctorWrongArgs() {
        Utils.assertWithAllModes_ES6(
                "TypeError: Expected argument of type object, but instead had type symbol",
                "try { new Proxy({}, Symbol()) } catch(e) { '' + e }");
        Utils.assertWithAllModes_ES6(
                "TypeError: Expected argument of type object, but instead had type symbol",
                "try { new Proxy(Symbol(), {}) } catch(e) { '' + e }");
    }

    @Test
    public void ctorAsFunction() {
        Utils.assertWithAllModes_ES6(
                "TypeError: \"Constructor Proxy\" may only be invoked from a \"new\" expression.",
                "try { Proxy() } catch(e) { '' + e }");
    }

    @Test
    public void construct() {
        String js =
                "var _target, _handler, _args, _P;\n"
                        + "function Target() {}\n"
                        + "var handler = {\n"
                        + "  construct: function(t, args, newTarget) {\n"
                        + "    _handler = this;\n"
                        + "    _target = t;\n"
                        + "    _args = args;\n"
                        + "    _P = newTarget;\n"
                        + "    return new t(args[0], args[1]);\n"
                        + "  }\n"
                        + "};\n"
                        + "var P = new Proxy(Target, handler);\n"
                        + "new P(1, 4);\n"
                        + "'' + (_handler === handler)\n"
                        + "+ ' ' + (_target === Target)"
                        + "+ ' ' + (_P === P)"
                        + "+ ' ' + _args.length + ' ' + _args[0] + ' ' + _args[1]";

        Utils.assertWithAllModes_ES6("true true true 2 1 4", js);
    }

    /**
     * Test parameter forwarding when the Proxy 'construct' trap forwards its argument list to
     * Reflect.construct. Verifies that the internal arguments array is correctly passed to the
     * target constructor.
     */
    @Test
    public void constructWithTrapArgumentsConsumedByReflect() {
        final String script =
                "  var res = '';\n"
                        + "function foo(a, b) {\n"
                        + "  res += 'foo(' + a + ' ' + b + ')';\n"
                        + "}\n"
                        + "var p = new Proxy(foo, {\n"
                        + "  construct: function(target, args, newTarget) {\n"
                        + "    return Reflect.construct(target, args, newTarget);\n"
                        + "  }\n"
                        + "});\n"
                        + "new p(1, 'test');\n"
                        + "res;";
        Utils.assertWithAllModes_ES6("foo(1 test)", script);
    }

    /**
     * The argument list of the trap has to be an array, also if there are no arguments (see #1551).
     */
    @Test
    public void constructTrapReflectConstructNoArguments() {
        String js =
                "function Foo() { this.count = arguments.length; }\n"
                        + "var P = new Proxy(Foo, {\n"
                        + "  construct: function(target, args) {\n"
                        + "    return Reflect.construct(target, args);\n"
                        + "  }\n"
                        + "});\n"
                        + "new P().count";
        Utils.assertWithAllModes_ES6(0, js);
    }

    @Test
    public void constructTrapApplyNoArguments() {
        String js =
                "function Foo() { this.count = arguments.length; }\n"
                        + "var P = new Proxy(Foo, {\n"
                        + "  construct: function(target, args) {\n"
                        + "    var obj = {};\n"
                        + "    target.apply(obj, args);\n"
                        + "    return obj;\n"
                        + "  }\n"
                        + "});\n"
                        + "new P().count";
        Utils.assertWithAllModes_ES6(0, js);
    }

    @Test
    public void constructTrapApply() {
        String js =
                "function Foo() { this.count = arguments.length; }\n"
                        + "var P = new Proxy(Foo, {\n"
                        + "  construct: function(target, args) {\n"
                        + "    var obj = {};\n"
                        + "    target.apply(obj, args);\n"
                        + "    return obj;\n"
                        + "  }\n"
                        + "});\n"
                        + "new P('a', 'b').count";
        Utils.assertWithAllModes_ES6(2, js);
    }

    @Test
    public void constructTrapArgumentsIsArray() {
        String js =
                "function Foo() { this.count = arguments.length; }\n"
                        + "var P = new Proxy(Foo, {\n"
                        + "  construct: function(target, args) {\n"
                        + "    return { res: Array.isArray(args) + ' ' + args.length };\n"
                        + "  }\n"
                        + "});\n"
                        + "new P().res";
        Utils.assertWithAllModes_ES6("true 0", js);
    }

    @Test
    public void apply() {
        String js =
                "function sum(a, b) {\n"
                        + "  return a + b;\n"
                        + "}\n"
                        + "var res = '';\n"
                        + "var handler = {\n"
                        + "  apply: function (target, thisArg, argumentsList) {\n"
                        + "    res += ' ' + `Calculate sum: ${argumentsList}`;\n"
                        + "    return target(argumentsList[0], argumentsList[1]) * 7;\n"
                        + "  },\n"
                        + "};\n"
                        + "var proxy1 = new Proxy(sum, handler);\n"
                        + "var x = ' ' + proxy1(1, 2);\n"
                        + "res + x";

        Utils.assertWithAllModes_ES6(" Calculate sum: 1,2 21", js);
    }

    @Test
    public void applyParameters() {
        String js =
                "var _target, _args, _handler, _context;\n"
                        + "var target = function() {\n"
                        + "  throw new Error('target should not be called');\n"
                        + "};\n"
                        + "var handler = {\n"
                        + "  apply: function(t, c, args) {\n"
                        + "    _handler = this;\n"
                        + "    _target = t;\n"
                        + "    _context = c;\n"
                        + "    _args = args;\n"
                        + "  }\n"
                        + "};\n"
                        + "var p = new Proxy(target, handler);\n"
                        + "var context = {};\n"
                        + "p.call(context, 1, 4);\n"
                        + "'' + (_handler === handler)\n"
                        + "+ ' ' + (_target === target)"
                        + "+ ' ' + (_context === context)"
                        + "+ ' ' + _args.length + ' ' + _args[0] + ' ' + _args[1]";

        Utils.assertWithAllModes_ES6("true true true 2 1 4", js);
    }

    @Test
    public void applyTrapIsNull() {
        String js =
                "var calls = 0;\n"
                        + "var _context;\n"
                        + "var target = new Proxy(function() {}, {\n"
                        + "  apply: function(_target, context, args) {\n"
                        + "    calls++;\n"
                        + "    _context = context;\n"
                        + "    return args[0] + args[1];\n"
                        + "  }\n"
                        + "})\n"
                        + "var p = new Proxy(target, {\n"
                        + "  apply: null\n"
                        + "});\n"
                        + "var context = {};\n"
                        + "var res = p.call(context, 1, 2);\n"
                        + "'' + calls\n"
                        + "+ ' ' + (_context === context)"
                        + "+ ' ' + res";

        Utils.assertWithAllModes_ES6("1 true 3", js);
    }

    @Test
    public void applyWithoutHandler() {
        String js =
                "function sum(a, b) {\n"
                        + "  return a + b;\n"
                        + "}\n"
                        + "var proxy1 = new Proxy(sum, {});\n"
                        + "proxy1(1, 2);";

        Utils.assertWithAllModes_ES6(3, js);
    }

    @Test
    public void defineProperty() {
        String js =
                "var o = {};\n"
                        + "var res = '';\n"
                        + "var handler = {\n"
                        + "         defineProperty(target, key, desc) {\n"
                        + "           res = res + target + ' ' + key + ' '\n"
                        + "                 + desc.writable + ' ' + desc.configurable + ' ' + desc.enumerable;\n"
                        + "           return true;\n"
                        + "         }\n"
                        + "       };\n"
                        + "var proxy1 = new Proxy(o, handler);\n"
                        + "Object.defineProperty(proxy1, 'p', { value: 42, writable: false });\n"
                        + "res;";
        Utils.assertWithAllModes_ES6("[object Object] p false undefined undefined", js);
    }

    @Test
    public void definePropertyTrapReturnsFalse() {
        String js =
                "var target = {};\n"
                        + "var p = new Proxy(target, {\n"
                        + "  defineProperty: function(t, prop, desc) {\n"
                        + "    return 0;\n"
                        + "  }\n"
                        + "});\n"
                        + "'' + Reflect.defineProperty(p, 'attr', {})"
                        + "+ ' ' + Object.getOwnPropertyDescriptor(target, 'attr')";
        Utils.assertWithAllModes_ES6("false undefined", js);
    }

    @Test
    public void
            definePropertyDescNotConfigurableAndTargetPropertyDescriptorConfigurableAndTrapResultIsTrue() {
        String js =
                "var target = {};\n"
                        + "var p = new Proxy(target, {\n"
                        + "  defineProperty: function(t, prop, desc) {\n"
                        + "    return true;\n"
                        + "  }\n"
                        + "});\n"
                        + "Object.defineProperty(target, \"foo\", {\n"
                        + "  value: 1,\n"
                        + "  configurable: true\n"
                        + "});\n"
                        + "try {\n"
                        + "  Object.defineProperty(p, \"foo\", {\n"
                        + "    value: 1,\n"
                        + "    configurable: false\n"
                        + "  });\n"
                        + "} catch(e) {\n"
                        + "  '' + e;\n"
                        + "}\n";
        Utils.assertWithAllModes_ES6(
                "TypeError: proxy can't define an incompatible property descriptor", js);
    }

    @Test
    public void definePropertyDescAndTargetPropertyDescriptorNotCompatibleAndTrapResultIsTrue() {
        String js =
                "var target = {};\n"
                        + "var p = new Proxy(target, {\n"
                        + "  defineProperty: function(t, prop, desc) {\n"
                        + "    return true;\n"
                        + "  }\n"
                        + "});\n"
                        + "Object.defineProperty(target, \"foo\", {\n"
                        + "  value: 1\n"
                        + "});\n"
                        + "try {\n"
                        + "  Object.defineProperty(p, \"foo\", {\n"
                        + "    value: 2\n"
                        + "  });\n"
                        + "} catch(e) {\n"
                        + "  '' + e;\n"
                        + "}\n";
        Utils.assertWithAllModes_ES6(
                "TypeError: proxy can't define an incompatible property descriptor", js);
    }

    @Test
    public void definePropertyDescAndTargetPropertyDescriptorNotCompatibleAndTrapResultIsTrue2() {
        String js =
                "var target = Object.create(null);\n"
                        + "var p = new Proxy(target, {\n"
                        + "  defineProperty: function() {\r\n"
                        + "    return true;\r\n"
                        + "  }\n"
                        + "});\n"
                        + "Object.defineProperty(target, 'prop', {\n"
                        + "  value: 1,\n"
                        + "  configurable: false\n"
                        + "});\n"
                        + "try {\n"
                        + "  Object.defineProperty(p, 'prop', {\n"
                        + "    value: 1,\n"
                        + "    configurable: true\n"
                        + "  });\n"
                        + "} catch(e) {\n"
                        + "  '' + e;\n"
                        + "}\n";
        Utils.assertWithAllModes_ES6(
                "TypeError: proxy can't define an incompatible property descriptor", js);
    }

    @Test
    public void definePropertyWithoutHandler() {
        String js =
                "var o = {};\n"
                        + "var proxy1 = new Proxy(o, {});\n"
                        + "proxy1.p = 42;\n"
                        + "'' + o.p;";
        Utils.assertWithAllModes_ES6("42", js);
    }

    @Test
    public void definePropertyFreezedWithoutHandler() {
        String js =
                "var o = {};\n"
                        + "Object.freeze(o);\n"
                        + "var proxy1 = new Proxy(o, {});\n"
                        + "try {\n"
                        + "  Object.defineProperty(proxy1, 'p', { value: 42, writable: false });\n"
                        + "  '' + o.p;\n"
                        + "} catch(e) {\n"
                        + "  '' + e;"
                        + "}\n";
        Utils.assertWithAllModes_ES6(
                "TypeError: Cannot add properties to this object because extensible is false.", js);
    }

    @Test
    public void definePropertyHandlerNotFunction() {
        String js =
                "var o = {};\n"
                        + "var proxy1 = new Proxy(o, { defineProperty: 7 });\n"
                        + "try {\n"
                        + "  Object.defineProperty(proxy1, 'p', { value: 42, writable: false });\n"
                        + "  '' + o.p;\n"
                        + "} catch(e) {\n"
                        + "  '' + e;"
                        + "}\n";
        Utils.assertWithAllModes_ES6(
                "TypeError: defineProperty is not a function, it is number.", js);
    }

    @Test
    public void definePropertyHandlerNull() {
        String js =
                "var o = {};\n"
                        + "var proxy1 = new Proxy(o, { defineProperty: null });\n"
                        + "try {\n"
                        + "  Object.defineProperty(proxy1, 'p', { value: 42, writable: false });\n"
                        + "  '' + o.p;\n"
                        + "} catch(e) {\n"
                        + "  '' + e;"
                        + "}\n";
        Utils.assertWithAllModes_ES6("42", js);
    }

    @Test
    public void definePropertyHandlerUndefined() {
        String js =
                "var o = {};\n"
                        + "var proxy1 = new Proxy(o, { defineProperty: undefined });\n"
                        + "try {\n"
                        + "  Object.defineProperty(proxy1, 'p', { value: 42, writable: false });\n"
                        + "  '' + o.p;\n"
                        + "} catch(e) {\n"
                        + "  '' + e;"
                        + "}\n";
        Utils.assertWithAllModes_ES6("42", js);
    }

    @Test
    public void deletePropertyWithoutHandler() {
        String js =
                "var o = { p: 42 };\n"
                        + "var proxy1 = new Proxy(o, {});\n"
                        + "delete proxy1.p;\n"
                        + "'' + o.p;";
        Utils.assertWithAllModes_ES6("undefined", js);
    }

    @Test
    public void getOwnPropertyDescriptor() {
        String js =
                "var o1 = {};\n"
                        + "var fn = function() {};\n"
                        + "Object.defineProperty(o1, 'p', {\n"
                        + "  get: fn,\n"
                        + "  configurable: true\n"
                        + "});\n"
                        + "var proxy1 = new Proxy(o1, {\n"
                        + "                     getOwnPropertyDescriptor(target, prop) {\n"
                        + "                         return { configurable: true, enumerable: true, value: 7 };\n"
                        + "                     }});\n"
                        + "var result = Object.getOwnPropertyDescriptor(proxy1, 'p');\n"
                        + "'' + o1.p + ' ' + result.value \n"
                        + "+ ' [' + Object.getOwnPropertyNames(result) + ']' "
                        + "+ ' ' + result.enumerable "
                        + "+ ' ' + result.configurable "
                        + "+ ' ' + result.writable "
                        + "+ ' ' + (result.get === fn) "
                        + "+ ' ' + (result.set === undefined)";
        Utils.assertWithAllModes_ES6(
                "undefined 7 [value,writable,enumerable,configurable] true true false false true",
                js);
    }

    @Test
    public void getOwnPropertyDescriptorResultUndefined() {
        String js =
                "var target = {attr: 1};\n"
                        + "var p = new Proxy(target, {\n"
                        + "            getOwnPropertyDescriptor: function(t, prop) {\n"
                        + "              return;\n"
                        + "            }\n"
                        + "          });\n"
                        + "'' + Object.getOwnPropertyDescriptor(p, 'attr');";
        Utils.assertWithAllModes_ES6("undefined", js);
    }

    @Test
    public void getOwnPropertyDescriptorWithoutHandler() {
        String js =
                "var o1 = {};\n"
                        + "var fn = function() {};\n"
                        + "Object.defineProperty(o1, 'p', {\n"
                        + "  get: fn,\n"
                        + "  configurable: true\n"
                        + "});\n"
                        + "var proxy1 = new Proxy(o1, {});\n"
                        + "var result = Object.getOwnPropertyDescriptor(proxy1, 'p');\n"
                        + "'[' + Object.getOwnPropertyNames(result) + ']'"
                        + "+ ' ' + result.enumerable"
                        + "+ ' ' + result.configurable"
                        + "+ ' ' + (result.get === fn)"
                        + "+ ' ' + (result.set === undefined)";
        Utils.assertWithAllModes_ES6("[get,set,enumerable,configurable] false true true true", js);
    }

    @Test
    public void isExtensible() {
        String js =
                "var o = {};\n"
                        + "var res = '';\n"
                        + "var handler = {\n"
                        + "         isExtensible(target) {\n"
                        + "           res += ' a ' + (target == o);\n"
                        + "           return Reflect.isExtensible(target);"
                        + "         },\n"
                        + "         preventExtensions(target) {\n"
                        + "           res += ' o ' + (target == o);\n"
                        + "         }\n"
                        + "       };\n"
                        + "var proxy1 = new Proxy(o, handler);\n"
                        + "var x = Object.isExtensible(proxy1);\n"
                        + "res += ' ' + x;\n"
                        + "res += ' ' + x;\n";
        Utils.assertWithAllModes_ES6(" a true true true", js);
    }

    @Test
    public void isExtensibleWithoutHandler() {
        String js =
                "var o1 = {};\n"
                        + "var proxy1 = new Proxy(o1, {});\n"
                        + "var result = '' + Object.isExtensible(o1) + '-' + Object.isExtensible(proxy1);\n"
                        + "Object.preventExtensions(proxy1);\n"
                        + "result += ' ' + Object.isExtensible(o1) + '-' + Object.isExtensible(proxy1);\n"
                        + "var o2 = Object.seal({});\n"
                        + "var proxy2 = new Proxy(o2, {});\n"
                        + "result += ' ' + Object.isExtensible(o2) + '-' + Object.isExtensible(proxy2);\n";

        Utils.assertWithAllModes_ES6("true-true false-false false-false", js);
    }

    @Test
    public void preventExtensionsTrapReturnsNoBoolean() {
        String js =
                "var target = {};\n"
                        + "var p = new Proxy({}, {\n"
                        + "  preventExtensions: function(t) {\n"
                        + "    return 0;\n"
                        + "  }\n"
                        + "});\n"
                        + "var res = '' + Reflect.preventExtensions(p);\n"
                        + "Object.preventExtensions(target);\n"
                        + "res += ' ' + Reflect.preventExtensions(p);\n";
        Utils.assertWithAllModes_ES6("false false", js);
    }

    @Test
    public void preventExtensionsTrapIsUndefined() {
        String js =
                "var target = {};\n"
                        + "var p = new Proxy(target, {});\n"
                        + "'' + Reflect.preventExtensions(p);";
        Utils.assertWithAllModes_ES6("true", js);
    }

    @Test
    public void ownKeys() {
        String js =
                "var o = { d: 42 };\n"
                        + "var res = '';\n"
                        + "var handler = {\n"
                        + "         ownKeys(target) {\n"
                        + "           res += (target == o);\n"
                        + "           return Reflect.ownKeys(target);"
                        + "         }\n"
                        + "       };\n"
                        + "var proxy1 = new Proxy(o, handler);\n"
                        + "var x = Object.keys(proxy1);\n"
                        + "res += ' ' + x;\n";
        Utils.assertWithAllModes_ES6("true d", js);
    }

    @Test
    public void ownKeysTrapUndefined() {
        String js =
                "var target = {\n"
                        + "  foo: 1,\n"
                        + "  bar: 2\n"
                        + "};\n"
                        + "var p = new Proxy(target, {});\n"
                        + "var keys = Object.getOwnPropertyNames(p);\n"
                        + "'' + keys[0] + ' ' + keys[1] + ' ' + keys.length";
        Utils.assertWithAllModes_ES6("foo bar 2", js);
    }

    @Test
    public void ownKeysArrayInTrapResult() {
        String js =
                "var p = new Proxy({}, {\n"
                        + "  ownKeys: function() {\n"
                        + "    return [ [] ];\n"
                        + "  }\n"
                        + "});\n"
                        + "try { Object.keys(p); } catch(e) { '' + e }\n";
        Utils.assertWithAllModes_ES6(
                "TypeError: proxy [[OwnPropertyKeys]] must return an array with only string and symbol elements",
                js);
    }

    @Test
    public void ownKeysWithoutHandler() {
        String js =
                "var o1 = {\n"
                        + "  p1: 42,\n"
                        + "  p2: 'one'\n"
                        + "};\n"
                        + "var a1 = [];\n"
                        + "var proxy1 = new Proxy(o1, {});\n"
                        + "var proxy2 = new Proxy(a1, {});\n"
                        + "'' + Object.keys(proxy1)"
                        + "+ ' ' + Object.keys(proxy2)";
        Utils.assertWithAllModes_ES6("p1,p2 ", js);
    }

    @Test
    public void ownKeysWithoutHandler2() {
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
                        + "var proxy1 = new Proxy(o1, {});\n"
                        + "'' + Object.keys(proxy1)";
        Utils.assertWithAllModes_ES6("0,6,8,55,773,s1,str,-1,s2,str2", js);
    }

    @Test
    public void ownKeysWithoutHandlerEmptyObj() {
        String js = "var proxy1 = new Proxy({}, {});\n" + "'' + Object.keys(proxy1).length";
        Utils.assertWithAllModes_ES6("0", js);
    }

    @Test
    public void ownKeysWithoutHandlerDeleteObj() {
        String js =
                "var o = { d: 42 };\n"
                        + "delete o.d;\n"
                        + "var proxy1 = new Proxy(o, {});\n"
                        + "'' + Object.keys(proxy1).length";
        Utils.assertWithAllModes_ES6("0", js);
    }

    @Test
    public void ownKeysWithoutHandlerEmptyArray() {
        String js = "var proxy1 = new Proxy([], {});\n" + "'' + Object.keys(proxy1)";
        Utils.assertWithAllModes_ES6("", js);
    }

    @Test
    public void ownKeysWithoutHandlerArray() {
        String js = "var proxy1 = new Proxy([, , 2], {});\n" + "'' + Object.keys(proxy1)";
        Utils.assertWithAllModes_ES6("2", js);
    }

    @Test
    public void ownKeysWithoutHandlerNotEnumerable() {
        String js =
                "var o = {};\n"
                        + "Object.defineProperty(o, 'p1', { value: 42, enumerable: false });\n"
                        + "Object.defineProperty(o, 'p2', { get: function() {}, enumerable: false });\n"
                        + "var proxy1 = new Proxy(o, {});\n"
                        + "'' + Object.keys(proxy1)";
        Utils.assertWithAllModes_ES6("", js);
    }

    @Test
    public void hasTargetNotExtensible() {
        String js =
                "var target = {};\n"
                        + "var handler = {\n"
                        + "  has: function(t, prop) {\n"
                        + "    return 0;\n"
                        + "  }\n"
                        + "};\n"
                        + "var p = new Proxy(target, handler);\n"
                        + "Object.defineProperty(target, 'attr', {\n"
                        + "  configurable: true,\n"
                        + "  extensible: false,\n"
                        + "  value: 1\n"
                        + "});\n"
                        + "Object.preventExtensions(target);\n"
                        + "try { 'attr' in p; } catch(e) { '' + e }\n";

        Utils.assertWithAllModes_ES6(
                "TypeError: proxy can't report an existing own property 'attr' as non-existent on a non-extensible object",
                js);
    }

    @Test
    public void hasHandlerCallsIn() {
        String js =
                "var _handler, _target, _prop;\n"
                        + "var target = {};\n"
                        + "var handler = {\n"
                        + "  has: function(t, prop) {\n"
                        + "    _handler = this;\n"
                        + "    _target = t;\n"
                        + "    _prop = prop;\n"
                        + "    return prop in t;\n"
                        + "  }\n"
                        + "};\n"
                        + "var p = new Proxy(target, handler);\n"
                        + "'' + (_handler === handler)\n"
                        + "+ ' ' + (_target === target)"
                        + "+ ' ' + ('attr' === _prop)"
                        + "+ ' ' + ('attr' in p)";

        Utils.assertWithAllModes_ES6("false false false false", js);
    }

    @Test
    public void hasWithoutHandler() {
        String js =
                "var o1 = { p: 42 }\n"
                        + "var proxy1 = new Proxy(o1, {});\n"
                        + "'' + ('p' in proxy1)"
                        + "+ ' ' + ('p2' in proxy1)"
                        + "+ ' ' + ('toString' in proxy1)";
        Utils.assertWithAllModes_ES6("true false true", js);
    }

    @Test
    public void hasSymbolWithoutHandler() {
        String js =
                "var s1 = Symbol('1');\n"
                        + "var s2 = Symbol('1');\n"
                        + "var o = {};\n"
                        + "o[s1] = 42;\n"
                        + "var proxy1 = new Proxy(o, {});\n"
                        + "'' + (s1 in proxy1)"
                        + "+ ' ' + (2 in proxy1)";
        Utils.assertWithAllModes_ES6("true false", js);
    }

    @Test
    public void getTrapIsNullTargetIsProxy() {
        String js =
                "var stringTarget = new Proxy(new String('str'), {});\n"
                        + "var stringProxy = new Proxy(stringTarget, {\n"
                        + "  get: null,\n"
                        + "});\n"
                        + "'' + stringProxy.length"
                        + " + ' ' + stringProxy[0]"
                        + " + ' ' + stringProxy[4];";
        Utils.assertWithAllModes_ES6("3 s undefined", js);
    }

    @Test
    public void getTrapIsNullTargetIsProxy2() {
        String js =
                "var sym = Symbol();\n"
                        + "var target = new Proxy({}, {\n"
                        + "  get: function(_target, key) {\n"
                        + "    switch (key) {\n"
                        + "      case sym: return 1;\n"
                        + "      case \"10\": return 2;\n"
                        + "      case \"foo\": return 3;\n"
                        + "    }\n"
                        + "  },\n"
                        + "});\n"
                        + "var proxy = new Proxy(target, {\n"
                        + "  get: null,\n"
                        + "});\n"
                        + "'' + proxy[sym]"
                        + " + ' ' + proxy[10]"
                        + " + ' ' + Object.create(proxy).foo"
                        + " + ' ' + proxy.bar;";
        Utils.assertWithAllModes_ES6("1 2 3 undefined", js);
    }

    @Test
    public void getTrapReceivesCorrectReceiverWhenDifferentFromProxy() {
        String js =
                "var log = [];\n"
                        + "var target = {};\n"
                        + "var otherReceiver = { label: 'other' };\n"
                        + "var proxy = new Proxy(target, {\n"
                        + "  get: function(t, prop, receiver) {\n"
                        + "    log.push(receiver === otherReceiver ? 'correct' : 'wrong');\n"
                        + "    return 42;\n"
                        + "  }\n"
                        + "});\n"
                        + "Reflect.get(proxy, 'p', otherReceiver);\n"
                        + "'' + log;";
        Utils.assertWithAllModes_ES6("correct", js);
    }

    @Test
    public void getTrapReceivesProxyAsReceiverWhenNoExplicitReceiverGiven() {
        String js =
                "var target = {};\n"
                        + "var proxy = new Proxy(target, {\n"
                        + "  get: function(t, prop, receiver) {\n"
                        + "    return receiver === proxy;\n"
                        + "  }\n"
                        + "});\n"
                        + "'' + Reflect.get(proxy, 'p');";
        Utils.assertWithAllModes_ES6("true", js);
    }

    @Test
    public void getTrapReceiverIsProxyForDirectPropertyRead() {
        String js =
                "var log = [];\n"
                        + "var target = {};\n"
                        + "var proxy = new Proxy(target, {\n"
                        + "  get: function(t, prop, receiver) {\n"
                        + "    log.push(receiver === proxy ? 'proxy' : 'other');\n"
                        + "    return 1;\n"
                        + "  }\n"
                        + "});\n"
                        + "var _ = proxy.p;\n"
                        + "'' + log;";
        Utils.assertWithAllModes_ES6("proxy", js);
    }

    @Test
    public void getTrapReceivesCorrectReceiverWithIndexKey() {
        String js =
                "var log = [];\n"
                        + "var target = [];\n"
                        + "var otherReceiver = { label: 'other' };\n"
                        + "var proxy = new Proxy(target, {\n"
                        + "  get: function(t, prop, receiver) {\n"
                        + "    if (prop === '0') {\n"
                        + "      log.push(receiver === otherReceiver ? 'correct' : 'wrong');\n"
                        + "    }\n"
                        + "    return undefined;\n"
                        + "  }\n"
                        + "});\n"
                        + "Reflect.get(proxy, 0, otherReceiver);\n"
                        + "'' + log;";
        Utils.assertWithAllModes_ES6("correct", js);
    }

    @Test
    public void getTrapReceivesCorrectReceiverWithSymbolKey() {
        String js =
                "var log = [];\n"
                        + "var sym = Symbol('test');\n"
                        + "var target = {};\n"
                        + "var otherReceiver = { label: 'other' };\n"
                        + "var proxy = new Proxy(target, {\n"
                        + "  get: function(t, prop, receiver) {\n"
                        + "    if (prop === sym) {\n"
                        + "      log.push(receiver === otherReceiver ? 'correct' : 'wrong');\n"
                        + "    }\n"
                        + "    return undefined;\n"
                        + "  }\n"
                        + "});\n"
                        + "Reflect.get(proxy, sym, otherReceiver);\n"
                        + "'' + log;";
        Utils.assertWithAllModes_ES6("correct", js);
    }

    @Test
    public void setTrap() {
        String js =
                "var res = '';\n"
                        + "var proxy = new Proxy({}, {\n"
                        + "  set(obj, prop, value) {\n"
                        + "    res += value + ' ' + (value instanceof Array);\n"
                        + "    obj[prop] = value;\n"
                        + "    return true;\n"
                        + "  },\n"
                        + "});\n"
                        + "proxy.foo = [1, 2, 3];\n"
                        + "res";

        Utils.assertWithAllModes_ES6("1,2,3 true", js);
    }

    @Test
    public void setTrapReceivesCorrectReceiverWhenDifferentFromProxy() {
        String js =
                "  var res = [];\n"
                        + "  var target = {};\n"
                        + "  var otherReceiver = { label: 'other' };\n"
                        + "  var proxy = new Proxy(target, {\n"
                        + "    set: function(t, prop, value, receiver) {\n"
                        + "      res.push(receiver === otherReceiver ? 'correct' : 'wrong');\n"
                        + "      return true;\n"
                        + "    }\n"
                        + "  });\n"
                        + "  Reflect.set(proxy, 'p', 1, otherReceiver);\n"
                        + "  '' + res;\n";

        Utils.assertWithAllModes_ES6("correct", js);
    }

    @Test
    public void setTrapReceivesProxyAsReceiverWhenNoExplicitReceiverGiven() {
        String js =
                "  var target = {};\n"
                        + "  var proxy = new Proxy(target, {\n"
                        + "    set: function(t, prop, value, receiver) {\n"
                        + "      return receiver === proxy;\n"
                        + "    }\n"
                        + "  });\n"
                        + "  Reflect.set(proxy, 'p', 1);\n";

        Utils.assertWithAllModes_ES6(true, js);
    }

    @Test
    public void setTrapReceiverIsProxyForDirectPropertyWrite() {
        String js =
                "  var res = [];\n"
                        + "  var target = {};\n"
                        + "  var proxy = new Proxy(target, {\n"
                        + "    set: function(t, prop, value, receiver) {\n"
                        + "      res.push(receiver === proxy ? 'proxy' : 'other');\n"
                        + "      return true;\n"
                        + "    }\n"
                        + "  });\n"
                        + "  proxy.p = 1;\n"
                        + "  '' + res;\n";

        Utils.assertWithAllModes_ES6("proxy", js);
    }

    @Test
    public void setTrapReceivesCorrectReceiverWithIndexKey() {
        String js =
                "  var res = [];\n"
                        + "  var target = [];\n"
                        + "  var otherReceiver = { label: 'other' };\n"
                        + "  var proxy = new Proxy(target, {\n"
                        + "    set: function(t, prop, value, receiver) {\n"
                        + "      if (prop === '0') {\n"
                        + "        res.push(receiver === otherReceiver ? 'correct' : 'wrong');\n"
                        + "      }\n"
                        + "      return true;\n"
                        + "    }\n"
                        + "  });\n"
                        + "  Reflect.set(proxy, 0, 42, otherReceiver);\n"
                        + "  '' + res;\n";

        Utils.assertWithAllModes_ES6("correct", js);
    }

    @Test
    public void setTrapReceivesCorrectReceiverWithSymbolKey() {
        String js =
                "  var res = [];\n"
                        + "  var sym = Symbol('test');\n"
                        + "  var target = {};\n"
                        + "  var otherReceiver = { label: 'other' };\n"
                        + "  var proxy = new Proxy(target, {\n"
                        + "    set: function(t, prop, value, receiver) {\n"
                        + "      if (prop === sym) {\n"
                        + "        res.push(receiver === otherReceiver ? 'correct' : 'wrong');\n"
                        + "      }\n"
                        + "      return true;\n"
                        + "    }\n"
                        + "  });\n"
                        + "  Reflect.set(proxy, sym, 42, otherReceiver);\n"
                        + "  '' + res;\n";

        Utils.assertWithAllModes_ES6("correct", js);
    }

    @Test
    public void getPropertyByIntWithoutHandler() {
        String js = "var a = ['zero', 'one'];" + "var proxy1 = new Proxy(a, {});\n" + "proxy1[1];";
        Utils.assertWithAllModes_ES6("one", js);
    }

    @Test
    public void getProperty() {
        String js =
                "var o = {};\n"
                        + "o.p1 = 'value 1';\n"
                        + "var proxy1 = new Proxy(o, { get: function(t, prop) {\n"
                        + "                   return t[prop] + '!';\n"
                        + "               }});\n"
                        + "var result = ''\n;"
                        + "result += proxy1.p1;\n"
                        + "Object.defineProperty(o, 'p3', { get: function() { return 'foo'; } });\n"
                        + "result += ', ' + proxy1.p3;\n"
                        + "var o2 = Object.create({ p: 42 });\n"
                        + "var proxy2 = new Proxy(o2, {});\n"
                        + "result += ', ' + proxy2.p;\n"
                        + "result += ', ' + proxy2.u;\n";

        Utils.assertWithAllModes_ES6("value 1!, foo!, 42, undefined", js);
    }

    @Test
    public void getPropertyParameters() {
        String js =
                "var _target, _handler, _prop, _receiver;\n"
                        + "var target = {\n"
                        + "  attr: 1\n"
                        + "};\n"
                        + "var handler = {\n"
                        + "  get: function(t, prop, receiver) {\n"
                        + "    _handler = this;\n"
                        + "    _target = t;\n"
                        + "    _prop = prop;\n"
                        + "    _receiver = receiver;\n"
                        + "  }\n"
                        + "};\n"
                        + "var p = new Proxy(target, handler);\r\n"
                        + "p.attr;\n"
                        + "var res = '' + (_handler === handler)\n"
                        + "+ ' ' + (_target === target)"
                        + "+ ' ' + (_prop == 'attr')"
                        + "+ ' ' + (_receiver === p);"
                        + "_prop = null;\n"
                        + "p['attr'];\n"
                        + "res + ' ' + (_prop == 'attr')";

        Utils.assertWithAllModes_ES6("true true true true true", js);
    }

    @Test
    public void getPropertyWithoutHandler() {
        String js =
                "var o = {};\n"
                        + "o.p1 = 'value 1';\n"
                        + "var proxy1 = new Proxy(o, {});\n"
                        + "var result = ''\n;"
                        + "result += proxy1.p1;\n"
                        + "Object.defineProperty(o, 'p2', { get: undefined });\n"
                        + "result += ', ' + proxy1.p2;\n"
                        + "Object.defineProperty(o, 'p3', { get: function() { return 'foo'; } });\n"
                        + "result += ', ' + proxy1.p3;\n"
                        + "var o2 = Object.create({ p: 42 });\n"
                        + "var proxy2 = new Proxy(o2, {});\n"
                        + "result += ', ' + proxy2.p;\n"
                        + "result += ', ' + proxy2.u;\n";

        Utils.assertWithAllModes_ES6("value 1, undefined, foo, 42, undefined", js);
    }

    @Test
    public void getPrototypeOfNull() {
        String js =
                "var plainObjectTarget = new Proxy(Object.create(null), {});\n"
                        + "var plainObjectProxy = new Proxy(plainObjectTarget, {\n"
                        + "  getPrototypeOf: null,\n"
                        + "});\n"
                        + "'' + Object.getPrototypeOf(plainObjectProxy);\n";
        Utils.assertWithAllModes_ES6("null", js);
    }

    @Test
    public void getPrototypeOfTrapReturningNull() {
        String js =
                "function Ctor() {}\n"
                        + "var ext = new Proxy({},\n"
                        + "  { getPrototypeOf: function() { return null; } });\n"
                        + "var nonExt = new Proxy(Object.preventExtensions(Object.create(null)),\n"
                        + "  { getPrototypeOf: function() { return null; } });\n"
                        + "var result = '' + Object.getPrototypeOf(ext);\n"
                        + "result += ' ' + Reflect.getPrototypeOf(ext);\n"
                        + "result += ' ' + Object.getPrototypeOf(nonExt);\n"
                        + "result += ' ' + (ext instanceof Ctor);\n"
                        + "result += ' ' + Object.prototype.isPrototypeOf(ext);\n";
        Utils.assertWithAllModes_ES6("null null null false false", js);
    }

    @Test
    public void getPrototypeOfTrapReturningNullNonExtensibleTarget() {
        String js =
                "var p = new Proxy(Object.preventExtensions({}),\n"
                        + "  { getPrototypeOf: function() { return null; } });\n"
                        + "try { Object.getPrototypeOf(p); } catch(e) { '' + e }";
        Utils.assertWithAllModes_ES6(
                "TypeError: getPrototypeOf trap has to return the original prototype", js);
    }

    @Test
    public void setPrototypeOfWithoutHandler() {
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
    public void setPrototypeOfCycleWithoutHandler() {
        String js = "var o1 = {};\n" + "'' + Reflect.setPrototypeOf(o1, o1);\n";
        Utils.assertWithAllModes_ES6("false", js);
    }

    @Test
    public void setPrototypeOfCycleComplexWithoutHandler() {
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
    public void setPrototypeOfSameWithoutHandler() {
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

    @Test
    public void typeof() {
        Utils.assertWithAllModes_ES6("object", "typeof new Proxy({}, {})");
        Utils.assertWithAllModes_ES6("function", "typeof new Proxy(function() {}, {})");
    }

    @Test
    public void typeofRevocable() {
        Utils.assertWithAllModes_ES6(
                "object", "var rev = Proxy.revocable({}, {}); rev.revoke(); typeof rev.proxy");
        Utils.assertWithAllModes_ES6(
                "function",
                "var rev = Proxy.revocable(function() {}, {}); rev.revoke(); typeof rev.proxy");

        String js =
                "var revocableTarget = Proxy.revocable(function() {}, {});\n"
                        + "revocableTarget.revoke();\n"
                        + "var revocable = Proxy.revocable(revocableTarget.proxy, {});\n"
                        + "'' + typeof revocable.proxy;\n";
        Utils.assertWithAllModes_ES6("function", js);
    }

    @Test
    public void revocableFunctionIsAnonymous() {
        String js =
                "var rev = Proxy.revocable({}, {}).revoke;\n"
                        + "var desc = Object.getOwnPropertyDescriptor(rev, 'name');\n"
                        + "'' + desc.name + ' ' + desc.value "
                        + "+ ' ' + desc.writable "
                        + "+ ' ' + desc.enumerable "
                        + "+ ' ' + desc.configurable";
        Utils.assertWithAllModes_ES6("undefined  false false true", js);
    }

    @Test
    public void revocableGetPrototypeOf() {
        Utils.assertWithAllModes_ES6(
                "TypeError: Illegal operation attempted on a revoked proxy",
                "var rev = Proxy.revocable({}, {}); rev.revoke(); "
                        + "try { Object.getPrototypeOf(rev.proxy); } catch(e) { '' + e }");
    }

    @Test
    public void keysFailsWithOwnKeysOverwritten() {
        String js =
                "var target = {};\n"
                        + "Object.defineProperty(target, 'prop', {\n"
                        + "  value: 1,\n"
                        + "  writable: true,\n"
                        + "  enumerable: false,\n"
                        + "  configurable: false,\n"
                        + "});\n"
                        + "var proxy = new Proxy(target, {\n"
                        + "  ownKeys: function() {\n"
                        + "    return [];\n"
                        + "  },\n"
                        + "});\n"
                        + "try {"
                        + "  Object.keys(proxy);\n"
                        + "} catch(e) {\n"
                        + "  '' + e;\n"
                        + "}";

        Utils.assertWithAllModes_ES6(
                "TypeError: proxy can't skip a non-configurable property 'prop'", js);
    }

    @Test
    public void keysPreventExtensions() {
        String js =
                "var target = {};\n"
                        + "Object.defineProperty(target, 'prop', {\n"
                        + "  value: 3,\n"
                        + "  writable: true,\n"
                        + "  enumerable: false,\n"
                        + "  configurable: true,\n"
                        + "});\n"
                        + "var proxy = new Proxy(target, {\n"
                        + "  ownKeys: function() {\n"
                        + "    return ['prop'];\n"
                        + "  },\n"
                        + "});\n"
                        + "Object.preventExtensions(target);\n"
                        + "try {"
                        + "  Object.keys(proxy).length === 0;\n"
                        + "} catch(e) {\n"
                        + "  '' + e;\n"
                        + "}";

        Utils.assertWithAllModes_ES6(true, js);
    }

    @Test
    public void setTrapWithProxyAsReceiverViaWith() {
        // 'with (proxy)' uses the proxy as both the
        // scope object and the receiver. Reflect.set(env, "p", 1, proxy) must
        // call proxy.[[DefineOwnProperty]].
        String js =
                "var log = [];\n"
                        + "var env = { p: 0 };\n"
                        + "var proxy = new Proxy(env, {\n"
                        + "  has(t, pk) {\n"
                        + "    log.push('has:' + String(pk));\n"
                        + "    return Reflect.has(t, pk);\n"
                        + "  },\n"
                        + "  get(t, pk, r) {\n"
                        + "    log.push('get:' + String(pk));\n"
                        + "    return Reflect.get(t, pk, r);\n"
                        + "  },\n"
                        + "  set(t, pk, v, r) {\n"
                        + "    log.push('set:' + String(pk));\n"
                        + "    return Reflect.set(t, pk, v, r);\n"
                        + "  },\n"
                        + "  getOwnPropertyDescriptor(t, pk) {\n"
                        + "    log.push('getOwnPropertyDescriptor:' + String(pk));\n"
                        + "    return Reflect.getOwnPropertyDescriptor(t, pk);\n"
                        + "  },\n"
                        + "  defineProperty(t, pk, d) {\n"
                        + "    log.push('defineProperty:' + String(pk));\n"
                        + "    return Reflect.defineProperty(t, pk, d);\n"
                        + "  },\n"
                        + "});\n"
                        + "with (proxy) {\n"
                        + "  p = 1;\n"
                        + "}\n"
                        + "'' + log";

        // finally should be
        // "has:p,get:Symbol(Symbol.unscopables),has:p,set:p,getOwnPropertyDescriptor:p,defineProperty:p"
        Utils.assertWithAllModes_ES6(
                "has:p,has:p,set:p,getOwnPropertyDescriptor:p,defineProperty:p", js);
    }

    /**
     * Constructing a Proxy with no `construct` trap forwards to the target; `new.target` is the
     * Proxy itself, not the underlying target.
     */
    @Test
    public void newTargetIsProxyWhenNoConstructTrap() {
        final String script =
                "  var res = '';\n"
                        + "function foo() {\n"
                        + "  res += (new.target === p);\n"
                        + "}\n"
                        + "var p = new Proxy(foo, {});\n"
                        + "new p();\n"
                        + "res;";
        Utils.assertWithAllModes_ES6("true", script);
    }

    /**
     * A `construct` trap receives `newTarget` as its third argument, defaulting to the Proxy itself
     * when constructed directly with `new`.
     */
    @Test
    public void newTargetPassedIntoConstructTrap() {
        final String script =
                "  var res = '';\n"
                        + "function foo() {}\n"
                        + "var p = new Proxy(foo, {\n"
                        + "  construct: function(target, args, newTarget) {\n"
                        + "    res += (newTarget === p);\n"
                        + "    return Reflect.construct(target, args, newTarget);\n"
                        + "  }\n"
                        + "});\n"
                        + "new p();\n"
                        + "res;";
        Utils.assertWithAllModes_ES6("true", script);
    }

    /**
     * When a `construct` trap forwards `newTarget` via `Reflect.construct`, `new.target` inside the
     * target function equals the Proxy.
     */
    @Test
    public void newTargetIsProxyViaConstructTrapForwarding() {
        final String script =
                "  var res = '';\n"
                        + "function foo() {\n"
                        + "  res += (new.target === p);\n"
                        + "}\n"
                        + "var p = new Proxy(foo, {\n"
                        + "  construct: function(target, args, newTarget) {\n"
                        + "    return Reflect.construct(target, args, newTarget);\n"
                        + "  }\n"
                        + "});\n"
                        + "new p();\n"
                        + "res;";
        Utils.assertWithAllModes_ES6("true", script);
    }

    /**
     * A `construct` trap can substitute a different `newTarget`, which is then reflected in
     * `new.target` inside the target function.
     */
    @Test
    public void newTargetIsSubstitutedByConstructTrap() {
        final String script =
                "  var res = '';\n"
                        + "function foo() {\n"
                        + "  res += new.target.name;\n"
                        + "}\n"
                        + "function bar() {}\n"
                        + "var p = new Proxy(foo, {\n"
                        + "  construct: function(target, args, newTarget) {\n"
                        + "    return Reflect.construct(target, args, bar);\n"
                        + "  }\n"
                        + "});\n"
                        + "new p();\n"
                        + "res;";
        Utils.assertWithAllModes_ES6("bar", script);
    }

    /**
     * Passing an explicit third argument to `Reflect.construct` on a Proxy target is forwarded as
     * `newTarget` into the `construct` trap.
     */
    @Test
    public void newTargetExplicitViaReflectConstructOnProxy() {
        final String script =
                "  var res = '';\n"
                        + "function foo() {}\n"
                        + "function bar() {}\n"
                        + "var p = new Proxy(foo, {\n"
                        + "  construct: function(target, args, newTarget) {\n"
                        + "    res += (newTarget === bar);\n"
                        + "    return Reflect.construct(target, args, newTarget);\n"
                        + "  }\n"
                        + "});\n"
                        + "Reflect.construct(p, [], bar);\n"
                        + "res;";
        Utils.assertWithAllModes_ES6("true", script);
    }

    /**
     * Calling a Proxy-wrapped constructor normally (no `new`), which triggers the `apply` trap,
     * leaves `new.target` as `undefined`.
     */
    @Test
    public void newTargetUndefinedViaApplyTrap() {
        final String script =
                "  var res = '';\n"
                        + "function foo() {\n"
                        + "  res += typeof new.target;\n"
                        + "}\n"
                        + "var p = new Proxy(foo, {\n"
                        + "  apply: function(target, thisArg, args) {\n"
                        + "    return target.apply(thisArg, args);\n"
                        + "  }\n"
                        + "});\n"
                        + "p();\n"
                        + "res;";
        Utils.assertWithAllModes_ES6("undefined", script);
    }

    /**
     * Invoking a Proxy-wrapped constructor via `Function.prototype.call`, which triggers the
     * `apply` trap, leaves `new.target` as `undefined`.
     */
    @Test
    public void newTargetUndefinedViaApplyTrapCall() {
        final String script =
                "  var res = '';\n"
                        + "function foo() {\n"
                        + "  res += typeof new.target;\n"
                        + "}\n"
                        + "var p = new Proxy(foo, {\n"
                        + "  apply: function(target, thisArg, args) {\n"
                        + "    return target.apply(thisArg, args);\n"
                        + "  }\n"
                        + "});\n"
                        + "p.call(null);\n"
                        + "res;";
        Utils.assertWithAllModes_ES6("undefined", script);
    }

    /**
     * Simulates a derived constructor calling its base via `Reflect.construct(Base, args,
     * new.target)` through a Proxy-wrapped base — `new.target` inside the base reflects the outer
     * derived constructor, not the Proxy or the base itself.
     */
    @Test
    public void newTargetIsDerivedFunctionWhenExtendingProxiedBase() {
        final String script =
                "  var res = '';\n"
                        + "function Base() {\n"
                        + "  res += (new.target === Derived);\n"
                        + "}\n"
                        + "var ProxiedBase = new Proxy(Base, {\n"
                        + "  construct: function(target, args, newTarget) {\n"
                        + "    return Reflect.construct(target, args, newTarget);\n"
                        + "  }\n"
                        + "});\n"
                        + "function Derived() {\n"
                        + "  Reflect.construct(ProxiedBase, [], Derived);\n"
                        + "}\n"
                        + "new Derived();\n"
                        + "res;";
        Utils.assertWithAllModes_ES6("true", script);
    }

    /**
     * Constructing through two layers of Proxy, each forwarding `newTarget`, results in
     * `new.target` being the outermost Proxy.
     */
    @Test
    public void newTargetIsOutermostProxyWithNestedProxies() {
        final String script =
                "  var res = '';\n"
                        + "function foo() {\n"
                        + "  res += (new.target === outer);\n"
                        + "}\n"
                        + "var inner = new Proxy(foo, {\n"
                        + "  construct: function(target, args, newTarget) {\n"
                        + "    return Reflect.construct(target, args, newTarget);\n"
                        + "  }\n"
                        + "});\n"
                        + "var outer = new Proxy(inner, {\n"
                        + "  construct: function(target, args, newTarget) {\n"
                        + "    return Reflect.construct(target, args, newTarget);\n"
                        + "  }\n"
                        + "});\n"
                        + "new outer();\n"
                        + "res;";
        Utils.assertWithAllModes_ES6("true", script);
    }

    /**
     * Inside a `construct` trap function itself, `new.target` is `undefined`, since the trap is
     * invoked as an internal `[[Call]]`, not via `new`.
     */
    @Test
    public void newTargetUndefinedInsideConstructTrapItself() {
        final String script =
                "  var res = '';\n"
                        + "function foo() {}\n"
                        + "var p = new Proxy(foo, {\n"
                        + "  construct: function(target, args, newTarget) {\n"
                        + "    res += typeof new.target;\n"
                        + "    return Reflect.construct(target, args, newTarget);\n"
                        + "  }\n"
                        + "});\n"
                        + "new p();\n"
                        + "res;";
        Utils.assertWithAllModes_ES6("undefined", script);
    }

    /**
     * A revoked Proxy over a constructor is still a constructor and can be used as {@code
     * newTarget} for {@code Reflect.construct}. ProxyCreate copies the target's [[Construct]] when
     * the Proxy is created, and revoking it does not remove that internal method. The target's
     * construct trap ignores {@code newTarget}, so it must run once and its result must be
     * returned.
     *
     * @see <a href="https://github.com/mozilla/rhino/issues/2560">Rhino issue #2560</a>
     */
    @Test
    public void reflectConstructAcceptsRevokedConstructorProxyAsNewTarget() {
        final String script =
                "var res = '';\n"
                        + "var expected = {};\n"
                        + "var targetCalls = 0;\n"
                        + "var target = new Proxy(function () {}, {\n"
                        + "  construct: function () {\n"
                        + "    targetCalls++;\n"
                        + "    return expected;\n"
                        + "  }\n"
                        + "});\n"
                        + "var revoked = Proxy.revocable(function () {}, {});\n"
                        + "revoked.revoke();\n"
                        + "try {\n"
                        + "  res += 'revoked newTarget: ' + (Reflect.construct(target, [], revoked.proxy) === expected);\n"
                        + "} catch (error) {\n"
                        + "  res += 'revoked newTarget: ' + error.name;\n"
                        + "}\n"
                        + "res += ' / target trap calls: ' + targetCalls;\n"
                        + "res;";
        Utils.assertWithAllModes_ES6("revoked newTarget: true / target trap calls: 1", script);
    }

    /**
     * A Proxy over a non-constructor ({@code Function.prototype.call}) has no [[Construct]]
     * internal method, even if its handler defines a construct trap. {@code new} must throw a
     * TypeError before the trap is called.
     *
     * @see <a href="https://github.com/mozilla/rhino/issues/2560">Rhino issue #2560</a>
     */
    @Test
    public void proxyOverNonConstructorIsNotConstructableDespiteConstructTrap() {
        final String script =
                "var res = '';\n"
                        + "var expected = {};\n"
                        + "var nonConstructorCalls = 0;\n"
                        + "var nonConstructor = new Proxy(Function.prototype.call, {\n"
                        + "  construct: function () {\n"
                        + "    nonConstructorCalls++;\n"
                        + "    return expected;\n"
                        + "  }\n"
                        + "});\n"
                        + "try {\n"
                        + "  res += 'proxy over non-constructor: ' + (new nonConstructor() === expected);\n"
                        + "} catch (error) {\n"
                        + "  res += 'proxy over non-constructor: ' + error.name;\n"
                        + "}\n"
                        + "res += ' / non-constructor trap calls: ' + nonConstructorCalls;\n"
                        + "res;";
        Utils.assertWithAllModes_ES6(
                "proxy over non-constructor: TypeError / non-constructor trap calls: 0", script);
    }

    /**
     * A Proxy over a non-constructor has no [[Construct]] internal method, so {@code new} must fail
     * with "not a constructor" before [[Construct]] is entered. This holds even after the Proxy is
     * revoked; the revocation check of [[Construct]] must not be reached.
     *
     * @see <a href="https://github.com/mozilla/rhino/issues/2560">Rhino issue #2560</a>
     */
    @Test
    public void revokedProxyOverNonConstructorIsNotAConstructor() {
        final String script =
                "var res = '';\n"
                        + "var trapCalls = 0;\n"
                        + "var revocable = Proxy.revocable(Function.prototype.call, {\n"
                        + "  construct: function () {\n"
                        + "    trapCalls++;\n"
                        + "    return {};\n"
                        + "  }\n"
                        + "});\n"
                        + "revocable.revoke();\n"
                        + "try {\n"
                        + "  new revocable.proxy();\n"
                        + "  res += 'no error';\n"
                        + "} catch (error) {\n"
                        + "  res += error.name;\n"
                        + "  res += ' / not a constructor: ' + (error.message.indexOf('not a constructor') !== -1);\n"
                        + "  res += ' / revoked: ' + (error.message.indexOf('revoked') !== -1);\n"
                        + "}\n"
                        + "res += ' / trap calls: ' + trapCalls;\n"
                        + "res;";
        Utils.assertWithAllModes_ES6(
                "TypeError / not a constructor: true / revoked: false / trap calls: 0", script);
    }

    @Test
    public void ownKeysTrapSymbolKey() {
        String js =
                "var o = { a: 1 };\n"
                        + "o[Symbol('s')] = 2;\n"
                        + "var p = new Proxy(o, { ownKeys: function (t) { return Reflect.ownKeys(t); } });\n"
                        + "var r = [];\n"
                        + "try { r.push(JSON.stringify(p)); } catch (e) { r.push(e.name); }\n"
                        + "try { r.push(JSON.stringify(Object.entries(p))); } catch (e) { r.push(e.name); }\n"
                        + "try { r.push(Object.getOwnPropertyNames(p).join()); } catch (e) { r.push(e.name); }\n"
                        + "r.join(' ')";
        Utils.assertWithAllModes_ES6("{\"a\":1} [[\"a\",1]] a", js);
    }

    @Test
    public void ownKeysTrapConcatenatedKey() {
        String js =
                "var key = 'a';\n"
                        + "key += 'b';\n"
                        + "var p = new Proxy({ ab: 1 }, { ownKeys: function () { return [key]; } });\n"
                        + "var forIn = [];\n"
                        + "for (var k in p) forIn.push(k);\n"
                        + "JSON.stringify(p) + ' ' + JSON.stringify(Object.assign({}, p)) + ' '"
                        + " + JSON.stringify({ ...p }) + ' ' + forIn.join()";
        Utils.assertWithAllModes_ES6("{\"ab\":1} {\"ab\":1} {\"ab\":1} ab", js);
    }

    @Test
    public void ownKeysTrapIndexKeys() {
        String js =
                "var p = new Proxy({ 0: 'x', a: 1 },"
                        + " { ownKeys: function (t) { return Reflect.ownKeys(t); } });\n"
                        + "JSON.stringify(p) + ' ' + Object.keys(p).join() + ' '"
                        + " + JSON.stringify(Object.values(p))";
        Utils.assertWithAllModes_ES6("{\"0\":\"x\",\"a\":1} 0,a [\"x\",1]", js);
    }

    @Test
    public void ownKeysTrapNonExtensibleTarget() {
        String js =
                "var forward = { ownKeys: function (t) { return Reflect.ownKeys(t); } };\n"
                        + "var reversed = { ownKeys: function () { return ['b', 'a']; } };\n"
                        + "Reflect.ownKeys(new Proxy(Object.freeze({ 0: 'x' }), forward)).join() + ' '"
                        + " + Reflect.ownKeys(new Proxy(Object.preventExtensions({ a: 1, b: 2 }), reversed)).join()";
        Utils.assertWithAllModes_ES6("0 b,a", js);
    }

    @Test
    public void ownKeysTrapNonConfigurableIndexKey() {
        String js =
                "var a = [];\n"
                        + "Object.defineProperty(a, 0, { value: 1 });\n"
                        + "Reflect.ownKeys(new Proxy(a,"
                        + " { ownKeys: function () { return ['0', 'length']; } })).join()";
        Utils.assertWithAllModes_ES6("0,length", js);
    }

    @Test
    public void ownKeysTrapDuplicateConcatenatedKey() {
        String js =
                "var key = 'a';\n"
                        + "key += 'b';\n"
                        + "var p = new Proxy({}, { ownKeys: function () { return [key, 'ab']; } });\n"
                        + "try { Reflect.ownKeys(p); 'no error'; } catch (e) { e.name; }";
        Utils.assertWithAllModes_ES6("TypeError", js);
    }

    @Test
    public void ownKeysTrapStringObjectKey() {
        String js =
                "var p = new Proxy({}, { ownKeys: function () { return [new String('a')]; } });\n"
                        + "try { Reflect.ownKeys(p); 'no error'; } catch (e) { e.name; }";
        Utils.assertWithAllModes_ES6("TypeError", js);
    }

    @Test
    public void ownKeysTrapEnumerableKeysOnly() {
        String js =
                "var s = Symbol('s'), o = { a: 1 };\n"
                        + "o[s] = 2;\n"
                        + "Object.defineProperty(o, 'h', { value: 3, enumerable: false });\n"
                        + "var p = new Proxy(o, { ownKeys: function () { return ['a', 'h', 'missing', s]; } });\n"
                        + "Object.keys(p).join() + ' ' + Object.getOwnPropertyNames(p).join() + ' '"
                        + " + (Object.getOwnPropertySymbols(p)[0] === s)";
        Utils.assertWithAllModes_ES6("a a,h,missing true", js);
    }

    @Test
    public void getOwnPropertyDescriptorTrapGetsStringKey() {
        String js =
                "var types = [];\n"
                        + "var p = new Proxy({ 0: 'x' }, {\n"
                        + "  ownKeys: function (t) { return Reflect.ownKeys(t); },\n"
                        + "  getOwnPropertyDescriptor: function (t, k) {"
                        + " types.push(typeof k); return Reflect.getOwnPropertyDescriptor(t, k); }\n"
                        + "});\n"
                        + "Object.keys(p);\n"
                        + "Object.assign({}, p);\n"
                        + "types.join()";
        Utils.assertWithAllModes_ES6("string,string", js);
    }

    private static final String OWN_KEYS_HELPERS =
            "var s = Symbol('s');\n"
                    + "function forward(target, handler) {\n"
                    + "  handler = handler || {};\n"
                    + "  handler.ownKeys = function (t) { return Reflect.ownKeys(t); };\n"
                    + "  return new Proxy(target, handler);\n"
                    + "}\n"
                    + "function forInKeys(o) {\n"
                    + "  var r = [];\n"
                    + "  for (var k in o) r.push(typeof k + ':' + k);\n"
                    + "  return r.join();\n"
                    + "}\n"
                    + "function sample() {\n"
                    + "  var o = { a: 1, 0: 'x' };\n"
                    + "  o[s] = 2;\n"
                    + "  Object.defineProperty(o, 'h', { value: 3, enumerable: false });\n"
                    + "  return o;\n"
                    + "}\n";

    @Test
    public void forInOwnKeysTrapSkipsSymbolsAndNonEnumerableKeys() {
        String js = OWN_KEYS_HELPERS + "forInKeys(forward(sample()))";
        Utils.assertWithAllModes_ES6("string:0,string:a", js);
    }

    @Test
    public void forInOwnKeysTrapOrderAndMissingKeys() {
        String js =
                OWN_KEYS_HELPERS
                        + "forInKeys(new Proxy({ a: 1, b: 2 },"
                        + " { ownKeys: function () { return ['b', 'missing', 'a']; } }))";
        Utils.assertWithAllModes_ES6("string:b,string:a", js);
    }

    @Test
    public void forInOwnKeysTrapGetOwnPropertyDescriptor() {
        String js =
                OWN_KEYS_HELPERS
                        + "var log = [];\n"
                        + "var p = forward({ a: 1, b: 2 }, { getOwnPropertyDescriptor: function (t, k) {\n"
                        + "  log.push(k);\n"
                        + "  return k === 'b' ? undefined : Reflect.getOwnPropertyDescriptor(t, k); } });\n"
                        + "forInKeys(p) + ' ' + log.join()";
        Utils.assertWithAllModes_ES6("string:a a,b", js);
    }

    @Test
    public void forInOwnKeysTrapInheritedKeys() {
        String js =
                OWN_KEYS_HELPERS
                        + "var o = Object.create({ inherited: 1 });\n"
                        + "o.own = 1;\n"
                        + "forInKeys(forward(o))";
        Utils.assertWithAllModes_ES6("string:own,string:inherited", js);
    }

    @Test
    public void forInOwnKeysTrapProxyAsPrototype() {
        String js =
                OWN_KEYS_HELPERS
                        + "var o = Object.create(forward(sample()));\n"
                        + "o.own = 1;\n"
                        + "forInKeys(o)";
        Utils.assertWithAllModes_ES6("string:own,string:0,string:a", js);
    }

    @Test
    public void forInOwnKeysTrapNonExtensibleAndArrayTarget() {
        String js =
                OWN_KEYS_HELPERS
                        + "forInKeys(forward(Object.freeze({ 0: 'x', a: 1 }))) + ' '"
                        + " + forInKeys(forward([5, 6]))";
        Utils.assertWithAllModes_ES6("string:0,string:a string:0,string:1", js);
    }

    @Test
    public void spreadOwnKeysTrapSymbolAndNonEnumerableKeys() {
        String js =
                OWN_KEYS_HELPERS
                        + "var r = { ...forward(sample()) };\n"
                        + "JSON.stringify(r) + ' ' + r[s] + ' ' + ('h' in r)";
        Utils.assertWithAllModes_ES6("{\"0\":\"x\",\"a\":1} 2 false", js);
    }

    @Test
    public void spreadOwnKeysTrapOrderAndMissingKeys() {
        String js =
                OWN_KEYS_HELPERS
                        + "JSON.stringify({ ...new Proxy({ a: 1, b: 2 },"
                        + " { ownKeys: function () { return ['b', 'missing', 'a']; } }) })";
        Utils.assertWithAllModes_ES6("{\"b\":2,\"a\":1}", js);
    }

    @Test
    public void spreadOwnKeysTrapWithLiteralProperties() {
        String js =
                OWN_KEYS_HELPERS
                        + "JSON.stringify({ z: 0, ...forward({ a: 1, 0: 2 }), y: 3 }) + ' '"
                        + " + JSON.stringify({ a: 0, ...forward({ a: 1 }), b: 9 })";
        Utils.assertWithAllModes_ES6("{\"0\":2,\"z\":0,\"a\":1,\"y\":3} {\"a\":1,\"b\":9}", js);
    }

    @Test
    public void spreadOwnKeysTrapNonExtensibleAndArrayTarget() {
        String js =
                OWN_KEYS_HELPERS
                        + "JSON.stringify({ ...forward(Object.freeze({ 0: 'x', a: 1 })) }) + ' '"
                        + " + JSON.stringify({ ...forward([5, 6]) })";
        Utils.assertWithAllModes_ES6("{\"0\":\"x\",\"a\":1} {\"0\":5,\"1\":6}", js);
    }

    @Test
    public void objectRestOwnKeysTrap() {
        String js =
                OWN_KEYS_HELPERS
                        + "var { a, ...rest } = forward(sample());\n"
                        + "JSON.stringify(rest) + ' ' + rest[s] + ' ' + a";
        Utils.assertWithAllModes_ES6("{\"0\":\"x\"} 2 1", js);
    }

    private static final String PROXY_WITH_OTHER_PROTOTYPE =
            "var s = Symbol('s'), log = [];\n"
                    + "function proxy(handler) {\n"
                    + "  var proto = { inherited: 'target', 0: 'target' };\n"
                    + "  proto[s] = 'target';\n"
                    + "  var other = { inherited: 'other', 0: 'other' };\n"
                    + "  other[s] = 'other';\n"
                    + "  handler.getPrototypeOf = function () { log.push('getPrototypeOf'); return other; };\n"
                    + "  return new Proxy(Object.create(proto), handler);\n"
                    + "}\n";

    @Test
    public void getWithoutTrapUsesPrototypeChainOfTarget() {
        String js =
                PROXY_WITH_OTHER_PROTOTYPE
                        + "var p = proxy({});\n"
                        + "[p.inherited, p[0], p[s], String(p.missing), Reflect.get(p, 'inherited'),"
                        + " log.length].join()";
        Utils.assertWithAllModes_ES6("target,target,target,undefined,target,0", js);
    }

    @Test
    public void getTrapUndefinedOrNullUsesPrototypeChainOfTarget() {
        String js =
                PROXY_WITH_OTHER_PROTOTYPE
                        + "[proxy({ get: undefined }).inherited, proxy({ get: null }).inherited,"
                        + " log.length].join()";
        Utils.assertWithAllModes_ES6("target,target,0", js);
    }

    @Test
    public void getWithoutTrapProxyAsPrototype() {
        String js =
                PROXY_WITH_OTHER_PROTOTYPE
                        + "var o = Object.create(proxy({}));\n"
                        + "[o.inherited, o[0], o[s], log.length].join()";
        Utils.assertWithAllModes_ES6("target,target,target,0", js);
    }

    @Test
    public void getWithoutTrapPassesReceiverToGetter() {
        String js =
                "var proto = { get me() { return this; } };\n"
                        + "var p = new Proxy(Object.create(proto), {});\n"
                        + "var o = Object.create(p), r = {};\n"
                        + "[p.me === p, o.me === o, Reflect.get(p, 'me', r) === r,"
                        + " p.__proto__ === proto].join()";
        Utils.assertWithAllModes_ES6("true,true,true,true", js);
    }

    @Test
    public void getWithoutTrapNestedProxies() {
        String js =
                "var log = [];\n"
                        + "var inner = new Proxy(Object.create({ x: 1 }),"
                        + " { getPrototypeOf: function () { log.push('inner'); return { x: 2 }; } });\n"
                        + "var outer = new Proxy(inner,"
                        + " { getPrototypeOf: function () { log.push('outer'); return { x: 3 }; } });\n"
                        + "outer.x + ' ' + log.length";
        Utils.assertWithAllModes_ES6("1 0", js);
    }

    @Test
    public void getWithoutTrapIncrementWritesToTarget() {
        String js =
                "var proto = { n: 1 }, target = Object.create(proto);\n"
                        + "var p = new Proxy(target, { getPrototypeOf: function () { return { n: 100 }; } });\n"
                        + "p.n++;\n"
                        + "[p.n, target.n, target.hasOwnProperty('n'), proto.n].join()";
        Utils.assertWithAllModes_ES6("2,2,true,1", js);
    }

    @Test
    public void getWithoutTrapIgnoresKeysOnlyOnTrapPrototype() {
        String js =
                "var sym = Symbol('s'), calls = 0;\n"
                        + "var fake = { b: 'onlyFake', 1: 'onlyFake1' };\n"
                        + "fake[sym] = 'fakeSym';\n"
                        + "var p = new Proxy({}, { getPrototypeOf: function () { calls++; return fake; } });\n"
                        + "[String(p.b), String(p[1]), String(p[sym]), String(Reflect.get(p, 'b')), calls]"
                        + ".join()";
        Utils.assertWithAllModes_ES6("undefined,undefined,undefined,undefined,0", js);
    }

    @Test
    public void regExpFromProxyDoesNotCallGetPrototypeOf() {
        String js =
                "var p = new Proxy({}, { getPrototypeOf: function () {"
                        + " throw new RangeError('getPrototypeOf called'); } });\n"
                        + "String(new RegExp(p))";
        Utils.assertWithAllModes_ES6("/[object Object]/", js);
    }

    private static final String OWN_KEYS_PROXY =
            "function desc(e) {\n"
                    + "  return { value: 'v', enumerable: e, configurable: true, writable: true };\n"
                    + "}\n"
                    + "var log = [];\n"
                    + "var p = new Proxy({}, {\n"
                    + "  ownKeys: function() { return ['a', 'b', '1']; },\n"
                    + "  getOwnPropertyDescriptor: function(t, k) {\n"
                    + "    log.push('gopd:' + k);\n"
                    + "    return k === 'b' ? desc(false) : desc(true);\n"
                    + "  },\n"
                    + "  get: function(t, k) { log.push('get:' + k); return 'v' + k; },\n"
                    + "  has: function() { throw new Error('has called'); }\n"
                    + "});\n";

    @Test
    public void assignUsesGetOwnPropertyDescriptorTrap() {
        String js = OWN_KEYS_PROXY + "JSON.stringify(Object.assign({}, p)) + ' ' + log.join()";
        Utils.assertWithAllModes_ES6(
                "{\"1\":\"v1\",\"a\":\"va\"} gopd:a,get:a,gopd:b,gopd:1,get:1", js);
    }

    @Test
    public void entriesUsesGetOwnPropertyDescriptorTrap() {
        String js = OWN_KEYS_PROXY + "JSON.stringify(Object.entries(p))";
        Utils.assertWithAllModes_ES6("[[\"a\",\"va\"],[\"1\",\"v1\"]]", js);
    }

    @Test
    public void valuesUsesGetOwnPropertyDescriptorTrap() {
        String js = OWN_KEYS_PROXY + "JSON.stringify(Object.values(p))";
        Utils.assertWithAllModes_ES6("[\"va\",\"v1\"]", js);
    }

    @Test
    public void assignSymbolUsesGetOwnPropertyDescriptorTrap() {
        String js =
                "var sym = Symbol('s');\n"
                        + "var p = new Proxy({}, {\n"
                        + "  ownKeys: function() { return [sym]; },\n"
                        + "  getOwnPropertyDescriptor: function() {"
                        + " return { value: 1, enumerable: true, configurable: true }; },\n"
                        + "  get: function() { return 'sv'; }\n"
                        + "});\n"
                        + "Object.assign({}, p)[sym]";
        Utils.assertWithAllModes_ES6("sv", js);
    }

    @Test
    public void assignSkipsKeysWithoutDescriptor() {
        String js =
                "var p = new Proxy({}, {\n"
                        + "  ownKeys: function() { return ['x']; },\n"
                        + "  getOwnPropertyDescriptor: function() { return undefined; },\n"
                        + "  get: function() { return 1; }\n"
                        + "});\n"
                        + "JSON.stringify(Object.assign({}, p))";
        Utils.assertWithAllModes_ES6("{}", js);
    }

    @Test
    public void assignWithoutTrapsUsesTarget() {
        String js =
                "var target = { a: 1 };\n"
                        + "Object.defineProperty(target, 'b', { value: 2, enumerable: false });\n"
                        + "JSON.stringify(Object.assign({}, new Proxy(target, {})))";
        Utils.assertWithAllModes_ES6("{\"a\":1}", js);
    }

    @Test
    public void assignProcessesKeysInOwnKeysOrder() {
        String js =
                "var sym = Symbol('s'), log = [];\n"
                        + "var p = new Proxy({}, {\n"
                        + "  ownKeys: function() { return [sym, 'foo', '0']; },\n"
                        + "  getOwnPropertyDescriptor: function(t, k) { log.push(String(k)); }\n"
                        + "});\n"
                        + "Object.assign({}, p);\n"
                        + "log.join()";
        Utils.assertWithAllModes_ES6("Symbol(s),foo,0", js);
    }

    @Test
    public void entriesCallsGetOwnPropertyDescriptorOncePerKey() {
        String js = OWN_KEYS_PROXY + "Object.entries(p);\n" + "log.join()";
        Utils.assertWithAllModes_ES6("gopd:a,get:a,gopd:b,gopd:1,get:1", js);
    }

    /** A property read must call only the "get" trap, in compiled mode as well. */
    @Test
    public void getDoesNotInvokeHasTrap() {
        final String script =
                "var log = [];\n"
                        + "var p = new Proxy({}, {\n"
                        + "  get(t, k, r) { log.push('get:' + String(k)); return Reflect.get(t, k, r); },\n"
                        + "  has(t, k) { log.push('has:' + String(k)); return k in t; },\n"
                        + "  getOwnPropertyDescriptor(t, k) { log.push('gopd:' + String(k));"
                        + " return Reflect.getOwnPropertyDescriptor(t, k); }\n"
                        + "});\n"
                        + "p.x; p.length; p[1];\n"
                        + "log.join(',');";
        Utils.assertWithAllModes_ES6("get:x,get:length,get:1", script);
    }

    /**
     * Reading a non-writable, non-configurable property through a Proxy must still use the trap.
     */
    @Test
    public void getOfConstantLikePropertyStillCallsTrap() {
        final String script =
                "var target = {};\n"
                        + "Object.defineProperty(target, 'c', { value: 1, writable: false, configurable: false });\n"
                        + "var n = 0;\n"
                        + "var p = new Proxy(target, { get(t, k, r) { n++; return Reflect.get(t, k, r); } });\n"
                        + "function read() { return p.c; }\n"
                        + "read(); read(); read();\n"
                        + "n;";
        Utils.assertWithAllModes_ES6(3, script);
    }

    /**
     * hasOwnProperty, Object.hasOwn and propertyIsEnumerable use [[GetOwnProperty]], so the has
     * trap must not affect them.
     */
    @Test
    public void hasOwnPropertyDoesNotInvokeHasTrap() {
        final String script =
                "var p = new Proxy({a: 1}, { has() { return false; } });\n"
                        + "[p.hasOwnProperty('a'), Object.hasOwn(p, 'a'),"
                        + " p.propertyIsEnumerable('a'), 'a' in p].join(',');";
        Utils.assertWithAllModes_ES6("true,true,true,false", script);

        final String missing =
                "var p = new Proxy({}, {\n"
                        + "  has() { return true; },\n"
                        + "  getOwnPropertyDescriptor() { return undefined; }\n"
                        + "});\n"
                        + "[p.hasOwnProperty('a'), p.propertyIsEnumerable('a'), 'a' in p].join(',');";
        Utils.assertWithAllModes_ES6("false,false,true", missing);

        final String symbolAndIndex =
                "var s = Symbol();\n"
                        + "var p = new Proxy({[s]: 1}, { has() { return false; } });\n"
                        + "var arr = new Proxy([10, 20], { has() { return false; } });\n"
                        + "[p.hasOwnProperty(s), p.propertyIsEnumerable(s),"
                        + " arr.hasOwnProperty(0), arr.hasOwnProperty('length'),"
                        + " arr.propertyIsEnumerable(1)].join(',');";
        Utils.assertWithAllModes_ES6("true,true,true,true,true", symbolAndIndex);

        final String nonEnumerable =
                "var p = new Proxy({a: 1}, {\n"
                        + "  getOwnPropertyDescriptor() {\n"
                        + "    return {value: 1, enumerable: false, configurable: true};\n"
                        + "  }\n"
                        + "});\n"
                        + "[p.hasOwnProperty('a'), p.propertyIsEnumerable('a')].join(',');";
        Utils.assertWithAllModes_ES6("true,false", nonEnumerable);
    }
}
