package org.mozilla.javascript.interpreterv2;

import org.junit.jupiter.api.Test;
import org.mozilla.javascript.testutils.Utils;

/**
 * Test suite for SimpleSwitch instruction in InterpreterV2. Tests switch statement behavior with
 * various edge cases.
 */
class SimpleSwitchTest {

    @Test
    void testNegativeNumbers() {
        String script =
                """
            var result = 'none';
            var x = -1;
            switch(x) {
                case -1:
                    result = 'negative one';
                    break;
                case 0:
                    result = 'zero';
                    break;
                case 1:
                    result = 'one';
                    break;
                default:
                    result = 'default';
            }
            result;""";

        Utils.assertWithAllModes_ES6("negative one", script);
    }

    @Test
    void testNegativeDoubleValues() {
        String script =
                """
            var result = 'none';
            var x = -2.5;
            switch(x) {
                case -2.5:
                    result = 'matched';
                    break;
                default:
                    result = 'default';
            }
            result;""";

        Utils.assertWithAllModes_ES6("matched", script);
    }

    @Test
    void testDuplicateCases() {
        // JavaScript spec says duplicate cases are allowed but only first match executes
        String script =
                """
            var result = 'none';
            var x = 1;
            switch(x) {
                case 1:
                    result = 'first';
                    break;
                case 2:
                    result = 'two';
                    break;
                case 1: // Duplicate case
                    result = 'second';
                    break;
                default:
                    result = 'default';
            }
            result;""";

        Utils.assertWithAllModes_ES6("first", script);
    }

    @Test
    void testZeroValue() {
        String script =
                """
            var result = 'none';
            var x = 0;
            switch(x) {
                case 0:
                    result = 'zero';
                    break;
                case 1:
                    result = 'one';
                    break;
                default:
                    result = 'default';
            }
            result;""";

        Utils.assertWithAllModes_ES6("zero", script);
    }

    @Test
    void testStringValues() {
        String script =
                """
            var result = 'none';
            var x = 'hello';
            switch(x) {
                case 'hi':
                    result = 'hi';
                    break;
                case 'hello':
                    result = 'hello matched';
                    break;
                case 'bye':
                    result = 'bye';
                    break;
                default:
                    result = 'default';
            }
            result;""";

        Utils.assertWithAllModes_ES6("hello matched", script);
    }

    @Test
    void testBooleanValues() {
        String script =
                """
            var result = 'none';
            var x = true;
            switch(x) {
                case true:
                    result = 'true';
                    break;
                case false:
                    result = 'false';
                    break;
                default:
                    result = 'default';
            }
            result;""";

        Utils.assertWithAllModes_ES6("true", script);
    }

    @Test
    void testNullValue() {
        String script =
                """
            var result = 'none';
            var x = null;
            switch(x) {
                case null:
                    result = 'null';
                    break;
                case undefined:
                    result = 'undefined';
                    break;
                default:
                    result = 'default';
            }
            result;""";

        Utils.assertWithAllModes_ES6("null", script);
    }

    @Test
    void testUndefinedValue() {
        String script =
                """
            var result = 'none';
            var x = undefined;
            switch(x) {
                case null:
                    result = 'null';
                    break;
                case undefined:
                    result = 'undefined';
                    break;
                default:
                    result = 'default';
            }
            result;""";

        Utils.assertWithAllModes_ES6("undefined", script);
    }

    @Test
    void testFallthrough() {
        String script =
                """
            var result = '';
            var x = 1;
            switch(x) {
                case 1:
                    result += 'one';
                case 2:
                    result += 'two';
                case 3:
                    result += 'three';
                    break;
                default:
                    result += 'default';
            }
            result;""";

        Utils.assertWithAllModes_ES6("onetwothree", script);
    }

    @Test
    void testNoMatchNoDefault() {
        String script =
                """
            var result = 'unchanged';
            var x = 99;
            switch(x) {
                case 1:
                    result = 'one';
                    break;
                case 2:
                    result = 'two';
                    break;
            }
            result;""";

        Utils.assertWithAllModes_ES6("unchanged", script);
    }

    @Test
    void testExpressionInCase() {
        String script =
                """
            var result = 'none';
            var x = 6;
            switch(x) {
                case 2 + 2:
                    result = 'four';
                    break;
                case 3 * 2:
                    result = 'six';
                    break;
                default:
                    result = 'default';
            }
            result;""";

        Utils.assertWithAllModes_ES6("six", script);
    }

    @Test
    void testEmptySwitch() {
        String script =
                """
            var result = 'before';
            var x = 1;
            switch(x) {
            }
            result = 'after';
            result;""";

        Utils.assertWithAllModes_ES6("after", script);
    }

    @Test
    void testOnlyDefault() {
        String script =
                """
            var result = 'none';
            var x = 99;
            switch(x) {
                default:
                    result = 'default';
            }
            result;""";

        Utils.assertWithAllModes_ES6("default", script);
    }

    @Test
    void testMixedPositiveNegativeNumbers() {
        String script =
                """
            var results = [];
            var values = [-3, -2, -1, 0, 1, 2, 3];
            for (var j = 0; j < values.length; j++) {
                var i = values[j];
                switch(i) {
                    case -3:
                        results.push('-3');
                        break;
                    case -2:
                        results.push('-2');
                        break;
                    case -1:
                        results.push('-1');
                        break;
                    case 0:
                        results.push('0');
                        break;
                    case 1:
                        results.push('1');
                        break;
                    case 2:
                        results.push('2');
                        break;
                    case 3:
                        results.push('3');
                        break;
                    default:
                        results.push('default');
                }
            }
            results.join(',');""";

        Utils.assertWithAllModes_ES6("-3,-2,-1,0,1,2,3", script);
    }

    @Test
    void testNegativeZeroEqualsPositiveZero() {
        // Test from regress-444979.js - JavaScript treats -0.0 and 0.0 as equal in switch
        String script =
                """
            var result = 'none';
            var x = -0.0;
            switch(x) {
                case 0:
                    result = 'zero';
                    break;
                default:
                    result = 'default';
            }
            result;""";

        Utils.assertWithAllModes_ES6("zero", script);
    }

    @Test
    void testPositiveZeroMatchesNegativeZeroCase() {
        // Reverse test - positive zero should match negative zero case
        String script =
                """
            var result = 'none';
            var x = 0.0;
            switch(x) {
                case -0:
                    result = 'matched';
                    break;
                default:
                    result = 'default';
            }
            result;""";

        Utils.assertWithAllModes_ES6("matched", script);
    }

    @Test
    void testEmptySwitchWithTryCatch() {
        // Test from regress-312260.js - empty switch in try block shouldn't throw
        String script =
                """
            var result = 'No error';
            try {
                switch ({}.foo) {}
            } catch(e) {
                result = 'Error: ' + e;
            }
            result;""";

        Utils.assertWithAllModes_ES6("No error", script);
    }

    @Test
    void matchingNullUnmatched() {
        String script =
                """
            var result;
            switch ('x') {
              case null: result = 'null'; break;
              default: result = 'default'; break;
            }
            result""";

        Utils.assertWithAllModes_ES6("default", script);
    }

    @Test
    void matchingNullMatched() {
        String script =
                """
            var result;
            switch (null) {
              case null: result = 'null'; break;
              default: result = 'default'; break;
            }
            result""";

        Utils.assertWithAllModes_ES6("null", script);
    }

    @Test
    void matchingUndefinedUnmatched() {
        String script =
                """
            var result;
            switch ('x') {
              case undefined: result = 'undefined'; break;
              default: result = 'default'; break;
            }
            result""";

        Utils.assertWithAllModes_ES6("default", script);
    }

    @Test
    void matchingUndefinedMatched() {
        String script =
                """
            var result;
            switch (undefined) {
              case undefined: result = 'undefined'; break;
              default: result = 'default'; break;
            }
            result""";

        Utils.assertWithAllModes_ES6("undefined", script);
    }

    @Test
    void matchingStrings() {
        String script =
                """
            var a = 'a';
            var result;
            switch (a) {
              case 'a': result = 'a'; break;
              default: result = 'default'; break;
            }
            result""";

        Utils.assertWithAllModes_ES6("a", script);
    }

    @Test
    void matchingConsStrings() {
        String script =
                """
            var a = 'a';
            var result;
            switch (a + 'b') {
              case 'ab': result = 'ab'; break;
              default: result = 'default'; break;
            }
            result""";

        Utils.assertWithAllModes_ES6("ab", script);
    }
}
