/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/. */

package org.mozilla.javascript.tests.es6;

import org.junit.jupiter.api.Test;
import org.mozilla.javascript.testutils.Utils;

/**
 * An error thrown by the runtime (TypeError, ReferenceError, a wrapped Java exception, ...) inside
 * of a generator completes the generator, like an exception thrown by the script; the next call of
 * next() returns {done: true}.
 */
public class GeneratorRuntimeErrorTest {

    @Test
    public void typeErrorThenNext() {
        String code =
                "function* g() { var o = {}; var x = yield 1; return o.m(x); }\n"
                        + "var it = g();\n"
                        + "it.next();\n"
                        + "var r;\n"
                        + "try { it.next('x'); } catch (e) { r = e.name; }\n"
                        + "var n = it.next();\n"
                        + "r + ' ' + n.done + ' ' + n.value;";
        Utils.assertWithAllModes_ES6("TypeError true undefined", code);
    }

    @Test
    public void referenceErrorThenNext() {
        String code =
                "function* g() { yield 1; return undefinedVariable; }\n"
                        + "var it = g();\n"
                        + "it.next();\n"
                        + "var r;\n"
                        + "try { it.next(); } catch (e) { r = e.name; }\n"
                        + "r + ' ' + it.next().done;";
        Utils.assertWithAllModes_ES6("ReferenceError true", code);
    }

    @Test
    public void typeErrorBeforeFirstYield() {
        String code =
                "function* g() { null.x; yield 1; }\n"
                        + "var it = g();\n"
                        + "var r;\n"
                        + "try { it.next(); } catch (e) { r = e.name; }\n"
                        + "r + ' ' + it.next().done;";
        Utils.assertWithAllModes_ES6("TypeError true", code);
    }

    @Test
    public void typeErrorThenThrow() {
        String code =
                "function* g() { var x = yield 1; null.x; }\n"
                        + "var it = g();\n"
                        + "it.next();\n"
                        + "var r;\n"
                        + "try { it.next(); } catch (e) { r = e.name; }\n"
                        + "try { it.throw('t'); } catch (e) { r += ' thrown ' + e; }\n"
                        + "r;";
        Utils.assertWithAllModes_ES6("TypeError thrown t", code);
    }

    @Test
    public void typeErrorThenReturn() {
        String code =
                "function* g() { var x = yield 1; null.x; }\n"
                        + "var it = g();\n"
                        + "it.next();\n"
                        + "var r;\n"
                        + "try { it.next(); } catch (e) { r = e.name; }\n"
                        + "var x = it.return('R');\n"
                        + "r + ' ' + x.value + ' ' + x.done;";
        Utils.assertWithAllModes_ES6("TypeError R true", code);
    }

    @Test
    public void typeErrorCaughtInsideContinues() {
        String code =
                "function* g() {\n"
                        + "  try { null.x; } catch (e) { yield e.name; }\n"
                        + "  yield 'after';\n"
                        + "}\n"
                        + "var it = g();\n"
                        + "it.next().value + ' ' + it.next().value + ' ' + it.next().done;";
        Utils.assertWithAllModes_ES6("TypeError after true", code);
    }

    @Test
    public void reentrantThenNext() {
        String code =
                "var it;\n"
                        + "function* g() { var x = yield 1; it.next(); }\n"
                        + "it = g();\n"
                        + "it.next();\n"
                        + "var r;\n"
                        + "try { it.next('x'); } catch (e) { r = e.name; }\n"
                        + "r + ' ' + it.next().done;";
        Utils.assertWithAllModes_ES6("TypeError true", code);
    }

    @Test
    public void reentrantFirstNext() {
        String code =
                "var it;\n"
                        + "function* g() { it.next(); }\n"
                        + "it = g();\n"
                        + "var r;\n"
                        + "try { it.next(); } catch (e) { r = e.name; }\n"
                        + "r + ' ' + it.next().done;";
        Utils.assertWithAllModes_ES6("TypeError true", code);
    }

    @Test
    public void typeErrorInForOf() {
        String code =
                "function* g() { yield 1; null.x; yield 2; }\n"
                        + "var r = [];\n"
                        + "try { for (var v of g()) r.push(v); } catch (e) { r.push(e.name); }\n"
                        + "r.join();";
        Utils.assertWithAllModes_ES6("1,TypeError", code);
    }

    @Test
    public void typeErrorFromDelegate() {
        String code =
                "function* inner() { yield 'i'; null.x; }\n"
                        + "function* g() {\n"
                        + "  try { yield* inner(); } catch (e) { yield 'c ' + e.name; }\n"
                        + "  yield 'after';\n"
                        + "}\n"
                        + "var it = g();\n"
                        + "var r = it.next().value;\n"
                        + "r += ' ' + it.next().value;\n"
                        + "r += ' ' + it.next().value;\n"
                        + "r + ' ' + it.next().done;";
        Utils.assertWithAllModes_ES6("i c TypeError after true", code);
    }

    @Test
    public void typeErrorAfterDelegateDone() {
        String code =
                "function* inner() { yield 'i'; return 'r'; }\n"
                        + "function* g() { var x = yield* inner(); null.x; }\n"
                        + "var it = g();\n"
                        + "it.next();\n"
                        + "var r;\n"
                        + "try { it.next(); } catch (e) { r = e.name; }\n"
                        + "r + ' ' + it.next().done;";
        Utils.assertWithAllModes_ES6("TypeError true", code);
    }

    @Test
    public void typeErrorAfterDelegateDoneCaught() {
        String code =
                "function* inner() { yield 'i'; return 'r'; }\n"
                        + "function* g() {\n"
                        + "  var x = yield* inner();\n"
                        + "  try { null.x; } catch (e) { yield 'c ' + e.name + ' ' + x; }\n"
                        + "}\n"
                        + "var it = g();\n"
                        + "it.next();\n"
                        + "var a = it.next().value;\n"
                        + "a + ' ' + it.next().done;";
        Utils.assertWithAllModes_ES6("c TypeError r true", code);
    }

    @Test
    public void javaExceptionThenNext() {
        String code =
                "function* g() { yield 1; java.lang.Integer.parseInt('x'); }\n"
                        + "var it = g();\n"
                        + "it.next();\n"
                        + "var r;\n"
                        + "try { it.next(); } catch (e) { r = 'err'; }\n"
                        + "r + ' ' + it.next().done;";
        Utils.assertWithAllModes_ES6("err true", code);
    }
}
