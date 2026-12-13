/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/. */

package org.mozilla.javascript.tests;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;
import org.mozilla.javascript.Context;
import org.mozilla.javascript.NativeObject;
import org.mozilla.javascript.ScriptableObject;
import org.mozilla.javascript.TopLevel;
import org.mozilla.javascript.testutils.Utils;

/**
 * Property assignment, in sloppy and strict mode. ScriptableObject has a fast path for plain
 * objects (NativeObject) that must behave like the generic getBase() and put().
 */
public class PutPropertyTest {

    @Test
    public void ownWritableProperty() {
        assertPut("2", "2", "var o = {x: 1}; o.x = 2; return o.x;");
    }

    @Test
    public void newProperty() {
        assertPut("2", "2", "var o = {}; o.x = 2; return o.x;");
    }

    @Test
    public void computedKey() {
        assertPut(
                "2,3",
                "2,3",
                "var o = {x: 1}; var k = 'x'; o[k] = 2; o['y'] = 3;\n" + "return o.x + ',' + o.y;");
    }

    @Test
    public void ownReadOnlyProperty() {
        assertPut(
                "1",
                "TypeError",
                "var o = {}; Object.defineProperty(o, 'x', {value: 1, writable: false});\n"
                        + "o.x = 2; return o.x;");
    }

    @Test
    public void ownGetterWithoutSetter() {
        assertPut("1", "TypeError", "var o = {get x() { return 1; }}; o.x = 2; return o.x;");
    }

    @Test
    public void ownSetterGetsObjectAsThis() {
        assertPut(
                "true",
                "true",
                "var self; var o = {set x(v) { self = this; }}; o.x = 1; return self === o;");
    }

    @Test
    public void frozenObject() {
        assertPut("1", "TypeError", "var o = Object.freeze({x: 1}); o.x = 2; return o.x;");
    }

    @Test
    public void objectSealExistingProperty() {
        assertPut("2", "2", "var o = Object.seal({x: 1}); o.x = 2; return o.x;");
    }

    @Test
    public void objectSealNewProperty() {
        assertPut("undefined", "TypeError", "var o = Object.seal({x: 1}); o.y = 2; return o.y;");
    }

    @Test
    public void nonExtensibleExistingProperty() {
        assertPut("2", "2", "var o = Object.preventExtensions({x: 1}); o.x = 2; return o.x;");
    }

    @Test
    public void nonExtensibleNewProperty() {
        assertPut(
                "undefined",
                "TypeError",
                "var o = Object.preventExtensions({x: 1}); o.y = 2; return o.y;");
    }

    @Test
    public void inheritedSetter() {
        assertPut(
                "5,0",
                "5,0",
                "var log = []; var p = {set x(v) { log.push(v); }};\n"
                        + "var o = Object.create(p); o.x = 5;\n"
                        + "return log + ',' + Object.keys(o).length;");
    }

    @Test
    public void inheritedReadOnlyProperty() {
        assertPut(
                "1,false",
                "TypeError",
                "var p = {}; Object.defineProperty(p, 'x', {value: 1, writable: false});\n"
                        + "var o = Object.create(p); o.x = 2;\n"
                        + "return o.x + ',' + o.hasOwnProperty('x');");
    }

    @Test
    public void inheritedWritableProperty() {
        assertPut(
                "2,1",
                "2,1",
                "function F() {} F.prototype.y = 1; var f = new F(); f.y = 2;\n"
                        + "return f.y + ',' + F.prototype.y;");
    }

    @Test
    public void arrayIsNotPlainObject() {
        assertPut(
                "1,3",
                "1,3",
                "var a = []; a.foo = 1; a.length = 3;\nreturn a.foo + ',' + a.length;");
    }

    @Test
    public void errorIsNotPlainObject() {
        assertPut("n", "n", "var e = new Error('m'); e.message = 'n'; return e.message;");
    }

    /** A sealed object (ScriptableObject.sealObject()) rejects every write. */
    @Test
    public void sealedObject() {
        Utils.runWithAllModes(
                cx -> {
                    cx.setLanguageVersion(Context.VERSION_ES6);
                    TopLevel scope = cx.initStandardObjects();
                    NativeObject o = new NativeObject();
                    o.put("x", o, 1);
                    o.sealObject();
                    ScriptableObject.putProperty(scope, "o", o);
                    String script =
                            "var r = [];\n"
                                    + "try { o.x = 2; r.push('set'); }"
                                    + " catch (e) { r.push(e.name); }\n"
                                    + "try { o.y = 2; r.push('add'); }"
                                    + " catch (e) { r.push(e.name); }\n"
                                    + "r.join() + ' ' + o.x + ' ' + o.y";
                    Object result = cx.evaluateString(scope, script, "test", 1, null);
                    assertEquals("InternalError,InternalError 1 undefined", result);
                    return null;
                });
    }

    /**
     * Runs the function body once in sloppy and once in strict mode. The result is the return value
     * as string, or the name of the error thrown.
     */
    private static void assertPut(String expectedSloppy, String expectedStrict, String body) {
        Utils.assertWithAllModes_ES6(expectedSloppy, script("", body));
        Utils.assertWithAllModes_ES6(expectedStrict, script("'use strict';\n", body));
    }

    private static String script(String directive, String body) {
        return "function test() {\n"
                + directive
                + body
                + "\n}\n"
                + "try { String(test()); } catch (e) { e.name; }";
    }
}
