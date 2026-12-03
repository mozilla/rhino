package org.mozilla.javascript.tests;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;
import org.mozilla.javascript.Context;
import org.mozilla.javascript.testutils.Utils;

class ArgumentsPropertiesTest {

    @Test
    void sloppyProperties() {
        Utils.assertWithAllModes_ES6(
                "0,1,length,callee|true|2|false",
                "function f() {\n"
                        + "  var d = Object.getOwnPropertyDescriptor(arguments, 'callee');\n"
                        + "  return Object.getOwnPropertyNames(arguments).join() + '|'\n"
                        + "    + (arguments.callee === f) + '|' + arguments.length + '|'\n"
                        + "    + d.enumerable;\n"
                        + "}\n"
                        + "f(1, 2)");
    }

    @Test
    void sloppyIterator() {
        Utils.assertWithAllModes_ES6(
                "1,2", "function f() { return Array.from(arguments).join(); }\n" + "f(1, 2)");
    }

    @Test
    void strictCalleeDescriptor() {
        Utils.assertWithAllModes_ES6(
                "true|true|false|false|false",
                "function f() {\n"
                        + "  'use strict';\n"
                        + "  var d = Object.getOwnPropertyDescriptor(arguments, 'callee');\n"
                        + "  return (typeof d.get === 'function') + '|' + (d.get === d.set) + '|'\n"
                        + "    + d.enumerable + '|' + d.configurable + '|'\n"
                        + "    + arguments.hasOwnProperty('caller');\n"
                        + "}\n"
                        + "f()");
    }

    @Test
    void strictCalleeThrows() {
        Utils.assertWithAllModes_ES6(
                "TypeError|TypeError",
                "function f() {\n"
                        + "  'use strict';\n"
                        + "  var r = [];\n"
                        + "  try { arguments.callee; } catch (e) { r.push(e.name); }\n"
                        + "  try { arguments.callee = 1; } catch (e) { r.push(e.name); }\n"
                        + "  return r.join('|');\n"
                        + "}\n"
                        + "f()");
    }

    @Test
    void legacyStrictPoisonsCaller() {
        Utils.assertWithAllModes_1_8(
                "TypeError|TypeError|true",
                "function f() {\n"
                        + "  'use strict';\n"
                        + "  var r = [];\n"
                        + "  try { arguments.caller; } catch (e) { r.push(e.name); }\n"
                        + "  try { arguments.callee; } catch (e) { r.push(e.name); }\n"
                        + "  r.push(arguments.__lookupGetter__('caller')"
                        + " === arguments.__lookupGetter__('callee'));\n"
                        + "  return r.join('|');\n"
                        + "}\n"
                        + "f()");
    }

    @Test
    void strictCalleeRedefinition() {
        Utils.assertWithAllModes_ES6(
                "ok|TypeError",
                "function f() {\n"
                        + "  'use strict';\n"
                        + "  var r = [];\n"
                        + "  var d = Object.getOwnPropertyDescriptor(arguments, 'callee');\n"
                        + "  Object.defineProperty(arguments, 'callee', {get: d.get});\n"
                        + "  r.push(Object.getOwnPropertyDescriptor(arguments, 'callee').set === d.set"
                        + " ? 'ok' : 'lost setter');\n"
                        + "  try { Object.defineProperty(arguments, 'callee', {get: function() {}}); }"
                        + " catch (e) { r.push(e.name); }\n"
                        + "  return r.join('|');\n"
                        + "}\n"
                        + "f()");
    }

    @Test
    void lengthRedefinedAsAccessor() {
        Utils.assertWithAllModes_ES6(
                "42|true",
                "function f() {\n"
                        + "  Object.defineProperty(arguments, 'length', {get: function() { return 42; }});\n"
                        + "  return arguments.length + '|' + (arguments.callee === f);\n"
                        + "}\n"
                        + "f(1, 2)");
    }

    @Test
    void frozenStrictArguments() {
        Utils.assertWithAllModes_ES6(
                "true|function",
                "function f() {\n"
                        + "  'use strict';\n"
                        + "  Object.freeze(arguments);\n"
                        + "  var d = Object.getOwnPropertyDescriptor(arguments, 'callee');\n"
                        + "  return Object.isFrozen(arguments) + '|' + typeof d.get;\n"
                        + "}\n"
                        + "f(1)");
    }

    @Test
    void threadSafeObjects() {
        Utils.runWithAllModes(
                Utils.contextFactoryWithFeatures(Context.FEATURE_THREAD_SAFE_OBJECTS),
                cx -> {
                    cx.setLanguageVersion(Context.VERSION_ES6);
                    var scope = cx.initStandardObjects();
                    var result =
                            cx.evaluateString(
                                    scope,
                                    "function f() { return arguments.length + '|' + (arguments.callee === f); }\n"
                                            + "function g() { 'use strict'; try { arguments.callee; }"
                                            + " catch (e) { return e.name; } }\n"
                                            + "f(1, 2) + '|' + g()",
                                    "test",
                                    1,
                                    null);
                    assertEquals("2|true|TypeError", result);
                    return null;
                });
    }
}
