package org.mozilla.javascript.optimizer;

import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import java.lang.invoke.MethodType;
import jdk.dynalink.StandardOperation;
import jdk.dynalink.linker.GuardedInvocation;
import jdk.dynalink.linker.GuardingDynamicLinker;
import jdk.dynalink.linker.LinkRequest;
import jdk.dynalink.linker.LinkerServices;
import jdk.dynalink.linker.support.Guards;
import org.mozilla.javascript.Context;
import org.mozilla.javascript.NameSetCache;
import org.mozilla.javascript.VarScope;

/**
 * This linker optimizes name assignments to scopes and global objects whose slot maps have shared
 * shapes, writing the value directly into the slot map holding the name, or adding the name to the
 * global object using a cached shape transition. An assignment to a name which is not bound has a
 * null receiver, which type based linkers never see, so this linker is not type based.
 */
@SuppressWarnings("AndroidJdkLibsChecker")
class NameSetLinker implements GuardingDynamicLinker {
    private static final MethodHandle TEST_OWN;
    private static final MethodHandle SET_OWN;
    private static final MethodHandle TEST_GLOBAL;
    private static final MethodHandle SET_GLOBAL;
    private static final MethodHandle TEST_ADD;
    private static final MethodHandle ADD;

    static {
        var lookup = MethodHandles.lookup();
        try {
            MethodType test =
                    MethodType.methodType(boolean.class, NameSetCache.class, VarScope.class);
            MethodType set =
                    MethodType.methodType(
                            Object.class,
                            NameSetCache.class,
                            VarScope.class,
                            Object.class,
                            Context.class,
                            VarScope.class);
            TEST_OWN = lookup.findStatic(NameSetCache.class, "testOwn", test);
            SET_OWN = lookup.findStatic(NameSetCache.class, "setOwn", set);
            TEST_GLOBAL = lookup.findStatic(NameSetCache.class, "testGlobal", test);
            SET_GLOBAL = lookup.findStatic(NameSetCache.class, "setGlobal", set);
            TEST_ADD =
                    lookup.findStatic(
                            NameSetCache.class, "testAdd", set.changeReturnType(boolean.class));
            ADD = lookup.findStatic(NameSetCache.class, "add", set);
        } catch (NoSuchMethodException | IllegalAccessException e) {
            throw new ExceptionInInitializerError(e);
        }
    }

    @Override
    public GuardedInvocation getGuardedInvocation(LinkRequest req, LinkerServices svc) {
        if (req.isCallSiteUnstable()) {
            return null;
        }

        ParsedOperation op = new ParsedOperation(req.getCallSiteDescriptor().getOperation());
        if (!op.isNamespace(RhinoNamespace.NAME)) {
            return null;
        }
        boolean strict;
        if (op.isOperation(StandardOperation.SET)) {
            strict = false;
        } else if (op.isOperation(RhinoOperation.SETSTRICT)) {
            strict = true;
        } else {
            return null;
        }

        Object[] args = req.getArguments();
        if (!(args[3] instanceof VarScope)) {
            return null;
        }
        NameSetCache cache =
                NameSetCache.create((VarScope) args[0], (VarScope) args[3], op.getName(), strict);
        if (cache == null) {
            return null;
        }

        MethodHandle test;
        MethodHandle set;
        switch (cache.getKind()) {
            case NameSetCache.OWN:
                test = TEST_OWN;
                set = SET_OWN;
                break;
            case NameSetCache.GLOBAL:
                test = TEST_GLOBAL;
                set = SET_GLOBAL;
                break;
            default:
                test = TEST_ADD;
                set = ADD;
                break;
        }
        MethodType mType = req.getCallSiteDescriptor().getMethodType();
        MethodHandle guard = Guards.asType(MethodHandles.insertArguments(test, 0, cache), mType);
        MethodHandle mh = MethodHandles.insertArguments(set, 0, cache).asType(mType);
        if (DefaultLinker.DEBUG) {
            System.out.println(op + ": cached name assignment of kind " + cache.getKind());
        }
        return new GuardedInvocation(mh, guard);
    }
}
