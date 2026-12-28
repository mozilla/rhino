package org.mozilla.javascript;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.mozilla.javascript.Context.EvaluationMethod;
import org.mozilla.javascript.debug.DebugFrame;
import org.mozilla.javascript.debug.DebuggableScript;
import org.mozilla.javascript.debug.Debugger;

public class IfLineNumberTest {

    private static class LineRecorder implements Debugger {
        private final List<Integer> lines = new ArrayList<>();
        private final Set<Integer> breakable = new TreeSet<>();

        @Override
        public void handleCompilationDone(Context cx, DebuggableScript fnOrScript, String source) {
            // InterpreterV2 does not list its line numbers
            if (cx.getEvaluationMethod() == EvaluationMethod.Interpreter) {
                for (int line : fnOrScript.getLineNumbers()) {
                    breakable.add(line);
                }
            }
        }

        @Override
        public DebugFrame getFrame(Context cx, DebuggableScript fnOrScript) {
            return new DebugFrame() {
                @Override
                public void onLineChange(Context cx, int lineNumber) {
                    lines.add(lineNumber);
                }
            };
        }
    }

    private static List<Integer> linesHit(String script) {
        List<Integer> lines = debug(EvaluationMethod.Interpreter, script).lines;
        assertEquals(lines, debug(EvaluationMethod.InterpreterV2, script).lines, "InterpreterV2");
        return lines;
    }

    private static Set<Integer> breakableLines(String script) {
        return debug(EvaluationMethod.Interpreter, script).breakable;
    }

    private static LineRecorder debug(EvaluationMethod method, String script) {
        try (Context cx = Context.enter()) {
            cx.setEvaluationMethod(method);
            cx.setGeneratingDebug(true);
            LineRecorder recorder = new LineRecorder();
            cx.setDebugger(recorder, null);
            cx.evaluateString(cx.initStandardObjects(), script, "test.js", 1, null);
            return recorder;
        }
    }

    private static int errorLine(EvaluationMethod method, String script) {
        try (Context cx = Context.enter()) {
            cx.setEvaluationMethod(method);
            VarScope scope = cx.initStandardObjects();
            EcmaError error =
                    assertThrows(
                            EcmaError.class,
                            () -> cx.evaluateString(scope, script, "test.js", 1, null));
            return error.lineNumber();
        }
    }

    private static void assertErrorLine(int expected, String script) {
        assertErrorLine(expected, expected, script);
    }

    /** InterpreterV2 also records the lines of the operands within an expression. */
    private static void assertErrorLine(int expected, int expectedV2, String script) {
        for (EvaluationMethod method : EvaluationMethod.values()) {
            int line = method == EvaluationMethod.InterpreterV2 ? expectedV2 : expected;
            assertEquals(line, errorLine(method, script), method.name());
        }
    }

    @Test
    public void debuggerReachesIfWhoseConditionStartsWithProperty() {
        String script =
                """
                var array = [{name: 'one'}, {name: 'two'}];
                for (var n = 0; n < array.length; n++) {
                  var item = array[n];
                  if (item.name === 'one') {
                    n = n;
                  }
                }
                """;
        assertEquals(List.of(1, 2, 3, 4, 5, 2, 3, 4, 2), linesHit(script));
    }

    @Test
    public void debuggerReachesElseIf() {
        String script =
                """
                var o = {a: 0, b: 0};
                if (o.a) {
                  o.c = 1;
                } else if (o.b && o.a) {
                  o.c = 2;
                }
                """;
        assertEquals(List.of(1, 2, 4), linesHit(script));
    }

    @ParameterizedTest
    @EnumSource(EvaluationMethod.class)
    public void errorInConditionIsReportedOnIfLine(EvaluationMethod method) {
        String script =
                """
                function check(req) {
                  var retries = 3;

                  if (req.user.name === 'admin') {
                    return true;
                  }
                  return false;
                }
                check({});
                """;
        assertEquals(4, errorLine(method, script));
    }

    @ParameterizedTest
    @EnumSource(EvaluationMethod.class)
    public void errorInElseIfConditionIsReportedOnElseIfLine(EvaluationMethod method) {
        String script =
                """
                var o = {};
                if (o.a) {
                  o.b = 1;
                } else if (o.c.d) {
                  o.b = 2;
                }
                """;
        assertEquals(4, errorLine(method, script));
    }

    @ParameterizedTest
    @ValueSource(
            strings = {
                "missing",
                "o.x.y",
                "o['x']['y']",
                "o.f()",
                "o.a = o.x.y",
                "o.x.y === 1",
                "!o.x.y",
                "(o.x.y)"
            })
    public void errorInConditionOnNextLine(String condition) {
        String script =
                """
                var o = {};
                if (
                  %s
                ) {
                  o.b = 1;
                }
                """
                        .formatted(condition);
        assertErrorLine(3, script);
    }

    @ParameterizedTest
    @ValueSource(strings = {"o", "'a'", "o.a", "o['a']", "o.f()", "o.b = 1", "o.a === 1", "!o.b"})
    public void debuggerReachesIfAndConditionOnNextLine(String condition) {
        String script =
                """
                var o = {a: 1, f: () => 1};
                if (
                  %s
                ) {
                  o.c = 1;
                }
                """
                        .formatted(condition);
        assertEquals(Set.of(1, 2, 3, 4, 5), breakableLines(script));
        // The function called by o.f() is on line 1
        List<Integer> expected =
                condition.equals("o.f()") ? List.of(1, 2, 3, 1, 4, 5) : List.of(1, 2, 3, 4, 5);
        assertEquals(expected, linesHit(script));
    }

    @Test
    public void constantConditionIsNotBreakable() {
        String script =
                """
                var o = {};
                if (
                  1
                ) {
                  o.c = 1;
                }
                """;
        assertEquals(Set.of(1, 4, 5), breakableLines(script));
        assertEquals(List.of(1, 4, 5), linesHit(script));
    }

    @ParameterizedTest
    @ValueSource(strings = {"o.a &&", "o.b ||"})
    public void conditionSpanningLines(String firstOperand) {
        String startsOnNextLine =
                """
                var o = {a: 1};
                if (
                  %s
                  o.x.y
                ) {
                  o.c = 1;
                }
                """
                        .formatted(firstOperand);
        assertErrorLine(3, 4, startsOnNextLine);

        String startsOnIfLine =
                """
                var o = {a: 1};
                if (%s
                    o.x.y) {
                  o.c = 1;
                }
                """
                        .formatted(firstOperand);
        assertErrorLine(2, 3, startsOnIfLine);
    }

    @Test
    public void callArgumentsSpanningLines() {
        String startsOnNextLine =
                """
                var o = {f: () => 1};
                if (
                  o.f(
                    1,
                    o.x.y
                  )
                ) {
                  o.c = 1;
                }
                """;
        assertErrorLine(3, 5, startsOnNextLine);

        String startsOnIfLine =
                """
                var o = {f: () => 1};
                if (o.f(
                  1,
                  o.x.y
                )) {
                  o.c = 1;
                }
                """;
        assertErrorLine(2, 4, startsOnIfLine);
    }

    @Test
    public void elseIfChainWithConditionsOnNextLine() {
        String script =
                """
                var o = {};
                if (
                  o.a
                ) {
                  o.c = 1;
                } else if (
                  o.b
                ) {
                  o.c = 2;
                } else if (
                  %s
                ) {
                  o.c = 3;
                } else {
                  o.c = 4;
                }
                """;
        assertEquals(List.of(1, 2, 3, 6, 7, 10, 11, 14, 15), linesHit(script.formatted("o.d")));
        assertErrorLine(11, script.formatted("o.x.y"));
    }

    @Test
    public void nestedIfWithConditionsOnNextLine() {
        String script =
                """
                var o = {a: 1};
                if (
                  o.a
                ) {
                  if (
                    %s
                  ) {
                    o.c = 1;
                  }
                }
                """;
        assertEquals(List.of(1, 2, 3, 4, 5, 6, 7, 8), linesHit(script.formatted("o.a")));
        assertErrorLine(6, script.formatted("o.x.y"));
    }

    @Test
    public void ifWithoutBraces() {
        String script =
                """
                var o = {a: 1};
                if (
                  %s
                )
                  o.c = 1;
                else
                  o.c = 2;
                """;
        assertEquals(List.of(1, 2, 3, 5), linesHit(script.formatted("o.a")));
        assertEquals(List.of(1, 2, 3, 7), linesHit(script.formatted("o.b")));
        assertErrorLine(3, script.formatted("o.x.y"));
    }

    @Test
    public void commentsBeforeCondition() {
        String script =
                """
                var o = {a: 1};
                if ( // first
                  /* second
                   */
                  %s
                ) {
                  o.c = 1;
                }
                """;
        assertEquals(List.of(1, 2, 5, 6, 7), linesHit(script.formatted("o.a")));
        assertErrorLine(5, script.formatted("o.x.y"));
    }

    @Test
    public void conditionOnNextLineInLoop() {
        String script =
                """
                var o = {};
                for (var i = 0; i < 2; i++) {
                  if (
                    o.a
                  ) {
                    o.c = 1;
                  }
                }
                """;
        assertEquals(List.of(1, 2, 3, 4, 2, 3, 4, 2), linesHit(script));
    }
}
