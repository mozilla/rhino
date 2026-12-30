/* -*- Mode: java; tab-width: 8; indent-tabs-mode: nil; c-basic-offset: 4 -*-
 *
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/.
 */
package org.mozilla.javascript.tests;

import static org.junit.jupiter.api.Assertions.*;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.LinkedList;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;
import org.mozilla.javascript.Context;
import org.mozilla.javascript.ContextFactory;
import org.mozilla.javascript.EcmaError;
import org.mozilla.javascript.NativeArray;
import org.mozilla.javascript.VarScope;
import org.mozilla.javascript.tools.shell.Global;

/** From @makusuko (Markus Sunela), imported from PR https://github.com/mozilla/rhino/pull/561 */
public class NativeJavaListTest {

    protected final Global global = new Global();

    public NativeJavaListTest() {
        global.init(ContextFactory.getGlobal());
    }

    @Test
    public void accessingNullValues() {
        List<Integer> list = new ArrayList<>();
        list.add(null);

        assertEquals(null, runScript("value[0]", list, Function.identity()));
        assertEquals(1, runScriptAsInt("value.length", list));
    }

    @Test
    public void autoGrowList() {
        List<String> list = new ArrayList<>();
        runScriptAsInt("value[10] = 'Foo'", list);
        assertEquals(11, list.size());
        assertEquals(null, list.get(9));
        assertEquals("Foo", list.get(10));

        list = new LinkedList<>();
        runScriptAsInt("value[10] = 'Foo'", list);
        assertEquals(11, list.size());
        assertEquals(null, list.get(9));
        assertEquals("Foo", list.get(10));
    }

    @Test
    public void accessingJavaListIntegerValues() {
        List<Integer> list = new ArrayList<>();
        list.add(1);
        list.add(2);
        list.add(3);

        assertEquals(2, runScriptAsInt("value[1]", list));
        assertEquals(3, runScriptAsInt("value[2]", list));
        assertEquals(3, runScriptAsInt("value.length", list));
    }

    @Test
    public void lengthProperty() {
        List<Integer> list = new ArrayList<>();
        assertEquals(0, runScriptAsInt("value.length", list));
        list.add(1);
        list.add(2);
        list.add(3);
        assertEquals(3, runScriptAsInt("value.length", list));
        runScriptAsInt("value.length = 6", list);
        assertEquals(6, list.size());
        runScriptAsInt("value.length = 2", list);
        assertEquals(2, list.size());
    }

    @Test
    public void javaMethodsCalls() {
        List<Integer> list = new ArrayList<>();
        assertEquals(0, runScriptAsInt("value.size()", list));
        list.add(1);
        list.add(2);
        list.add(3);
        assertEquals(3, runScriptAsInt("value.size()", list));
    }

    @Test
    public void updatingJavaListIntegerValues() {
        List<Number> list = new ArrayList<>();
        list.add(1);
        list.add(2);
        list.add(3);

        assertEquals(2, runScriptAsInt("value[1]", list));
        // setting values in lists will set them as double
        assertEquals("5.0", runScriptAsString("value[1]=5;value[1]", list));
        assertEquals(5.0, list.get(1));
    }

    @Test
    public void accessingJavaListStringValues() {
        List<String> list = new ArrayList<>();
        list.add("a");
        list.add("b");
        list.add("c");

        assertEquals("b", runScriptAsString("value[1]", list));
        assertEquals("c", runScriptAsString("value[2]", list));
    }

    @Test
    public void updatingJavaListStringValues() {
        List<String> list = new ArrayList<>();
        list.add("a");
        list.add("b");
        list.add("c");

        assertEquals("b", runScriptAsString("value[1]", list));
        assertEquals("f", runScriptAsString("value[1]=\"f\";value[1]", list));
        assertEquals("f", list.get(1));
    }

    @Test
    public void autoGrow() {
        List<String> list = new ArrayList<>();
        // Object list = runScript("[]", null, Function.identity());
        assertEquals(0, runScriptAsInt("value.length", list));
        assertEquals(1, runScriptAsInt("value[0]='a'; value.length", list));
        assertEquals(3, runScriptAsInt("value[2]='c'; value.length", list));
        assertEquals("a", runScriptAsString("value[0]", list));
        // NativeArray will have 'undefined' here.
        assertEquals("null", runScriptAsString("value[1]", list));
        assertEquals("c", runScriptAsString("value[2]", list));
        // NativeList will return "a,,c"
        assertEquals("a,,c", runScriptAsString("Array.prototype.join.call(value)", list));
    }

    @Test
    public void length() {
        List<String> list = new ArrayList<>();
        list.add("a");
        list.add("b");
        list.add("c");
        runScriptAsString("value.length = 0", list);
        assertEquals(0, list.size());
        runScriptAsString("value.length = 10", list);
        assertEquals(10, list.size());

        try {
            runScriptAsString("value.length = -10", list);
            fail();
        } catch (EcmaError e) {
            assertEquals("RangeError: Inappropriate array length. (#1)", e.getMessage());
        }

        try {
            runScriptAsString("value.length = 2.1", list);
            fail();
        } catch (EcmaError e) {
            assertEquals("RangeError: Inappropriate array length. (#1)", e.getMessage());
        }

        try {
            runScriptAsString("value.length = 2147483648", list); // Integer.MAX_VALUE + 1
            fail();
        } catch (EcmaError e) {
            assertEquals("RangeError: Inappropriate array length. (#1)", e.getMessage());
        }
    }

    @Test
    public void delete() {
        List<String> list = new ArrayList<>();
        list.add("a");
        list.add("b");
        list.add("c");
        //        Object list = runScript("['a','b','c']", null, Function.identity());
        assertEquals("true", runScriptAsString("delete value[1]", list));
        assertEquals("a,c", runScriptAsString("Array.prototype.join.call(value)", list));
    }

    @Test
    public void add() {
        List<String> list = new ArrayList<>();
        runScriptAsString("value[0] = 'a'", list);
        runScriptAsString("value[1] = 'b'", list);
        runScriptAsString("value[2] = 'c'", list);
        assertEquals("[a, b, c]", list.toString());
        runScriptAsString("value[5] = 'f'", list);
        assertEquals("[a, b, c, null, null, f]", list.toString());
        runScriptAsString("value[4] = 'e'", list);
        runScriptAsString("value[3] = 'd'", list);
        assertEquals("[a, b, c, d, e, f]", list.toString());
    }

    @Test
    public void keys() {
        List<String> list = new ArrayList<>();
        NativeArray resEmpty =
                (NativeArray) runScript("Object.keys(value)", list, Function.identity());
        Assertions.assertEquals(0, resEmpty.size());

        list.add("a");
        list.add("b");
        list.add("c");

        NativeArray res = (NativeArray) runScript("Object.keys(value)", list, Function.identity());
        assertEquals(3, res.size());
        assertTrue(res.contains("0"));
        assertTrue(res.contains("1"));
        assertTrue(res.contains("2"));
    }

    @Test
    public void genericPop() {
        List<String> list = new ArrayList<>(List.of("a", "b", "c"));
        assertEquals("c", runScriptAsString("Array.prototype.pop.call(value)", list));
        assertEquals(List.of("a", "b"), list);

        list.clear();
        assertEquals("undefined", runScriptAsString("Array.prototype.pop.call(value)", list));
        assertTrue(list.isEmpty());
    }

    @Test
    public void genericPush() {
        List<String> list = new ArrayList<>(List.of("a"));
        assertEquals(3, runScriptAsInt("Array.prototype.push.call(value, 'b', 'c')", list));
        assertEquals(List.of("a", "b", "c"), list);

        assertEquals(3, runScriptAsInt("Array.prototype.push.call(value)", list));
        assertEquals(List.of("a", "b", "c"), list);
    }

    @Test
    public void genericShift() {
        List<String> list = new ArrayList<>(List.of("a", "b", "c"));
        assertEquals("a", runScriptAsString("Array.prototype.shift.call(value)", list));
        assertEquals(List.of("b", "c"), list);

        list.clear();
        assertEquals("undefined", runScriptAsString("Array.prototype.shift.call(value)", list));
        assertTrue(list.isEmpty());
    }

    @Test
    public void genericUnshift() {
        List<String> list = new ArrayList<>(List.of("c"));
        assertEquals(3, runScriptAsInt("Array.prototype.unshift.call(value, 'a', 'b')", list));
        assertEquals(List.of("a", "b", "c"), list);
    }

    @Test
    public void genericMethodsOnLinkedList() {
        List<String> list = new LinkedList<>(List.of("b"));
        runScriptAsInt("Array.prototype.unshift.call(value, 'a')", list);
        runScriptAsInt("Array.prototype.push.call(value, 'c')", list);
        assertEquals(List.of("a", "b", "c"), list);
        assertEquals("a", runScriptAsString("Array.prototype.shift.call(value)", list));
        assertEquals("c", runScriptAsString("Array.prototype.pop.call(value)", list));
        assertEquals(List.of("b"), list);
    }

    @Test
    public void genericSpliceRemoves() {
        List<String> list = new ArrayList<>(List.of("a", "b", "c", "d"));
        assertEquals("b,c", runScriptAsString("Array.prototype.splice.call(value, 1, 2)", list));
        assertEquals(List.of("a", "d"), list);
    }

    @Test
    public void genericSpliceInserts() {
        List<String> list = new ArrayList<>(List.of("a", "d"));
        assertEquals(
                "", runScriptAsString("Array.prototype.splice.call(value, 1, 0, 'b', 'c')", list));
        assertEquals(List.of("a", "b", "c", "d"), list);
    }

    @Test
    public void genericSpliceReplacesSameCount() {
        List<String> list = new ArrayList<>(List.of("a", "b", "c"));
        assertEquals(
                "b,c",
                runScriptAsString("Array.prototype.splice.call(value, 1, 2, 'x', 'y')", list));
        assertEquals(List.of("a", "x", "y"), list);
    }

    @Test
    public void genericSpliceReplacesFewerWithMore() {
        List<String> list = new ArrayList<>(List.of("a", "b", "c"));
        assertEquals(
                "b", runScriptAsString("Array.prototype.splice.call(value, 1, 1, 'x', 'y')", list));
        assertEquals(List.of("a", "x", "y", "c"), list);
    }

    @Test
    public void genericSpliceReplacesMoreWithFewer() {
        List<String> list = new ArrayList<>(List.of("a", "b", "c", "d"));
        assertEquals(
                "b,c", runScriptAsString("Array.prototype.splice.call(value, 1, 2, 'x')", list));
        assertEquals(List.of("a", "x", "d"), list);
    }

    @Test
    public void genericSpliceWithoutDeleteCountRemovesToEnd() {
        List<String> list = new ArrayList<>(List.of("a", "b", "c"));
        assertEquals("b,c", runScriptAsString("Array.prototype.splice.call(value, 1)", list));
        assertEquals(List.of("a"), list);
    }

    @Test
    public void genericSpliceNegativeStart() {
        List<String> list = new ArrayList<>(List.of("a", "b", "c"));
        assertEquals("c", runScriptAsString("Array.prototype.splice.call(value, -1, 1)", list));
        assertEquals(List.of("a", "b"), list);
    }

    @Test
    public void genericSpliceStartPastEndAppends() {
        List<String> list = new ArrayList<>(List.of("a"));
        assertEquals(
                "", runScriptAsString("Array.prototype.splice.call(value, 10, 5, 'b', 'c')", list));
        assertEquals(List.of("a", "b", "c"), list);
    }

    @Test
    public void genericSpliceDeleteCountPastEnd() {
        List<String> list = new ArrayList<>(List.of("a", "b", "c"));
        assertEquals("b,c", runScriptAsString("Array.prototype.splice.call(value, 1, 10)", list));
        assertEquals(List.of("a"), list);
    }

    @Test
    public void genericSpliceReturnsArray() {
        List<String> list = new ArrayList<>(List.of("a", "b", "c"));
        assertEquals(
                "true,2",
                runScriptAsString(
                        "var r = Array.prototype.splice.call(value, 0, 2);"
                                + "Array.isArray(r) + ',' + r.length",
                        list));
    }

    @Test
    public void genericSpliceOnLinkedList() {
        List<String> list = new LinkedList<>(List.of("a", "b", "c"));
        assertEquals(
                "b", runScriptAsString("Array.prototype.splice.call(value, 1, 1, 'x', 'y')", list));
        assertEquals(List.of("a", "x", "y", "c"), list);
    }

    private static List<Object> mixedList() {
        return new ArrayList<>(
                Arrays.asList(
                        "str",
                        Integer.valueOf(7),
                        Double.valueOf(2.5),
                        Boolean.TRUE,
                        null,
                        new StringBuilder("sb"),
                        new ArrayList<>(List.of("n1", "n2")),
                        new HashMap<>(Map.of("k", "v"))));
    }

    private static final String SAME_AS =
            "function same(a, b) {"
                    + "  if (typeof a !== typeof b) return false;"
                    + "  if (a === null || b === null) return a === b;"
                    + "  if (String(a) !== String(b)) return false;"
                    + "  if (typeof a === 'object' && a.getClass && b.getClass)"
                    + "    return a.getClass().getName() === b.getClass().getName();"
                    + "  return true;"
                    + "}";

    @Test
    public void popReturnsSameWrappingAsIndexedGet() {
        int size = mixedList().size();
        for (int i = size - 1; i >= 0; i--) {
            List<Object> list = mixedList();
            list.subList(i + 1, size).clear();
            assertEquals(
                    "true",
                    runScriptAsString(
                            SAME_AS
                                    + "var g = value[value.length - 1];"
                                    + "var r = Array.prototype.pop.call(value);"
                                    + "String(same(g, r))",
                            list),
                    "index " + i);
            assertEquals(i, list.size());
        }
    }

    @Test
    public void shiftReturnsSameWrappingAsIndexedGet() {
        List<Object> list = mixedList();
        int size = list.size();
        for (int i = 0; i < size; i++) {
            assertEquals(
                    "true",
                    runScriptAsString(
                            SAME_AS
                                    + "var g = value[0];"
                                    + "var r = Array.prototype.shift.call(value);"
                                    + "String(same(g, r))",
                            list),
                    "index " + i);
        }
        assertTrue(list.isEmpty());
    }

    @Test
    public void spliceReturnsSameWrappingAsIndexedGet() {
        List<Object> list = mixedList();
        int size = list.size();
        assertEquals(
                "true",
                runScriptAsString(
                        SAME_AS
                                + "var g = [];"
                                + "for (var i = 0; i < value.length; i++) g.push(value[i]);"
                                + "var r = Array.prototype.splice.call(value, 0, value.length);"
                                + "var ok = r.length === g.length;"
                                + "for (var i = 0; i < g.length; i++) ok = ok && same(g[i], r[i]);"
                                + "String(ok)",
                        list));
        assertTrue(list.isEmpty());
        assertEquals(size, mixedList().size());
    }

    @Test
    public void spliceReplaceReturnsSameWrappingAsIndexedGet() {
        List<Object> list = mixedList();
        assertEquals(
                "true",
                runScriptAsString(
                        SAME_AS
                                + "var g = [];"
                                + "for (var i = 1; i < 7; i++) g.push(value[i]);"
                                + "var r = Array.prototype.splice.call("
                                + "  value, 1, 6, 'a', 'b', 'c', 'd', 'e', 'f');"
                                + "var ok = r.length === g.length;"
                                + "for (var i = 0; i < g.length; i++) ok = ok && same(g[i], r[i]);"
                                + "String(ok)",
                        list));
        assertEquals(List.of("a", "b", "c", "d", "e", "f"), list.subList(1, 7));
    }

    @Test
    public void spliceRemoveSomeReturnsSameWrappingAsIndexedGet() {
        List<Object> list = mixedList();
        assertEquals(
                "true",
                runScriptAsString(
                        SAME_AS
                                + "var g = [value[5], value[6], value[7]];"
                                + "var r = Array.prototype.splice.call(value, 5, 3, 'x');"
                                + "var ok = r.length === 3;"
                                + "for (var i = 0; i < 3; i++) ok = ok && same(g[i], r[i]);"
                                + "String(ok)",
                        list));
        assertEquals(6, list.size());
        assertEquals("x", list.get(5));
    }

    private int runScriptAsInt(String scriptSourceText, Object value) {
        return runScript(scriptSourceText, value, Context::toNumber).intValue();
    }

    private String runScriptAsString(String scriptSourceText, Object value) {
        return runScript(scriptSourceText, value, Context::toString);
    }

    private <T> T runScript(String scriptSourceText, Object value, Function<Object, T> convert) {
        return ContextFactory.getGlobal()
                .call(
                        context -> {
                            VarScope scope = context.newVarEnv(global);
                            scope.put("value", scope, Context.javaToJS(value, scope));
                            return convert.apply(
                                    context.evaluateString(scope, scriptSourceText, "", 1, null));
                        });
    }
}
