/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/. */

package org.mozilla.javascript.tests;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.mozilla.javascript.testutils.Utils;

class StrictCompoundAssignmentTest {

    @ParameterizedTest
    @ValueSource(
            strings = {
                "+=", "-=", "*=", "/=", "%=", "**=", "<<=", ">>=", ">>>=", "&=", "|=", "^=", "&&=",
                "||=", "??="
            })
    void compoundAssignmentToArgumentsIsErrorInStrictMode(String op) {
        Utils.assertEvaluatorExceptionES6(
                "\"arguments\" is not a valid identifier for this use in strict mode.",
                "'use strict'; function f() { arguments " + op + " 2; }");
    }

    @ParameterizedTest
    @ValueSource(
            strings = {
                "+=", "-=", "*=", "/=", "%=", "**=", "<<=", ">>=", ">>>=", "&=", "|=", "^=", "&&=",
                "||=", "??="
            })
    void compoundAssignmentToEvalIsErrorInStrictMode(String op) {
        Utils.assertEvaluatorExceptionES6(
                "\"eval\" is not a valid identifier for this use in strict mode.",
                "'use strict'; eval " + op + " 2;");
    }

    @Test
    void compoundAssignmentToArgumentsIsAllowedInSloppyMode() {
        Utils.assertWithAllModes_ES6(
                "[object Arguments]x", "function f() { arguments += 'x'; return arguments; } f()");
    }
}
