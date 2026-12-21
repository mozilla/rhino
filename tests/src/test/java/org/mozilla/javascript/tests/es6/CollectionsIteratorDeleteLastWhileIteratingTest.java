/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/. */

package org.mozilla.javascript.tests.es6;

import org.junit.jupiter.api.Test;
import org.mozilla.javascript.testutils.Utils;

/**
 * Deleting the last entry of a Set or Map while an iteration is positioned on it, and adding
 * entries afterwards: the iteration must continue with the added entries (issue #2705).
 */
public class CollectionsIteratorDeleteLastWhileIteratingTest {

    @Test
    public void setForEach() {
        Utils.assertWithAllModes_ES6(
                "0,1,2 has2:true",
                "var s = new Set([0, 1]), seen = [];\n"
                        + "s.forEach(function (v) {\n"
                        + "  seen.push(v);\n"
                        + "  if (v === 1) { s.delete(1); s.add(2); }\n"
                        + "});\n"
                        + "seen.join() + ' has2:' + s.has(2);");
    }

    @Test
    public void mapForEach() {
        Utils.assertWithAllModes_ES6(
                "0,1,2",
                "var m = new Map([[0, 'a'], [1, 'b']]), seen = [];\n"
                        + "m.forEach(function (v, k) {\n"
                        + "  seen.push(k);\n"
                        + "  if (k === 1) { m.delete(1); m.set(2, 'c'); }\n"
                        + "});\n"
                        + "seen.join();");
    }

    @Test
    public void setForOf() {
        Utils.assertWithAllModes_ES6(
                "0,1,2",
                "var s = new Set([0, 1]), seen = [];\n"
                        + "for (var v of s) {\n"
                        + "  seen.push(v);\n"
                        + "  if (v === 1) { s.delete(1); s.add(2); }\n"
                        + "}\n"
                        + "seen.join();");
    }

    @Test
    public void mapForOf() {
        Utils.assertWithAllModes_ES6(
                "0,1,2",
                "var m = new Map([[0, 0], [1, 1]]), seen = [];\n"
                        + "for (var e of m) {\n"
                        + "  seen.push(e[0]);\n"
                        + "  if (e[0] === 1) { m.delete(1); m.set(2, 2); }\n"
                        + "}\n"
                        + "seen.join();");
    }

    @Test
    public void setValuesIteratorNext() {
        Utils.assertWithAllModes_ES6(
                "c,false",
                "var s = new Set(['a', 'b']), it = s.values();\n"
                        + "it.next(); it.next();\n"
                        + "s.delete('b'); s.add('c');\n"
                        + "var r = it.next();\n"
                        + "r.value + ',' + r.done;");
    }

    @Test
    public void twoIteratorsOnDifferentEntries() {
        Utils.assertWithAllModes_ES6(
                "2,2,true",
                "var s = new Set([0, 1]), a = s.values(), b = s.values();\n"
                        + "a.next(); a.next(); b.next();\n"
                        + "s.delete(1); s.add(2);\n"
                        + "a.next().value + ',' + b.next().value + ',' + b.next().done;");
    }

    @Test
    public void addTwoEntries() {
        Utils.assertWithAllModes_ES6(
                "0,1,2,3",
                "var s = new Set([0, 1]), seen = [];\n"
                        + "s.forEach(function (v) {\n"
                        + "  seen.push(v);\n"
                        + "  if (v === 1) { s.delete(1); s.add(2); s.add(3); }\n"
                        + "});\n"
                        + "seen.join();");
    }

    @Test
    public void deleteLastAndPrevious() {
        Utils.assertWithAllModes_ES6(
                "0,1,2,3 0,3",
                "var s = new Set([0, 1, 2]), seen = [];\n"
                        + "s.forEach(function (v) {\n"
                        + "  seen.push(v);\n"
                        + "  if (v === 2) { s.delete(2); s.delete(1); s.add(3); }\n"
                        + "});\n"
                        + "seen.join() + ' ' + Array.from(s).join();");
    }

    @Test
    public void deleteAll() {
        Utils.assertWithAllModes_ES6(
                "0,1,5 size:1",
                "var s = new Set([0, 1]), seen = [];\n"
                        + "s.forEach(function (v) {\n"
                        + "  seen.push(v);\n"
                        + "  if (v === 1) { s.delete(1); s.delete(0); s.add(5); }\n"
                        + "});\n"
                        + "seen.join() + ' size:' + s.size;");
    }

    @Test
    public void deleteOnlyEntry() {
        Utils.assertWithAllModes_ES6(
                "0,1",
                "var s = new Set([0]), seen = [];\n"
                        + "s.forEach(function (v) {\n"
                        + "  seen.push(v);\n"
                        + "  if (v === 0) { s.delete(0); s.add(1); }\n"
                        + "});\n"
                        + "seen.join();");
    }

    @Test
    public void reAddDeletedEntry() {
        Utils.assertWithAllModes_ES6(
                "0,1,1",
                "var s = new Set([0, 1]), seen = [];\n"
                        + "s.forEach(function (v) {\n"
                        + "  seen.push(v);\n"
                        + "  if (v === 1 && seen.length < 3) { s.delete(1); s.add(1); }\n"
                        + "});\n"
                        + "seen.join();");
    }

    @Test
    public void mapSetExistingKeyThenNewKey() {
        Utils.assertWithAllModes_ES6(
                "0a,1b,1c 0,z;1,c",
                "var m = new Map([[0, 'a'], [1, 'b']]), seen = [];\n"
                        + "m.forEach(function (v, k) {\n"
                        + "  seen.push(k + v);\n"
                        + "  if (k === 1 && v === 'b') {\n"
                        + "    m.delete(1); m.set(0, 'z'); m.set(1, 'c');\n"
                        + "  }\n"
                        + "});\n"
                        + "seen.join() + ' ' + Array.from(m).join(';');");
    }

    @Test
    public void deleteLastThenClearThenAdd() {
        Utils.assertWithAllModes_ES6(
                "0,1,7",
                "var s = new Set([0, 1]), seen = [];\n"
                        + "s.forEach(function (v) {\n"
                        + "  seen.push(v);\n"
                        + "  if (v === 1) { s.delete(1); s.clear(); s.add(7); }\n"
                        + "});\n"
                        + "seen.join();");
    }

    @Test
    public void deleteLastAndAddRepeatedly() {
        Utils.assertWithAllModes_ES6(
                "0,1,2,3,4,5 size:1",
                "var s = new Set([0]), seen = [];\n"
                        + "s.forEach(function (v) {\n"
                        + "  seen.push(v);\n"
                        + "  if (v < 5) { s.delete(v); s.add(v + 1); }\n"
                        + "});\n"
                        + "seen.join() + ' size:' + s.size;");
    }

    @Test
    public void deleteLastNotCurrent() {
        Utils.assertWithAllModes_ES6(
                "0,1,3",
                "var s = new Set([0, 1, 2]), seen = [];\n"
                        + "s.forEach(function (v) {\n"
                        + "  seen.push(v);\n"
                        + "  if (v === 0) { s.delete(2); s.add(3); }\n"
                        + "});\n"
                        + "seen.join();");
    }

    @Test
    public void finishedIteratorStaysDone() {
        Utils.assertWithAllModes_ES6(
                "true,true",
                "var s = new Set([0]), it = s.values();\n"
                        + "it.next();\n"
                        + "var done = it.next().done;\n"
                        + "s.delete(0); s.add(1);\n"
                        + "done + ',' + it.next().done;");
    }
}
