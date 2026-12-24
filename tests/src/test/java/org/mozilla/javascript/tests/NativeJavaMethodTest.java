package org.mozilla.javascript.tests;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.function.Supplier;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;
import org.mozilla.javascript.Context;
import org.mozilla.javascript.EvaluatorException;
import org.mozilla.javascript.ScopeObject;
import org.mozilla.javascript.ScriptableObject;
import org.mozilla.javascript.testutils.Utils;

/**
 * @author ZZZank
 */
public class NativeJavaMethodTest {

    public abstract static class CaptureDummy {
        public final List<String> captured = new ArrayList<>();
    }

    public static class MethodDummy extends CaptureDummy {

        public void f1(String s) {
            captured.add("1");
        }

        public void f1(String s, int forOverload) {
            captured.add("1.1");
        }

        public void f1(String s, String forOverload) {
            captured.add("1.2");
        }

        public void f2(String s1, String s2) {
            captured.add("2");
        }

        public void f2(String s1, String s2, String... sN) {
            captured.add("2.N");
        }

        public void fN(String s1, String s2, String... sN) {
            captured.add("N." + sN.length);
        }

        public void fV(String... s) {
            captured.add("V.string:" + s.length);
        }

        public void fV(Number... n) {
            captured.add("V.number:" + n.length);
        }
    }

    public abstract static class NonVarArgParent extends CaptureDummy {
        public void someMethod(int i) {
            captured.add("NonVarArgParent.someMethod");
        }
    }

    public static class VarArgAtSubclass extends NonVarArgParent {
        public void someMethod(int i, int... extra) {
            captured.add("VarArgAtSubclass.someMethod");
        }
    }

    public abstract static class VarArgParent extends CaptureDummy {
        public void someMethod(int i, int... extra) {
            captured.add("VarArgParent.someMethod");
        }
    }

    public static class VarArgAtParent extends VarArgParent {
        public void someMethod(int i) {
            captured.add("VarArgAtParent.someMethod");
        }
    }

    public static void expect(List<String> expected, String... lines) {
        expect(expected, MethodDummy::new, lines);
    }

    public static void expect(
            List<String> expected, Supplier<CaptureDummy> beanSupplier, String... lines) {
        Utils.runWithAllModes(
                cx -> {
                    final var bean = beanSupplier.get();
                    final var scope = initContext(cx, bean);

                    cx.evaluateString(
                            scope, String.join("\n", lines), "NativeJavaMethodTest.js", 0, null);

                    Assertions.assertEquals(expected, bean.captured);
                    return null;
                });
    }

    private static ScopeObject initContext(Context cx, CaptureDummy methodDummy) {
        cx.setLanguageVersion(Context.VERSION_ES6);
        final var scope = cx.initStandardObjects();
        ScriptableObject.putProperty(scope, "d", Context.javaToJS(methodDummy, scope));
        return scope;
    }

    private static void expectException(
            Class<? extends Exception> exception, String msgPrefix, String... lines) {
        Utils.runWithAllModes(
                cx -> {
                    final var methodDummy = new MethodDummy();
                    final var scope = initContext(cx, methodDummy);

                    final var ex =
                            Assertions.assertThrows(
                                    exception,
                                    () ->
                                            cx.evaluateString(
                                                    scope,
                                                    String.join("\n", lines),
                                                    "NativeJavaMethodTest.js",
                                                    0,
                                                    null));

                    Assertions.assertTrue(
                            ex.getMessage().startsWith(msgPrefix),
                            String.format(
                                    "'%s' does not start with '%s'", ex.getMessage(), msgPrefix));

                    return null;
                });
    }

    @Test
    void fixedArg() {
        expect(Arrays.asList("1", "2"), "d.f1('xxx');", "d.f2('x', 'y');");
    }

    @Test
    void overload() {
        expect(
                Arrays.asList("1", "1.2", "1.1", "1.2"),
                "d.f1('xxx');",
                "d.f1('x', 'y');",
                "d.f1('x', 3);",
                "d.f1('x', '3');");
    }

    @Test
    void overloadMethodOrdering() {
        expect(
                List.of("NonVarArgParent.someMethod", "VarArgAtSubclass.someMethod"),
                VarArgAtSubclass::new,
                "d.someMethod(1);",
                "d.someMethod(1, 2);");

        expect(
                List.of("VarArgAtParent.someMethod", "VarArgParent.someMethod"),
                VarArgAtParent::new,
                "d.someMethod(1);",
                "d.someMethod(1, 2);");
    }

    @Test
    void varArg() {
        expect(
                Arrays.asList("N.0", "N.3", "N.2"),
                "d.fN('x', 'y');",
                "d.fN('x', 'y', 'extra1', 'extra2', 'extra3');",
                "d.fN('x', 'y', 'extra1', 'extra2');");
    }

    @Test
    void argsTooShortForFixedArg() {
        expectException(EvaluatorException.class, "Can't find method", "d.f2('x');");
    }

    @Test
    void argsTooShortForVarArg() {
        expectException(EvaluatorException.class, "Can't find method", "d.fN('x');");
    }

    @Test
    void varArgElementType() {
        expect(
                Arrays.asList("V.number:1", "V.string:1", "V.number:2"),
                "d.fV(1);",
                "d.fV('x');",
                "d.fV(1, 2);");
    }

    // A lone array argument fills the vararg slot itself, so the argument is
    // compared against String[] and Number[] directly. Native-array-to-array
    // conversions are ranked equally, hence the ambiguity.
    @Test
    void varArgLoneArrayArgumentIsAmbiguous() {
        expectException(EvaluatorException.class, "The choice of Java method", "d.fV(['1']);");
    }

    // Once the varargs collect more than one argument, each one is matched
    // against the component type, so both arrays convert to String.
    @Test
    void varArgArrayElementsConvertToString() {
        expect(Arrays.asList("V.string:2"), "d.fV([1], ['1']);");
    }

    // `null` also fills the vararg slot itself, so both String[] and Number[] accept
    // it and neither is closer.
    @Test
    void varArgLoneNullArgumentIsAmbiguous() {
        expectException(EvaluatorException.class, "The choice of Java method", "d.fV(null);");
    }

    @Test
    void varArgAndFixedArgPreference() {
        expect(
                Arrays.asList("2", "2.N", "2"),
                "d.f2('x', 'y');",
                "d.f2('x', 'y', 'overflow');",
                "d.f2('y', 'x');");
    }

    @Test
    void explicit() {
        Utils.assertWithAllModes(
                "null", "const s = java.lang.String['valueOf(java.lang.Object)'](null);s + ''");
    }

    @Test
    void explicitMultiArg() {
        var target = "examp";
        var script =
                String.format(
                        "const s = java.lang.String['valueOf(char[],int,int)'](%s, 0, %s);",
                        Arrays.toString(target.getBytes()), target.length());
        Utils.assertWithAllModes(target, script + "\ns + ''");
    }

    @Test
    void cursed() {
        expect(
                Arrays.asList("2.N", "2"),
                "const dum = new Packages.org.mozilla.javascript.tests.NativeJavaMethodTest$MethodDummy();\n",
                "dum.f2('x', 'y', 'overflow');",
                "dum.f2('x', 'y');",
                "d.captured.addAll(dum.captured)");
    }
}
