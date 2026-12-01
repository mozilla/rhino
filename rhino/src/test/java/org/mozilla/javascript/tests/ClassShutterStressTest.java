/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/. */

package org.mozilla.javascript.tests;

import static org.junit.jupiter.api.Assertions.*;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Random;
import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.Test;
import org.mozilla.javascript.ClassShutter;
import org.mozilla.javascript.Context;
import org.mozilla.javascript.ContextFactory;
import org.mozilla.javascript.NativeJavaClass;
import org.mozilla.javascript.RhinoException;
import org.mozilla.javascript.Scriptable;

/**
 * Stress tests for the ClassShutter/ClassCache interplay: concurrent readers on one shared scope
 * with different shutters per context, and a randomized name x shutter matrix asserting the
 * visibility invariants, including the poison/re-allow sequencing.
 */
public class ClassShutterStressTest {

    private static final ClassShutter ALLOW_LIST =
            name ->
                    name.startsWith("java.util.")
                            || name.equals("java.lang.String")
                            || name.equals("java.lang.Math");
    private static final ClassShutter DENY_ALL = name -> false;

    private static final int THREAD_COUNT = 8;
    private static final int ITERATIONS = 400;

    private static final String[] CLASS_NAMES = {
        "java.lang.String",
        "java.lang.Math",
        "java.lang.Runtime",
        "java.lang.Thread",
        "java.lang.Integer",
        "java.util.ArrayList",
        "java.util.HashMap",
        "java.io.File",
        "java.net.URL",
        "java.util.concurrent.atomic.AtomicInteger"
    };
    private static final String[] PACKAGE_NAMES = {
        "java.lang", "java.util", "java.io", "java.lang.annotation", "java.lang.reflect"
    };
    private static final String[] MISSING_NAMES = {
        "NoSuchClass", "java.lang.NoSuchClass", "foo", "foo.bar.Baz"
    };

    @Test
    public void concurrentReadersWithMixedShutters() throws Exception {
        ContextFactory factory = new ContextFactory();
        Scriptable scope;
        try (Context cx = factory.enterContext()) {
            cx.setLanguageVersion(Context.VERSION_ES6);
            scope = cx.initStandardObjects(null, false);
        }

        AtomicInteger violations = new AtomicInteger();
        AtomicReference<Throwable> firstFailure = new AtomicReference<>();
        CyclicBarrier barrier = new CyclicBarrier(THREAD_COUNT);
        List<Future<?>> futures = new ArrayList<>();

        ExecutorService pool = Executors.newFixedThreadPool(THREAD_COUNT);
        try {
            for (int t = 0; t < THREAD_COUNT; t++) {
                final boolean shuttered = t % 2 == 0;
                futures.add(
                        pool.submit(
                                () -> {
                                    try (Context cx = factory.enterContext()) {
                                        cx.setLanguageVersion(Context.VERSION_ES6);
                                        if (shuttered) {
                                            cx.setClassShutter(ALLOW_LIST);
                                        }
                                        barrier.await();
                                        for (int i = 0; i < ITERATIONS; i++) {
                                            // Visible to every context, must always work.
                                            Object s =
                                                    cx.evaluateString(
                                                            scope,
                                                            "java.lang.String.valueOf('x')",
                                                            "s",
                                                            1,
                                                            null);
                                            if (!"x".equals(Context.toString(s))) {
                                                violations.incrementAndGet();
                                            }
                                            Object m =
                                                    cx.evaluateString(
                                                            scope,
                                                            "java.lang.Math.max(1, 2)",
                                                            "m",
                                                            1,
                                                            null);
                                            if (((Number) m).intValue() != 2) {
                                                violations.incrementAndGet();
                                            }
                                            // Denied by ALLOW_LIST: must work only unshuttered.
                                            try {
                                                cx.evaluateString(
                                                        scope,
                                                        "Packages.java.lang.Runtime.getRuntime()",
                                                        "r",
                                                        1,
                                                        null);
                                                if (shuttered) {
                                                    violations.incrementAndGet();
                                                }
                                            } catch (RhinoException expected) {
                                                if (!shuttered) {
                                                    violations.incrementAndGet();
                                                }
                                            }
                                        }
                                    } catch (Throwable failure) {
                                        firstFailure.compareAndSet(null, failure);
                                    }
                                }));
            }
            for (Future<?> f : futures) {
                f.get(180, TimeUnit.SECONDS);
            }
        } finally {
            pool.shutdown();
        }

        assertNull(firstFailure.get(), "worker threads must not fail");
        assertEquals(0, violations.get(), "shutter invariants must hold under concurrency");

        // Quiescent re-check on the shared scope: no cross-thread poisoning, and
        // wrapper identity is stable once the caches have settled.
        try (Context cx = factory.enterContext()) {
            cx.setLanguageVersion(Context.VERSION_ES6);
            Object n =
                    cx.evaluateString(
                            scope,
                            "Packages.java.lang.Runtime.getRuntime().availableProcessors()",
                            "q",
                            1,
                            null);
            assertTrue(((Number) n).intValue() > 0);
            Object a = cx.evaluateString(scope, "Packages.java.lang.String", "a", 1, null);
            Object b = cx.evaluateString(scope, "Packages.java.lang.String", "b", 1, null);
            assertSame(a, b);
        }
    }

    @Test
    public void randomizedNameShutterMatrix() {
        try (Context cx = new ContextFactory().enterContext()) {
            cx.setLanguageVersion(Context.VERSION_ES6);
            Scriptable scope = cx.initStandardObjects(null, false);
            Context.ClassShutterSetter setter = cx.getClassShutterSetter();

            List<String> names = new ArrayList<>();
            names.addAll(Arrays.asList(CLASS_NAMES));
            names.addAll(Arrays.asList(PACKAGE_NAMES));
            names.addAll(Arrays.asList(MISSING_NAMES));

            Random rnd = new Random(0x5EED);
            for (int i = 0; i < 1000; i++) {
                String name = names.get(rnd.nextInt(names.size()));
                int mode = rnd.nextInt(4);
                ClassShutter shutter =
                        mode == 0
                                ? null
                                : mode == 1 ? n -> true : mode == 2 ? ALLOW_LIST : DENY_ALL;
                setter.setClassShutter(shutter);

                Object value = cx.evaluateString(scope, "Packages." + name, "f", 1, null);
                boolean isClass = value instanceof NativeJavaClass;
                if (isRealClass(name)) {
                    boolean visible = shutter == null || shutter.visibleToScripts(name);
                    if (visible) {
                        assertTrue(
                                isClass, name + " should be a class wrapper, shutter=" + shutter);
                    } else {
                        assertFalse(
                                isClass, name + " must not be a class wrapper, shutter=" + shutter);
                    }
                } else {
                    assertFalse(isClass, name + " is not a class and must not resolve to one");
                }
            }

            // Deterministic poison/re-allow sequence: the exact ordering the original
            // cache-poisoning bug depended on.
            for (String name :
                    new String[] {"java.lang.Runtime", "java.lang.Thread", "java.io.File"}) {
                Object[] values = new Object[4];
                values[0] = access(cx, scope, setter, null, name);
                values[1] = access(cx, scope, setter, DENY_ALL, name);
                values[2] = access(cx, scope, setter, null, name);
                values[3] = access(cx, scope, setter, ALLOW_LIST, name);
                assertInstanceOf(NativeJavaClass.class, values[0], name + " step 1");
                assertFalse(values[1] instanceof NativeJavaClass, name + " step 2");
                assertInstanceOf(NativeJavaClass.class, values[2], name + " step 3");
                assertFalse(values[3] instanceof NativeJavaClass, name + " step 4");
            }
        }
    }

    private static boolean isRealClass(String name) {
        for (String n : CLASS_NAMES) {
            if (n.equals(name)) return true;
        }
        return false;
    }

    private static Object access(
            Context cx,
            Scriptable scope,
            Context.ClassShutterSetter setter,
            ClassShutter shutter,
            String name) {
        setter.setClassShutter(shutter);
        return cx.evaluateString(scope, "Packages." + name, "seq", 1, null);
    }
}
