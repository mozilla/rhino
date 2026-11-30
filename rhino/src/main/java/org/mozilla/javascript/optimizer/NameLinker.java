package org.mozilla.javascript.optimizer;

import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import java.lang.invoke.MethodType;
import jdk.dynalink.StandardOperation;
import jdk.dynalink.linker.GuardedInvocation;
import jdk.dynalink.linker.LinkRequest;
import jdk.dynalink.linker.LinkerServices;
import jdk.dynalink.linker.TypeBasedGuardingDynamicLinker;
import jdk.dynalink.linker.support.Guards;
import org.mozilla.javascript.Context;
import org.mozilla.javascript.NameCache;
import org.mozilla.javascript.ScopeObject;
import org.mozilla.javascript.VarScope;

/**
 * This linker optimizes name lookups in scopes whose slot maps have a shared shape. When the name
 * is found in the scope, the call site reads its value directly from the scope's slot map for as
 * long as the scope has the same shape, avoiding a hash lookup.
 */
@SuppressWarnings("AndroidJdkLibsChecker")
class NameLinker implements TypeBasedGuardingDynamicLinker {
    private static final MethodHandle TEST;
    private static final MethodHandle GET;

    static {
        var lookup = MethodHandles.lookup();
        try {
            TEST =
                    lookup.findStatic(
                            NameCache.class,
                            "test",
                            MethodType.methodType(boolean.class, NameCache.class, VarScope.class));
            GET =
                    lookup.findStatic(
                            NameCache.class,
                            "get",
                            MethodType.methodType(
                                    Object.class, NameCache.class, VarScope.class, Context.class));
        } catch (NoSuchMethodException | IllegalAccessException e) {
            throw new ExceptionInInitializerError(e);
        }
    }

    @Override
    public boolean canLinkType(Class<?> type) {
        return ScopeObject.class.isAssignableFrom(type);
    }

    @Override
    public GuardedInvocation getGuardedInvocation(LinkRequest req, LinkerServices svc) {
        if (req.isCallSiteUnstable()) {
            return null;
        }

        ParsedOperation op = new ParsedOperation(req.getCallSiteDescriptor().getOperation());
        if (!op.isNamespace(RhinoNamespace.NAME) || !op.isOperation(StandardOperation.GET)) {
            return null;
        }

        NameCache cache = NameCache.create((VarScope) req.getReceiver(), op.getName());
        if (cache == null) {
            return null;
        }

        MethodType mType = req.getCallSiteDescriptor().getMethodType();
        MethodHandle guard = Guards.asType(MethodHandles.insertArguments(TEST, 0, cache), mType);
        MethodHandle mh = MethodHandles.insertArguments(GET, 0, cache).asType(mType);
        if (DefaultLinker.DEBUG) {
            System.out.println(op + ": cached name");
        }
        return new GuardedInvocation(mh, guard);
    }
}
