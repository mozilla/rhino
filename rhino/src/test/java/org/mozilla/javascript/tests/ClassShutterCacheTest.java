/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/. */

package org.mozilla.javascript.tests;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.concurrent.atomic.AtomicBoolean;
import org.junit.jupiter.api.Test;
import org.mozilla.javascript.ClassShutter;
import org.mozilla.javascript.Context;
import org.mozilla.javascript.ContextFactory;
import org.mozilla.javascript.EcmaError;
import org.mozilla.javascript.EvaluatorException;
import org.mozilla.javascript.ImporterTopLevel;
import org.mozilla.javascript.NativeJavaClass;
import org.mozilla.javascript.NativeJavaObject;
import org.mozilla.javascript.TopLevel;
import org.mozilla.javascript.lc.type.TypeInfo;

public class ClassShutterCacheTest {

    private static final String PRELUDE =
            "Packages.java.lang.Runtime.getRuntime().availableProcessors();";
    private static final String UNTRUSTED = PRELUDE;

    @Test
    public void untrustedScriptRespectsClassShutter() {
        try (Context cx = new ContextFactory().enterContext()) {
            cx.setLanguageVersion(Context.VERSION_ES6);
            TopLevel scope = cx.initStandardObjects(null, false);
            cx.evaluateString(scope, PRELUDE, "prelude.js", 1, null);
            cx.setClassShutter(new AllowListShutter());
            assertThrows(
                    EcmaError.class,
                    () -> cx.evaluateString(scope, UNTRUSTED, "untrusted.js", 1, null));
        }
    }

    @Test
    public void ownPropertyDescriptorDoesNotBypassClassShutter() {
        try (Context cx = new ContextFactory().enterContext()) {
            cx.setLanguageVersion(Context.VERSION_ES6);
            TopLevel scope = cx.initStandardObjects(null, false);
            cx.evaluateString(scope, PRELUDE, "prelude.js", 1, null);
            cx.setClassShutter(new AllowListShutter());
            assertEquals(
                    "undefined",
                    Context.toString(
                            cx.evaluateString(
                                    scope,
                                    "typeof Object.getOwnPropertyDescriptor(Packages.java.lang, 'Runtime')",
                                    "test",
                                    1,
                                    null)));
            assertEquals(
                    true,
                    cx.evaluateString(
                            scope,
                            "Reflect.getOwnPropertyDescriptor(Packages.java.lang, 'Runtime') === undefined",
                            "test",
                            1,
                            null));
            assertEquals(
                    0,
                    ((Number)
                                    cx.evaluateString(
                                            scope,
                                            "Object.values(Packages.java.lang).length",
                                            "test",
                                            1,
                                            null))
                            .intValue());
        }
    }

    @Test
    public void untrustedLookupDoesNotPoisonTrustedScript() {
        ContextFactory factory = new ContextFactory();
        ImporterTopLevel scope;
        try (Context untrustedCx = factory.enterContext()) {
            untrustedCx.setLanguageVersion(Context.VERSION_ES6);
            scope = new ImporterTopLevel(untrustedCx, false);
            untrustedCx.setClassShutter(new AllowListShutter());
            assertThrows(
                    EcmaError.class,
                    () -> untrustedCx.evaluateString(scope, UNTRUSTED, "untrusted.js", 1, null));
            assertThrows(
                    EcmaError.class,
                    () ->
                            untrustedCx.evaluateString(
                                    scope,
                                    "importPackage(java.lang); Runtime.getRuntime().availableProcessors();",
                                    "test",
                                    1,
                                    null));
        }

        try (Context trustedCx = factory.enterContext()) {
            trustedCx.setLanguageVersion(Context.VERSION_ES6);
            Object directResult = trustedCx.evaluateString(scope, PRELUDE, "prelude.js", 1, null);
            assertTrue(((Number) directResult).intValue() > 0);
            Object importedResult =
                    trustedCx.evaluateString(
                            scope,
                            "importPackage(java.lang); Runtime.getRuntime().availableProcessors();",
                            "test",
                            1,
                            null);
            assertTrue(((Number) importedResult).intValue() > 0);
        }
    }

    @Test
    public void importPackageRespectsClassShutterAfterPrelude() {
        try (Context cx = new ContextFactory().enterContext()) {
            cx.setLanguageVersion(Context.VERSION_ES6);
            ImporterTopLevel scope = new ImporterTopLevel(cx, false);
            cx.evaluateString(scope, PRELUDE, "prelude.js", 1, null);
            cx.setClassShutter(new AllowListShutter());
            assertThrows(
                    EcmaError.class,
                    () ->
                            cx.evaluateString(
                                    scope,
                                    "importPackage(java.lang); Runtime.getRuntime().availableProcessors();",
                                    "test",
                                    1,
                                    null));
        }
    }

    @Test
    public void javaMembersCacheDoesNotBypassClassShutter() {
        try (Context cx = new ContextFactory().enterContext()) {
            cx.setLanguageVersion(Context.VERSION_ES6);
            TopLevel scope = cx.initStandardObjects(null, false);
            scope.put("helper", scope, Context.javaToJS(new Helper(), scope));
            cx.evaluateString(scope, "java.lang.String.__javaObject__.getName();", "p1", 1, null);
            cx.evaluateString(scope, "helper.getRuntime().availableProcessors();", "p2", 1, null);

            cx.setClassShutter(
                    name ->
                            new AllowListShutter().visibleToScripts(name)
                                    || name.equals(Helper.class.getName()));
            EvaluatorException classErr =
                    assertThrows(
                            EvaluatorException.class,
                            () ->
                                    cx.evaluateString(
                                            scope,
                                            "java.lang.String.__javaObject__.getName();",
                                            "u1",
                                            1,
                                            null));
            assertTrue(classErr.getMessage().contains("java.lang.Class"), classErr.getMessage());

            EvaluatorException runtimeErr =
                    assertThrows(
                            EvaluatorException.class,
                            () ->
                                    cx.evaluateString(
                                            scope,
                                            "helper.getRuntime().availableProcessors();",
                                            "u2",
                                            1,
                                            null));
            assertTrue(
                    runtimeErr.getMessage().contains("java.lang.Runtime"), runtimeErr.getMessage());
        }
    }

    @Test
    public void javaMembersCacheAcrossSeparateContextsAndMutableShutter() {
        ContextFactory factory = new ContextFactory();
        for (boolean interpreted : new boolean[] {true, false}) {
            TopLevel scope;
            try (Context permissiveCx = factory.enterContext()) {
                permissiveCx.setInterpretedMode(interpreted);
                permissiveCx.setLanguageVersion(Context.VERSION_ES6);
                scope = permissiveCx.initStandardObjects(null, false);
                scope.put("helper", scope, Context.javaToJS(new Helper(), scope));
                Object n =
                        permissiveCx.evaluateString(
                                scope,
                                "var r = helper.getRuntime(); r.availableProcessors();",
                                "warm",
                                1,
                                null);
                assertTrue(((Number) n).intValue() > 0);
                permissiveCx.evaluateString(scope, "delete r;", "cleanup", 1, null);
            }

            try (Context restrictiveCx = factory.enterContext()) {
                restrictiveCx.setInterpretedMode(interpreted);
                restrictiveCx.setLanguageVersion(Context.VERSION_ES6);
                AtomicBoolean allowRuntime = new AtomicBoolean(false);
                restrictiveCx.setClassShutter(
                        name ->
                                name.equals(Helper.class.getName())
                                        || (allowRuntime.get()
                                                && name.equals("java.lang.Runtime")));

                EvaluatorException err =
                        assertThrows(
                                EvaluatorException.class,
                                () ->
                                        restrictiveCx.evaluateString(
                                                scope,
                                                "helper.getRuntime().availableProcessors();",
                                                "denied",
                                                1,
                                                null));
                assertTrue(err.getMessage().contains("java.lang.Runtime"), err.getMessage());

                allowRuntime.set(true);
                Object allowed =
                        restrictiveCx.evaluateString(
                                scope, "helper.getRuntime().availableProcessors();", "ok", 1, null);
                assertTrue(((Number) allowed).intValue() > 0);

                allowRuntime.set(false);
                assertThrows(
                        EvaluatorException.class,
                        () ->
                                restrictiveCx.evaluateString(
                                        scope,
                                        "helper.getRuntime().availableProcessors();",
                                        "deniedAgain",
                                        1,
                                        null));
            }
        }
    }

    @Test
    public void securityExceptionShutterFallbackDoesNotPoisonClassCache() {
        ContextFactory factory = new ContextFactory();
        TopLevel scope;
        try (Context restrictedCx = factory.enterContext()) {
            restrictedCx.setLanguageVersion(Context.VERSION_ES6);
            scope = restrictedCx.initStandardObjects(null, false);
            scope.put("helper", scope, Context.javaToJS(new Helper(), scope));
            restrictedCx.setClassShutter(
                    name -> {
                        if (name.equals(SecretImpl.class.getName())) {
                            throw new SecurityException("denied: " + name);
                        }
                        return true;
                    });
            assertEquals(
                    "public",
                    Context.toString(
                            restrictedCx.evaluateString(
                                    scope,
                                    "helper.getPublicApi().publicMethod();",
                                    "r1",
                                    1,
                                    null)));
            assertThrows(
                    EcmaError.class,
                    () ->
                            restrictedCx.evaluateString(
                                    scope, "helper.getPublicApi().secretMethod();", "r2", 1, null));
        }

        try (Context unrestrictedCx = factory.enterContext()) {
            unrestrictedCx.setLanguageVersion(Context.VERSION_ES6);
            assertEquals(
                    "secret",
                    Context.toString(
                            unrestrictedCx.evaluateString(
                                    scope,
                                    "helper.getPublicApi().secretMethod();",
                                    "u1",
                                    1,
                                    null)));
        }
    }

    @Test
    public void lookupClassWithoutEnteredContextRespectsGlobalFactoryShutter() {
        TopLevel scope;
        try (Context cx = ContextFactory.getGlobal().enterContext()) {
            scope = cx.initStandardObjects(null, false);
            // Warm ClassCache for java.lang.Runtime while unshuttered.
            new NativeJavaObject(scope, Runtime.getRuntime(), TypeInfo.NONE);
        }

        Thread testThread = Thread.currentThread();
        ContextFactory.Listener listener =
                new ContextFactory.Listener() {
                    @Override
                    public void contextCreated(Context cx) {
                        if (Thread.currentThread() == testThread) {
                            cx.setClassShutter(name -> !name.equals("java.lang.Runtime"));
                        }
                    }

                    @Override
                    public void contextReleased(Context cx) {}
                };

        ContextFactory.getGlobal().addListener(listener);
        try {
            EvaluatorException cachedErr =
                    assertThrows(
                            EvaluatorException.class,
                            () -> new NativeJavaObject(scope, Runtime.getRuntime(), TypeInfo.NONE));
            assertTrue(
                    cachedErr.getMessage().contains("java.lang.Runtime"), cachedErr.getMessage());

            EvaluatorException uncachedErr =
                    assertThrows(
                            EvaluatorException.class,
                            () -> new NativeJavaClass(scope, Runtime.class));
            assertTrue(
                    uncachedErr.getMessage().contains("java.lang.Runtime"),
                    uncachedErr.getMessage());
        } finally {
            ContextFactory.getGlobal().removeListener(listener);
        }
    }

    @Test
    public void nestedClassRespectsClassShutter() {
        try (Context cx = new ContextFactory().enterContext()) {
            cx.setLanguageVersion(Context.VERSION_ES6);
            TopLevel scope = cx.initStandardObjects(null, false);
            String expr = "Packages." + AllowedOuter.class.getName() + ".HiddenInner.secret();";
            assertEquals(42, ((Number) cx.evaluateString(scope, expr, "p", 1, null)).intValue());

            cx.setClassShutter(name -> name.equals(AllowedOuter.class.getName()));
            EvaluatorException err =
                    assertThrows(
                            EvaluatorException.class,
                            () -> cx.evaluateString(scope, expr, "u", 1, null));
            assertTrue(err.getMessage().contains("HiddenInner"), err.getMessage());
        }
    }

    @Test
    public void topLevelPackageAliasesUnderClassShutter() {
        ContextFactory factory = new ContextFactory();
        TopLevel scope;
        try (Context shutteredCx = factory.enterContext()) {
            shutteredCx.setLanguageVersion(Context.VERSION_ES6);
            scope = shutteredCx.initStandardObjects(null, false);
            shutteredCx.setClassShutter(name -> name.startsWith("com.example."));
            assertEquals(
                    true,
                    shutteredCx.evaluateString(scope, "Packages.com === com", "eq1", 1, null));
            assertEquals(
                    true,
                    shutteredCx.evaluateString(scope, "Packages.org === org", "eq2", 1, null));
            assertEquals(
                    true,
                    shutteredCx.evaluateString(
                            scope, "Packages.com === Packages.com", "eq3", 1, null));
        }

        try (Context unshutteredCx = factory.enterContext()) {
            unshutteredCx.setLanguageVersion(Context.VERSION_ES6);
            assertEquals(
                    true,
                    unshutteredCx.evaluateString(scope, "Packages.com === com", "eq4", 1, null));
            assertEquals(
                    true,
                    unshutteredCx.evaluateString(scope, "Packages.org === org", "eq5", 1, null));
        }
    }

    @Test
    public void allowListShutterCachesSubpackagesAndAllowedClasses() {
        ContextFactory factory = new ContextFactory();
        TopLevel scope;
        Object shutteredPkg;
        Object shutteredInstant;
        try (Context shutteredCx = factory.enterContext()) {
            shutteredCx.setLanguageVersion(Context.VERSION_ES6);
            scope = shutteredCx.initStandardObjects(null, false);
            shutteredCx.setClassShutter(name -> name.equals("java.time.Instant"));

            assertEquals(
                    true,
                    shutteredCx.evaluateString(scope, "java.time === java.time", "p1", 1, null));
            assertEquals(
                    true,
                    shutteredCx.evaluateString(
                            scope, "Packages.java.time === java.time", "p2", 1, null));

            shutteredPkg = shutteredCx.evaluateString(scope, "java.time", "p3", 1, null);
            shutteredInstant =
                    shutteredCx.evaluateString(scope, "java.time.Instant", "c1", 1, null);
            Object secondInstant =
                    shutteredCx.evaluateString(scope, "java.time.Instant", "c2", 1, null);
            assertSame(shutteredInstant, secondInstant);
            assertTrue(shutteredInstant instanceof NativeJavaClass);
        }

        try (Context unshutteredCx = factory.enterContext()) {
            unshutteredCx.setLanguageVersion(Context.VERSION_ES6);
            Object promotedPkg = unshutteredCx.evaluateString(scope, "java.time", "p4", 1, null);
            Object promotedInstant =
                    unshutteredCx.evaluateString(scope, "java.time.Instant", "c3", 1, null);
            assertSame(shutteredPkg, promotedPkg);
            assertSame(shutteredInstant, promotedInstant);
        }
    }

    @Test
    public void isolatedScopeRespectsClassShutter() {
        ContextFactory factory = new ContextFactory();
        TopLevel shared;
        try (Context trustedCx = factory.enterContext()) {
            trustedCx.setLanguageVersion(Context.VERSION_ES6);
            shared = trustedCx.initStandardObjects(null, false);
            trustedCx.evaluateString(shared, PRELUDE, "prelude.js", 1, null);
        }

        try (Context untrustedCx = factory.enterContext()) {
            untrustedCx.setLanguageVersion(Context.VERSION_ES6);
            untrustedCx.setClassShutter(new AllowListShutter());
            TopLevel isolate = TopLevel.createIsolate(shared);
            assertThrows(
                    EcmaError.class,
                    () -> untrustedCx.evaluateString(isolate, UNTRUSTED, "untrusted.js", 1, null));
            assertEquals(
                    "hello",
                    Context.toString(
                            untrustedCx.evaluateString(
                                    isolate, "java.lang.String.valueOf('hello')", "ok1", 1, null)));
        }
    }

    @Test
    public void allowedClassesWorkUnderShutter() {
        try (Context cx = new ContextFactory().enterContext()) {
            cx.setLanguageVersion(Context.VERSION_ES6);
            TopLevel scope = cx.initStandardObjects(null, false);
            cx.evaluateString(scope, PRELUDE, "prelude.js", 1, null);
            cx.setClassShutter(new AllowListShutter());

            assertEquals(
                    true,
                    cx.evaluateString(scope, "Packages.java.lang === java.lang", "eq", 1, null));
            assertEquals(
                    "hello",
                    Context.toString(
                            cx.evaluateString(
                                    scope, "java.lang.String.valueOf('hello')", "s", 1, null)));
            assertEquals(
                    2,
                    ((Number) cx.evaluateString(scope, "java.lang.Math.max(1, 2)", "m", 1, null))
                            .intValue());
            assertEquals(
                    0,
                    ((Number)
                                    cx.evaluateString(
                                            scope,
                                            "new java.util.ArrayList().size()",
                                            "u",
                                            1,
                                            null))
                            .intValue());
        }
    }

    public interface PublicApi {
        String publicMethod();
    }

    public static class SecretImpl implements PublicApi {
        @Override
        public String publicMethod() {
            return "public";
        }

        public String secretMethod() {
            return "secret";
        }
    }

    public static class Helper {
        public Runtime getRuntime() {
            return Runtime.getRuntime();
        }

        public PublicApi getPublicApi() {
            return new SecretImpl();
        }
    }

    public static class AllowedOuter {
        public static class HiddenInner {
            public static int secret() {
                return 42;
            }
        }
    }

    /** A class shutter that allows only java.util.*, java.lang.String and java.lang.Math. */
    static class AllowListShutter implements ClassShutter {
        @Override
        public boolean visibleToScripts(String name) {
            return name.startsWith("java.util.")
                    || name.equals("java.lang.String")
                    || name.equals("java.lang.Math");
        }
    }
}
