/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/. */

package org.mozilla.javascript.tests.es6;

import org.junit.jupiter.api.Test;
import org.mozilla.javascript.testutils.Utils;

/** A direct eval has the same this as the code around it, also if it is a primitive. */
public class EvalPrimitiveThisTest {

    @Test
    public void strictNumber() {
        Utils.assertWithAllModes_ES6(
                "number",
                "function f() {\n"
                        + "  'use strict';\n"
                        + "  return eval('typeof this');\n"
                        + "}\n"
                        + "f.call(1);");
    }

    @Test
    public void strictString() {
        Utils.assertWithAllModes_ES6(
                "string",
                "function f() {\n"
                        + "  'use strict';\n"
                        + "  return eval('typeof this');\n"
                        + "}\n"
                        + "f.call('x');");
    }

    @Test
    public void strictBoolean() {
        Utils.assertWithAllModes_ES6(
                "boolean",
                "function f() {\n"
                        + "  'use strict';\n"
                        + "  return eval('typeof this');\n"
                        + "}\n"
                        + "f.call(true);");
    }

    @Test
    public void strictBigInt() {
        Utils.assertWithAllModes_ES6(
                "bigint",
                "function f() {\n"
                        + "  'use strict';\n"
                        + "  return eval('typeof this');\n"
                        + "}\n"
                        + "f.call(1n);");
    }

    @Test
    public void strictSymbol() {
        Utils.assertWithAllModes_ES6(
                "symbol",
                "function f() {\n"
                        + "  'use strict';\n"
                        + "  return eval('typeof this');\n"
                        + "}\n"
                        + "f.call(Symbol.iterator);");
    }

    @Test
    public void strictUndefined() {
        Utils.assertWithAllModes_ES6(
                "undefined",
                "function f() {\n"
                        + "  'use strict';\n"
                        + "  return eval('typeof this');\n"
                        + "}\n"
                        + "f.call(undefined);");
    }

    @Test
    public void strictNull() {
        Utils.assertWithAllModes_ES6(
                true,
                "function f() {\n"
                        + "  'use strict';\n"
                        + "  return eval('this === null');\n"
                        + "}\n"
                        + "f.call(null);");
    }

    @Test
    public void strictObject() {
        Utils.assertWithAllModes_ES6(
                true,
                "var o = {};\n"
                        + "function f() {\n"
                        + "  'use strict';\n"
                        + "  return eval('this') === this && eval('this') === o;\n"
                        + "}\n"
                        + "f.call(o);");
    }

    @Test
    public void strictSameValue() {
        Utils.assertWithAllModes_ES6(
                true,
                "function f() {\n"
                        + "  'use strict';\n"
                        + "  return eval('this') === this;\n"
                        + "}\n"
                        + "f.call('x');");
    }

    @Test
    public void evalCodeIsStrict() {
        Utils.assertWithAllModes_ES6(
                "number",
                "function f() {\n"
                        + "  'use strict';\n"
                        + "  return eval('\"use strict\"; typeof this');\n"
                        + "}\n"
                        + "f.call(1);");
    }

    @Test
    public void nestedEval() {
        Utils.assertWithAllModes_ES6(
                "number",
                "function f() {\n"
                        + "  'use strict';\n"
                        + "  return eval('eval(\"typeof this\")');\n"
                        + "}\n"
                        + "f.call(1);");
    }

    @Test
    public void arrowFunctionInEval() {
        Utils.assertWithAllModes_ES6(
                "number",
                "function f() {\n"
                        + "  'use strict';\n"
                        + "  return eval('(() => typeof this)()');\n"
                        + "}\n"
                        + "f.call(1);");
    }

    @Test
    public void evalInArrowFunction() {
        Utils.assertWithAllModes_ES6(
                "number",
                "function f() {\n"
                        + "  'use strict';\n"
                        + "  return (() => eval('typeof this'))();\n"
                        + "}\n"
                        + "f.call(1);");
    }

    /** A function has its own this. */
    @Test
    public void functionInEval() {
        Utils.assertWithAllModes_ES6(
                "undefined",
                "function f() {\n"
                        + "  'use strict';\n"
                        + "  return eval('(function() { return typeof this; })()');\n"
                        + "}\n"
                        + "f.call(1);");
    }

    @Test
    public void methodOfPrimitive() {
        Utils.assertWithAllModes_ES6(
                "string,x",
                "String.prototype.evalThis = function() {\n"
                        + "  'use strict';\n"
                        + "  return eval('typeof this + \",\" + this');\n"
                        + "};\n"
                        + "'x'.evalThis();");
    }

    /** An indirect eval always uses the global object. */
    @Test
    public void indirectEval() {
        Utils.assertWithAllModes_ES6(
                true,
                "var global = this;\n"
                        + "function f() {\n"
                        + "  'use strict';\n"
                        + "  var e = eval; return e('this') === global;\n"
                        + "}\n"
                        + "f.call(1);");
    }

    /** A non-strict function has the wrapper object. */
    @Test
    public void nonStrictNumber() {
        Utils.assertWithAllModes_ES6(
                "object true",
                "function f() {\n"
                        + "  return eval('typeof this + \" \" + (this instanceof Number)');\n"
                        + "}\n"
                        + "f.call(1);");
    }

    @Test
    public void nonStrictSameObject() {
        Utils.assertWithAllModes_ES6(
                true,
                "function f() {\n" + "  return eval('this') === this;\n" + "}\n" + "f.call(1);");
    }

    @Test
    public void nonStrictUndefined() {
        Utils.assertWithAllModes_ES6(
                true,
                "var global = this;\n"
                        + "function f() {\n"
                        + "  return eval('this') === global;\n"
                        + "}\n"
                        + "f.call(undefined);");
    }
}
