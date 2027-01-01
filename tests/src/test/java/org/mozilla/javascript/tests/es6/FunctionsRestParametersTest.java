/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/. */

package org.mozilla.javascript.tests.es6;

import org.junit.jupiter.api.Test;
import org.mozilla.javascript.testutils.Utils;

/**
 * Tests for Functions Rest Parameters.
 *
 * @author Ronald Brill
 */
public class FunctionsRestParametersTest {

    @Test
    public void oneRestArg() {
        String code =
                "function rest(...restArgs) {\n"
                        + "  return restArgs;\n"
                        + "}\n"
                        + "rest(1, 'abc', 2, '##').toString();\n";

        Utils.assertWithAllModes_ES6("1,abc,2,##", code);
    }

    @Test
    public void oneRestArgActivation() {
        String code =
                "function rest(...restArgs) {\n"
                        + "  try {\n"
                        + "    return restArgs;\n"
                        + "  } catch {}\n"
                        + "}\n"
                        + "  rest(1, 'abc', 2, '##').toString();\n";

        Utils.assertWithAllModes_ES6("1,abc,2,##", code);
    }

    @Test
    public void oneRestArgNothingProvided() {
        String code =
                "function rest(...restArgs) {\n"
                        + "  return restArgs;\n"
                        + "}\n"
                        + "var r = rest();\n"
                        + "'' + Array.isArray(r) + '-' + r.length;\n";

        Utils.assertWithAllModes_ES6("true-0", code);
    }

    @Test
    public void oneRestArgNothingProvidedActivation() {
        String code =
                "function rest(...restArgs) {\n"
                        + "  try {\n"
                        + "    return restArgs;\n"
                        + "  } catch {}\n"
                        + "}\n"
                        + "var r = rest();\n"
                        + "'' + Array.isArray(r) + '-' + r.length;\n";

        Utils.assertWithAllModes_ES6("true-0", code);
    }

    @Test
    public void oneRestArgOneProvided() {
        String code =
                "function rest(...restArgs) {\n"
                        + "  return restArgs;\n"
                        + "}\n"
                        + "var r = rest('xy');\n"
                        + "'' + Array.isArray(r) + '-' + r.length;\n";

        Utils.assertWithAllModes_ES6("true-1", code);
    }

    @Test
    public void oneRestArgOneProvidedActivation() {
        String code =
                "function rest(...restArgs) {\n"
                        + "  try {\n"
                        + "    return restArgs;\n"
                        + "  } catch {}\n"
                        + "}\n"
                        + "var r = rest('xy');\n"
                        + "'' + Array.isArray(r) + '-' + r.length;\n";

        Utils.assertWithAllModes_ES6("true-1", code);
    }

    @Test
    public void twoRestArg() {
        String code =
                "function rest(v, ...restArgs) {\n"
                        + "  return restArgs;\n"
                        + "}\n"
                        + "rest(1, 'abc', 2, '##').toString();\n";

        Utils.assertWithAllModes_ES6("abc,2,##", code);
    }

    @Test
    public void twoRestArgActivation() {
        String code =
                "function rest(v, ...restArgs) {\n"
                        + "  try {\n"
                        + "    return restArgs;\n"
                        + "  } catch {}\n"
                        + "}\n"
                        + "rest(1, 'abc', 2, '##').toString();\n";

        Utils.assertWithAllModes_ES6("abc,2,##", code);
    }

    @Test
    public void twoRestArgNothingProvided() {
        String code =
                "function rest(v, ...restArgs) {\n"
                        + "  return '' + typeof v + ' - ' + Array.isArray(restArgs) + '-' + restArgs.length;\n"
                        + "}\n"
                        + "rest();\n";

        Utils.assertWithAllModes_ES6("undefined - true-0", code);
    }

    @Test
    public void twoRestArgNothingProvidedActivation() {
        String code =
                "function rest(v, ...restArgs) {\n"
                        + "  try {\n"
                        + "    return '' + typeof v + ' - ' + Array.isArray(restArgs) + '-' + restArgs.length;\n"
                        + "  } catch {}\n"
                        + "}\n"
                        + "rest();\n";

        Utils.assertWithAllModes_ES6("undefined - true-0", code);
    }

    @Test
    public void twoRestArgOneProvided() {
        String code =
                "function rest(v, ...restArgs) {\n"
                        + "  return v + ' - ' + Array.isArray(restArgs) + '-' + restArgs.length;\n"
                        + "}\n"
                        + "rest('77');";

        Utils.assertWithAllModes_ES6("77 - true-0", code);
    }

    @Test
    public void twoRestArgOneProvidedActivation() {
        String code =
                "function rest(v, ...restArgs) {\n"
                        + "  try {\n"
                        + "    return v + ' - ' + Array.isArray(restArgs) + '-' + restArgs.length;\n"
                        + "  } catch {}\n"
                        + "}\n"
                        + "rest('77');";

        Utils.assertWithAllModes_ES6("77 - true-0", code);
    }

    @Test
    public void arguments() {
        String code =
                "function rest(arg, ...restArgs) {\n"
                        + "  return arguments.length;\n"
                        + "}\n"
                        + "'' + rest('77') + '-' + rest(1, 2, 3, 4);\n";

        Utils.assertWithAllModes_ES6("1-4", code);
    }

    @Test
    public void argumentsActivation() {
        String code =
                "function rest(arg, ...restArgs) {\n"
                        + "  try {\n"
                        + "    return arguments.length;\n"
                        + "  } catch {}\n"
                        + "}\n"
                        + "'' + rest('77') + '-' + rest(1, 2, 3, 4);\n";

        Utils.assertWithAllModes_ES6("1-4", code);
    }

    @Test
    public void argLength() {
        String code =
                "function rest(...restArgs) {\n"
                        + "  return restArgs.length;\n"
                        + "}\n"
                        + "  rest(1,2) + '-' + rest(1) + '-' + rest();\n";

        Utils.assertWithAllModes_ES6("2-1-0", code);
    }

    @Test
    public void argLengthActivation() {
        String code =
                "function rest(...restArgs) {\n"
                        + "  try {\n"
                        + "    return restArgs.length;\n"
                        + "  } catch {}\n"
                        + "}\n"
                        + "  rest(1,2) + '-' + rest(1) + '-' + rest();\n";

        Utils.assertWithAllModes_ES6("2-1-0", code);
    }

    @Test
    public void length() {
        String code =
                "function foo1(...restArgs) {}\n"
                        + "function foo2(arg, ...restArgs) {}\n"
                        + "foo1.length + '-' + foo2.length;\n";

        Utils.assertWithAllModes_ES6("0-1", code);
    }

    @Test
    public void string1() {
        String code =
                "function rest(...restArgs) {\n"
                        + "  return restArgs.length;\n"
                        + "}\n"
                        + "rest.toString();\n";

        Utils.assertWithAllModes_ES6(
                "function rest(...restArgs) {\n  return restArgs.length;\n}", code);
    }

    @Test
    public void string2() {
        String code =
                "function rest( arg ,  ...restArgs ) {\n"
                        + "  return restArgs.length;\n"
                        + "}\n"
                        + "rest.toString();\n";

        Utils.assertWithAllModes_ES6(
                "function rest( arg ,  ...restArgs ) {\n  return restArgs.length;\n}", code);
    }

    @Test
    public void trailingComma() {
        String code = "function rest(...restArgs,) {\n" + "  return restArgs;\n" + "}\n";

        Utils.assertEvaluatorExceptionES6("parameter after rest parameter (test#1)", code);
    }

    @Test
    public void twoRestParams() {
        String code = "function rest(...rest1, ...rest2) {\n" + "  return restArgs;\n" + "}\n";

        Utils.assertEvaluatorExceptionES6("parameter after rest parameter (test#1)", code);
    }

    @Test
    public void paramAfterRestParam() {
        String code = "function rest(...rest1, param) {\n" + "  return restArgs;\n" + "}\n";

        Utils.assertEvaluatorExceptionES6("parameter after rest parameter (test#1)", code);
    }

    @Test
    public void restArgOfDirectCallTarget() {
        String code =
                "function rest(a, ...restArgs) {\n"
                        + "  return restArgs;\n"
                        + "}\n"
                        + "function caller() {\n"
                        + "  return rest(0, 7);\n"
                        + "}\n"
                        + "JSON.stringify([rest(0, 7), caller(), rest(0, 7, 8), rest(0)]);\n";

        Utils.assertWithAllModes_ES6("[[7],[7],[7,8],[]]", code);
    }

    @Test
    public void onlyRestArgOfDirectCallTarget() {
        String code =
                "function rest(...restArgs) {\n"
                        + "  return restArgs;\n"
                        + "}\n"
                        + "function caller() {\n"
                        + "  return rest(7);\n"
                        + "}\n"
                        + "JSON.stringify(caller());\n";

        Utils.assertWithAllModes_ES6("[7]", code);
    }

    @Test
    public void restArgOfDirectCallTargetIsNotTheCallersArray() {
        String code =
                "var arr = [1, 2];\n"
                        + "function rest(a, ...restArgs) {\n"
                        + "  restArgs.length = 0;\n"
                        + "}\n"
                        + "function caller() {\n"
                        + "  rest(0, arr);\n"
                        + "}\n"
                        + "caller();\n"
                        + "arr.length;\n";

        Utils.assertWithAllModes_ES6(2, code);
    }

    @Test
    public void restArgsFromApply() {
        String code =
                "function rest(...restArgs) { return restArgs; }\n"
                        + "function named(a, b, ...restArgs) { return [a, b, restArgs]; }\n"
                        + "JSON.stringify([\n"
                        + "  rest.apply(null, [1, 'x', 2.5]),\n"
                        + "  named.apply(null, [1, 'x', 2.5, 4]),\n"
                        + "  named.apply(null, [1, 'x']),\n"
                        + "  rest.apply(null)\n"
                        + "]);\n";

        Utils.assertWithAllModes_ES6("[[1,\"x\",2.5],[1,\"x\",[2.5,4]],[1,\"x\",[]],[]]", code);
    }

    @Test
    public void restArgsFromApplyWithManyArgs() {
        String code =
                "function rest(a, ...restArgs) { return restArgs; }\n"
                        + "var args = [];\n"
                        + "for (var i = 0; i < 100; i++) args.push(i);\n"
                        + "var r = rest.apply(null, args);\n"
                        + "r.length + '-' + r[0] + '-' + r[98];\n";

        Utils.assertWithAllModes_ES6("99-1-99", code);
    }

    @Test
    public void restArgsFromBoundAndCallArgs() {
        String code =
                "function named(a, b, ...restArgs) { return [a, b, restArgs]; }\n"
                        + "JSON.stringify([\n"
                        // fewer, as many, and more bound arguments than named parameters
                        + "  named.bind(null, 1)(2.5, 3.5, 'x'),\n"
                        + "  named.bind(null, 1, 2)(3.5, 'x'),\n"
                        + "  named.bind(null, 1, 2, 3)(4.5, 'x'),\n"
                        + "  named.bind(null, 1, 2, 3)()\n"
                        + "]);\n";

        Utils.assertWithAllModes_ES6(
                "[[1,2.5,[3.5,\"x\"]],[1,2,[3.5,\"x\"]],[1,2,[3,4.5,\"x\"]],[1,2,[3]]]", code);
    }
}
