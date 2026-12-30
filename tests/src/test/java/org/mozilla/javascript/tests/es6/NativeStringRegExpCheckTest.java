/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/. */

package org.mozilla.javascript.tests.es6;

import org.junit.jupiter.api.Test;
import org.mozilla.javascript.testutils.Utils;

/** IsRegExp checks done by String.prototype.startsWith, endsWith and includes. */
public class NativeStringRegExpCheckTest {

    @Test
    public void symbolMatchGetterErrorIsPropagated() {
        String template =
                "var o = {};\n"
                        + "Object.defineProperty(o, Symbol.match, {\n"
                        + "  get: function() { throw new Error('boom'); }\n"
                        + "});\n"
                        + "try { 'abc'.METHOD(o); 'no error'; } catch (e) { e.message; }";
        for (String method : new String[] {"startsWith", "endsWith", "includes"}) {
            Utils.assertWithAllModes_ES6("boom", template.replace("METHOD", method));
        }
    }

    @Test
    public void nonRegExpObjectWithTruthySymbolMatchIsRejected() {
        String template =
                "var o = {};\n"
                        + "o[Symbol.match] = true;\n"
                        + "try { 'abc'.METHOD(o); 'no error'; } catch (e) { e.name; }";
        for (String method : new String[] {"startsWith", "endsWith", "includes"}) {
            Utils.assertWithAllModes_ES6("TypeError", template.replace("METHOD", method));
        }
    }

    @Test
    public void regExpWithFalseSymbolMatchIsAccepted() {
        String js =
                "var r = /a/;\n"
                        + "r[Symbol.match] = false;\n"
                        + "'/a/b'.startsWith(r) + ',' + 'x/a/y'.includes(r) + ',' + '1/a/'.endsWith(r);";
        Utils.assertWithAllModes_ES6("true,true,true", js);
    }

    @Test
    public void isRegExpIsCheckedBeforeArgumentToString() {
        String template =
                "var log = [];\n"
                        + "var o = { toString: function() { log.push('ts'); return 'x'; } };\n"
                        + "o[Symbol.match] = true;\n"
                        + "try { 'x'.METHOD(o); } catch (e) { log.push(e.name); }\n"
                        + "log.join(',');";
        for (String method : new String[] {"startsWith", "endsWith", "includes"}) {
            Utils.assertWithAllModes_ES6("TypeError", template.replace("METHOD", method));
        }
    }

    @Test
    public void regExpWithUndefinedSymbolMatchIsRejected() {
        String template =
                "var r = /a/; r[Symbol.match] = undefined;\n"
                        + "try { 'abc'.METHOD(r); 'no error'; } catch (e) { e.name; }";
        for (String method : new String[] {"startsWith", "endsWith", "includes"}) {
            Utils.assertWithAllModes_ES6("TypeError", template.replace("METHOD", method));
        }
    }

    @Test
    public void symbolMatchThenToStringThenPosition() {
        String template =
                "var log = [];\n"
                        + "var search = { toString: function() { log.push('toString'); return 'a'; } };\n"
                        + "Object.defineProperty(search, Symbol.match, { get: function() { log.push('Symbol.match'); return false; } });\n"
                        + "var position = { valueOf: function() { log.push('position'); return 0; } };\n"
                        + "'abc'.METHOD(search, position); log.join(',');";
        for (String method : new String[] {"startsWith", "endsWith", "includes"}) {
            Utils.assertWithAllModes_ES6(
                    "Symbol.match,toString,position", template.replace("METHOD", method));
        }
    }
}
