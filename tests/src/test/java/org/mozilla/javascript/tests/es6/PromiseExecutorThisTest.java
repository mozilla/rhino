/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/. */

package org.mozilla.javascript.tests.es6;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;
import org.mozilla.javascript.Context;
import org.mozilla.javascript.ScriptableObject;
import org.mozilla.javascript.TopLevel;
import org.mozilla.javascript.testutils.Utils;

/**
 * The executor of a Promise is called with undefined as this. What it sees depends only on the
 * executor itself, not on the code that creates the Promise.
 */
public class PromiseExecutorThisTest {

    @Test
    public void strictExecutor() {
        Utils.assertWithAllModes_ES6(
                true,
                "var global = this, seen;\n"
                        + "function executor() { 'use strict'; seen = this; }\n"
                        + "new Promise(executor);\n"
                        + "seen === undefined;");
    }

    @Test
    public void strictExecutorInStrictFunction() {
        Utils.assertWithAllModes_ES6(
                true,
                "var global = this, seen;\n"
                        + "function executor() { 'use strict'; seen = this; }\n"
                        + "(function() { 'use strict'; new Promise(executor); })();\n"
                        + "seen === undefined;");
    }

    @Test
    public void strictExecutorInStrictScript() {
        Utils.assertWithAllModes_ES6(
                true,
                "'use strict';\n"
                        + "var global = this, seen;\n"
                        + "new Promise(function() { seen = this; });\n"
                        + "seen === undefined;");
    }

    @Test
    public void nonStrictExecutor() {
        Utils.assertWithAllModes_ES6(
                true,
                "var global = this, seen;\n"
                        + "function executor() { seen = this; }\n"
                        + "new Promise(executor);\n"
                        + "seen === global;");
    }

    @Test
    public void nonStrictExecutorInStrictFunction() {
        Utils.assertWithAllModes_ES6(
                true,
                "var global = this, seen;\n"
                        + "function executor() { seen = this; }\n"
                        + "(function() { 'use strict'; new Promise(executor); })();\n"
                        + "seen === global;");
    }

    /** An arrow function keeps the this of the code around it. */
    @Test
    public void arrowFunction() {
        Utils.assertWithAllModes_ES6(
                true,
                "var o = {}, seen;\n"
                        + "(function() { new Promise(() => { seen = this; }); }).call(o);\n"
                        + "seen === o;");
    }

    @Test
    public void boundFunction() {
        Utils.assertWithAllModes_ES6(
                true,
                "var o = {}, seen;\n"
                        + "new Promise(function() { 'use strict'; seen = this; }.bind(o));\n"
                        + "seen === o;");
    }

    @Test
    public void proxyAsExecutor() {
        Utils.assertWithAllModes_ES6(
                true,
                "var seen = 'none';\n"
                        + "new Promise(new Proxy(function() {}, {\n"
                        + "  apply: function(target, thisArg) { seen = thisArg; }\n"
                        + "}));\n"
                        + "seen === undefined;");
    }

    @Test
    public void reflectConstruct() {
        Utils.assertWithAllModes_ES6(
                true,
                "var global = this, seen;\n"
                        + "function executor() { 'use strict'; seen = this; }\n"
                        + "Reflect.construct(Promise, [executor]);\n"
                        + "seen === undefined;");
    }

    @Test
    public void strictExecutorArguments() {
        Utils.assertWithAllModes_ES6(
                "undefined,2,function,function",
                "var seen;\n"
                        + "new Promise(function(resolve, reject) {\n"
                        + "  'use strict';\n"
                        + "  seen = [typeof this, arguments.length, typeof resolve, typeof"
                        + " reject].join();\n"
                        + "});\n"
                        + "seen;");
    }

    /** Errors of the executor still reject the Promise. */
    @Test
    public void strictExecutorThrows() {
        Utils.runWithAllModes(
                cx -> {
                    cx.setLanguageVersion(Context.VERSION_ES6);
                    TopLevel scope = cx.initStandardObjects();
                    cx.evaluateString(
                            scope,
                            "var res;\n"
                                    + "new Promise(function() { 'use strict'; throw typeof this; })\n"
                                    + "    .catch(function(e) { res = e; });",
                            "test",
                            1,
                            null);
                    cx.processMicrotasks();
                    assertEquals("undefined", cx.evaluateString(scope, "res", "test", 1, null));
                    return null;
                });
    }

    /** A non-strict executor sees the global object it was created in. */
    @Test
    public void nonStrictExecutorOfOtherScope() {
        Utils.runWithAllModes(
                cx -> {
                    cx.setLanguageVersion(Context.VERSION_ES6);
                    TopLevel scope = cx.initStandardObjects();
                    TopLevel other = cx.initStandardObjects();
                    Object executor =
                            cx.evaluateString(
                                    other,
                                    "var global = this, res;\n"
                                            + "(function() { res = this === global; })",
                                    "test",
                                    1,
                                    null);
                    ScriptableObject.putProperty(scope.getGlobalThis(), "executor", executor);
                    cx.evaluateString(scope, "new Promise(executor);", "test", 1, null);
                    assertEquals(true, cx.evaluateString(other, "res", "test", 1, null));
                    return null;
                });
    }
}
