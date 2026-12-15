/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/. */

package org.mozilla.javascript.tests;

import org.junit.jupiter.api.Test;
import org.mozilla.javascript.testutils.Utils;

/**
 * A regexp with many alternatives (a|b|c|...) is compiled without a recursion per alternative.
 * Before, about 2,500 alternatives overflowed a 1 MB thread stack in NativeRegExp.emitREBytecode().
 *
 * <p>The tests run on a thread with a small stack, so they fail without the fix independent of the
 * default stack size of the test JVM.
 */
public class RegExpLongAlternationTest {

    private static final long STACK_SIZE = 256 * 1024;

    /** w0|w1|w2|...|w1999 */
    private static final String WORDS =
            "var words = [];\n"
                    + "for (var i = 0; i < 2000; i++) words.push('w' + i);\n"
                    + "var alternation = words.join('|');\n";

    @Test
    public void manyAlternatives() {
        assertOnSmallStack(
                "true,true,true,false",
                WORDS
                        + "var re = new RegExp('^(?:' + alternation + ')$');\n"
                        + "[re.test('w0'), re.test('w1000'), re.test('w1999'), re.test('w2000')]"
                        + ".join()");
    }

    @Test
    public void manyAlternativesIgnoreCase() {
        assertOnSmallStack(
                "true,true,false",
                WORDS
                        + "var re = new RegExp('^(?:' + alternation + ')$', 'i');\n"
                        + "[re.test('W0'), re.test('W1999'), re.test('X1')].join()");
    }

    @Test
    public void manySingleCharAlternatives() {
        // single chars use the prerequisite ops ALTPREREQ and ALTPREREQ2
        assertOnSmallStack(
                "true,true,true,false",
                "var chars = [];\n"
                        + "for (var i = 0; i < 2000; i++) {\n"
                        + "  chars.push(i % 2 ? String.fromCharCode(0x4e00 + i) : '[\\\\d]');\n"
                        + "}\n"
                        + "var re = new RegExp('^(?:' + chars.join('|') + ')$');\n"
                        + "[re.test(String.fromCharCode(0x4e01)), re.test('7'),"
                        + " re.test(String.fromCharCode(0x4e00 + 1999)), re.test('x')].join()");
    }

    @Test
    public void manyAlternativesFollowedByTerm() {
        assertOnSmallStack(
                "w1500!,w1500",
                WORDS
                        + "var re = new RegExp('(' + alternation + ')!');\n"
                        + "re.exec('x w1500! y').join()");
    }

    @Test
    public void manyAlternativesNested() {
        assertOnSmallStack(
                "a-w1999-z",
                WORDS
                        + "var re = new RegExp('a-(?:' + alternation + '|(?:x|y))-z');\n"
                        + "re.exec('_a-w1999-z_')[0]");
    }

    @Test
    public void manyAlternativesInReplace() {
        assertOnSmallStack(
                "<w5> <w1999> x",
                WORDS
                        + "var re = new RegExp('\\\\b(?:' + alternation + ')\\\\b', 'g');\n"
                        + "'w5 w1999 x'.replace(re, function(m) { return '<' + m + '>'; })");
    }

    @Test
    public void manyNamedGroups() {
        assertOnSmallStack(
                "w0,w1999,true",
                "var parts = [];\n"
                        + "for (var i = 0; i < 2000; i++) {\n"
                        + "  parts.push('(?<g' + i + '>w' + i + ')');\n"
                        + "}\n"
                        + "var re = new RegExp('^(?:' + parts.join('|') + ')$');\n"
                        + "var m1 = re.exec('w0'), m2 = re.exec('w1999');\n"
                        + "[m1.groups.g0, m2.groups.g1999, m2.groups.g0 === undefined].join()");
    }

    @Test
    public void manyAlternativesWithSameGroupName() {
        // the same name may be used in different alternatives
        assertOnSmallStack(
                "w0,w1500,w1999",
                "var parts = [];\n"
                        + "for (var i = 0; i < 2000; i++) parts.push('(?<word>w' + i + ')');\n"
                        + "var re = new RegExp('^(?:' + parts.join('|') + ')$');\n"
                        + "[re.exec('w0').groups.word, re.exec('w1500').groups.word,"
                        + " re.exec('w1999').groups.word].join()");
    }

    @Test
    public void manyAlternativesWithSameGroupNameInReplace() {
        assertOnSmallStack(
                "[w3] [w1999] x",
                "var parts = [];\n"
                        + "for (var i = 0; i < 2000; i++) parts.push('(?<word>w' + i + ')');\n"
                        + "var re = new RegExp('\\\\b(?:' + parts.join('|') + ')\\\\b', 'g');\n"
                        + "'w3 w1999 x'.replace(re, '[$<word>]')");
    }

    @Test
    public void duplicateGroupNameInOneOfManyAlternatives() {
        // a name used twice in the same alternative is still an error
        assertOnSmallStack(
                "SyntaxError",
                "var parts = [];\n"
                        + "for (var i = 0; i < 2000; i++) parts.push('(?<word>w' + i + ')');\n"
                        + "parts.push('(?<word>x)(?<word>y)');\n"
                        + "try { new RegExp(parts.join('|')); 'no error'; } catch (e) { e.name; }");
    }

    /** Runs Utils.assertWithAllModes_ES6() on a thread with a small stack. */
    private static void assertOnSmallStack(String expected, String script) {
        Throwable[] failure = new Throwable[1];
        Thread thread =
                new Thread(
                        null,
                        () -> {
                            try {
                                Utils.assertWithAllModes_ES6(expected, script);
                            } catch (Throwable t) {
                                failure[0] = t;
                            }
                        },
                        "small-stack",
                        STACK_SIZE);
        thread.start();
        try {
            thread.join();
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new AssertionError(e);
        }
        if (failure[0] instanceof Error) {
            throw (Error) failure[0];
        }
        if (failure[0] != null) {
            throw new AssertionError(failure[0]);
        }
    }
}
