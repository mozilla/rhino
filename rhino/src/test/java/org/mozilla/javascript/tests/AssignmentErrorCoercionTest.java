/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/. */

package org.mozilla.javascript.tests;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.mozilla.javascript.testutils.Utils;

class AssignmentErrorCoercionTest {
    @ParameterizedTest
    @ValueSource(strings = {"null", "undefined"})
    void superAssignmentConvertsKeyButNotValue(String receiver) {
        Utils.assertWithAllModes_ES6(
                "key,TypeError",
                "var events = [];"
                        + "var key = {toString() { events.push('key'); return 'x'; }};"
                        + "var value = {toString() { events.push('value'); return 'v'; }};"
                        + "var obj = {m() { 'use strict'; super[key] = value; }};"
                        + "Object.setPrototypeOf(obj, {});"
                        + "try { obj.m.call("
                        + receiver
                        + "); } catch (e) { events.push(e.name); }"
                        + "events.join(',');");
    }

    @ParameterizedTest
    @CsvSource({"null, =", "undefined, =", "null, +=", "undefined, +="})
    void superAssignmentPreservesKeyConversionError(String receiver, String operator) {
        Utils.assertWithAllModes_ES6(
                "Error:key conversion",
                "var key = {toString() { throw new Error('key conversion'); }};"
                        + "var value = {toString() { throw new Error('value conversion'); }};"
                        + "var obj = {m() { 'use strict'; super[key] "
                        + operator
                        + " value; }};"
                        + "Object.setPrototypeOf(obj, {});"
                        + "try { obj.m.call("
                        + receiver
                        + "); } catch (e) { e.name + ':' + e.message; }");
    }

    @ParameterizedTest
    @CsvSource({"null, .x", "undefined, .x", "null, [0]", "undefined, [0]"})
    void superAssignmentDoesNotConvertValue(String receiver, String property) {
        Utils.assertWithAllModes_ES6(
                "TypeError",
                "var value = {toString() { throw new Error('value conversion'); }};"
                        + "var obj = {m() { 'use strict'; super"
                        + property
                        + " = value; }};"
                        + "Object.setPrototypeOf(obj, {});"
                        + "try { obj.m.call("
                        + receiver
                        + "); } catch (e) { e.name; }");
    }

    @ParameterizedTest
    @ValueSource(strings = {"null", "undefined"})
    void superAssignmentConvertsKeyToSymbol(String receiver) {
        Utils.assertWithAllModes_ES6(
                "rhs,string,TypeError",
                "var events = [];"
                        + "var key = {[Symbol.toPrimitive](hint) {"
                        + "events.push(hint); return Symbol.for('x'); }};"
                        + "var obj = {m() { 'use strict';"
                        + "super[key] = (events.push('rhs'), 1); }};"
                        + "Object.setPrototypeOf(obj, {});"
                        + "try { obj.m.call("
                        + receiver
                        + "); } catch (e) { events.push(e.name); }"
                        + "events.join(',');");
    }

    @ParameterizedTest
    @ValueSource(strings = {"null", "undefined"})
    void invalidTargetDoesNotConvertKey(String target) {
        Utils.assertWithAllModes_ES6(
                "TypeError",
                "function MyError() {}"
                        + "var key = {toString: function() { throw new MyError(); }};"
                        + "try { "
                        + target
                        + "[key] = 42; } catch (e) { e.name; }");
    }

    @ParameterizedTest
    @ValueSource(strings = {"null", "undefined"})
    void strictInvalidTargetDoesNotConvertKeyOrValue(String target) {
        Utils.assertWithAllModes_ES6(
                "TypeError:0",
                "'use strict';"
                        + "var conversions = 0;"
                        + "var key = {toString: function() { conversions++; return 'key'; }};"
                        + "var value = {toString: function() { conversions++; return 'value'; }};"
                        + "try { ("
                        + target
                        + ")[key] = value; }"
                        + "catch (e) { e.name + ':' + conversions; }");
    }

    @ParameterizedTest
    @ValueSource(strings = {"1", "true", "'text'"})
    void strictPrimitiveTargetErrorMessageIsUnchanged(String target) {
        Utils.assertWithAllModes_ES6(
                "TypeError: Cannot set property \"key\" of "
                        + target.replace("'", "")
                        + " to \"value\"",
                "'use strict';"
                        + "var key = {toString: function() { return 'key'; }};"
                        + "var value = {toString: function() { return 'value'; }};"
                        + "try { ("
                        + target
                        + ")[key] = value; } catch (e) { String(e); }");
    }

    @Test
    void invalidTargetDoesNotConvertValue() {
        Utils.assertWithAllModes_ES6(
                "TypeError",
                "var value = {toString: function() { throw new Error('value conversion'); }};"
                        + "try { null.key = value; } catch (e) { e.name; }");
    }

    @Test
    void errorFormattingDoesNotReadToStringTag() {
        Utils.assertWithAllModes_ES6(
                "TypeError:0",
                "var reads = 0; var key = {};"
                        + "Object.defineProperty(key, Symbol.toStringTag, {"
                        + "get: function() { reads++; throw new Error('tag read'); }});"
                        + "try { null[key] = 42; } catch (e) { e.name + ':' + reads; }");
    }

    @Test
    void keyExpressionAndRightHandSideAreStillEvaluated() {
        Utils.assertWithAllModes_ES6(
                "key,rhs,TypeError",
                "var events = [];"
                        + "var key = {toString: function() { events.push('convert'); return 'x'; }};"
                        + "try { null[(events.push('key'), key)] = (events.push('rhs'), 42); }"
                        + "catch (e) { events.push(e.name); }"
                        + "events.join(',');");
    }

    @Test
    void successfulAssignmentConvertsOnlyKey() {
        Utils.assertWithAllModes_ES6(
                "key,rhs,convert:true",
                "var events = []; var target = {};"
                        + "var key = {toString: function() { events.push('convert'); return 'x'; }};"
                        + "var value = {toString: function() { throw new Error('value conversion'); }};"
                        + "target[(events.push('key'), key)] = (events.push('rhs'), value);"
                        + "events.join(',') + ':' + (target.x === value);");
    }

    @Test
    void primitiveWriteErrorMessageIsUnchanged() {
        Utils.assertWithAllModes_ES6(
                "TypeError: Cannot set property \"key\" of null to \"42\"",
                "try { null.key = 42; } catch (e) { String(e); }");
    }
}
