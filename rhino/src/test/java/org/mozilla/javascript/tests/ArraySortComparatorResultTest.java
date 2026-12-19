/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/. */

package org.mozilla.javascript.tests;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.stream.Stream;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.mozilla.javascript.ArrayLikeAbstractOperations;
import org.mozilla.javascript.Context;
import org.mozilla.javascript.testutils.Utils;

class ArraySortComparatorResultTest {
    private static String[] equalResults() {
        return new String[] {
            "-0", "+0", "NaN", "undefined", "null", "false", "'-0'", "({valueOf() { return NaN; }})"
        };
    }

    @ParameterizedTest
    @MethodSource("equalResults")
    void comparatorTreatsResultAsEqual(String result) {
        try (Context cx = Context.enter()) {
            var scope = cx.initStandardObjects();
            var function =
                    cx.evaluateString(
                            scope,
                            "(function () { return " + result + "; })",
                            "comparator",
                            1,
                            null);
            var comparator =
                    ArrayLikeAbstractOperations.getSortComparatorFromArguments(
                            cx, scope, new Object[] {function});
            assertEquals(0, comparator.compare(1, 2));
        }
    }

    private static Stream<Arguments> sortMethods() {
        return Stream.of(
                        "[23, 14, 21, 12]",
                        "new Int32Array([23, 14, 21, 12])",
                        "new Float64Array([23, 14, 21, 12])",
                        "new BigInt64Array([23n, 14n, 21n, 12n])")
                .flatMap(
                        input ->
                                Stream.of(
                                        Arguments.of(input, "sort"),
                                        Arguments.of(input, "toSorted")));
    }

    @ParameterizedTest
    @MethodSource("sortMethods")
    void keepsEqualElementsInInputOrder(String input, String method) {
        for (String tie : equalResults()) {
            Utils.assertWithAllModes_ES6(
                    "Comparator result: " + tie,
                    "14,12,23,21",
                    """
                    var input = %s;
                    var method = '%s';
                    var sorted = input[method](function (a, b) {
                        var rank = Math.floor(Number(a) / 10) - Math.floor(Number(b) / 10);
                        return rank === 0 ? %s : rank;
                    });
                    var valid = method === 'sort' ? sorted === input :
                        sorted !== input && input.join(',') === '23,14,21,12';
                    valid && sorted.join(',');
                    """
                            .formatted(input, method, tie));
        }
    }

    @ParameterizedTest
    @MethodSource("sortMethods")
    void ordersBySignAfterConversion(String input, String method) {
        for (String result :
                new String[] {
                    "a < b ? '-0.25' : '+0.25'",
                    "a < b ? -Number.MIN_VALUE : Number.MIN_VALUE",
                    "a < b ? -Infinity : Infinity"
                }) {
            Utils.assertWithAllModes_ES6(
                    "Comparator result: " + result,
                    "12,14,21,23",
                    "%s.%s((a, b) => a === b ? 0 : (%s)).join(',');"
                            .formatted(input, method, result));
        }
    }

    @ParameterizedTest
    @MethodSource("sortMethods")
    void propagatesComparatorAndConversionErrors(String input, String method) {
        Utils.assertWithAllModes_ES6(
                true,
                """
                function errorFrom(compare) {
                    try {
                        %s.%s(compare);
                    } catch (e) {
                        return e;
                    }
                }
                var sentinel = new Error();
                errorFrom(() => 0n) instanceof TypeError &&
                    errorFrom(() => Symbol()) instanceof TypeError &&
                    errorFrom(() => { throw sentinel; }) === sentinel &&
                    errorFrom(() => ({ valueOf() { throw sentinel; } })) === sentinel;
                """
                        .formatted(input, method));
    }
}
