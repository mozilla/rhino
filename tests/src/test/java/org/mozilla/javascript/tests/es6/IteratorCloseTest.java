/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/. */

package org.mozilla.javascript.tests.es6;

import org.junit.jupiter.api.Test;
import org.mozilla.javascript.testutils.Utils;

/** Built-ins that consume an iterator only close it when they stop early (GH #2627). */
public class IteratorCloseTest {

    private static final String SOURCE =
            "var log;\n"
                    + "function source(values, options) {\n"
                    + "  var index = 0;\n"
                    + "  var iterator = {\n"
                    + "    next: function () {\n"
                    + "      log.push('next');\n"
                    + "      if (options.nextThrows) throw new Error('next failed');\n"
                    + "      return index < values.length\n"
                    + "          ? { value: values[index++], done: false }\n"
                    + "          : { value: undefined, done: true };\n"
                    + "    }\n"
                    + "  };\n"
                    + "  if ('returnMethod' in options) {\n"
                    + "    iterator['return'] = options.returnMethod;\n"
                    + "  } else {\n"
                    + "    Object.defineProperty(iterator, 'return', {\n"
                    + "      get: function () {\n"
                    + "        log.push('get return');\n"
                    + "        if (options.returnGetterThrows) throw new TypeError('return failed');\n"
                    + "        return function () { log.push('return'); return {}; };\n"
                    + "      }\n"
                    + "    });\n"
                    + "  }\n"
                    + "  var iterable = {};\n"
                    + "  iterable[Symbol.iterator] = function () { return iterator; };\n"
                    + "  return iterable;\n"
                    + "}\n"
                    + "function run(fn) {\n"
                    + "  log = [];\n"
                    + "  var result;\n"
                    + "  try {\n"
                    + "    result = JSON.stringify(fn());\n"
                    + "  } catch (e) {\n"
                    + "    result = e.name;\n"
                    + "  }\n"
                    + "  return result + ' | ' + log.join(', ');\n"
                    + "}\n";

    @Test
    public void notClosedWhenExhausted() {
        Utils.assertWithAllModes_ES6(
                "[1,2] | next, next, next",
                SOURCE + "run(function () { return Array.from(source([1, 2], {})); })");
    }

    @Test
    public void notClosedWhenNextThrows() {
        Utils.assertWithAllModes_ES6(
                "Error | next",
                SOURCE + "run(function () { return new Set(source([], { nextThrows: true })); })");
    }

    @Test
    public void closedWhenStoppedEarly() {
        Utils.assertWithAllModes_ES6(
                "Error | next, get return, return",
                SOURCE
                        + "run(function () {\n"
                        + "  return Array.from(source([1, 2], {}), function () {\n"
                        + "    throw new Error('map failed');\n"
                        + "  });\n"
                        + "})");
    }

    @Test
    public void returnNotReadUnlessClosed() {
        Utils.assertWithAllModes_ES6(
                "[1,2] | next, next, next",
                SOURCE
                        + "run(function () { return Array.from(source([1, 2], { returnMethod: 1 })); })");
    }

    @Test
    public void errorWhileClosingDoesNotReplaceEarlierError() {
        Utils.assertWithAllModes_ES6(
                "RangeError | next, get return",
                SOURCE
                        + "run(function () {\n"
                        + "  return Array.from(source([1], { returnGetterThrows: true }), function () {\n"
                        + "    throw new RangeError('map failed');\n"
                        + "  });\n"
                        + "})");
    }

    @Test
    public void promiseCombinatorKeepsEarlierError() {
        Utils.assertWithAllModes_ES6(
                "RangeError | next, get return",
                SOURCE
                        + "var rejected;\n"
                        + "function C(executor) {\n"
                        + "  executor(function () {}, function (e) { rejected = e.name; });\n"
                        + "}\n"
                        + "C.resolve = function () { throw new RangeError('resolve failed'); };\n"
                        + "var out = run(function () {\n"
                        + "  Promise.all.call(C, source([1], { returnGetterThrows: true }));\n"
                        + "});\n"
                        + "out.replace('undefined', rejected)");
    }
}
