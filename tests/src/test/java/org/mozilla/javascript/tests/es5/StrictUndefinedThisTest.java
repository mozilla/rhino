/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/. */

package org.mozilla.javascript.tests.es5;

import org.junit.jupiter.api.Test;
import org.mozilla.javascript.testutils.Utils;

/**
 * Strict functions called without a this value (or bound to undefined/null) must see the real
 * undefined/null and never the global object (ES5 10.4.3, issue #442, PR #443).
 */
public class StrictUndefinedThisTest {

    private static final String SETUP =
            "var global = this;\n"
                    + "function s() {\n"
                    + "  'use strict';\n"
                    + "  if (this === global) return 'global';\n"
                    + "  if (this === undefined) return 'undefined';\n"
                    + "  if (this === null) return 'null';\n"
                    + "  return typeof this;\n"
                    + "}\n"
                    + "function ns() { return this === global ? 'global' : typeof this; }\n";

    private static void assertThis(String expected, String expression) {
        Utils.assertWithAllModes_ES6(expected, SETUP + expression);
    }

    // --- bind (test262 language/function-code/10.4.3-1-76 .. 78)

    @Test
    public void bindWithoutArgument() {
        assertThis("undefined", "s.bind()();");
    }

    @Test
    public void bindUndefined() {
        assertThis("undefined", "s.bind(undefined)();");
    }

    @Test
    public void bindNull() {
        assertThis("null", "s.bind(null)();");
    }

    @Test
    public void bindUndefinedWithArguments() {
        Utils.assertWithAllModes_ES6(
                "undefined 1,2",
                "function f(a, b) { 'use strict'; return typeof this + ' ' + a + ',' + b; }\n"
                        + "f.bind(undefined, 1)(2);");
    }

    @Test
    public void bindUndefinedIgnoresCallThis() {
        assertThis("undefined", "s.bind(undefined).call({});");
    }

    @Test
    public void bindUndefinedIgnoresApplyThis() {
        assertThis("undefined", "s.bind(undefined).apply({});");
    }

    @Test
    public void bindUndefinedIgnoresMethodThis() {
        assertThis("undefined", "var o = {m: s.bind(undefined)}; o.m();");
    }

    @Test
    public void bindUndefinedThenBindObject() {
        assertThis("undefined", "s.bind(undefined).bind({})();");
    }

    @Test
    public void bindUndefinedReflectApply() {
        assertThis("undefined", "Reflect.apply(s.bind(undefined), {}, []);");
    }

    @Test
    public void bindUndefinedAsCallback() {
        assertThis("undefined", "[1].map(s.bind(undefined))[0];");
    }

    @Test
    public void bindUndefinedConstruct() {
        Utils.assertWithAllModes_ES6(
                "object 1",
                "function C() { 'use strict'; this.x = 1; }\n"
                        + "var o = new (C.bind(undefined))();\n"
                        + "typeof o + ' ' + o.x;");
    }

    @Test
    public void bindUndefinedBuiltIn() {
        Utils.assertWithAllModes_ES6(
                "[object Undefined]", "Object.prototype.toString.bind(undefined)();");
    }

    @Test
    public void bindNullBuiltIn() {
        Utils.assertWithAllModes_ES6("[object Null]", "Object.prototype.toString.bind(null)();");
    }

    @Test
    public void bindUndefinedBuiltInThrows() {
        Utils.assertWithAllModes_ES6(
                "TypeError",
                "try { Array.prototype.at.bind(undefined)(0); 'no error'; } catch (e) { e.name; }");
    }

    // --- non-strict targets still get the global object (10.4.3-1-95 .. 97)

    @Test
    public void nonStrictBindWithoutArgument() {
        assertThis("global", "ns.bind()();");
    }

    @Test
    public void nonStrictBindUndefined() {
        assertThis("global", "ns.bind(undefined)();");
    }

    @Test
    public void nonStrictBindNull() {
        assertThis("global", "ns.bind(null)();");
    }

    @Test
    public void nonStrictBindUndefinedFromStrictCaller() {
        assertThis("global", "(function () { 'use strict'; return ns.bind(undefined)(); })();");
    }

    // --- the this value inside strict code is the real undefined

    @Test
    public void plainCallTypeofThis() {
        Utils.assertWithAllModes_ES6(
                "undefined", "function f() { 'use strict'; return typeof this; } f();");
    }

    @Test
    public void callUndefinedTypeofThis() {
        Utils.assertWithAllModes_ES6(
                "undefined",
                "function f() { 'use strict'; return typeof this; } f.call(undefined);");
    }

    @Test
    public void callWithoutArgumentTypeofThis() {
        Utils.assertWithAllModes_ES6(
                "undefined", "function f() { 'use strict'; return typeof this; } f.call();");
    }

    @Test
    public void applyUndefinedTypeofThis() {
        Utils.assertWithAllModes_ES6(
                "undefined",
                "function f() { 'use strict'; return typeof this; } f.apply(undefined);");
    }

    @Test
    public void bindUndefinedTypeofThis() {
        Utils.assertWithAllModes_ES6(
                "undefined",
                "function f() { 'use strict'; return typeof this; } f.bind(undefined)();");
    }

    @Test
    public void plainCallPropertyReadThrows() {
        Utils.assertWithAllModes_ES6(
                "TypeError",
                "function f() { 'use strict'; return this.x; }\n"
                        + "try { f(); 'no error'; } catch (e) { e.name; }");
    }

    @Test
    public void callUndefinedPropertyReadThrows() {
        Utils.assertWithAllModes_ES6(
                "TypeError",
                "function f() { 'use strict'; return this.x; }\n"
                        + "try { f.call(undefined); 'no error'; } catch (e) { e.name; }");
    }

    @Test
    public void bindUndefinedPropertyReadThrows() {
        Utils.assertWithAllModes_ES6(
                "TypeError",
                "function f() { 'use strict'; return this.x; }\n"
                        + "try { f.bind(undefined)(); 'no error'; } catch (e) { e.name; }");
    }

    @Test
    public void callUndefinedPropertyWriteThrows() {
        Utils.assertWithAllModes_ES6(
                "TypeError",
                "function f() { 'use strict'; this.x = 1; }\n"
                        + "try { f.call(undefined); 'no error'; } catch (e) { e.name; }");
    }

    @Test
    public void bindUndefinedStringOfThis() {
        Utils.assertWithAllModes_ES6(
                "undefined", "function f() { 'use strict'; return String(this); } f.bind()();");
    }

    @Test
    public void callUndefinedReturnsUndefined() {
        Utils.assertWithAllModes_ES6(
                "true",
                "function f() { 'use strict'; return this; }\n" + "String(f.call() === void 0);");
    }

    @Test
    public void strictGeneratorTypeofThis() {
        Utils.assertWithAllModes_ES6(
                "undefined",
                "function* g() { 'use strict'; yield typeof this; }\n" + "g().next().value;");
    }

    // --- primitive receivers are passed unboxed to strict methods

    private static final String PRIMITIVE_SETUP =
            "var sym = Symbol('m');\n"
                    + "String.prototype[sym] = function () { 'use strict'; return typeof this; };\n"
                    + "String.prototype.plain = function () { 'use strict'; return typeof this; };\n"
                    + "var key = 'plain';\n";

    @Test
    public void primitivePropertyCallThis() {
        Utils.assertWithAllModes_ES6("string", PRIMITIVE_SETUP + "'abc'.plain();");
    }

    @Test
    public void primitiveStringElementCallThis() {
        Utils.assertWithAllModes_ES6("string", PRIMITIVE_SETUP + "'abc'[key]();");
    }

    @Test
    public void primitiveSymbolElementCallThis() {
        Utils.assertWithAllModes_ES6("string", PRIMITIVE_SETUP + "'abc'[sym]();");
    }
}
