/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/. */

package org.mozilla.javascript.tests.es6;

import org.junit.jupiter.api.Test;
import org.mozilla.javascript.Context;
import org.mozilla.javascript.ContextFactory;
import org.mozilla.javascript.testutils.Utils;

/**
 * With FEATURE_ENHANCED_JAVA_ACCESS a catch clause handles every Java exception; but it must not
 * handle the internal exception that is used to implement generator.return().
 */
public class GeneratorEnhancedJavaAccessTest {

    @Test
    public void returnSkipsCatch() {
        String code =
                "var log = [];\n"
                        + "function* g() { try { yield 1; } catch (e) { log.push('c'); } }\n"
                        + "var it = g();\n"
                        + "it.next();\n"
                        + "var r = it.return('R');\n"
                        + "log.push(r.value, r.done);\n"
                        + "log.join();";
        assertWithEnhancedJavaAccess("R,true", code);
    }

    @Test
    public void returnSkipsCatchAndRunsFinally() {
        String code =
                "var log = [];\n"
                        + "function* g() {\n"
                        + "  try { yield 1; } catch (e) { log.push('c'); }\n"
                        + "  finally { log.push('f'); }\n"
                        + "}\n"
                        + "var it = g();\n"
                        + "it.next();\n"
                        + "var r = it.return('R');\n"
                        + "log.push(r.value, r.done);\n"
                        + "log.join();";
        assertWithEnhancedJavaAccess("f,R,true", code);
    }

    @Test
    public void returnSkipsNestedCatchClauses() {
        String code =
                "var log = [];\n"
                        + "function* g() {\n"
                        + "  try {\n"
                        + "    try { yield 1; } catch (e) { log.push('c1'); }\n"
                        + "  } catch (e) { log.push('c2'); } finally { log.push('f'); }\n"
                        + "}\n"
                        + "var it = g();\n"
                        + "it.next();\n"
                        + "var r = it.return('R');\n"
                        + "log.push(r.value, r.done);\n"
                        + "log.join();";
        assertWithEnhancedJavaAccess("f,R,true", code);
    }

    @Test
    public void returnSkipsCatchAfterFinallyYielded() {
        String code =
                "var log = [];\n"
                        + "function* g() {\n"
                        + "  try {\n"
                        + "    try { yield 1; } finally { yield 2; }\n"
                        + "  } catch (e) { log.push('c'); } finally { log.push('f'); }\n"
                        + "}\n"
                        + "var it = g();\n"
                        + "it.next();\n"
                        + "log.push(it.return('R').value);\n"
                        + "var r = it.next();\n"
                        + "log.push(r.value, r.done);\n"
                        + "log.join();";
        assertWithEnhancedJavaAccess("2,f,R,true", code);
    }

    @Test
    public void returnAfterCatchYielded() {
        String code =
                "var log = [];\n"
                        + "function* g() {\n"
                        + "  try { throw 'E'; } catch (e) { yield e; } finally { log.push('f'); }\n"
                        + "}\n"
                        + "var it = g();\n"
                        + "it.next();\n"
                        + "var r = it.return('R');\n"
                        + "log.push(r.value, r.done);\n"
                        + "log.join();";
        assertWithEnhancedJavaAccess("f,R,true", code);
    }

    @Test
    public void throwIsHandledByCatch() {
        String code =
                "var log = [];\n"
                        + "function* g() { try { yield 1; } catch (e) { yield 'c' + e; } }\n"
                        + "var it = g();\n"
                        + "it.next();\n"
                        + "it.throw('T').value;";
        assertWithEnhancedJavaAccess("cT", code);
    }

    @Test
    public void javaExceptionIsHandledByCatch() {
        String code =
                "function* g() {\n"
                        + "  try { yield 1; java.lang.Integer.parseInt('x'); }\n"
                        + "  catch (e) { yield 'c'; }\n"
                        + "}\n"
                        + "var it = g();\n"
                        + "it.next();\n"
                        + "it.next().value;";
        assertWithEnhancedJavaAccess("c", code);
    }

    private static void assertWithEnhancedJavaAccess(String expected, String code) {
        ContextFactory factory =
                Utils.contextFactoryWithFeatures(Context.FEATURE_ENHANCED_JAVA_ACCESS);
        Utils.assertWithAllModes(factory, Context.VERSION_ES6, null, expected, code);
    }
}
