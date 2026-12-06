/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/. */

package org.mozilla.javascript.tests;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.mozilla.javascript.ArrayLikeAbstractOperations;
import org.mozilla.javascript.Context;

class ArraySortComparatorResultTest {
    @ParameterizedTest
    @ValueSource(strings = {"-0", "NaN", "undefined"})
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
}
