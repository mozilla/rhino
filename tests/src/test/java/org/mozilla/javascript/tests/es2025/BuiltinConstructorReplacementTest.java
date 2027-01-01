/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/. */

package org.mozilla.javascript.tests.es2025;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;
import org.mozilla.javascript.Context;
import org.mozilla.javascript.TopLevel;
import org.mozilla.javascript.testutils.Utils;

/** Built-in methods must use intrinsic constructors, not mutable global properties. */
public class BuiltinConstructorReplacementTest {

    @Test
    public void setMethodsIgnoreReplacedAndDeletedGlobal() {
        final String script =
                "var OrigSet = Set;\n"
                        + "var a = new OrigSet([1, 2]), b = new OrigSet([2, 3]);\n"
                        + "function run(label) {\n"
                        + "  var r = a.intersection(b), u = a.union(b), d = a.difference(b), s = a.symmetricDifference(b);\n"
                        + "  return label + ':' + (r instanceof OrigSet) + ',' + Array.from(r).join('/')\n"
                        + "    + ':' + (u instanceof OrigSet) + ',' + Array.from(u).join('/')\n"
                        + "    + ':' + (d instanceof OrigSet) + ',' + Array.from(d).join('/')\n"
                        + "    + ':' + (s instanceof OrigSet) + ',' + Array.from(s).join('/');\n"
                        + "}\n"
                        + "var out = [];\n"
                        + "delete globalThis.Set;\n"
                        + "out.push(run('deleted'));\n"
                        + "globalThis.Set = function () { return {}; };\n"
                        + "out.push(run('replaced'));\n"
                        + "out.join('|');";
        Utils.assertWithAllModes_ES6(
                "deleted:true,2:true,1/2/3:true,1:true,1/3"
                        + "|replaced:true,2:true,1/2/3:true,1:true,1/3",
                script);
    }

    @Test
    public void mapGroupByIgnoresReplacedAndDeletedGlobal() {
        final String script =
                "var OrigMap = Map;\n"
                        + "function run(label) {\n"
                        + "  var m = OrigMap.groupBy([1, 2], function (x) { return x % 2; });\n"
                        + "  return label + ':' + (m instanceof OrigMap) + ',' + m.get(1).join('/');\n"
                        + "}\n"
                        + "var out = [];\n"
                        + "delete globalThis.Map;\n"
                        + "out.push(run('deleted'));\n"
                        + "globalThis.Map = function () { return {}; };\n"
                        + "out.push(run('replaced'));\n"
                        + "out.join('|');";
        Utils.assertWithAllModes_ES6("deleted:true,1|replaced:true,1", script);
    }

    @Test
    public void typedArrayConstructionIgnoresDeletedArrayBuffer() {
        final String script =
                "var OrigArrayBuffer = ArrayBuffer, OrigInt8Array = Int8Array, OrigInt32Array = Int32Array;\n"
                        + "delete globalThis.ArrayBuffer;\n"
                        + "var a = new OrigInt8Array(2);\n"
                        + "var range = 'none';\n"
                        + "try { new OrigInt32Array(600000000); } catch (e) { range = e.name; }\n"
                        + "(a.buffer instanceof OrigArrayBuffer) + ',' + a.length + ',' + range;";
        Utils.assertWithAllModes_ES6("true,2,RangeError", script);
    }

    @Test
    public void prepareStackTraceIgnoresDeletedAndReplacedCallSite() {
        final String script =
                "var OrigCallSite = CallSite, OrigError = Error;\n"
                        + "function run(label) {\n"
                        + "  OrigError.prepareStackTrace = function (err, frames) {\n"
                        + "    return frames.length > 0 ? label + ':' + (Object.getPrototypeOf(frames[0]) === OrigCallSite.prototype) : label + ':none';\n"
                        + "  };\n"
                        + "  return new OrigError('x').stack;\n"
                        + "}\n"
                        + "var out = [];\n"
                        + "delete globalThis.CallSite;\n"
                        + "out.push(run('deleted'));\n"
                        + "globalThis.CallSite = function () { return {}; };\n"
                        + "out.push(run('replaced'));\n"
                        + "out.join('|');";
        Utils.assertWithAllModes_ES6("deleted:true|replaced:true", script);
    }

    @Test
    public void promiseAnyIgnoresDeletedAndReplacedAggregateError() {
        final String script =
                "var OrigAggregateError = AggregateError;\n"
                        + "var out = [];\n"
                        + "function run(label) {\n"
                        + "  Promise.any([]).then(function () { out.push(label + ':resolved'); },\n"
                        + "    function (err) { out.push(label + ':empty:' + (err instanceof OrigAggregateError) + ':' + (err.errors.length === 0)); });\n"
                        + "  Promise.any([Promise.reject(1), Promise.reject(2)]).then(function () { out.push(label + ':resolved'); },\n"
                        + "    function (err) { out.push(label + ':rejected:' + (err instanceof OrigAggregateError) + ':' + err.errors.join('/')); });\n"
                        + "}\n"
                        + "delete globalThis.AggregateError;\n"
                        + "run('deleted');\n"
                        + "globalThis.AggregateError = function () { return {}; };\n"
                        + "run('replaced');\n"
                        + "out;";
        Utils.runWithAllModes(
                cx -> {
                    cx.setLanguageVersion(Context.VERSION_ES6);
                    TopLevel scope = cx.initStandardObjects();
                    cx.evaluateString(scope, script, "test.js", 1, null);
                    cx.processMicrotasks();
                    assertEquals(
                            "deleted:empty:true:true,replaced:empty:true:true,"
                                    + "deleted:rejected:true:1/2,replaced:rejected:true:1/2",
                            cx.evaluateString(scope, "out.join(',')", "test.js", 1, null));
                    return null;
                });
    }
}
