/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/. */

package org.mozilla.javascript.tests.es6;

import org.junit.jupiter.api.Test;
import org.mozilla.javascript.testutils.Utils;

/**
 * Nested try statements in generators. The class compiler did not register the exception handlers
 * of an enclosing try statement when a nested try statement was compiled before its catch block; an
 * exception thrown in the outer try block after the nested one (e.g. rethrown from the inner catch
 * block) was not caught.
 */
public class GeneratorNestedTryTest {

    @Test
    public void rethrowFromInnerCatchWithoutYield() {
        String code =
                "function* g() {\n"
                        + "  var r = '';\n"
                        + "  try {\n"
                        + "    try { throw 'E'; } catch (e) { r = 'in ' + e; throw 'rethrow'; }\n"
                        + "  } catch (e) { r += ' outer ' + e; }\n"
                        + "  yield r;\n"
                        + "}\n"
                        + "g().next().value;";
        Utils.assertWithAllModes_ES6("in E outer rethrow", code);
    }

    @Test
    public void rethrowFromInnerCatchAfterYield() {
        String code =
                "function* g() {\n"
                        + "  var r = '';\n"
                        + "  yield 0;\n"
                        + "  try {\n"
                        + "    try { throw 'E'; } catch (e) { r = 'in ' + e; throw 'rethrow'; }\n"
                        + "  } catch (e) { r += ' outer ' + e; }\n"
                        + "  return r;\n"
                        + "}\n"
                        + "var it = g();\n"
                        + "it.next();\n"
                        + "it.next().value;";
        Utils.assertWithAllModes_ES6("in E outer rethrow", code);
    }

    @Test
    public void rethrowFromInnerCatchYieldInInnerTry() {
        String code =
                "function* g() {\n"
                        + "  var r = '';\n"
                        + "  try {\n"
                        + "    try {\n"
                        + "      yield 1;\n"
                        + "      throw 'E';\n"
                        + "    } catch (e) { r = 'inner ' + e; throw 'rethrow'; }\n"
                        + "  } catch (e) { r += ' outer ' + e; }\n"
                        + "  return r;\n"
                        + "}\n"
                        + "var it = g();\n"
                        + "it.next();\n"
                        + "it.next().value;";
        Utils.assertWithAllModes_ES6("inner E outer rethrow", code);
    }

    @Test
    public void throwIntoInnerTryRethrow() {
        String code =
                "function* g() {\n"
                        + "  var r = '';\n"
                        + "  try {\n"
                        + "    try { yield 1; } catch (e) { r = 'inner ' + e; throw 'rethrow'; }\n"
                        + "  } catch (e) { r += ' outer ' + e; }\n"
                        + "  return r;\n"
                        + "}\n"
                        + "var it = g();\n"
                        + "it.next();\n"
                        + "it.throw('E').value;";
        Utils.assertWithAllModes_ES6("inner E outer rethrow", code);
    }

    @Test
    public void yieldInInnerCatch() {
        String code =
                "function* g() {\n"
                        + "  var r = '';\n"
                        + "  try {\n"
                        + "    try { throw 'E'; } catch (e) { yield 1; throw 'rethrow'; }\n"
                        + "  } catch (e) { r += 'outer ' + e; }\n"
                        + "  return r;\n"
                        + "}\n"
                        + "var it = g();\n"
                        + "it.next();\n"
                        + "it.next().value;";
        Utils.assertWithAllModes_ES6("outer rethrow", code);
    }

    @Test
    public void yieldInOuterTryBeforeInnerTry() {
        String code =
                "function* g() {\n"
                        + "  var r = '';\n"
                        + "  try {\n"
                        + "    yield 1;\n"
                        + "    try { throw 'E'; } catch (e) { throw 'rethrow'; }\n"
                        + "  } catch (e) { r += 'outer ' + e; }\n"
                        + "  return r;\n"
                        + "}\n"
                        + "var it = g();\n"
                        + "it.next();\n"
                        + "it.next().value;";
        Utils.assertWithAllModes_ES6("outer rethrow", code);
    }

    @Test
    public void throwAfterInnerTry() {
        String code =
                "function* g() {\n"
                        + "  try {\n"
                        + "    try { } catch (e) { }\n"
                        + "    throw 'x';\n"
                        + "  } catch (e) { return 'outer ' + e; }\n"
                        + "}\n"
                        + "g().next().value;";
        Utils.assertWithAllModes_ES6("outer x", code);
    }

    @Test
    public void typeErrorFromInnerCatch() {
        String code =
                "function* g() {\n"
                        + "  try {\n"
                        + "    try { throw 'E'; } catch (e) { null.x; }\n"
                        + "  } catch (e) { return 'outer ' + e.name; }\n"
                        + "}\n"
                        + "g().next().value;";
        Utils.assertWithAllModes_ES6("outer TypeError", code);
    }

    @Test
    public void threeLevels() {
        String code =
                "function* g() {\n"
                        + "  var r = '';\n"
                        + "  try {\n"
                        + "    try {\n"
                        + "      try { yield 1; } catch (e) { throw 'a'; }\n"
                        + "    } catch (e) { throw e + 'b'; }\n"
                        + "  } catch (e) { r = e; }\n"
                        + "  return r;\n"
                        + "}\n"
                        + "var it = g();\n"
                        + "it.next();\n"
                        + "it.throw('E').value;";
        Utils.assertWithAllModes_ES6("ab", code);
    }

    @Test
    public void innerFinallyThenOuterCatch() {
        String code =
                "var log = [];\n"
                        + "function* g() {\n"
                        + "  try {\n"
                        + "    try { yield 1; throw 'E'; } finally { log.push('fin'); }\n"
                        + "  } catch (e) { log.push('outer ' + e); }\n"
                        + "  return log.join();\n"
                        + "}\n"
                        + "var it = g();\n"
                        + "it.next();\n"
                        + "it.next().value;";
        Utils.assertWithAllModes_ES6("fin,outer E", code);
    }

    @Test
    public void throwIntoInnerFinallyThenOuterCatch() {
        String code =
                "var log = [];\n"
                        + "function* g() {\n"
                        + "  try {\n"
                        + "    try { yield 1; } finally { log.push('inner fin'); }\n"
                        + "  } catch (e) { log.push('outer ' + e); }\n"
                        + "  return log.join();\n"
                        + "}\n"
                        + "var it = g();\n"
                        + "it.next();\n"
                        + "it.throw('E').value;";
        Utils.assertWithAllModes_ES6("inner fin,outer E", code);
    }

    @Test
    public void rethrowFromInnerCatchWithFinally() {
        String code =
                "var log = [];\n"
                        + "function* g() {\n"
                        + "  try {\n"
                        + "    try { yield 1; } catch (e) { throw 'R'; }\n"
                        + "    finally { log.push('fin'); }\n"
                        + "  } catch (e) { log.push('outer ' + e); }\n"
                        + "  return log.join();\n"
                        + "}\n"
                        + "var it = g();\n"
                        + "it.next();\n"
                        + "it.throw('E').value;";
        Utils.assertWithAllModes_ES6("fin,outer R", code);
    }

    @Test
    public void returnThroughNestedFinally() {
        String code =
                "var log = [];\n"
                        + "function* g() {\n"
                        + "  try {\n"
                        + "    try { yield 1; return 'ret'; } finally { log.push('inner'); }\n"
                        + "  } finally { log.push('outer'); }\n"
                        + "}\n"
                        + "var it = g();\n"
                        + "it.next();\n"
                        + "it.next().value + ' ' + log.join();";
        Utils.assertWithAllModes_ES6("ret inner,outer", code);
    }

    @Test
    public void sequentialTries() {
        String code =
                "function* g() {\n"
                        + "  var r = [];\n"
                        + "  try { throw 1; } catch (e) { r.push(e); }\n"
                        + "  yield 0;\n"
                        + "  try { throw 2; } catch (e) { r.push(e); }\n"
                        + "  return r.join();\n"
                        + "}\n"
                        + "var it = g();\n"
                        + "it.next();\n"
                        + "it.next().value;";
        Utils.assertWithAllModes_ES6("1,2", code);
    }

    @Test
    public void nestedTryInLoop() {
        String code =
                "function* g() {\n"
                        + "  var r = [];\n"
                        + "  for (var i = 0; i < 3; i++) {\n"
                        + "    try {\n"
                        + "      try { if (yield i) throw 'x' + i; } catch (e) { throw e + '!'; }\n"
                        + "    } catch (e) { r.push(e); }\n"
                        + "  }\n"
                        + "  return r.join();\n"
                        + "}\n"
                        + "var it = g();\n"
                        + "it.next();\n"
                        + "it.next(true);\n"
                        + "it.next(false);\n"
                        + "it.next(true).value;";
        Utils.assertWithAllModes_ES6("x0!,x2!", code);
    }

    @Test
    public void outerCatchYields() {
        String code =
                "function* g() {\n"
                        + "  try {\n"
                        + "    try { throw 'E'; } catch (e) { throw 'R'; }\n"
                        + "  } catch (e) { var x = yield e; return x; }\n"
                        + "}\n"
                        + "var it = g();\n"
                        + "it.next().value + ' ' + it.next('back').value;";
        Utils.assertWithAllModes_ES6("R back", code);
    }

    @Test
    public void legacyGeneratorRethrowFromInnerCatch() {
        String code =
                "function g() {\n"
                        + "  try {\n"
                        + "    try { yield 1; } catch (e) { throw 'R'; }\n"
                        + "  } catch (e) { yield 'outer ' + e; }\n"
                        + "}\n"
                        + "var it = g();\n"
                        + "it.next();\n"
                        + "it.throw('E');";
        Utils.assertWithAllModes_1_8("outer R", code);
    }
}
