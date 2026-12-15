/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/. */

package org.mozilla.javascript.tests.es6;

import org.junit.jupiter.api.Test;
import org.mozilla.javascript.testutils.Utils;

/**
 * String.prototype.match, matchAll, replace, replaceAll, search and split pass the String object
 * they are called on unchanged to the Symbol.match, Symbol.replace, Symbol.search or Symbol.split
 * method of their argument (issue #2681).
 */
public class StringSymbolMethodArgumentTest {

    private static final String SETUP =
            "var str = new String('abc');\n"
                    + "function custom(symbol) {\n"
                    + "  var o = {};\n"
                    + "  o[symbol] = function(s) { return typeof s + ' ' + (s === str); };\n"
                    + "  return o;\n"
                    + "}\n";

    @Test
    public void replace() {
        Utils.assertWithAllModes_ES6(
                "object true", SETUP + "str.replace(custom(Symbol.replace), 'x')");
    }

    @Test
    public void split() {
        Utils.assertWithAllModes_ES6("object true", SETUP + "str.split(custom(Symbol.split))");
    }

    @Test
    public void replaceAll() {
        Utils.assertWithAllModes_ES6(
                "object true", SETUP + "str.replaceAll(custom(Symbol.replace), 'x')");
    }

    @Test
    public void match() {
        Utils.assertWithAllModes_ES6("object true", SETUP + "str.match(custom(Symbol.match))");
    }

    @Test
    public void search() {
        Utils.assertWithAllModes_ES6("object true", SETUP + "str.search(custom(Symbol.search))");
    }

    @Test
    public void replaceOtherObject() {
        Utils.assertWithAllModes_ES6(
                "true",
                "var o = {}, seen;\n"
                        + "var r = {};\n"
                        + "r[Symbol.replace] = function(s) { seen = s; return ''; };\n"
                        + "String.prototype.replace.call(o, r);\n"
                        + "String(seen === o)");
    }

    @Test
    public void splitOtherObject() {
        Utils.assertWithAllModes_ES6(
                "true",
                "var o = {}, seen;\n"
                        + "var r = {};\n"
                        + "r[Symbol.split] = function(s) { seen = s; return []; };\n"
                        + "String.prototype.split.call(o, r);\n"
                        + "String(seen === o)");
    }

    @Test
    public void replacePassesReplaceValue() {
        Utils.assertWithAllModes_ES6(
                "2 v",
                "var args, r = {};\n"
                        + "r[Symbol.replace] = function() { args = arguments; return ''; };\n"
                        + "new String('abc').replace(r, 'v');\n"
                        + "args.length + ' ' + args[1]");
    }

    @Test
    public void splitPassesLimit() {
        Utils.assertWithAllModes_ES6(
                "2 3",
                "var args, r = {};\n"
                        + "r[Symbol.split] = function() { args = arguments; return []; };\n"
                        + "new String('abc').split(r, 3);\n"
                        + "args.length + ' ' + args[1]");
    }

    @Test
    public void regExpReplaceConvertsStringObject() {
        // RegExp.prototype[Symbol.replace] calls ToString on the String object
        Utils.assertWithAllModes_ES6(
                "bXb|zbz",
                "var s = new String('aXa');\n"
                        + "var t = new String('aXa');\n"
                        + "t.toString = function() { return 'zaz'; };\n"
                        + "s.replace(/a/g, 'b') + '|' + t.replace(/a/g, 'b')");
    }

    @Test
    public void regExpSplitConvertsStringObject() {
        // RegExp.prototype[Symbol.split] calls ToString on the String object
        Utils.assertWithAllModes_ES6(
                "a|b|c/x|y|z",
                "var s = new String('a,b,c');\n"
                        + "var t = new String('a,b');\n"
                        + "t.toString = function() { return 'x,y,z'; };\n"
                        + "s.split(/,/).join('|') + '/' + t.split(/,/).join('|')");
    }
}
