/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/. */

package org.mozilla.javascript.tests;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;
import org.mozilla.javascript.Context;
import org.mozilla.javascript.ScriptableObject;
import org.mozilla.javascript.TopLevel;
import org.mozilla.javascript.annotations.JSGetter;
import org.mozilla.javascript.annotations.JSSetter;
import org.mozilla.javascript.testutils.Utils;

/**
 * Getters and setters that are implemented by Java methods can be called with every {@code this},
 * if the script gets the function from the property descriptor.
 */
public class JavaAccessorThisTest {

    private static final String HOST =
            "var desc = Object.getOwnPropertyDescriptor(Host.prototype, 'foo');\n"
                    + "var getter = desc.get, setter = desc.set, host = new Host();\n";

    private static final String TITLE =
            "var desc = Object.getOwnPropertyDescriptor(this, 'title');\n"
                    + "var getter = desc.get, setter = desc.set;\n";

    private static final String DELEGATED =
            "var desc = Object.getOwnPropertyDescriptor(this, 'number');\n"
                    + "var getter = desc.get, setter = desc.set;\n";

    private static final String STATIC =
            "var desc = Object.getOwnPropertyDescriptor(this, 'flag');\n"
                    + "var getter = desc.get, setter = desc.set;\n";

    @Test
    public void getter() {
        test("1", HOST + "getter.call(host);");
    }

    @Test
    public void setter() {
        test("7", HOST + "setter.call(host, 7);\n" + "host.foo;");
    }

    @Test
    public void getterOfObject() {
        test(
                "true Method \"foo\" called on incompatible object.",
                HOST
                        + "try { getter.call({}); 'no error'; } catch (e) {\n"
                        + "  (e instanceof TypeError) + ' ' + e.message;\n"
                        + "}");
    }

    @Test
    public void setterOfObject() {
        test(
                "true Method \"foo\" called on incompatible object.",
                HOST
                        + "try { setter.call({}, 1); 'no error'; } catch (e) {\n"
                        + "  (e instanceof TypeError) + ' ' + e.message;\n"
                        + "}");
    }

    @Test
    public void getterOfNumber() {
        test(
                "true Method \"foo\" called on incompatible object.",
                HOST
                        + "try { getter.call(1); 'no error'; } catch (e) {\n"
                        + "  (e instanceof TypeError) + ' ' + e.message;\n"
                        + "}");
    }

    @Test
    public void setterOfNumber() {
        test(
                "true Method \"foo\" called on incompatible object.",
                HOST
                        + "try { setter.call(1, 1); 'no error'; } catch (e) {\n"
                        + "  (e instanceof TypeError) + ' ' + e.message;\n"
                        + "}");
    }

    @Test
    public void getterOfString() {
        test(
                "true Method \"foo\" called on incompatible object.",
                HOST
                        + "try { getter.call('x'); 'no error'; } catch (e) {\n"
                        + "  (e instanceof TypeError) + ' ' + e.message;\n"
                        + "}");
    }

    @Test
    public void setterOfString() {
        test(
                "true Method \"foo\" called on incompatible object.",
                HOST
                        + "try { setter.call('x', 1); 'no error'; } catch (e) {\n"
                        + "  (e instanceof TypeError) + ' ' + e.message;\n"
                        + "}");
    }

    @Test
    public void getterOfSymbol() {
        test(
                "true Method \"foo\" called on incompatible object.",
                HOST
                        + "try { getter.call(Symbol()); 'no error'; } catch (e) {\n"
                        + "  (e instanceof TypeError) + ' ' + e.message;\n"
                        + "}");
    }

    @Test
    public void setterOfSymbol() {
        test(
                "true Method \"foo\" called on incompatible object.",
                HOST
                        + "try { setter.call(Symbol(), 1); 'no error'; } catch (e) {\n"
                        + "  (e instanceof TypeError) + ' ' + e.message;\n"
                        + "}");
    }

    @Test
    public void getterOfUndefined() {
        test(
                "true Method \"foo\" called on incompatible object.",
                HOST
                        + "try { getter.call(undefined); 'no error'; } catch (e) {\n"
                        + "  (e instanceof TypeError) + ' ' + e.message;\n"
                        + "}");
    }

    @Test
    public void setterOfUndefined() {
        test(
                "true Method \"foo\" called on incompatible object.",
                HOST
                        + "try { setter.call(undefined, 1); 'no error'; } catch (e) {\n"
                        + "  (e instanceof TypeError) + ' ' + e.message;\n"
                        + "}");
    }

    @Test
    public void getterOfNull() {
        test(
                "true Method \"foo\" called on incompatible object.",
                HOST
                        + "try { getter.call(null); 'no error'; } catch (e) {\n"
                        + "  (e instanceof TypeError) + ' ' + e.message;\n"
                        + "}");
    }

    @Test
    public void setterOfNull() {
        test(
                "true Method \"foo\" called on incompatible object.",
                HOST
                        + "try { setter.call(null, 1); 'no error'; } catch (e) {\n"
                        + "  (e instanceof TypeError) + ' ' + e.message;\n"
                        + "}");
    }

    @Test
    public void getterWithoutThis() {
        test(
                "true Method \"foo\" called on incompatible object.",
                HOST
                        + "try { getter(); 'no error'; } catch (e) {\n"
                        + "  (e instanceof TypeError) + ' ' + e.message;\n"
                        + "}");
    }

    @Test
    public void getterOfDerivedObject() {
        test(
                "true Method \"foo\" called on incompatible object.",
                HOST
                        + "try { getter.call(Object.create(host)); 'no error'; } catch (e) {\n"
                        + "  (e instanceof TypeError) + ' ' + e.message;\n"
                        + "}");
    }

    @Test
    public void lookupGetter() {
        test(
                "true Method \"foo\" called on incompatible object.",
                HOST
                        + "try { host.__lookupGetter__('foo').call({}); 'no error'; } catch (e) {\n"
                        + "  (e instanceof TypeError) + ' ' + e.message;\n"
                        + "}");
    }

    @Test
    public void lookupSetter() {
        test(
                "true Method \"foo\" called on incompatible object.",
                HOST
                        + "try { host.__lookupSetter__('foo').call({}, 1); 'no error'; } catch (e)"
                        + " {\n"
                        + "  (e instanceof TypeError) + ' ' + e.message;\n"
                        + "}");
    }

    /** A normal access with an incompatible object. */
    @Test
    public void propertyOfDerivedObject() {
        test(
                "true",
                HOST + "try { Object.create(host).foo; } catch (e) { e instanceof TypeError; }");
    }

    @Test
    public void assignToDerivedObject() {
        test(
                "true",
                HOST
                        + "var derived = Object.create(host);\n"
                        + "try { derived.foo = 1; } catch (e) { e instanceof TypeError; }");
    }

    @Test
    public void reflectGetReceiver() {
        test(
                "true",
                HOST
                        + "try { Reflect.get(host, 'foo', {}); } catch (e) { e instanceof"
                        + " TypeError; }");
    }

    /** The value is not converted if the setter fails. */
    @Test
    public void setterChecksThisBeforeConversion() {
        test(
                "0",
                HOST
                        + "var count = 0;\n"
                        + "var value = { valueOf: function() { count++; return 1; } };\n"
                        + "try { setter.call({}, value); } catch (e) { }\n"
                        + "count;");
    }

    /** A missing value is undefined, for an int this is 0. */
    @Test
    public void setterWithoutValue() {
        test("0", HOST + "setter.call(host);\n" + "host.foo;");
    }

    @Test
    public void setterReturnsUndefined() {
        test("undefined", HOST + "String(setter.call(host, 7));");
    }

    /** Without an object the global object is used. */
    @Test
    public void globalGetterWithoutThis() {
        test("win", TITLE + "getter();");
    }

    @Test
    public void globalGetterInStrictFunction() {
        test("win", TITLE + "(function() { 'use strict'; return getter(); })();");
    }

    @Test
    public void globalGetterOfNull() {
        test("win", TITLE + "getter.call(null);");
    }

    @Test
    public void globalGetterOfUndefined() {
        test("win", TITLE + "getter.call(undefined);");
    }

    @Test
    public void globalGetterAsCallback() {
        test("win", TITLE + "[1].map(getter)[0];");
    }

    @Test
    public void globalSetterWithoutThis() {
        test("new", TITLE + "setter('new');\n" + "this.title;");
    }

    @Test
    public void globalSetterOfNull() {
        test("new", TITLE + "setter.call(null, 'new');\n" + "this.title;");
    }

    @Test
    public void globalGetterOfObject() {
        test(
                "true Method \"title\" called on incompatible object.",
                TITLE
                        + "try { getter.call({}); 'no error'; } catch (e) {\n"
                        + "  (e instanceof TypeError) + ' ' + e.message;\n"
                        + "}");
    }

    /** A delegate gets the object as argument. */
    @Test
    public void delegatedGetter() {
        test("number of Object", DELEGATED + "getter.call({});");
    }

    @Test
    public void delegatedGetterOfPrimitive() {
        test("number of Number", DELEGATED + "getter.call(1);");
    }

    @Test
    public void delegatedGetterWithoutThis() {
        test("number of Window", DELEGATED + "getter();");
    }

    @Test
    public void delegatedSetter() {
        test("5", DELEGATED + "var o = {};\n" + "setter.call(o, 5);\n" + "o.value;");
    }

    @Test
    public void delegatedSetterConvertsValue() {
        test("6", DELEGATED + "var o = {};\n" + "setter.call(o, '6');\n" + "o.value;");
    }

    @Test
    public void delegatedSetterWithoutThis() {
        test("5", DELEGATED + "setter(5);\n" + "this.value;");
    }

    @Test
    public void delegatedSetterAssignment() {
        test("5", DELEGATED + "this.number = 5;\n" + "this.value;");
    }

    @Test
    public void staticGetter() {
        test("flag of Object", STATIC + "getter.call({});");
    }

    @Test
    public void staticGetterWithoutThis() {
        test("flag of Window", STATIC + "getter();");
    }

    @Test
    public void staticSetter() {
        test("true", STATIC + "var o = {};\n" + "setter.call(o, 1);\n" + "o.value;");
    }

    /** The function of one global object can be called for the global object of the caller. */
    @Test
    public void globalGetterOfOtherScope() {
        Utils.runWithAllModes(
                cx -> {
                    cx.setLanguageVersion(Context.VERSION_ES6);
                    TopLevel window = createScope(cx);
                    TopLevel other = cx.initStandardObjects();
                    Object getter = cx.evaluateString(window, TITLE + "getter;", "test", 1, null);
                    ScriptableObject.putProperty(other.getGlobalThis(), "getter", getter);
                    assertEquals("win", cx.evaluateString(other, "getter();", "test", 1, null));
                    return null;
                });
    }

    private static void test(String expected, String script) {
        Utils.runWithAllModes(
                cx -> {
                    cx.setLanguageVersion(Context.VERSION_ES6);
                    TopLevel scope = createScope(cx);
                    Object result = cx.evaluateString(scope, script, "test", 1, null);
                    assertEquals(expected, Context.toString(result));
                    return null;
                });
    }

    private static TopLevel createScope(Context cx) {
        try {
            Window window = new Window();
            TopLevel scope = new TopLevel(window);
            cx.initStandardObjects(scope);
            ScriptableObject.defineClass(scope, Host.class);

            window.defineProperty(
                    scope,
                    "title",
                    null,
                    Window.class.getMethod("getTitle"),
                    Window.class.getMethod("setTitle", String.class),
                    0);
            window.defineProperty(
                    scope,
                    "number",
                    new Delegate(),
                    Delegate.class.getMethod("getNumber", ScriptableObject.class),
                    Delegate.class.getMethod("setNumber", ScriptableObject.class, int.class),
                    0);
            window.defineProperty(
                    scope,
                    "flag",
                    null,
                    Delegate.class.getMethod("getFlag", ScriptableObject.class),
                    Delegate.class.getMethod("setFlag", ScriptableObject.class, boolean.class),
                    0);
            return scope;
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
    }

    public static class Host extends ScriptableObject {
        private int foo = 1;

        @JSGetter
        public int getFoo() {
            return foo;
        }

        @JSSetter
        public void setFoo(int value) {
            foo = value;
        }

        @Override
        public String getClassName() {
            return "Host";
        }
    }

    /** A host object that is the global object. */
    public static class Window extends ScriptableObject {
        private String title = "win";

        public String getTitle() {
            return title;
        }

        public void setTitle(String value) {
            title = value;
        }

        @Override
        public String getClassName() {
            return "Window";
        }
    }

    public static class Delegate {
        public Object getNumber(ScriptableObject obj) {
            return "number of " + obj.getClassName();
        }

        public void setNumber(ScriptableObject obj, int value) {
            obj.put("value", obj, value);
        }

        public static Object getFlag(ScriptableObject obj) {
            return "flag of " + obj.getClassName();
        }

        public static void setFlag(ScriptableObject obj, boolean value) {
            obj.put("value", obj, value);
        }
    }
}
