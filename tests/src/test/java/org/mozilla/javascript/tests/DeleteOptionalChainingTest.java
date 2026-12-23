/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/. */

package org.mozilla.javascript.tests;

import org.junit.jupiter.api.Test;
import org.mozilla.javascript.testutils.Utils;

/**
 * delete for an optional chain; if there is no object, there is nothing to delete, the result is
 * true and the property expression is not evaluated.
 */
public class DeleteOptionalChainingTest {

    @Test
    public void elemNull() {
        String code = "var o = null;\n" + "String(delete o?.['a']);";
        Utils.assertWithAllModes_ES6("true", code);
    }

    @Test
    public void elemUndefined() {
        String code = "var o;\n" + "String(delete o?.['a']);";
        Utils.assertWithAllModes_ES6("true", code);
    }

    @Test
    public void elemDeletes() {
        String code = "var o = {a: 1, b: 2};\n" + "String(delete o?.['a']) + JSON.stringify(o);";
        Utils.assertWithAllModes_ES6("true{\"b\":2}", code);
    }

    @Test
    public void propNull() {
        String code = "var o = null;\n" + "String(delete o?.a);";
        Utils.assertWithAllModes_ES6("true", code);
    }

    @Test
    public void propUndefined() {
        String code = "var o;\n" + "String(delete o?.a);";
        Utils.assertWithAllModes_ES6("true", code);
    }

    @Test
    public void propDeletes() {
        String code = "var o = {a: 1, b: 2};\n" + "String(delete o?.a) + JSON.stringify(o);";
        Utils.assertWithAllModes_ES6("true{\"b\":2}", code);
    }

    @Test
    public void keyNotEvaluated() {
        String code = "var o = null, n = 0;\n" + "String(delete o?.[n++]) + n;";
        Utils.assertWithAllModes_ES6("true0", code);
    }

    @Test
    public void keyEvaluatedOnce() {
        String code =
                "var o = {0: 1}, n = 0;\n" + "String(delete o?.[n++]) + n + JSON.stringify(o);";
        Utils.assertWithAllModes_ES6("true1{}", code);
    }

    @Test
    public void chainPropNull() {
        String code = "var o = null;\n" + "String(delete o?.a.b);";
        Utils.assertWithAllModes_ES6("true", code);
    }

    @Test
    public void chainLongNull() {
        String code = "var o = null;\n" + "String(delete o?.a.b.c);";
        Utils.assertWithAllModes_ES6("true", code);
    }

    @Test
    public void chainDeletes() {
        String code = "var o = {a: {b: 1}};\n" + "String(delete o?.a.b) + JSON.stringify(o);";
        Utils.assertWithAllModes_ES6("true{\"a\":{}}", code);
    }

    @Test
    public void chainMiddle() {
        String code = "var o = {};\n" + "String(delete o.a?.b);";
        Utils.assertWithAllModes_ES6("true", code);
    }

    @Test
    public void chainMiddleDeep() {
        String code = "var o = {};\n" + "String(delete o.a?.b.c);";
        Utils.assertWithAllModes_ES6("true", code);
    }

    @Test
    public void doubleOptional() {
        String code = "var o = {};\n" + "String(delete o?.a?.b);";
        Utils.assertWithAllModes_ES6("true", code);
    }

    @Test
    public void callInChain() {
        String code = "var o = null;\n" + "String(delete o?.f().x);";
        Utils.assertWithAllModes_ES6("true", code);
    }

    @Test
    public void callInChainDeletes() {
        String code =
                "var p = {x: 1}; var o = {f() { return p; }};\n"
                        + "String(delete o?.f().x) + JSON.stringify(p);";
        Utils.assertWithAllModes_ES6("true{}", code);
    }

    @Test
    public void optionalCall() {
        String code = "var o = {};\n" + "String(delete o.f?.().x);";
        Utils.assertWithAllModes_ES6("true", code);
    }

    @Test
    public void nonConfigurable() {
        String code = "var o = Object.freeze({a: 1});\n" + "String(delete o?.a);";
        Utils.assertWithAllModes_ES6("false", code);
    }

    @Test
    public void strictNonConfigurable() {
        String code =
                "'use strict';\n"
                        + "var o = Object.freeze({a: 1});\n"
                        + "var r;\n"
                        + "try { r = delete o?.a; } catch (e) { r = e.name; }\n"
                        + "String(r);";
        Utils.assertWithAllModes_ES6("TypeError", code);
    }

    @Test
    public void strictNull() {
        String code = "'use strict';\n" + "var o = null;\n" + "String(delete o?.a);";
        Utils.assertWithAllModes_ES6("true", code);
    }

    @Test
    public void inFunctionLocal() {
        String code = "function f(o) { return delete o?.a; }\n" + "String(f(null)) + f({a: 1});";
        Utils.assertWithAllModes_ES6("truetrue", code);
    }

    @Test
    public void inFunctionKey() {
        String code =
                "function f(o, k) { return delete o?.[k]; }\n"
                        + "String(f(null, 1)) + f({1: 1}, 1);";
        Utils.assertWithAllModes_ES6("truetrue", code);
    }

    @Test
    public void asStatement() {
        String code = "var o = null; delete o?.a; delete o?.['a'];\n" + "'ok';";
        Utils.assertWithAllModes_ES6("ok", code);
    }

    @Test
    public void inExpression() {
        String code = "var o = null;\n" + "[1, delete o?.a, 2, delete o?.['b'], 3].join();";
        Utils.assertWithAllModes_ES6("1,true,2,true,3", code);
    }

    @Test
    public void inCall() {
        String code = "var o = null;\n" + "String([].concat(1, delete o?.a.b, 2));";
        Utils.assertWithAllModes_ES6("1,true,2", code);
    }

    @Test
    public void inCondition() {
        String code = "var o = null;\n" + "(delete o?.a) ? 'y' : 'n';";
        Utils.assertWithAllModes_ES6("y", code);
    }

    @Test
    public void undefinedLiteral() {
        String code = "String(delete undefined?.a);";
        Utils.assertWithAllModes_ES6("true", code);
    }

    @Test
    public void falsyBase() {
        String code = "String(delete (0)?.a) + (delete ''?.a) + (delete false?.a);";
        Utils.assertWithAllModes_ES6("truetruetrue", code);
    }

    @Test
    public void parenthesizedChain() {
        String code =
                "var o = null;\n"
                        + "var r;\n"
                        + "try { r = String(delete (o?.a).b); } catch (e) { r = e.name; }\n"
                        + "r;";
        Utils.assertWithAllModes_ES6("TypeError", code);
    }

    @Test
    public void nonOptionalNull() {
        String code =
                "var o = null;\n"
                        + "var r;\n"
                        + "try { r = String(delete o.a); } catch (e) { r = e.name; }\n"
                        + "r;";
        Utils.assertWithAllModes_ES6("TypeError", code);
    }

    @Test
    public void nonOptionalElemNull() {
        String code =
                "var o = null;\n"
                        + "var r;\n"
                        + "try { r = String(delete o['a']); } catch (e) { r = e.name; }\n"
                        + "r;";
        Utils.assertWithAllModes_ES6("TypeError", code);
    }

    @Test
    public void symbolKey() {
        String code = "var s = Symbol(); var o = {[s]: 1};\n" + "String(delete o?.[s]) + (s in o);";
        Utils.assertWithAllModes_ES6("truefalse", code);
    }

    @Test
    public void array() {
        String code = "var a = [1,2,3];\n" + "String(delete a?.[1]) + (1 in a);";
        Utils.assertWithAllModes_ES6("truefalse", code);
    }

    @Test
    public void proto() {
        String code = "var o = null;\n" + "String(delete o?.__proto__);";
        Utils.assertWithAllModes_ES6("true", code);
    }

    @Test
    public void protoDeletes() {
        String code = "var o = {};\n" + "String(delete o?.__proto__);";
        Utils.assertWithAllModes_ES6("true", code);
    }

    @Test
    public void generatorKey() {
        String code =
                "function* g(o) { return delete o?.[yield 1]; }\n"
                        + "var i = g({a: 1});\n"
                        + "i.next();\n"
                        + "String(i.next('a').value) + g(null).next().value;";
        Utils.assertWithAllModes_ES6("truetrue", code);
    }

    @Test
    public void loop() {
        String code =
                "var r = [];\n"
                        + "for (var o of [null, {a: 1}, undefined, {}]) r.push(delete o?.a);\n"
                        + "r.join();";
        Utils.assertWithAllModes_ES6("true,true,true,true", code);
    }

    @Test
    public void superBase() {
        String code =
                "var o = {__proto__: {}, m() { return delete this.q?.a.b; }};\n" + "String(o.m());";
        Utils.assertWithAllModes_ES6("true", code);
    }

    @Test
    public void parenthesized() {
        String code = "var o = null;\n" + "String(delete (o?.a));";
        Utils.assertWithAllModes_ES6("true", code);
    }

    @Test
    public void methodKeyThrows() {
        String code = "var o = null;\n" + "String(delete o?.[nope()]);";
        Utils.assertWithAllModes_ES6("true", code);
    }

    @Test
    public void keyThrows() {
        String code =
                "var o = {};\n"
                        + "var r;\n"
                        + "try { r = delete o?.[nope()]; } catch (e) { r = e.name; }\n"
                        + "String(r);";
        Utils.assertWithAllModes_ES6("ReferenceError", code);
    }

    @Test
    public void numberKeyLocal() {
        String code =
                "function f(o) { var i = 1; return delete o?.[i]; }\n"
                        + "String(f(null)) + f([0,1]);";
        Utils.assertWithAllModes_ES6("truetrue", code);
    }

    @Test
    public void nested() {
        String code =
                "var a = null, b = {k: 'x'}, c = {x: 1};\n"
                        + "String(delete c?.[\n"
                        + "  b?.k\n"
                        + "]) + ('x' in c) + (delete a?.[\n"
                        + "  delete b?.k\n"
                        + "]) + JSON.stringify(b);";
        Utils.assertWithAllModes_ES6("truefalsetrue{\"k\":\"x\"}", code);
    }

    @Test
    public void getterCalledOnce() {
        String code =
                "var n = 0; var o = {get a() { n++; return null; }};\n"
                        + "String(delete o.a?.b) + n;";
        Utils.assertWithAllModes_ES6("true1", code);
    }
}
