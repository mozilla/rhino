/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/. */

package org.mozilla.javascript.tests.es6;

import org.junit.jupiter.api.Test;
import org.mozilla.javascript.testutils.Utils;

/**
 * A yield saves and restores the current scope and all registers in use. This has to work after
 * break, continue, return and catch clauses, for object literals that are only evaluated on some
 * paths and if a yielding finally block is entered from a nested try statement.
 */
public class GeneratorScopeTest {

    @Test
    public void blockAfterTryCatch() {
        String code =
                "function* g() {\n"
                        + "  try { throw 1; } catch (e) { }\n"
                        + "  { let a = 'A'; yield 1; yield a; }\n"
                        + "}\n"
                        + "var it = g();\n"
                        + "it.next();\n"
                        + "it.next().value;";
        Utils.assertWithAllModes_ES6("A", code);
    }

    @Test
    public void breakInWithBeforeYield() {
        String code =
                "function* g() {\n"
                        + "  for (var i = 0; i < 2; i++) {\n"
                        + "    with ({q: 'Q' + i}) { if (i == 7) break; yield 1; yield q; }\n"
                        + "  }\n"
                        + "}\n"
                        + "var log = [];\n"
                        + "for (var x of g()) log.push(x);\n"
                        + "log.join();";
        Utils.assertWithAllModes_ES6("1,Q0,1,Q1", code);
    }

    @Test
    public void breakInCatchBeforeYield() {
        String code =
                "function* g() {\n"
                        + "  for (;;) {\n"
                        + "    try {\n"
                        + "      throw 'E';\n"
                        + "    } catch (e) {\n"
                        + "      if (e == 'x') break;\n"
                        + "      yield 1;\n"
                        + "      yield e;\n"
                        + "      break;\n"
                        + "    }\n"
                        + "  }\n"
                        + "}\n"
                        + "var log = [];\n"
                        + "for (var x of g()) log.push(x);\n"
                        + "log.join();";
        Utils.assertWithAllModes_ES6("1,E", code);
    }

    @Test
    public void continueInCatchBeforeYield() {
        String code =
                "function* g() {\n"
                        + "  for (var i = 0; i < 2; i++) {\n"
                        + "    try {\n"
                        + "      throw 'E' + i;\n"
                        + "    } catch (e) {\n"
                        + "      if (i == 9) continue;\n"
                        + "      yield 1;\n"
                        + "      yield e;\n"
                        + "    }\n"
                        + "  }\n"
                        + "}\n"
                        + "var log = [];\n"
                        + "for (var x of g()) log.push(x);\n"
                        + "log.join();";
        Utils.assertWithAllModes_ES6("1,E0,1,E1", code);
    }

    @Test
    public void returnInCatchBeforeYield() {
        String code =
                "function* g() {\n"
                        + "  try {\n"
                        + "    throw 'E';\n"
                        + "  } catch (e) {\n"
                        + "    if (e == 'x') return;\n"
                        + "    yield 1;\n"
                        + "    yield e;\n"
                        + "  }\n"
                        + "}\n"
                        + "var it = g();\n"
                        + "it.next();\n"
                        + "it.next().value;";
        Utils.assertWithAllModes_ES6("E", code);
    }

    @Test
    public void breakInLetLoopBeforeYield() {
        String code =
                "function* g() {\n"
                        + "  for (let i = 0; i < 3; i++) {\n"
                        + "    if (i == 5) break;\n"
                        + "    yield 1;\n"
                        + "    yield i;\n"
                        + "  }\n"
                        + "}\n"
                        + "var log = [];\n"
                        + "for (var x of g()) log.push(x);\n"
                        + "log.join();";
        Utils.assertWithAllModes_ES6("1,0,1,1,1,2", code);
    }

    @Test
    public void continueInLetLoopBeforeYield() {
        String code =
                "function* g() {\n"
                        + "  for (let i = 0; i < 3; i++) {\n"
                        + "    if (i == 1) continue;\n"
                        + "    yield 1;\n"
                        + "    yield i;\n"
                        + "  }\n"
                        + "}\n"
                        + "var log = [];\n"
                        + "for (var x of g()) log.push(x);\n"
                        + "log.join();";
        Utils.assertWithAllModes_ES6("1,0,1,2", code);
    }

    @Test
    public void continueInConstForOfBeforeYield() {
        String code =
                "function* g(a) {\n"
                        + "  for (const x of a) { if (!x) continue; yield 0; yield x; }\n"
                        + "}\n"
                        + "var log = [];\n"
                        + "for (var x of g([1, 0, 2])) log.push(x);\n"
                        + "log.join();";
        Utils.assertWithAllModes_ES6("0,1,0,2", code);
    }

    @Test
    public void returnInBlockBeforeYield() {
        String code =
                "function* g() {\n"
                        + "  { let a = 'A'; if (a == 'B') return 1; yield 1; yield a; }\n"
                        + "}\n"
                        + "var it = g();\n"
                        + "it.next();\n"
                        + "it.next().value;";
        Utils.assertWithAllModes_ES6("A", code);
    }

    @Test
    public void closureInLetLoopAfterYield() {
        String code =
                "function* g() {\n"
                        + "  for (let i = 0; i < 2; i++) {\n"
                        + "    if (i == 9) return;\n"
                        + "    yield 1;\n"
                        + "    yield (function() { return i; })();\n"
                        + "  }\n"
                        + "}\n"
                        + "var log = [];\n"
                        + "for (var x of g()) log.push(x);\n"
                        + "log.join();";
        Utils.assertWithAllModes_ES6("1,0,1,1", code);
    }

    @Test
    public void letLoopInFinallyAfterCatch() {
        String code =
                "function* g() {\n"
                        + "  var v = 7;\n"
                        + "  try {\n"
                        + "    yield 1;\n"
                        + "  } catch (e) {\n"
                        + "    yield 's';\n"
                        + "  } finally {\n"
                        + "    for (let j = 0; j < 2; j++) { yield j; }\n"
                        + "  }\n"
                        + "  return v;\n"
                        + "}\n"
                        + "var it = g();\n"
                        + "var log = [it.next().value, it.next().value, it.next().value];\n"
                        + "log.push(it.next().value);\n"
                        + "log.join();";
        Utils.assertWithAllModes_ES6("1,0,1,7", code);
    }

    @Test
    public void tryCatchFinallyInLetLoop() {
        String code =
                "function* g() {\n"
                        + "  var v = 0;\n"
                        + "  for (let i = 0; i < 2; i++) {\n"
                        + "    try {\n"
                        + "      yield i;\n"
                        + "    } catch (e) {\n"
                        + "      yield 'c';\n"
                        + "    } finally {\n"
                        + "      yield 'f' + i;\n"
                        + "    }\n"
                        + "  }\n"
                        + "  return v;\n"
                        + "}\n"
                        + "var log = [];\n"
                        + "var it = g();\n"
                        + "for (var r = it.next(); !r.done; r = it.next()) log.push(r.value);\n"
                        + "log.push(r.value);\n"
                        + "log.join();";
        Utils.assertWithAllModes_ES6("0,f0,1,f1,0", code);
    }

    @Test
    public void variableAfterCatchWithYield() {
        String code =
                "function* g() {\n"
                        + "  var v = 'V';\n"
                        + "  { let a = 1; try { yield 2; } catch (e) { yield 3; } }\n"
                        + "  return v;\n"
                        + "}\n"
                        + "var it = g();\n"
                        + "it.next();\n"
                        + "it.throw('x');\n"
                        + "it.next().value;";
        Utils.assertWithAllModes_ES6("V", code);
    }

    @Test
    public void nestedCatchScopes() {
        String code =
                "function* g() {\n"
                        + "  try {\n"
                        + "    throw 'a';\n"
                        + "  } catch (e) {\n"
                        + "    try { throw 'b'; } catch (e) { yield e; }\n"
                        + "    yield e;\n"
                        + "  }\n"
                        + "}\n"
                        + "var it = g();\n"
                        + "it.next().value + it.next().value;";
        Utils.assertWithAllModes_ES6("ba", code);
    }

    @Test
    public void innerTryReturnsOuterCatchAndFinally() {
        String code =
                "function* g() {\n"
                        + "  try {\n"
                        + "    try { return yield 1; } finally { yield 2; }\n"
                        + "  } catch (e) {\n"
                        + "    yield 3;\n"
                        + "  } finally {\n"
                        + "    yield 4;\n"
                        + "  }\n"
                        + "}\n"
                        + "var it = g();\n"
                        + "var log = [it.next().value, it.next('r').value, it.next().value];\n"
                        + "log.push(it.next().value);\n"
                        + "log.join();";
        Utils.assertWithAllModes_ES6("1,2,4,r", code);
    }

    @Test
    public void innerTryReturnsFromCatch() {
        String code =
                "function* g() {\n"
                        + "  try {\n"
                        + "    try {\n"
                        + "      yield 1;\n"
                        + "    } catch (e) {\n"
                        + "      return yield e;\n"
                        + "    } finally {\n"
                        + "      yield 4;\n"
                        + "    }\n"
                        + "  } finally {\n"
                        + "    yield 5;\n"
                        + "  }\n"
                        + "}\n"
                        + "var it = g();\n"
                        + "var log = [\n"
                        + "  it.next().value,\n"
                        + "  it.throw('T').value,\n"
                        + "  it.next('r').value,\n"
                        + "  it.next().value\n"
                        + "];\n"
                        + "log.push(it.next().value);\n"
                        + "log.join();";
        Utils.assertWithAllModes_ES6("1,T,4,5,r", code);
    }

    @Test
    public void innerTryBreaksThroughOuterFinally() {
        String code =
                "function* g() {\n"
                        + "  for (var i = 0; i < 2; i++) {\n"
                        + "    try {\n"
                        + "      try {\n"
                        + "        if (i == 0) continue;\n"
                        + "        break;\n"
                        + "      } catch (e) { } finally {\n"
                        + "        yield 'i' + i;\n"
                        + "      }\n"
                        + "    } finally {\n"
                        + "      yield 'o' + i;\n"
                        + "    }\n"
                        + "  }\n"
                        + "  return 'end';\n"
                        + "}\n"
                        + "var it = g();\n"
                        + "var log = [];\n"
                        + "for (var r = it.next(); !r.done; r = it.next()) log.push(r.value);\n"
                        + "log.push(r.value);\n"
                        + "log.join();";
        Utils.assertWithAllModes_ES6("i0,o0,i1,o1,end", code);
    }

    @Test
    public void throwInOuterFinallyAfterInnerReturn() {
        String code =
                "function* g() {\n"
                        + "  try {\n"
                        + "    try { return 1; } catch (e) { yield 'wrong'; }\n"
                        + "  } finally {\n"
                        + "    yield 2;\n"
                        + "    throw 'F';\n"
                        + "  }\n"
                        + "}\n"
                        + "var it = g();\n"
                        + "var log = [it.next().value];\n"
                        + "try { it.next(); } catch (e) { log.push(e); }\n"
                        + "log.push(it.next().done);\n"
                        + "log.join();";
        Utils.assertWithAllModes_ES6("2,F,true", code);
    }

    @Test
    public void objectLiteralInConditional() {
        String code =
                "function* g(v) { return v ? {a: yield 2} : yield 3; }\n"
                        + "var log = [];\n"
                        + "for (var i = 0; i < 2; i++) {\n"
                        + "  var it = g(i);\n"
                        + "  it.next();\n"
                        + "  log.push(JSON.stringify(it.next('x').value));\n"
                        + "}\n"
                        + "log.join();";
        Utils.assertWithAllModes_ES6("\"x\",{\"a\":\"x\"}", code);
    }

    @Test
    public void objectLiteralInIfElse() {
        String code =
                "function* g(v) {\n"
                        + "  var r;\n"
                        + "  if (v) { r = {a: yield 2}; } else { r = yield 3; }\n"
                        + "  return r;\n"
                        + "}\n"
                        + "var log = [];\n"
                        + "for (var i = 0; i < 2; i++) {\n"
                        + "  var it = g(i);\n"
                        + "  it.next();\n"
                        + "  log.push(JSON.stringify(it.next('x').value));\n"
                        + "}\n"
                        + "log.join();";
        Utils.assertWithAllModes_ES6("\"x\",{\"a\":\"x\"}", code);
    }

    @Test
    public void objectLiteralSkippedBeforeYield() {
        String code =
                "function* g(v) { var r = v && {a: 1}; yield 7; return r; }\n"
                        + "var it = g(0);\n"
                        + "it.next();\n"
                        + "String(it.next().value);";
        Utils.assertWithAllModes_ES6("0", code);
    }

    @Test
    public void objectSpreadInLogicalAnd() {
        String code =
                "function* g(v) {\n"
                        + "  var r = v && {...{q: yield 2}};\n"
                        + "  yield 7;\n"
                        + "  return r;\n"
                        + "}\n"
                        + "var it = g(1);\n"
                        + "it.next();\n"
                        + "it.next(3);\n"
                        + "JSON.stringify(it.next().value);";
        Utils.assertWithAllModes_ES6("{\"q\":3}", code);
    }

    @Test
    public void objectLiteralInTryYieldInCatch() {
        String code =
                "function* g() {\n"
                        + "  try { return {a: yield 2}; } catch (e) { return yield e; }\n"
                        + "}\n"
                        + "var it = g();\n"
                        + "it.next();\n"
                        + "it.throw('x').value + it.next('y').value;";
        Utils.assertWithAllModes_ES6("xy", code);
    }

    @Test
    public void nestedObjectLiteralsWithYield() {
        String code =
                "function* g() {\n"
                        + "  var x = {a: {b: yield 1}, c: yield 2, d: {e: {f: yield 3}}};\n"
                        + "  yield 4;\n"
                        + "  return x;\n"
                        + "}\n"
                        + "var it = g();\n"
                        + "for (var i = 0; i < 4; i++) it.next(i);\n"
                        + "JSON.stringify(it.next().value);";
        Utils.assertWithAllModes_ES6("{\"a\":{\"b\":1},\"c\":2,\"d\":{\"e\":{\"f\":3}}}", code);
    }

    @Test
    public void arraySpreadInConditional() {
        String code =
                "function* g(v) { return v ? [...(yield 2), 1] : yield 3; }\n"
                        + "var log = [];\n"
                        + "for (var i = 0; i < 2; i++) {\n"
                        + "  var it = g(i);\n"
                        + "  it.next();\n"
                        + "  log.push(String(it.next('xy').value));\n"
                        + "}\n"
                        + "log.join(';');";
        Utils.assertWithAllModes_ES6("xy;x,y,1", code);
    }

    @Test
    public void switchWithObjectLiterals() {
        String code =
                "function* g(v) {\n"
                        + "  switch (v) {\n"
                        + "    case 0: return {a: yield 1};\n"
                        + "    case yield 'c': return {b: yield 2};\n"
                        + "    default: return yield 3;\n"
                        + "  }\n"
                        + "}\n"
                        + "var log = [];\n"
                        + "for (var i = 0; i < 3; i++) {\n"
                        + "  var it = g(i);\n"
                        + "  it.next();\n"
                        + "  it.next(1);\n"
                        + "  log.push(JSON.stringify(it.next('x').value));\n"
                        + "}\n"
                        + "log.join();";
        Utils.assertWithAllModes_ES6(",{\"b\":\"x\"},\"x\"", code);
    }
}
