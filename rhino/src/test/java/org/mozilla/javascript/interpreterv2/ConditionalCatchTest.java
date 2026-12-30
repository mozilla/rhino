package org.mozilla.javascript.interpreterv2;

import org.junit.jupiter.api.Test;
import org.mozilla.javascript.testutils.Utils;

/**
 * Test suite for conditional catch blocks functionality in InterpreterV2. Tests the Mozilla/Rhino
 * extension: catch (e if condition) { ... }
 */
class ConditionalCatchTest {

    @Test
    void testBasicConditionalCatch() {
        String script =
                """
            var result = 'none';
            try {
                throw new TypeError('test error');
            } catch (e if e instanceof TypeError) {
                result = 'caught TypeError';
            } catch (e) {
                result = 'caught other';
            }
            result;""";

        Utils.assertWithAllModes_ES6("caught TypeError", script);
    }

    @Test
    void testMultipleConditionalCatches() {
        String script =
                """
            var result = 'none';
            try {
                throw new ReferenceError('reference error');
            } catch (e if e instanceof TypeError) {
                result = 'caught TypeError';
            } catch (e if e instanceof ReferenceError) {
                result = 'caught ReferenceError';
            } catch (e) {
                result = 'caught other';
            }
            result;""";

        Utils.assertWithAllModes_ES6("caught ReferenceError", script);
    }

    @Test
    void testComplexCondition() {
        String script =
                """
            var result = 'none';
            try {
                throw new TypeError('special error');
            } catch (e if e instanceof TypeError && e.message.indexOf('special') >= 0) {
                result = 'caught special TypeError';
            } catch (e if e instanceof TypeError) {
                result = 'caught regular TypeError';
            } catch (e) {
                result = 'caught other';
            }
            result;""";

        Utils.assertWithAllModes_ES6("caught special TypeError", script);
    }

    @Test
    void testFallthroughToDefault() {
        String script =
                """
            var result = 'none';
            try {
                throw new Error('generic error');
            } catch (e if e instanceof TypeError) {
                result = 'caught TypeError';
            } catch (e if e instanceof ReferenceError) {
                result = 'caught ReferenceError';
            } catch (e) {
                result = 'caught default';
            }
            result;""";

        Utils.assertWithAllModes_ES6("caught default", script);
    }

    @Test
    void testVariableBinding() {
        String script =
                """
            var result = 'none';
            var outerVar = 'outer';
            try {
                throw new TypeError('test');
            } catch (e if outerVar === 'outer' && e instanceof TypeError) {
                result = 'caught with outer variable: ' + outerVar;
            } catch (e) {
                result = 'caught other';
            }
            result;""";

        Utils.assertWithAllModes_ES6("caught with outer variable: outer", script);
    }

    @Test
    void testScopeIsolation() {
        String script =
                """
            var e = 'outer';
            var result = 'none';
            try {
                throw new TypeError('test');
            } catch (e if e instanceof TypeError) {
                result = 'inner e is TypeError: ' + (e instanceof TypeError);
            }
            result + ', outer e: ' + e;""";

        Utils.assertWithAllModes_ES6("inner e is TypeError: true, outer e: outer", script);
    }

    @Test
    void testNestedConditionalCatch() {
        String script =
                """
            var result = 'none';
            try {
                try {
                    throw new TypeError('inner error');
                } catch (e if e instanceof ReferenceError) {
                    result = 'caught inner ReferenceError';
                } catch (e if e instanceof TypeError) {
                    result = 'caught inner TypeError';
                    throw new ReferenceError('outer error');
                }
            } catch (e if e instanceof ReferenceError) {
                result = 'caught outer ReferenceError';
            } catch (e) {
                result = 'caught outer other';
            }
            result;""";

        Utils.assertWithAllModes_ES6("caught outer ReferenceError", script);
    }

    @Test
    void testConditionalCatchWithFinally() {
        String script =
                """
            var result = 'none';
            var finallyExecuted = false;
            try {
                throw new TypeError('test');
            } catch (e if e instanceof TypeError) {
                result = 'caught TypeError';
            } catch (e) {
                result = 'caught other';
            } finally {
                finallyExecuted = true;
            }
            result + ',' + finallyExecuted;""";

        Utils.assertWithAllModes_ES6("caught TypeError,true", script);
    }

    @Test
    void testStringException() {
        String script =
                """
            var result = 'none';
            try {
                throw 'string exception';
            } catch (e if typeof e === 'string') {
                result = 'caught string: ' + e;
            } catch (e) {
                result = 'caught other';
            }
            result;""";

        Utils.assertWithAllModes_ES6("caught string: string exception", script);
    }

    @Test
    void testNumberException() {
        String script =
                """
            var result = 'none';
            try {
                throw 42;
            } catch (e if typeof e === 'number') {
                result = 'caught number: ' + e;
            } catch (e) {
                result = 'caught other';
            }
            result;""";

        Utils.assertWithAllModes_ES6("caught number: 42", script);
    }

    @Test
    void testFunctionCallInCondition() {
        String script =
                """
            function isSpecialError(e) {
                return e instanceof TypeError && e.message === 'special';
            }

            var result = 'none';
            try {
                throw new TypeError('special');
            } catch (e if isSpecialError(e)) {
                result = 'caught special error';
            } catch (e) {
                result = 'caught other';
            }
            result;""";

        Utils.assertWithAllModes_ES6("caught special error", script);
    }

    @Test
    void testConditionEvaluationOrder() {
        String script =
                """
            var evaluationOrder = [];

            function condition1(e) {
                evaluationOrder.push('condition1');
                return false;
            }

            function condition2(e) {
                evaluationOrder.push('condition2');
                return true;
            }

            try {
                throw new Error('test');
            } catch (e if condition1(e)) {
                // Should not reach here
            } catch (e if condition2(e)) {
                // Should reach here
            } catch (e) {
                // Should not reach here
            }

            evaluationOrder.join(',');""";

        Utils.assertWithAllModes_ES6("condition1,condition2", script);
    }
}
