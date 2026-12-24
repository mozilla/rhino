/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/. */

package org.mozilla.javascript.tests;

import org.junit.jupiter.api.Test;
import org.mozilla.javascript.testutils.Utils;

/**
 * A finally block runs exactly once, also if it is left by a throw, a runtime error or a return.
 * The class compiler inlines the finally block at every exit of the try block; the inlined code
 * must not be covered by the handlers of its own try statement, but the code following it has to
 * be.
 */
public class ThrowInFinallyTest {

    @Test
    public void tryFinallyThrow() {
        String code =
                "var l = [];\n"
                        + "function f() {\n"
                        + "  try { l.push('t'); } finally { l.push('f'); throw 'E'; }\n"
                        + "}\n"
                        + "try { f(); } catch (e) { l.push(e); } l.join()";
        Utils.assertWithAllModes_ES6("t,f,E", code);
    }

    @Test
    public void tryCatchFinallyThrow() {
        String code =
                "var l = [];\n"
                        + "function f() {\n"
                        + "  try {\n"
                        + "    l.push('t');\n"
                        + "  } catch (e) {\n"
                        + "    l.push('c');\n"
                        + "  } finally {\n"
                        + "    l.push('f');\n"
                        + "    throw 'E';\n"
                        + "  }\n"
                        + "}\n"
                        + "try { f(); } catch (e) { l.push(e); } l.join()";
        Utils.assertWithAllModes_ES6("t,f,E", code);
    }

    @Test
    public void catchTakenFinallyThrow() {
        String code =
                "var l = [];\n"
                        + "function f() {\n"
                        + "  try {\n"
                        + "    throw 1;\n"
                        + "  } catch (e) {\n"
                        + "    l.push('c');\n"
                        + "  } finally {\n"
                        + "    l.push('f');\n"
                        + "    throw 'E';\n"
                        + "  }\n"
                        + "}\n"
                        + "try { f(); } catch (e) { l.push(e); } l.join()";
        Utils.assertWithAllModes_ES6("c,f,E", code);
    }

    @Test
    public void returnTryCatchFinallyThrow() {
        String code =
                "var l = [];\n"
                        + "function f() {\n"
                        + "  try {\n"
                        + "    return 1;\n"
                        + "  } catch (e) {\n"
                        + "    l.push('c');\n"
                        + "  } finally {\n"
                        + "    l.push('f');\n"
                        + "    throw 'E';\n"
                        + "  }\n"
                        + "}\n"
                        + "try { f(); } catch (e) { l.push(e); } l.join()";
        Utils.assertWithAllModes_ES6("f,E", code);
    }

    @Test
    public void returnTryFinallyThrow() {
        String code =
                "var l = [];\n"
                        + "function f() {\n"
                        + "  try { return 1; } finally { l.push('f'); throw 'E'; }\n"
                        + "}\n"
                        + "try { f(); } catch (e) { l.push(e); } l.join()";
        Utils.assertWithAllModes_ES6("f,E", code);
    }

    @Test
    public void returnInCatchFinallyThrow() {
        String code =
                "var l = [];\n"
                        + "function f() {\n"
                        + "  try {\n"
                        + "    throw 1;\n"
                        + "  } catch (e) {\n"
                        + "    return 2;\n"
                        + "  } finally {\n"
                        + "    l.push('f');\n"
                        + "    throw 'E';\n"
                        + "  }\n"
                        + "}\n"
                        + "try { f(); } catch (e) { l.push(e); } l.join()";
        Utils.assertWithAllModes_ES6("f,E", code);
    }

    @Test
    public void throwInCatchFinallyThrow() {
        String code =
                "var l = [];\n"
                        + "function f() {\n"
                        + "  try {\n"
                        + "    throw 1;\n"
                        + "  } catch (e) {\n"
                        + "    throw 2;\n"
                        + "  } finally {\n"
                        + "    l.push('f');\n"
                        + "    throw 'E';\n"
                        + "  }\n"
                        + "}\n"
                        + "try { f(); } catch (e) { l.push(e); } l.join()";
        Utils.assertWithAllModes_ES6("f,E", code);
    }

    @Test
    public void breakInTry() {
        String code =
                "var l = [];\n"
                        + "function f() {\n"
                        + "  for (;;) {\n"
                        + "    try {\n"
                        + "      break;\n"
                        + "    } catch (e) {\n"
                        + "      l.push('c');\n"
                        + "    } finally {\n"
                        + "      l.push('f');\n"
                        + "      throw 'E';\n"
                        + "    }\n"
                        + "  }\n"
                        + "}\n"
                        + "try { f(); } catch (e) { l.push(e); } l.join()";
        Utils.assertWithAllModes_ES6("f,E", code);
    }

    @Test
    public void breakInCatch() {
        String code =
                "var l = [];\n"
                        + "function f() {\n"
                        + "  for (;;) {\n"
                        + "    try {\n"
                        + "      throw 1;\n"
                        + "    } catch (e) {\n"
                        + "      break;\n"
                        + "    } finally {\n"
                        + "      l.push('f');\n"
                        + "      throw 'E';\n"
                        + "    }\n"
                        + "  }\n"
                        + "}\n"
                        + "try { f(); } catch (e) { l.push(e); } l.join()";
        Utils.assertWithAllModes_ES6("f,E", code);
    }

    @Test
    public void continueInCatch() {
        String code =
                "var l = [];\n"
                        + "function f() {\n"
                        + "  for (var i = 0; i < 2; i++) {\n"
                        + "    try {\n"
                        + "      throw 1;\n"
                        + "    } catch (e) {\n"
                        + "      continue;\n"
                        + "    } finally {\n"
                        + "      l.push('f');\n"
                        + "      throw 'E';\n"
                        + "    }\n"
                        + "  }\n"
                        + "}\n"
                        + "try { f(); } catch (e) { l.push(e); } l.join()";
        Utils.assertWithAllModes_ES6("f,E", code);
    }

    @Test
    public void referenceErrorInFinally() {
        String code =
                "var l = [];\n"
                        + "function f() {\n"
                        + "  try { } catch (e) {\n"
                        + "    l.push('c');\n"
                        + "  } finally {\n"
                        + "    l.push('f');\n"
                        + "    nope();\n"
                        + "  }\n"
                        + "}\n"
                        + "try { f(); } catch (e) { l.push(e.name); } l.join()";
        Utils.assertWithAllModes_ES6("f,ReferenceError", code);
    }

    @Test
    public void outerCatch() {
        String code =
                "var l = [];\n"
                        + "function f() {\n"
                        + "  try {\n"
                        + "    try {\n"
                        + "      l.push('t');\n"
                        + "    } catch (e) {\n"
                        + "      l.push('c');\n"
                        + "    } finally {\n"
                        + "      l.push('f');\n"
                        + "      throw 'E';\n"
                        + "    }\n"
                        + "  } catch (e) {\n"
                        + "    l.push('o'+e);\n"
                        + "  }\n"
                        + "}\n"
                        + "f();\n"
                        + "l.join()";
        Utils.assertWithAllModes_ES6("t,f,oE", code);
    }

    @Test
    public void outerCatchFinally() {
        String code =
                "var l = [];\n"
                        + "function f() {\n"
                        + "  try {\n"
                        + "    try {\n"
                        + "      return 1;\n"
                        + "    } catch (e) {\n"
                        + "      l.push('c');\n"
                        + "    } finally {\n"
                        + "      l.push('f');\n"
                        + "      throw 'E';\n"
                        + "    }\n"
                        + "  } catch (e) {\n"
                        + "    l.push('o'+e);\n"
                        + "  } finally {\n"
                        + "    l.push('of');\n"
                        + "  }\n"
                        + "  return 3;\n"
                        + "}\n"
                        + "l.push(f()); l.join()";
        Utils.assertWithAllModes_ES6("f,oE,of,3", code);
    }

    @Test
    public void outerFinallyThrows() {
        String code =
                "var l = [];\n"
                        + "function f() {\n"
                        + "  try {\n"
                        + "    try {\n"
                        + "      return 1;\n"
                        + "    } catch (e) {\n"
                        + "      l.push('c');\n"
                        + "    } finally {\n"
                        + "      l.push('f');\n"
                        + "    }\n"
                        + "  } catch (e) {\n"
                        + "    l.push('oc');\n"
                        + "  } finally {\n"
                        + "    l.push('of');\n"
                        + "    throw 'E';\n"
                        + "  }\n"
                        + "}\n"
                        + "try { f(); } catch (e) { l.push(e); } l.join()";
        Utils.assertWithAllModes_ES6("f,of,E", code);
    }

    @Test
    public void nestedReturnBothThrow() {
        String code =
                "var l = [];\n"
                        + "function f() {\n"
                        + "  try {\n"
                        + "    try {\n"
                        + "      throw 0;\n"
                        + "    } catch (e) {\n"
                        + "      return 1;\n"
                        + "    } finally {\n"
                        + "      l.push('f');\n"
                        + "      throw 'E';\n"
                        + "    }\n"
                        + "  } catch (e) {\n"
                        + "    l.push('o'+e);\n"
                        + "    return 2;\n"
                        + "  } finally {\n"
                        + "    l.push('of');\n"
                        + "    throw 'F';\n"
                        + "  }\n"
                        + "}\n"
                        + "try { f(); } catch (e) { l.push(e); } l.join()";
        Utils.assertWithAllModes_ES6("f,oE,of,F", code);
    }

    @Test
    public void innerTryInFinally() {
        String code =
                "var l = [];\n"
                        + "function f() {\n"
                        + "  try {\n"
                        + "    throw 1;\n"
                        + "  } catch (e) {\n"
                        + "    l.push('c');\n"
                        + "  } finally {\n"
                        + "    try {\n"
                        + "      l.push('f');\n"
                        + "      throw 'E';\n"
                        + "    } catch (e) {\n"
                        + "      l.push('i'+e);\n"
                        + "    } finally {\n"
                        + "      l.push('if');\n"
                        + "      throw 'G';\n"
                        + "    }\n"
                        + "  }\n"
                        + "}\n"
                        + "try { f(); } catch (e) { l.push(e); } l.join()";
        Utils.assertWithAllModes_ES6("c,f,iE,if,G", code);
    }

    @Test
    public void tryInCatchFinallyThrow() {
        String code =
                "var l = [];\n"
                        + "function f() {\n"
                        + "  try {\n"
                        + "    throw 1;\n"
                        + "  } catch (e) {\n"
                        + "    try {\n"
                        + "      return 5;\n"
                        + "    } catch (e2) {\n"
                        + "      l.push('c2');\n"
                        + "    } finally {\n"
                        + "      l.push('f2');\n"
                        + "      throw 'H';\n"
                        + "    }\n"
                        + "  } finally {\n"
                        + "    l.push('f');\n"
                        + "  }\n"
                        + "}\n"
                        + "try { f(); } catch (e) { l.push(e); } l.join()";
        Utils.assertWithAllModes_ES6("f2,f,H", code);
    }

    @Test
    public void catchThrowsFinallyOnce() {
        String code =
                "var l = [];\n"
                        + "function f() {\n"
                        + "  try {\n"
                        + "    throw 1;\n"
                        + "  } catch (e) {\n"
                        + "    l.push('c');\n"
                        + "    throw 2;\n"
                        + "  } finally {\n"
                        + "    l.push('f');\n"
                        + "  }\n"
                        + "}\n"
                        + "try { f(); } catch (e) { l.push(e); } l.join()";
        Utils.assertWithAllModes_ES6("c,f,2", code);
    }

    @Test
    public void conditionalReturns() {
        String code =
                "var l = [];\n"
                        + "function f(x) {\n"
                        + "  try {\n"
                        + "    if (x) return 1;\n"
                        + "    l.push('t');\n"
                        + "  } catch (e) {\n"
                        + "    l.push('c');\n"
                        + "  } finally {\n"
                        + "    l.push('f');\n"
                        + "    if (x < 2) throw 'E' + x;\n"
                        + "  }\n"
                        + "  l.push('end');\n"
                        + "}\n"
                        + "for (var i = 0; i < 3; i++) {\n"
                        + "  try { f(i) } catch (e) { l.push(e); }\n"
                        + "}\n"
                        + "l.join()";
        Utils.assertWithAllModes_ES6("t,f,E0,f,E1,f", code);
    }

    @Test
    public void returnInFinally() {
        String code =
                "var l = [];\n"
                        + "function f() {\n"
                        + "  try {\n"
                        + "    return 1;\n"
                        + "  } catch (e) {\n"
                        + "    l.push('c');\n"
                        + "  } finally {\n"
                        + "    l.push('f');\n"
                        + "    return 2;\n"
                        + "  }\n"
                        + "}\n"
                        + "l.push(f()); l.join()";
        Utils.assertWithAllModes_ES6("f,2", code);
    }

    @Test
    public void twoReturns() {
        String code =
                "var l = [];\n"
                        + "function f(x) {\n"
                        + "  try {\n"
                        + "    if (x) return 1;\n"
                        + "    return 2;\n"
                        + "  } catch (e) {\n"
                        + "    if (x) return 3;\n"
                        + "    return 4;\n"
                        + "  } finally {\n"
                        + "    l.push('f');\n"
                        + "    throw 'E';\n"
                        + "  }\n"
                        + "}\n"
                        + "for (var i = 0; i < 2; i++) {\n"
                        + "  try { f(i) } catch (e) { l.push(e); }\n"
                        + "}\n"
                        + "l.join()";
        Utils.assertWithAllModes_ES6("f,E,f,E", code);
    }

    @Test
    public void throwAfterReturnPathInCatch() {
        String code =
                "var l = [];\n"
                        + "function f(x) {\n"
                        + "  try {\n"
                        + "    throw 'a';\n"
                        + "  } catch (e) {\n"
                        + "    if (x) return 1;\n"
                        + "    throw 'b';\n"
                        + "  } finally {\n"
                        + "    l.push('f');\n"
                        + "  }\n"
                        + "}\n"
                        + "for (var i = 0; i < 2; i++) {\n"
                        + "  try { l.push(f(i)) } catch (e) { l.push(e); }\n"
                        + "}\n"
                        + "l.join()";
        Utils.assertWithAllModes_ES6("f,b,f,1", code);
    }

    @Test
    public void returnReferenceErrorInFinally() {
        String code =
                "var l = [];\n"
                        + "function f() {\n"
                        + "  try {\n"
                        + "    return 1;\n"
                        + "  } catch (e) {\n"
                        + "    l.push('c');\n"
                        + "  } finally {\n"
                        + "    l.push('f');\n"
                        + "    nope();\n"
                        + "  }\n"
                        + "}\n"
                        + "try { f(); } catch (e) { l.push(e.name); } l.join()";
        Utils.assertWithAllModes_ES6("f,ReferenceError", code);
    }

    @Test
    public void breakReferenceErrorInFinally() {
        String code =
                "var l = [];\n"
                        + "function f() {\n"
                        + "  for (;;) {\n"
                        + "    try {\n"
                        + "      break;\n"
                        + "    } catch (e) {\n"
                        + "      l.push('c');\n"
                        + "      return 9;\n"
                        + "    } finally {\n"
                        + "      l.push('f');\n"
                        + "      nope();\n"
                        + "    }\n"
                        + "  }\n"
                        + "}\n"
                        + "try { l.push(f()); } catch (e) { l.push(e.name); } l.join()";
        Utils.assertWithAllModes_ES6("f,ReferenceError", code);
    }

    @Test
    public void continueTypeErrorInFinally() {
        String code =
                "var l = [];\n"
                        + "function f() {\n"
                        + "  for (var i = 0; i < 2; i++) {\n"
                        + "    try {\n"
                        + "      continue;\n"
                        + "    } catch (e) {\n"
                        + "      l.push('c');\n"
                        + "    } finally {\n"
                        + "      l.push('f');\n"
                        + "      null.x;\n"
                        + "    }\n"
                        + "  }\n"
                        + "}\n"
                        + "try { f(); } catch (e) { l.push(e.name); } l.join()";
        Utils.assertWithAllModes_ES6("f,TypeError", code);
    }

    @Test
    public void returnSyntaxErrorInFinally() {
        String code =
                "var l = [];\n"
                        + "function f() {\n"
                        + "  try {\n"
                        + "    return 1;\n"
                        + "  } catch (e) {\n"
                        + "    l.push('c');\n"
                        + "  } finally {\n"
                        + "    l.push('f');\n"
                        + "    new RegExp('(');\n"
                        + "  }\n"
                        + "}\n"
                        + "try { f(); } catch (e) { l.push(e.name); } l.join()";
        Utils.assertWithAllModes_ES6("f,SyntaxError", code);
    }

    @Test
    public void returnRefErrorNestedOuterCatch() {
        String code =
                "var l = [];\n"
                        + "function f() {\n"
                        + "  try {\n"
                        + "    try {\n"
                        + "      return 1;\n"
                        + "    } catch (e) {\n"
                        + "      l.push('c');\n"
                        + "    } finally {\n"
                        + "      l.push('f');\n"
                        + "      nope();\n"
                        + "    }\n"
                        + "  } catch (e) {\n"
                        + "    l.push('o' + e.name);\n"
                        + "  } finally {\n"
                        + "    l.push('of');\n"
                        + "  }\n"
                        + "  return 3;\n"
                        + "}\n"
                        + "l.push(f()); l.join()";
        Utils.assertWithAllModes_ES6("f,oReferenceError,of,3", code);
    }

    @Test
    public void errorAfterConditionalReturn() {
        String code =
                "var l = [];\n"
                        + "function f(x) {\n"
                        + "  try {\n"
                        + "    if (x) return 1;\n"
                        + "    nope();\n"
                        + "  } catch (e) {\n"
                        + "    l.push(e.name);\n"
                        + "  } finally {\n"
                        + "    l.push('f');\n"
                        + "  }\n"
                        + "}\n"
                        + "f(1);\n"
                        + "f(0);\n"
                        + "l.join()";
        Utils.assertWithAllModes_ES6("f,ReferenceError,f", code);
    }

    @Test
    public void labeledContinueThroughTwoFinally() {
        String code =
                "var l = [];\n"
                        + "function f() {\n"
                        + "  a: for (var i = 0; i < 2; i++) {\n"
                        + "    try {\n"
                        + "      try {\n"
                        + "        continue a;\n"
                        + "      } catch (e) {\n"
                        + "        l.push('c');\n"
                        + "      } finally {\n"
                        + "        l.push('f' + i);\n"
                        + "      }\n"
                        + "    } catch (e) {\n"
                        + "      l.push('oc');\n"
                        + "    } finally {\n"
                        + "      l.push('of');\n"
                        + "      if (i) nope();\n"
                        + "    }\n"
                        + "  }\n"
                        + "}\n"
                        + "try { f(); } catch (e) { l.push(e.name); } l.join()";
        Utils.assertWithAllModes_ES6("f0,of,f1,of,ReferenceError", code);
    }

    @Test
    public void finallyTryReturnsInside() {
        String code =
                "var l = [];\n"
                        + "function f() {\n"
                        + "  try {\n"
                        + "    return 1;\n"
                        + "  } catch (e) {\n"
                        + "    l.push('c');\n"
                        + "  } finally {\n"
                        + "    try {\n"
                        + "      return 2;\n"
                        + "    } catch (e) {\n"
                        + "      l.push('ic');\n"
                        + "    } finally {\n"
                        + "      l.push('if');\n"
                        + "      nope();\n"
                        + "    }\n"
                        + "  }\n"
                        + "}\n"
                        + "try { f(); } catch (e) { l.push(e.name); } l.join()";
        Utils.assertWithAllModes_ES6("if,ReferenceError", code);
    }

    @Test
    public void tryInCatchReturnsNoThrow() {
        String code =
                "var l = [];\n"
                        + "function f() {\n"
                        + "  try {\n"
                        + "    throw 1;\n"
                        + "  } catch (e) {\n"
                        + "    try {\n"
                        + "      return 5;\n"
                        + "    } catch (e2) {\n"
                        + "      l.push('c2');\n"
                        + "    } finally {\n"
                        + "      l.push('f2');\n"
                        + "    }\n"
                        + "  } finally {\n"
                        + "    l.push('f');\n"
                        + "  }\n"
                        + "}\n"
                        + "l.push(f()); l.join()";
        Utils.assertWithAllModes_ES6("f2,f,5", code);
    }

    @Test
    public void tryInCatchReturnsFinallyOnly() {
        String code =
                "var l = [];\n"
                        + "function f() {\n"
                        + "  try {\n"
                        + "    throw 1;\n"
                        + "  } catch (e) {\n"
                        + "    try { return 5; } finally { l.push('f2'); }\n"
                        + "  } finally {\n"
                        + "    l.push('f');\n"
                        + "  }\n"
                        + "}\n"
                        + "l.push(f()); l.join()";
        Utils.assertWithAllModes_ES6("f2,f,5", code);
    }

    @Test
    public void tryInCatchNoReturn() {
        String code =
                "var l = [];\n"
                        + "function f() {\n"
                        + "  try {\n"
                        + "    throw 1;\n"
                        + "  } catch (e) {\n"
                        + "    try {\n"
                        + "      l.push('x');\n"
                        + "    } catch (e2) {\n"
                        + "      l.push('c2');\n"
                        + "    } finally {\n"
                        + "      l.push('f2');\n"
                        + "    }\n"
                        + "  } finally {\n"
                        + "    l.push('f');\n"
                        + "  }\n"
                        + "}\n"
                        + "l.push(f()); l.join()";
        Utils.assertWithAllModes_ES6("x,f2,f,", code);
    }

    @Test
    public void conditionalReturnThenReferenceError() {
        String code =
                "var l = [];\n"
                        + "function f(x) {\n"
                        + "  try {\n"
                        + "    if (x) return 1;\n"
                        + "    nope();\n"
                        + "  } catch (e) {\n"
                        + "    l.push('c' + e.name);\n"
                        + "  } finally {\n"
                        + "    l.push('f');\n"
                        + "    throw 'E';\n"
                        + "  }\n"
                        + "}\n"
                        + "for (var i = 0; i < 2; i++) {\n"
                        + "  try { f(i) } catch (e) { l.push(e.name || e) }\n"
                        + "}\n"
                        + "l.join()";
        Utils.assertWithAllModes_ES6("cReferenceError,f,E,f,E", code);
    }

    @Test
    public void conditionalReturnThenThrow() {
        String code =
                "var l = [];\n"
                        + "function f(x) {\n"
                        + "  try {\n"
                        + "    if (x) return 1;\n"
                        + "    throw 'T';\n"
                        + "  } catch (e) {\n"
                        + "    l.push('c' + e);\n"
                        + "  } finally {\n"
                        + "    l.push('f');\n"
                        + "    throw 'E';\n"
                        + "  }\n"
                        + "}\n"
                        + "for (var i = 0; i < 2; i++) {\n"
                        + "  try { f(i) } catch (e) { l.push(e.name || e) }\n"
                        + "}\n"
                        + "l.join()";
        Utils.assertWithAllModes_ES6("cT,f,E,f,E", code);
    }

    @Test
    public void conditionalReturnThenThrowNoCatch() {
        String code =
                "var l = [];\n"
                        + "function f(x) {\n"
                        + "  try {\n"
                        + "    if (x) return 1;\n"
                        + "    nope();\n"
                        + "  } finally {\n"
                        + "    l.push('f');\n"
                        + "    throw 'E';\n"
                        + "  }\n"
                        + "}\n"
                        + "for (var i = 0; i < 2; i++) {\n"
                        + "  try { f(i) } catch (e) { l.push(e.name || e) }\n"
                        + "}\n"
                        + "l.join()";
        Utils.assertWithAllModes_ES6("f,E,f,E", code);
    }

    @Test
    public void conditionalReturnInCatchThenThrow() {
        String code =
                "var l = [];\n"
                        + "function f(x) {\n"
                        + "  try {\n"
                        + "    nope();\n"
                        + "  } catch (e) {\n"
                        + "    if (x) return 1;\n"
                        + "    nope();\n"
                        + "  } finally {\n"
                        + "    l.push('f');\n"
                        + "    throw 'E';\n"
                        + "  }\n"
                        + "}\n"
                        + "for (var i = 0; i < 2; i++) {\n"
                        + "  try { f(i) } catch (e) { l.push(e.name || e) }\n"
                        + "}\n"
                        + "l.join()";
        Utils.assertWithAllModes_ES6("f,E,f,E", code);
    }

    @Test
    public void conditionalBreakThenError() {
        String code =
                "var l = [];\n"
                        + "function f(x) {\n"
                        + "  for (;;) {\n"
                        + "    try {\n"
                        + "      if (x) break;\n"
                        + "      nope();\n"
                        + "    } catch (e) {\n"
                        + "      l.push('c' + e.name);\n"
                        + "    } finally {\n"
                        + "      l.push('f');\n"
                        + "      return 7;\n"
                        + "    }\n"
                        + "  }\n"
                        + "}\n"
                        + "for (var i = 0; i < 2; i++) { l.push(f(i)); } l.join()";
        Utils.assertWithAllModes_ES6("cReferenceError,f,7,f,7", code);
    }

    @Test
    public void switchReturns() {
        String code =
                "var l = [];\n"
                        + "function f(x) {\n"
                        + "  try {\n"
                        + "    switch (x) {\n"
                        + "      case 0: return 1;\n"
                        + "      case 1: nope();\n"
                        + "      case 2: return 3;\n"
                        + "      default: throw 'D';\n"
                        + "    }\n"
                        + "  } catch (e) {\n"
                        + "    l.push('c' + (e.name || e));\n"
                        + "  } finally {\n"
                        + "    l.push('f' + x);\n"
                        + "    throw 'E';\n"
                        + "  }\n"
                        + "}\n"
                        + "for (var i = 0; i < 4; i++) {\n"
                        + "  try { f(i) } catch (e) { l.push(e.name || e) }\n"
                        + "}\n"
                        + "l.join()";
        Utils.assertWithAllModes_ES6("f0,E,cReferenceError,f1,E,f2,E,cD,f3,E", code);
    }

    @Test
    public void tryInCatchOuterFinally() {
        String code =
                "var l = [];\n"
                        + "function f() {\n"
                        + "  try {\n"
                        + "    throw 1;\n"
                        + "  } catch (e) {\n"
                        + "    try {\n"
                        + "      return 5;\n"
                        + "    } catch (e2) {\n"
                        + "      l.push('c2');\n"
                        + "    } finally {\n"
                        + "      l.push('f2');\n"
                        + "      throw 'H';\n"
                        + "    }\n"
                        + "  } finally {\n"
                        + "    l.push('f');\n"
                        + "  }\n"
                        + "}\n"
                        + "try { f(); } catch (e) { l.push(e); } l.join()";
        Utils.assertWithAllModes_ES6("f2,f,H", code);
    }

    @Test
    public void returnInFinallyInCatchOuterFinally() {
        String code =
                "var l = [];\n"
                        + "function f() {\n"
                        + "  try {\n"
                        + "    throw 1;\n"
                        + "  } catch (e) {\n"
                        + "    try {\n"
                        + "      return 5;\n"
                        + "    } catch (e2) {\n"
                        + "      l.push('c2');\n"
                        + "    } finally {\n"
                        + "      return 6;\n"
                        + "    }\n"
                        + "  } finally {\n"
                        + "    l.push('f');\n"
                        + "  }\n"
                        + "}\n"
                        + "l.push(f()); l.join()";
        Utils.assertWithAllModes_ES6("f,6", code);
    }
}
