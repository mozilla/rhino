/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/. */

package org.mozilla.javascript.tests.es6;

import org.junit.jupiter.api.Test;
import org.mozilla.javascript.testutils.Utils;

/**
 * generator.return() runs the finally blocks; an ES6 generator may yield inside of them. The
 * generator is suspended and completes with the value of return() when the finally blocks are done.
 * The interpreters reported 'Yield from closing generator', the class compiler lost the return
 * value.
 */
public class GeneratorReturnWithYieldingFinallyTest {

    @Test
    public void finallyYieldsDuringReturn() {
        String code =
                "function* g() {\n"
                        + "  try { yield 1; } finally { yield 'f'; }\n"
                        + "}\n"
                        + "var it = g();\n"
                        + "it.next();\n"
                        + "var a = it.return('R');\n"
                        + "var b = it.next();\n"
                        + "a.value + ' ' + a.done + ' ' + b.value + ' ' + b.done;";
        Utils.assertWithAllModes_ES6("f false R true", code);
    }

    @Test
    public void finallyYieldsTwiceDuringReturn() {
        String code =
                "function* g() {\n"
                        + "  try { yield 1; } finally { yield 'f1'; yield 'f2'; }\n"
                        + "}\n"
                        + "var it = g();\n"
                        + "it.next();\n"
                        + "var a = it.return('R');\n"
                        + "var b = it.next();\n"
                        + "var c = it.next();\n"
                        + "[a.value, a.done, b.value, b.done, c.value, c.done].join();";
        Utils.assertWithAllModes_ES6("f1,false,f2,false,R,true", code);
    }

    @Test
    public void valueSentIntoFinallyDuringReturn() {
        String code =
                "var log = [];\n"
                        + "function* g() {\n"
                        + "  try { yield 1; } finally { var x = yield 'f'; log.push(x); }\n"
                        + "}\n"
                        + "var it = g();\n"
                        + "it.next();\n"
                        + "it.return('R');\n"
                        + "var r = it.next('sent');\n"
                        + "r.value + ' ' + r.done + ' ' + log.join();";
        Utils.assertWithAllModes_ES6("R true sent", code);
    }

    @Test
    public void returnAgainWhileFinallyIsSuspended() {
        String code =
                "function* g() {\n"
                        + "  try { yield 1; } finally { yield 'f'; }\n"
                        + "}\n"
                        + "var it = g();\n"
                        + "it.next();\n"
                        + "it.return('R1');\n"
                        + "var r = it.return('R2');\n"
                        + "r.value + ' ' + r.done;";
        Utils.assertWithAllModes_ES6("R2 true", code);
    }

    @Test
    public void throwWhileFinallyIsSuspended() {
        String code =
                "function* g() {\n"
                        + "  try { yield 1; } finally { yield 'f'; }\n"
                        + "}\n"
                        + "var it = g();\n"
                        + "it.next();\n"
                        + "it.return('R');\n"
                        + "var r;\n"
                        + "try { it.throw('E'); } catch (e) { r = 'c' + e; }\n"
                        + "r + ' ' + it.next().done;";
        Utils.assertWithAllModes_ES6("cE true", code);
    }

    @Test
    public void returnInFinallyOverridesReturn() {
        String code =
                "function* g() {\n"
                        + "  try { yield 1; } finally { return 'F'; }\n"
                        + "}\n"
                        + "var it = g();\n"
                        + "it.next();\n"
                        + "var r = it.return('R');\n"
                        + "r.value + ' ' + r.done;";
        Utils.assertWithAllModes_ES6("F true", code);
    }

    @Test
    public void throwInFinallyDuringReturn() {
        String code =
                "function* g() {\n"
                        + "  try { yield 1; } finally { throw 'T'; }\n"
                        + "}\n"
                        + "var it = g();\n"
                        + "it.next();\n"
                        + "var r;\n"
                        + "try { it.return('R'); } catch (e) { r = 'c' + e; }\n"
                        + "r + ' ' + it.next().done;";
        Utils.assertWithAllModes_ES6("cT true", code);
    }

    @Test
    public void nestedFinallyYieldsDuringReturn() {
        String code =
                "var log = [];\n"
                        + "function* g() {\n"
                        + "  try {\n"
                        + "    try { yield 1; } finally { yield 'inner'; log.push('i'); }\n"
                        + "  } finally { log.push('o'); }\n"
                        + "}\n"
                        + "var it = g();\n"
                        + "it.next();\n"
                        + "var a = it.return('R');\n"
                        + "var b = it.next();\n"
                        + "[a.value, a.done, b.value, b.done, log.join()].join(' ');";
        Utils.assertWithAllModes_ES6("inner false R true i,o", code);
    }

    @Test
    public void catchIsSkippedDuringReturn() {
        String code =
                "function* g() {\n"
                        + "  try { yield 1; }\n"
                        + "  catch (e) { return 'caught'; }\n"
                        + "  finally { yield 'f'; }\n"
                        + "}\n"
                        + "var it = g();\n"
                        + "it.next();\n"
                        + "var a = it.return('R');\n"
                        + "var b = it.next();\n"
                        + "a.value + ' ' + b.value + ' ' + b.done;";
        Utils.assertWithAllModes_ES6("f R true", code);
    }

    @Test
    public void catchIsSkippedAfterFinallyYielded() {
        String code =
                "var log = [];\n"
                        + "function* g() {\n"
                        + "  try {\n"
                        + "    try { yield 1; } finally { yield 'f'; }\n"
                        + "  } catch (e) { log.push('caught'); }\n"
                        + "}\n"
                        + "var it = g();\n"
                        + "it.next();\n"
                        + "it.return('R');\n"
                        + "var r = it.next();\n"
                        + "r.value + ' ' + r.done + ' ' + log.length;";
        Utils.assertWithAllModes_ES6("R true 0", code);
    }

    @Test
    public void loopInFinallyDuringReturn() {
        String code =
                "function* g() {\n"
                        + "  try { yield 1; }\n"
                        + "  finally { for (var i = 0; i < 2; i++) yield 'f' + i; }\n"
                        + "}\n"
                        + "var it = g();\n"
                        + "it.next();\n"
                        + "var a = it.return('R');\n"
                        + "var b = it.next();\n"
                        + "var c = it.next();\n"
                        + "[a.value, b.value, c.value, c.done].join();";
        Utils.assertWithAllModes_ES6("f0,f1,R,true", code);
    }

    @Test
    public void returnAfterFinallyCompleted() {
        String code =
                "var log = [];\n"
                        + "function* g() {\n"
                        + "  try { yield 1; } finally { log.push('fin'); }\n"
                        + "  yield 'after';\n"
                        + "}\n"
                        + "var it = g();\n"
                        + "it.next();\n"
                        + "var r = it.return('R');\n"
                        + "r.value + ' ' + r.done + ' ' + log.join() + ' ' + it.next().done;";
        Utils.assertWithAllModes_ES6("R true fin true", code);
    }

    @Test
    public void legacyGeneratorCloseRunsFinally() {
        String code =
                "var log = [];\n"
                        + "function g() { try { yield 1; } finally { log.push('fin'); } }\n"
                        + "var it = g();\n"
                        + "it.next();\n"
                        + "String(it.close()) + ' ' + log.join();";
        Utils.assertWithAllModes_1_8("undefined fin", code);
    }
}
