package org.mozilla.javascript;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.mozilla.javascript.Context.EvaluationMethod;
import org.mozilla.javascript.debug.DebugFrame;
import org.mozilla.javascript.debug.DebuggableScript;
import org.mozilla.javascript.debug.Debugger;

public class IfLineNumberTest {

    private static class LineRecorder implements Debugger {
        private final List<Integer> lines = new ArrayList<>();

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
        try (Context cx = Context.enter()) {
            cx.setEvaluationMethod(EvaluationMethod.Interpreter);
            cx.setGeneratingDebug(true);
            LineRecorder recorder = new LineRecorder();
            cx.setDebugger(recorder, null);
            cx.evaluateString(cx.initStandardObjects(), script, "test.js", 1, null);
            return recorder.lines;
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
}
