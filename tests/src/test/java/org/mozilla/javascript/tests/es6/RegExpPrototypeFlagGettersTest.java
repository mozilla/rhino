/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/. */

package org.mozilla.javascript.tests.es6;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;
import org.mozilla.javascript.Context;
import org.mozilla.javascript.ScriptableObject;
import org.mozilla.javascript.TopLevel;
import org.mozilla.javascript.testutils.Utils;

/** RegExp.prototype is no regular expression, the getters for the flags return undefined for it. */
public class RegExpPrototypeFlagGettersTest {

    @Test
    public void prototypeGlobal() {
        Utils.assertWithAllModes_ES6("undefined", "typeof RegExp.prototype.global;");
    }

    @Test
    public void getterOfPrototypeGlobal() {
        Utils.assertWithAllModes_ES6(
                "undefined",
                "var getter = Object.getOwnPropertyDescriptor(RegExp.prototype, 'global').get;\n"
                        + "typeof getter.call(RegExp.prototype);");
    }

    @Test
    public void regExpGlobal() {
        Utils.assertWithAllModes_ES6("true,false", "[/a/g.global, /a/.global].join();");
    }

    @Test
    public void objectWithPrototypeGlobal() {
        Utils.assertWithAllModes_ES6(
                "TypeError",
                "try { Object.create(RegExp.prototype).global; } catch (e) { e.name; }");
    }

    @Test
    public void plainObjectGlobal() {
        Utils.assertWithAllModes_ES6(
                "TypeError",
                "var getter = Object.getOwnPropertyDescriptor(RegExp.prototype, 'global').get;\n"
                        + "try { getter.call({}); } catch (e) { e.name; }");
    }

    @Test
    public void prototypeOfOtherScopeGlobal() {
        otherScope("global");
    }

    @Test
    public void prototypeIgnoreCase() {
        Utils.assertWithAllModes_ES6("undefined", "typeof RegExp.prototype.ignoreCase;");
    }

    @Test
    public void getterOfPrototypeIgnoreCase() {
        Utils.assertWithAllModes_ES6(
                "undefined",
                "var getter = Object.getOwnPropertyDescriptor(RegExp.prototype,"
                        + " 'ignoreCase').get;\n"
                        + "typeof getter.call(RegExp.prototype);");
    }

    @Test
    public void regExpIgnoreCase() {
        Utils.assertWithAllModes_ES6("true,false", "[/a/i.ignoreCase, /a/.ignoreCase].join();");
    }

    @Test
    public void objectWithPrototypeIgnoreCase() {
        Utils.assertWithAllModes_ES6(
                "TypeError",
                "try { Object.create(RegExp.prototype).ignoreCase; } catch (e) { e.name; }");
    }

    @Test
    public void plainObjectIgnoreCase() {
        Utils.assertWithAllModes_ES6(
                "TypeError",
                "var getter = Object.getOwnPropertyDescriptor(RegExp.prototype,"
                        + " 'ignoreCase').get;\n"
                        + "try { getter.call({}); } catch (e) { e.name; }");
    }

    @Test
    public void prototypeOfOtherScopeIgnoreCase() {
        otherScope("ignoreCase");
    }

    @Test
    public void prototypeMultiline() {
        Utils.assertWithAllModes_ES6("undefined", "typeof RegExp.prototype.multiline;");
    }

    @Test
    public void getterOfPrototypeMultiline() {
        Utils.assertWithAllModes_ES6(
                "undefined",
                "var getter = Object.getOwnPropertyDescriptor(RegExp.prototype, 'multiline').get;\n"
                        + "typeof getter.call(RegExp.prototype);");
    }

    @Test
    public void regExpMultiline() {
        Utils.assertWithAllModes_ES6("true,false", "[/a/m.multiline, /a/.multiline].join();");
    }

    @Test
    public void objectWithPrototypeMultiline() {
        Utils.assertWithAllModes_ES6(
                "TypeError",
                "try { Object.create(RegExp.prototype).multiline; } catch (e) { e.name; }");
    }

    @Test
    public void plainObjectMultiline() {
        Utils.assertWithAllModes_ES6(
                "TypeError",
                "var getter = Object.getOwnPropertyDescriptor(RegExp.prototype, 'multiline').get;\n"
                        + "try { getter.call({}); } catch (e) { e.name; }");
    }

    @Test
    public void prototypeOfOtherScopeMultiline() {
        otherScope("multiline");
    }

    @Test
    public void prototypeDotAll() {
        Utils.assertWithAllModes_ES6("undefined", "typeof RegExp.prototype.dotAll;");
    }

    @Test
    public void getterOfPrototypeDotAll() {
        Utils.assertWithAllModes_ES6(
                "undefined",
                "var getter = Object.getOwnPropertyDescriptor(RegExp.prototype, 'dotAll').get;\n"
                        + "typeof getter.call(RegExp.prototype);");
    }

    @Test
    public void regExpDotAll() {
        Utils.assertWithAllModes_ES6("true,false", "[/a/s.dotAll, /a/.dotAll].join();");
    }

    @Test
    public void objectWithPrototypeDotAll() {
        Utils.assertWithAllModes_ES6(
                "TypeError",
                "try { Object.create(RegExp.prototype).dotAll; } catch (e) { e.name; }");
    }

    @Test
    public void plainObjectDotAll() {
        Utils.assertWithAllModes_ES6(
                "TypeError",
                "var getter = Object.getOwnPropertyDescriptor(RegExp.prototype, 'dotAll').get;\n"
                        + "try { getter.call({}); } catch (e) { e.name; }");
    }

    @Test
    public void prototypeOfOtherScopeDotAll() {
        otherScope("dotAll");
    }

    @Test
    public void prototypeSticky() {
        Utils.assertWithAllModes_ES6("undefined", "typeof RegExp.prototype.sticky;");
    }

    @Test
    public void getterOfPrototypeSticky() {
        Utils.assertWithAllModes_ES6(
                "undefined",
                "var getter = Object.getOwnPropertyDescriptor(RegExp.prototype, 'sticky').get;\n"
                        + "typeof getter.call(RegExp.prototype);");
    }

    @Test
    public void regExpSticky() {
        Utils.assertWithAllModes_ES6("true,false", "[/a/y.sticky, /a/.sticky].join();");
    }

    @Test
    public void objectWithPrototypeSticky() {
        Utils.assertWithAllModes_ES6(
                "TypeError",
                "try { Object.create(RegExp.prototype).sticky; } catch (e) { e.name; }");
    }

    @Test
    public void plainObjectSticky() {
        Utils.assertWithAllModes_ES6(
                "TypeError",
                "var getter = Object.getOwnPropertyDescriptor(RegExp.prototype, 'sticky').get;\n"
                        + "try { getter.call({}); } catch (e) { e.name; }");
    }

    @Test
    public void prototypeOfOtherScopeSticky() {
        otherScope("sticky");
    }

    @Test
    public void prototypeUnicode() {
        Utils.assertWithAllModes_ES6("undefined", "typeof RegExp.prototype.unicode;");
    }

    @Test
    public void getterOfPrototypeUnicode() {
        Utils.assertWithAllModes_ES6(
                "undefined",
                "var getter = Object.getOwnPropertyDescriptor(RegExp.prototype, 'unicode').get;\n"
                        + "typeof getter.call(RegExp.prototype);");
    }

    @Test
    public void regExpUnicode() {
        Utils.assertWithAllModes_ES6("true,false", "[/a/u.unicode, /a/.unicode].join();");
    }

    @Test
    public void objectWithPrototypeUnicode() {
        Utils.assertWithAllModes_ES6(
                "TypeError",
                "try { Object.create(RegExp.prototype).unicode; } catch (e) { e.name; }");
    }

    @Test
    public void plainObjectUnicode() {
        Utils.assertWithAllModes_ES6(
                "TypeError",
                "var getter = Object.getOwnPropertyDescriptor(RegExp.prototype, 'unicode').get;\n"
                        + "try { getter.call({}); } catch (e) { e.name; }");
    }

    @Test
    public void prototypeOfOtherScopeUnicode() {
        otherScope("unicode");
    }

    @Test
    public void emptyRegExp() {
        Utils.assertWithAllModes_ES6(false, "new RegExp('').global;");
    }

    @Test
    public void errorMessage() {
        Utils.assertWithAllModes_ES6(
                "true",
                "var getter = Object.getOwnPropertyDescriptor(RegExp.prototype, 'sticky').get;\n"
                        + "try { getter.call({}); } catch (e) {\n"
                        + "  String(e.message.includes('\"get sticky\"'));\n"
                        + "}");
    }

    @Test
    public void prototypeFlags() {
        Utils.assertWithAllModes_ES6("", "RegExp.prototype.flags;");
    }

    @Test
    public void prototypeToString() {
        Utils.assertWithAllModes_ES6("/(?:)/", "String(RegExp.prototype);");
    }

    @Test
    public void constructorReplaced() {
        Utils.assertWithAllModes_ES6(
                "undefined",
                "var proto = RegExp.prototype;\n"
                        + "RegExp = function() {};\n"
                        + "typeof proto.global;");
    }

    /** The getter accepts only the prototype of its own global object. */
    private static void otherScope(String name) {
        Utils.runWithAllModes(
                cx -> {
                    cx.setLanguageVersion(Context.VERSION_ES6);
                    TopLevel scope = cx.initStandardObjects();
                    TopLevel other = cx.initStandardObjects();
                    ScriptableObject.putProperty(
                            scope.getGlobalThis(),
                            "otherPrototype",
                            cx.evaluateString(other, "RegExp.prototype", "test", 1, null));
                    String script =
                            "var getter = Object.getOwnPropertyDescriptor(RegExp.prototype,"
                                    + " 'NAME').get;\n"
                                    + "var res = typeof otherPrototype.NAME;\n"
                                    + "try { getter.call(otherPrototype); } catch (e) {\n"
                                    + "  res += ' ' + (e instanceof TypeError);\n"
                                    + "}\n"
                                    + "res;";
                    assertEquals(
                            "undefined true",
                            cx.evaluateString(
                                    scope, script.replace("NAME", name), "test", 1, null));
                    return null;
                });
    }
}
