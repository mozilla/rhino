/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/. */

package org.mozilla.javascript.tests.es6;

import org.junit.jupiter.api.Test;
import org.mozilla.javascript.testutils.Utils;

/**
 * lastIndex handling of RegExp.prototype[Symbol.replace] (issue #2680).
 *
 * <ul>
 *   <li>with g, the replacement starts at 0 and lastIndex ends at 0, also with y
 *   <li>with y only, the match starts at lastIndex, which is updated
 *   <li>without g and y, lastIndex is read once but not changed
 * </ul>
 *
 * Most tests run twice: with the built-in exec (the fast path) and with an own exec that calls the
 * built-in one (the generic path of the spec).
 */
public class RegExpReplaceLastIndexTest {

    @Test
    public void globalStickyStartsAtZero() {
        assertReplace("bb 0", "/a/gy", 1, "'aa'.replace(re, 'b')");
    }

    @Test
    public void globalStickyStartsAtZeroFunctionReplacement() {
        assertReplace("bb 0", "/a/gy", 1, "'aa'.replace(re, function() { return 'b'; })");
    }

    @Test
    public void globalStickyStopsAtFirstNonMatch() {
        assertReplace("bbba 0", "/a/gy", 2, "'aaba'.replace(re, 'b')");
    }

    @Test
    public void globalStickyEmptyMatches() {
        assertReplace("--b- 0", "/a*/gy", 1, "'aab'.replace(re, '-')");
    }

    @Test
    public void globalStartsAtZero() {
        assertReplace("bb 0", "/a/g", 5, "'aa'.replace(re, 'b')");
    }

    @Test
    public void noFlagsMatchKeepsLastIndex() {
        assertReplace("xa 7", "/a/", 7, "'aa'.replace(re, 'x')");
    }

    @Test
    public void noFlagsNoMatchKeepsLastIndex() {
        assertReplace("aa 7", "/b/", 7, "'aa'.replace(re, 'x')");
    }

    @Test
    public void stickyMatchAtLastIndex() {
        assertReplace("ab 2", "/a/y", 1, "'aa'.replace(re, 'b')");
    }

    @Test
    public void stickyNoMatchResetsLastIndex() {
        assertReplace("ab 0", "/a/y", 1, "'ab'.replace(re, 'x')");
    }

    @Test
    public void stickyLastIndexBeyondString() {
        assertReplace("aa 0", "/a/y", "Math.pow(2, 40)", "'aa'.replace(re, 'x')");
    }

    @Test
    public void noFlagsLastIndexIsReadOnce() {
        assertResult(
                "ba 1 true",
                "var n = 0;\n"
                        + "var li = { valueOf: function() { n++; return 0; } };\n"
                        + "re = wrap(/a/);\n"
                        + "re.lastIndex = li;\n"
                        + "'aa'.replace(re, 'b') + ' ' + n + ' ' + (re.lastIndex === li)");
    }

    @Test
    public void stickyLastIndexIsReadOnce() {
        assertResult(
                "ab 1 2",
                "var n = 0;\n"
                        + "re = wrap(/a/y);\n"
                        + "re.lastIndex = { valueOf: function() { n++; return 1; } };\n"
                        + "'aa'.replace(re, 'b') + ' ' + n + ' ' + re.lastIndex");
    }

    @Test
    public void globalLastIndexIsNotRead() {
        assertResult(
                "bb 0 0",
                "var n = 0;\n"
                        + "re = wrap(/a/g);\n"
                        + "re.lastIndex = { valueOf: function() { n++; return 1; } };\n"
                        + "'aa'.replace(re, 'b') + ' ' + n + ' ' + re.lastIndex");
    }

    @Test
    public void replacerSeesLastIndex() {
        assertResult(
                "0,0|2|7",
                "function seen(re, lastIndex, s) {\n"
                        + "  var result = [];\n"
                        + "  re.lastIndex = lastIndex;\n"
                        + "  s.replace(re, function() { result.push(re.lastIndex); return ''; });\n"
                        + "  return result.join();\n"
                        + "}\n"
                        + "[seen(wrap(/a/g), 3, 'aa'), seen(wrap(/a/y), 1, 'aa'),"
                        + " seen(wrap(/a/), 7, 'aa')].join('|')");
    }

    /**
     * Sets re.lastIndex to lastIndex, evaluates the replace expression and appends ' ' and the
     * resulting lastIndex.
     */
    private static void assertReplace(
            String expected, String regexp, Object lastIndex, String replace) {
        assertResult(
                expected,
                "re = wrap("
                        + regexp
                        + ");\n"
                        + "re.lastIndex = "
                        + lastIndex
                        + ";\n"
                        + "("
                        + replace
                        + ") + ' ' + re.lastIndex");
    }

    /**
     * Evaluates the script with the built-in exec and with an own exec; wrap(re) prepares the
     * regexp.
     */
    private static void assertResult(String expected, String script) {
        Utils.assertWithAllModes_ES6(expected, "var re; function wrap(r) { return r; }\n" + script);
        Utils.assertWithAllModes_ES6(
                expected,
                "var re;\n"
                        + "function wrap(r) {\n"
                        + "  r.exec = function(s) {\n"
                        + "    return RegExp.prototype.exec.call(this, s);\n"
                        + "  };\n"
                        + "  return r;\n"
                        + "}\n"
                        + script);
    }
}
