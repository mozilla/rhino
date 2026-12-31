/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/. */

package org.mozilla.javascript.tests.es6;

import org.junit.jupiter.api.Test;
import org.mozilla.javascript.testutils.Utils;

/** The getter RegExp.prototype.flags works for all objects, not only for regular expressions. */
public class RegExpFlagsGetterTest {

    @Test
    public void emptyObject() {
        Utils.assertWithAllModes_ES6(
                "",
                "var flags = Object.getOwnPropertyDescriptor(RegExp.prototype, 'flags').get;\n"
                        + "flags.call({});");
    }

    @Test
    public void onlyHasIndices() {
        Utils.assertWithAllModes_ES6(
                "d",
                "var flags = Object.getOwnPropertyDescriptor(RegExp.prototype, 'flags').get;\n"
                        + "flags.call({ hasIndices: true });");
    }

    @Test
    public void onlyGlobal() {
        Utils.assertWithAllModes_ES6(
                "g",
                "var flags = Object.getOwnPropertyDescriptor(RegExp.prototype, 'flags').get;\n"
                        + "flags.call({ global: true });");
    }

    @Test
    public void onlyIgnoreCase() {
        Utils.assertWithAllModes_ES6(
                "i",
                "var flags = Object.getOwnPropertyDescriptor(RegExp.prototype, 'flags').get;\n"
                        + "flags.call({ ignoreCase: true });");
    }

    @Test
    public void onlyMultiline() {
        Utils.assertWithAllModes_ES6(
                "m",
                "var flags = Object.getOwnPropertyDescriptor(RegExp.prototype, 'flags').get;\n"
                        + "flags.call({ multiline: true });");
    }

    @Test
    public void onlyDotAll() {
        Utils.assertWithAllModes_ES6(
                "s",
                "var flags = Object.getOwnPropertyDescriptor(RegExp.prototype, 'flags').get;\n"
                        + "flags.call({ dotAll: true });");
    }

    @Test
    public void onlyUnicode() {
        Utils.assertWithAllModes_ES6(
                "u",
                "var flags = Object.getOwnPropertyDescriptor(RegExp.prototype, 'flags').get;\n"
                        + "flags.call({ unicode: true });");
    }

    @Test
    public void onlyUnicodeSets() {
        Utils.assertWithAllModes_ES6(
                "v",
                "var flags = Object.getOwnPropertyDescriptor(RegExp.prototype, 'flags').get;\n"
                        + "flags.call({ unicodeSets: true });");
    }

    @Test
    public void onlySticky() {
        Utils.assertWithAllModes_ES6(
                "y",
                "var flags = Object.getOwnPropertyDescriptor(RegExp.prototype, 'flags').get;\n"
                        + "flags.call({ sticky: true });");
    }

    /** The order is fixed. */
    @Test
    public void allFlags() {
        Utils.assertWithAllModes_ES6(
                "dgimsuvy",
                "var flags = Object.getOwnPropertyDescriptor(RegExp.prototype, 'flags').get;\n"
                        + "var o = { sticky: 1, unicodeSets: 1, unicode: 1, dotAll: 1,\n"
                        + "  multiline: 1, ignoreCase: 1, global: 1, hasIndices: 1 };\n"
                        + "flags.call(o);");
    }

    @Test
    public void truthyValues() {
        Utils.assertWithAllModes_ES6(
                "gim",
                "var flags = Object.getOwnPropertyDescriptor(RegExp.prototype, 'flags').get;\n"
                        + "flags.call({ global: 1, ignoreCase: 'x', multiline: {} });");
    }

    @Test
    public void falsyValues() {
        Utils.assertWithAllModes_ES6(
                "",
                "var flags = Object.getOwnPropertyDescriptor(RegExp.prototype, 'flags').get;\n"
                        + "flags.call({ global: 0, ignoreCase: '', multiline: null, dotAll: undefined,"
                        + " sticky: NaN });");
    }

    @Test
    public void inheritedProperty() {
        Utils.assertWithAllModes_ES6(
                "g",
                "var flags = Object.getOwnPropertyDescriptor(RegExp.prototype, 'flags').get;\n"
                        + "flags.call(Object.create({ global: true }));");
    }

    @Test
    public void array() {
        Utils.assertWithAllModes_ES6(
                "",
                "var flags = Object.getOwnPropertyDescriptor(RegExp.prototype, 'flags').get;\n"
                        + "flags.call([]);");
    }

    @Test
    public void function() {
        Utils.assertWithAllModes_ES6(
                "",
                "var flags = Object.getOwnPropertyDescriptor(RegExp.prototype, 'flags').get;\n"
                        + "flags.call(function() {});");
    }

    /** All properties are read once and in the order of the spec. */
    @Test
    public void readOrder() {
        Utils.assertWithAllModes_ES6(
                "hasIndices,global,ignoreCase,multiline,dotAll,unicode,unicodeSets,sticky",
                "var flags = Object.getOwnPropertyDescriptor(RegExp.prototype, 'flags').get;\n"
                        + "var log = [];\n"
                        + "flags.call(new Proxy({}, { get: function(t, k) { log.push(k); } }));\n"
                        + "log.join();");
    }

    @Test
    public void errorInGetter() {
        Utils.assertWithAllModes_ES6(
                "boom",
                "var flags = Object.getOwnPropertyDescriptor(RegExp.prototype, 'flags').get;\n"
                        + "try { flags.call({ get global() { throw 'boom'; } }); } catch (e) { e; }");
    }

    @Test
    public void primitiveUndefined() {
        Utils.assertWithAllModes_ES6(
                "TypeError",
                "var flags = Object.getOwnPropertyDescriptor(RegExp.prototype, 'flags').get;\n"
                        + "try { flags.call(undefined); } catch (e) { e.name; }");
    }

    @Test
    public void primitiveNull() {
        Utils.assertWithAllModes_ES6(
                "TypeError",
                "var flags = Object.getOwnPropertyDescriptor(RegExp.prototype, 'flags').get;\n"
                        + "try { flags.call(null); } catch (e) { e.name; }");
    }

    @Test
    public void primitiveNumber() {
        Utils.assertWithAllModes_ES6(
                "TypeError",
                "var flags = Object.getOwnPropertyDescriptor(RegExp.prototype, 'flags').get;\n"
                        + "try { flags.call(1); } catch (e) { e.name; }");
    }

    @Test
    public void primitiveString() {
        Utils.assertWithAllModes_ES6(
                "TypeError",
                "var flags = Object.getOwnPropertyDescriptor(RegExp.prototype, 'flags').get;\n"
                        + "try { flags.call('g'); } catch (e) { e.name; }");
    }

    @Test
    public void primitiveSymbol() {
        Utils.assertWithAllModes_ES6(
                "TypeError",
                "var flags = Object.getOwnPropertyDescriptor(RegExp.prototype, 'flags').get;\n"
                        + "try { flags.call(Symbol()); } catch (e) { e.name; }");
    }

    @Test
    public void regExp() {
        Utils.assertWithAllModes_ES6("gimsuy", "/a/yusmig.flags;");
    }

    @Test
    public void regExpWithoutFlags() {
        Utils.assertWithAllModes_ES6("", "/a/.flags;");
    }

    /** The unicode flag comes before the sticky flag. */
    @Test
    public void regExpUnicodeSticky() {
        Utils.assertWithAllModes_ES6("uy", "/a/yu.flags;");
    }

    @Test
    public void regExpToString() {
        Utils.assertWithAllModes_ES6("/a/uy", "String(/a/yu);");
    }

    @Test
    public void regExpWithOwnProperty() {
        Utils.assertWithAllModes_ES6(
                "g",
                "var r = /a/;\n"
                        + "Object.defineProperty(r, 'global', { value: true });\n"
                        + "r.flags;");
    }
}
