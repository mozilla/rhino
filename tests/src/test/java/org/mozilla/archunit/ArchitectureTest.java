/* -*- Mode: java; tab-width: 8; indent-tabs-mode: nil; c-basic-offset: 4 -*-
 *
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/. */

package org.mozilla.archunit;

import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.methods;
import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;
import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noMethods;

import com.tngtech.archunit.core.domain.AccessTarget;
import com.tngtech.archunit.core.domain.JavaAccess;
import com.tngtech.archunit.core.domain.JavaClasses;
import com.tngtech.archunit.core.domain.JavaMethod;
import com.tngtech.archunit.core.importer.ImportOption;
import com.tngtech.archunit.junit.AnalyzeClasses;
import com.tngtech.archunit.junit.ArchTest;
import com.tngtech.archunit.lang.ArchCondition;
import com.tngtech.archunit.lang.ArchRule;
import com.tngtech.archunit.lang.ConditionEvents;
import com.tngtech.archunit.lang.SimpleConditionEvent;
import java.util.Arrays;
import java.util.List;
import org.mozilla.javascript.NativeObject;
import org.mozilla.javascript.PropHolder;
import org.mozilla.javascript.Scriptable;
import org.mozilla.javascript.ScriptableObject;
import org.mozilla.javascript.SlotMapOwner;

/**
 * Architecture tests.
 *
 * @author Ronald Brill
 */
@AnalyzeClasses(
        packages = "org.mozilla.javascript",
        importOptions = ImportOption.DoNotIncludeTests.class)
public class ArchitectureTest {

    /** Use only the RegExpProxy. */
    @ArchTest
    public static final ArchRule regExpProxyRule =
            noClasses()
                    .that()
                    .resideOutsideOfPackage("org.mozilla.javascript.regexp..")
                    .and()
                    .doNotHaveFullyQualifiedName("org.mozilla.javascript.RegExpProxy")
                    .should()
                    .dependOnClassesThat()
                    .resideInAnyPackage("org.mozilla.javascript.regexp..");

    /*
     * Assumptions of the put fast path.
     *
     * ScriptableObject.putProperty(Scriptable, String, Object, Context), used by
     * ScriptRuntime.setObjectProp() and setObjectElem(), replaces getBase() and put() for objects
     * whose class is exactly NativeObject:
     * - an own property is found with a single getMap().query() instead of has(), and its value is
     *   set directly; put(), putOwnProperty() and putImpl() are skipped
     * - otherwise putImpl() is called directly with cx.isStrictMode(), which skips the ThreadLocal
     *   lookup in Context.isCurrentContextStrict()
     *
     * This is only correct as long as the tests below pass. If one of them fails, either
     * update the fast path to do the same as the changed method, or remove the fast path.
     */

    private static final String PUT_FAST_PATH =
            "ScriptableObject.putProperty(Scriptable, String, Object, Context)"
                    + " bypasses this method for NativeObject";

    /** The fast path finds an own property without calling NativeObject.has(). */
    @ArchTest
    public static void nativeObjectDoesNotOverrideHas(JavaClasses classes) {
        noMethods()
                .that()
                .haveName("has")
                .and()
                .haveRawParameterTypes(String.class, Scriptable.class)
                .should()
                .beDeclaredIn(NativeObject.class)
                .because(PUT_FAST_PATH)
                .check(classes);
    }

    /** The fast path does not call NativeObject.put(). */
    @ArchTest
    public static void nativeObjectDoesNotOverridePut(JavaClasses classes) {
        noMethods()
                .that()
                .haveName("put")
                .and()
                .haveRawParameterTypes(String.class, Scriptable.class, Object.class)
                .should()
                .beDeclaredIn(NativeObject.class)
                .because(PUT_FAST_PATH)
                .check(classes);
    }

    /** The fast path calls putImpl() instead of NativeObject.putOwnProperty(). */
    @ArchTest
    public static void nativeObjectDoesNotOverridePutOwnProperty(JavaClasses classes) {
        noMethods()
                .that()
                .haveName("putOwnProperty")
                .and()
                .haveRawParameterTypes(String.class, Scriptable.class, Object.class, boolean.class)
                .should()
                .beDeclaredIn(NativeObject.class)
                .because(PUT_FAST_PATH)
                .check(classes);
    }

    /**
     * The fast path finds an own property with getMap().query(name, 0) instead of has(name, start),
     * so ScriptableObject.has() must stay a plain slot lookup.
     *
     * <p>ScriptableObject inherits has() from SlotMapOwner; the method checked here is the bridge
     * the compiler generates for Scriptable.has(), which only delegates to SlotMapOwner.has(). If
     * ScriptableObject gets its own has(), this test checks that one instead.
     */
    @ArchTest
    public static void scriptableObjectHasOnlyDelegates(JavaClasses classes) {
        methods()
                .that()
                .areDeclaredIn(ScriptableObject.class)
                .and()
                .haveName("has")
                .and()
                .haveRawParameterTypes(String.class, Scriptable.class)
                .should(onlyAccess("SlotMapOwner.has"))
                .because(PUT_FAST_PATH)
                .check(classes);
    }

    /** SlotMapOwner.has(), used by ScriptableObject.has(), only queries the slot map. */
    @ArchTest
    public static void slotMapOwnerHasOnlyQueriesTheSlotMap(JavaClasses classes) {
        methods()
                .that()
                .areDeclaredIn(SlotMapOwner.class)
                .and()
                .haveName("has")
                .and()
                .haveRawParameterTypes(String.class, PropHolder.class)
                .should(onlyAccess("SlotMapOwner.getMap", "SlotMap.query"))
                .because(PUT_FAST_PATH)
                .check(classes);
    }

    /**
     * The fast path skips ScriptableObject.put(): it must do nothing but get the strict flag, call
     * putOwnProperty() and, if the property was not set, put it on start.
     */
    @ArchTest
    public static void scriptableObjectPutOnlyDelegates(JavaClasses classes) {
        methods()
                .that()
                .areDeclaredIn(ScriptableObject.class)
                .and()
                .haveName("put")
                .and()
                .haveRawParameterTypes(String.class, Scriptable.class, Object.class)
                .should(
                        onlyAccess(
                                "Context.isCurrentContextStrict",
                                "ScriptableObject.putOwnProperty",
                                "Kit.codeBug",
                                "Scriptable.put"))
                .because(PUT_FAST_PATH)
                .check(classes);
    }

    /** The fast path calls putImpl() instead of ScriptableObject.putOwnProperty(). */
    @ArchTest
    public static void scriptableObjectPutOwnPropertyOnlyCallsPutImpl(JavaClasses classes) {
        methods()
                .that()
                .areDeclaredIn(ScriptableObject.class)
                .and()
                .haveName("putOwnProperty")
                .and()
                .haveRawParameterTypes(String.class, Scriptable.class, Object.class, boolean.class)
                .should(onlyAccess("ScriptableObject.putImpl"))
                .because(PUT_FAST_PATH)
                .check(classes);
    }

    /**
     * The method accesses (calls, field reads and writes) nothing but the given targets, each
     * written as SimpleClassName.memberName.
     */
    private static ArchCondition<JavaMethod> onlyAccess(String... allowedTargets) {
        List<String> allowed = Arrays.asList(allowedTargets);
        return new ArchCondition<>("only access " + allowed) {
            @Override
            public void check(JavaMethod method, ConditionEvents events) {
                for (JavaAccess<?> access : method.getAccessesFromSelf()) {
                    AccessTarget target = access.getTarget();
                    String name = target.getOwner().getSimpleName() + "." + target.getName();
                    if (!allowed.contains(name)) {
                        events.add(
                                SimpleConditionEvent.violated(
                                        method, access.getDescription() + " is not expected"));
                    }
                }
            }
        };
    }
}
