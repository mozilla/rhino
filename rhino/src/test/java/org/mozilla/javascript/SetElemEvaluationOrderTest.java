package org.mozilla.javascript;

import org.junit.jupiter.api.Test;
import org.mozilla.javascript.testutils.Utils;

/** The target object and index of an element assignment are evaluated before the right side. */
class SetElemEvaluationOrderTest {

    @Test
    void indexVariableModifiedByRightHandSide() {
        String script =
                """
            (function() {
              var x = [1, 2, 3, 4, 5], c = 1;
              x[c] = x[c] + x[++c];
              return x.join() + ' ' + c;
            })()""";

        Utils.assertWithAllModes_ES6("1,5,3,4,5 2", script);
    }

    @Test
    void chainedAssignmentWithIncrementInRightHandSide() {
        String script =
                """
            (function() {
              var x = [0, 0, 0, 0, 0], c = 1, last = 2;
              last = x[c] = 10 + last + x[++c];
              return x.join() + ' ' + c + ' ' + last;
            })()""";

        Utils.assertWithAllModes_ES6("0,12,0,0,0 2 12", script);
    }

    @Test
    void indexVariableReassignedByRightHandSide() {
        String script =
                """
            (function() {
              var x = [0, 0, 0], i = 0;
              x[i] = (i += 1, 5);
              return x.join() + ' ' + i;
            })()""";

        Utils.assertWithAllModes_ES6("5,0,0 1", script);
    }

    @Test
    void objectVariableReassignedByRightHandSide() {
        String script =
                """
            (function() {
              var a = [0], b = [0], o = a;
              o[0] = (o = b, 7);
              return a[0] + ' ' + b[0];
            })()""";

        Utils.assertWithAllModes_ES6("7 0", script);
    }
}
