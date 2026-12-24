/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/. */

package org.mozilla.javascript.tests;

import org.junit.jupiter.api.Test;
import org.mozilla.javascript.testutils.Utils;

/**
 * Tests for the pre-ES6 (1.8) generator protocol, where generator completion is signaled by
 * throwing a {@code StopIteration} exception. These generators are handled by NativeGenerator,
 * which must preserve the exception-based protocol even when the underlying generator function runs
 * on a backend that signals completion with a sentinel value internally.
 */
public class LegacyGeneratorStopIterationTest {

    @Test
    public void completionThrowsStopIteration() {
        String code =
                "function g() { yield 1; yield 2; }\n"
                        + "var it = g();\n"
                        + "var a = it.next();\n"
                        + "var b = it.next();\n"
                        + "var r = 'none';\n"
                        + "try { it.next(); } catch (e) {\n"
                        + "  r = (e instanceof StopIteration) ? 'StopIteration' : 'other';\n"
                        + "}\n"
                        + "a + ',' + b + ',' + r;";
        Utils.assertWithAllModes_1_8("1,2,StopIteration", code);
    }

    @Test
    public void nextAfterCompletionThrowsStopIteration() {
        String code =
                "function g() { yield 1; }\n"
                        + "var it = g();\n"
                        + "it.next();\n"
                        + "var r1 = 'none', r2 = 'none';\n"
                        + "try { it.next(); } catch (e) {\n"
                        + "  r1 = (e instanceof StopIteration) ? 'StopIteration' : 'other';\n"
                        + "}\n"
                        + "try { it.next(); } catch (e) {\n"
                        + "  r2 = (e instanceof StopIteration) ? 'StopIteration' : 'other';\n"
                        + "}\n"
                        + "r1 + ',' + r2;";
        Utils.assertWithAllModes_1_8("StopIteration,StopIteration", code);
    }

    @Test
    public void closeRunsFinallyAndCompletes() {
        String code =
                "var fin = false;\n"
                        + "function g() { try { yield 1; } finally { fin = true; } }\n"
                        + "var it = g();\n"
                        + "it.next();\n"
                        + "var r = it.close();\n"
                        + "String(fin) + ',' + r;";
        Utils.assertWithAllModes_1_8("true,undefined", code);
    }

    @Test
    public void throwIntoGeneratorThatCatches() {
        String code =
                "var caught = '';\n"
                        + "function g() { try { yield 1; } catch (e) { caught = String(e); } }\n"
                        + "var it = g();\n"
                        + "it.next();\n"
                        + "var r = 'none';\n"
                        + "try { it.throw('zz'); } catch (e) {\n"
                        + "  r = (e instanceof StopIteration) ? 'StopIteration' : 'other:' + e;\n"
                        + "}\n"
                        + "caught + ',' + r;";
        Utils.assertWithAllModes_1_8("zz,StopIteration", code);
    }
}
