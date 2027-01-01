/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/. */

package org.mozilla.javascript.tests.es6;

import org.junit.jupiter.api.Test;
import org.mozilla.javascript.testutils.Utils;

/**
 * @author Ronald Brill
 */
public class NativeRegExpTest {

    @Test
    public void regExIsCallableForBackwardCompatibility() {
        Utils.assertWithAllModes_1_8("1", "var a = new RegExp('1'); a(1).toString();");
        Utils.assertWithAllModes_1_8("{1234},1234", "/^\\{(.*)\\}$/('{1234}').toString();");
        Utils.assertWithAllModes_1_8(null, "RegExp('a|b','g')()");
        Utils.assertWithAllModes_1_8(null, "new /z/();");
        Utils.assertWithAllModes_1_8("", "(new new RegExp).toString()");
    }

    @Test
    public void regExMinusInRangeBorderCases() {
        Utils.assertWithAllModes_1_8(
                "axbxc d efg 1 23", "var r = 'a-b_c d efg 1 23';\n" + "r.replace(/[_-]+/g, 'x');");
        Utils.assertWithAllModes_1_8(
                "axbxcxdxefgx1x23",
                "var r = 'a-b_c d efg 1 23';\n" + "r.replace(/[_-\\s]+/g, 'x');");
        Utils.assertWithAllModes_1_8(
                "x x x x x", "var r = 'a-b_c d efg 1 23';\n" + "r.replace(/[_-\\S]+/g, 'x');");
        Utils.assertWithAllModes_1_8(
                "x x x x x", "var r = 'a-b_c d efg 1 23';\n" + "r.replace(/[_-\\w]+/g, 'x');");
        Utils.assertWithAllModes_1_8(
                "axbxcxdxefgx1x23",
                "var r = 'a-b_c d efg 1 23';\n" + "r.replace(/[_-\\W]+/g, 'x');");
        Utils.assertWithAllModes_1_8(
                "axbxc d efg x x",
                "var r = 'a-b_c d efg 1 23';\n" + "r.replace(/[_-\\d]+/g, 'x');");
        Utils.assertWithAllModes_1_8(
                "x1x23", "var r = 'a-b_c d efg 1 23';\n" + "r.replace(/[_-\\D]+/g, 'x');");
        Utils.assertWithAllModes_1_8(
                "x-bxc d efg 1 23",
                "var r = 'a-b_c d efg 1 23';\n" + "r.replace(/[_-\\a]+/g, 'x');");
    }

    @Test
    public void regExIsNotCallable() {
        Utils.assertEcmaErrorES6(
                "TypeError: a is not a function, it is object.", "var a = new RegExp('1'); a(1);");
        Utils.assertEcmaErrorES6(
                "TypeError: /^\\{(.*)\\}$/ is not a function, it is object.",
                "/^\\{(.*)\\}$/('{1234}');");
        Utils.assertEcmaErrorES6(
                "TypeError: /a|b/g is not a function, it is object.", "RegExp('a|b','g')();");
        Utils.assertEcmaErrorES6("TypeError: /z/ is not a function, it is object.", "new /z/();");
        Utils.assertEcmaErrorES6(
                "TypeError: /(?:)/ is not a function, it is object.", "new new RegExp");
    }

    @Test
    public void lastIndexReadonly() {
        final String script =
                "try { "
                        + "  var r = /c/g;"
                        + "  Object.defineProperty(r, 'lastIndex', { writable: false });"
                        + "  r.exec('abc');"
                        + "} catch (e) { e.message }";
        Utils.assertWithAllModes("Cannot modify readonly property: lastIndex.", script);
    }

    @Test
    public void search() {
        Utils.assertWithAllModes_ES6(1, "'abc'.search(/b/);");
        Utils.assertWithAllModes_ES6(1, "/b/[Symbol.search]('abc');");
        Utils.assertWithAllModes_ES6(-1, "'abc'.search(/d/);");
        Utils.assertWithAllModes_ES6(-1, "/d/[Symbol.search]('abc');");
    }

    @Test
    public void regExWrongQuantifier() {
        Utils.assertEcmaError(
                "SyntaxError: Invalid regular expression: The quantifier maximum '1' is less than the minimum '2'.",
                "'abc'.search(/b{2,1}/);");
    }

    @Test
    public void canCreateRegExpPassingExistingRegExp() {
        String script =
                "var pattern = /./i;\n"
                        + "var re = new RegExp(pattern);\n"
                        + "pattern.script === re.script &&"
                        + "  pattern.multiline === re.multiline &&"
                        + "  pattern.global === re.global && "
                        + "  pattern.ignoreCase === re.ignoreCase";
        Utils.assertWithAllModes(true, script);
    }

    @Test
    public void canCreateRegExpPassingExistingRegExpAndUndefinedFlags() {
        String script =
                "var pattern = /./i;\n"
                        + "var re = new RegExp(pattern, undefined);\n"
                        + "pattern.script === re.script &&"
                        + "  pattern.multiline === re.multiline &&"
                        + "  pattern.global === re.global && "
                        + "  pattern.ignoreCase === re.ignoreCase";
        Utils.assertWithAllModes(true, script);
    }

    @Test
    public void cannotCreateRegExpPassingExistingRegExpAndNewFlagsBeforeEs6() {
        String script =
                "var pattern = /./im;\n"
                        + "pattern.lastIndex = 42;\n"
                        + "new RegExp(pattern, \"g\");\n";
        Utils.assertEcmaError_1_8(
                "TypeError: Only one argument may be specified if the first argument to RegExp.prototype.compile is a RegExp object.",
                script);
    }

    @Test
    public void canCreateRegExpPassingExistingRegExpAndNewFlagsEs6() {
        String script =
                "var pattern = /./im;\n"
                        + "pattern.lastIndex = 42;\n"
                        + "var re = new RegExp(pattern, \"g\");\n"
                        + "re.global && re.lastIndex === 0";
        Utils.assertWithAllModes_ES6(true, script);
    }

    @Test
    public void lookaroundMatchingEmptyString() {
        // each body matches the empty string at every position
        final String[] bodies = {
            "", "|x", "x|", "()", "(?:)", "b*?", "b{0}", "(?:x|)", "(x|)", "(?=)", "(?!x|a|b)|"
        };
        for (String body : bodies) {
            assertExec("0:a", "(?=" + body + ")a", "ab");
            assertExec("1:b", "(?<=" + body + ")b", "ab");
            assertExec("null", "(?!" + body + ")", "ab");
            assertExec("null", "(?<!" + body + ")", "ab");
            assertExec("0:b", "(?!" + body + ")a|b", "b");
        }
    }

    @Test
    public void lookaroundMatchingEmptyStringInContext() {
        assertExec("0:", "(?=)", "ab");
        assertExec("0:", "(?=)", "");
        assertExec("null", "(?!)", "");
        assertExec("0:ab", "(?:(?=)[ab])*", "abc");
        assertExec("0:", "(?:(?!)[ab])*", "abc");
        assertExec("1:b", "(?!(?!))b", "ab");
        assertExec("null", "(?=(?!))", "ab");
        // the lookahead fails after its first alternative has been tried
        assertExec("0:a", "(?=x|())a", "ab");
        // matching goes on forward after a lookbehind
        assertExec("1:bc", "(?<=x|)bc", "abc");
        assertExec("1:bc", "(?<!x)bc", "abc");
        Utils.assertWithAllModes_ES6("ab", "'ab'.replace(/(?!)/g, '-')");
        Utils.assertWithAllModes_ES6("-a-b-", "'ab'.replace(/(?=)/g, '-')");
    }

    @Test
    public void lookaroundNotMatching() {
        assertExec("null", "(?=x)", "ab");
        assertExec("null", "(?=x|(y))a", "ab");
        assertExec("null", "(?<=x)b", "ab");
        assertExec("0:a", "(?!x)a", "ab");
        assertExec("0:a", "(?!x|(y))a", "ab");
        assertExec("1:b", "(?<!x|y)b", "ab");
        assertExec("null", "(?!a)a", "ab");
        assertExec("null", "(?<!a)b", "ab");
    }

    @Test
    public void namedReplacementWithIndexKey() {
        String script =
                "var re = /a/;"
                        + "re.exec = function () {"
                        + "  var m = ['a']; m.index = 0;"
                        + "  m.groups = {0: 'A', 12: 'B', '01': 'C', b: 'D'};"
                        + "  return m;"
                        + "};"
                        + "'a'.replace(re, '$<0>|$<12>|$<01>|$<b>|$<x>')";
        Utils.assertWithAllModes_ES6("A|B|C|D|", script);
    }

    private static void assertExec(String expected, String regExp, String input) {
        String script =
                "var m = /" + regExp + "/.exec('" + input + "'); m ? m.index + ':' + m[0] : 'null'";
        Utils.assertWithAllModes_ES6(regExp, expected, script);
    }
}
