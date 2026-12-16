package org.mozilla.javascript.interpreterv2;

import org.junit.jupiter.api.Test;
import org.mozilla.javascript.testutils.Utils;

/**
 * Regression test for conditional string add operations in InterpreterV2. Tests the fix for
 * conditional string concatenation that previously broke.
 */
class ConditionalStringAddTest {

    @Test
    void testConditionalStringAdd() {
        String script =
                """
            var args = "";
            var i = 2;
            args += ( i == 2 ) ? i : i + ', ';
            args;""";

        Utils.assertWithAllModes_ES6("2", script);
    }

    @Test
    void testConditionalStringAddWithElse() {
        String script =
                """
            var args = "";
            var i = 3;
            args += ( i == 2 ) ? i : i + ', ';
            args;""";

        Utils.assertWithAllModes_ES6("3, ", script);
    }

    @Test
    void testConditionalStringAddChained() {
        String script =
                """
            var args = "start";
            for (var i = 1; i <= 3; i++) {
                args += ( i == 1 ) ? i : ', ' + i;
            }
            args;""";

        Utils.assertWithAllModes_ES6("start1, 2, 3", script);
    }

    @Test
    void testConditionalStringAddWithComplexExpression() {
        String script =
                """
            var result = "";
            var x = 5;
            result += (x > 3) ? "big: " + x : "small: " + x;
            result;""";

        Utils.assertWithAllModes_ES6("big: 5", script);
    }
}
