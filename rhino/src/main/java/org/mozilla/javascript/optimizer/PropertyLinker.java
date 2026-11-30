package org.mozilla.javascript.optimizer;

import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import java.lang.invoke.MethodType;
import jdk.dynalink.StandardNamespace;
import jdk.dynalink.StandardOperation;
import jdk.dynalink.linker.GuardedInvocation;
import jdk.dynalink.linker.LinkRequest;
import jdk.dynalink.linker.LinkerServices;
import jdk.dynalink.linker.TypeBasedGuardingDynamicLinker;
import jdk.dynalink.linker.support.Guards;
import org.mozilla.javascript.Context;
import org.mozilla.javascript.PropertyCache;
import org.mozilla.javascript.ScriptRuntime;
import org.mozilla.javascript.ScriptableObject;
import org.mozilla.javascript.VarScope;

/**
 * This linker optimizes property reads from objects whose slot maps, and whose prototypes' slot
 * maps, have shared shapes. The call site reads the value directly from the slot map holding the
 * property for as long as the object and its prototypes have the same shapes, avoiding hash
 * lookups.
 */
@SuppressWarnings("AndroidJdkLibsChecker")
class PropertyLinker implements TypeBasedGuardingDynamicLinker {
    private static final MethodHandle TEST;
    private static final MethodHandle GET;
    private static final MethodHandle GET_NOWARN;
    private static final MethodHandle GET_WITH_THIS;
    private static final MethodHandle GET_WITH_THIS_OPTIONAL;

    static {
        var lookup = MethodHandles.lookup();
        try {
            TEST =
                    lookup.findStatic(
                            PropertyCache.class,
                            "test",
                            MethodType.methodType(
                                    boolean.class, PropertyCache.class, Object.class));
            MethodType get =
                    MethodType.methodType(
                            Object.class,
                            PropertyCache.class,
                            Object.class,
                            Context.class,
                            VarScope.class);
            GET = lookup.findStatic(PropertyCache.class, "get", get);
            GET_NOWARN = lookup.findStatic(PropertyCache.class, "getNoWarn", get);
            MethodType withThis = get.changeReturnType(ScriptRuntime.LookupResult.class);
            GET_WITH_THIS = lookup.findStatic(PropertyCache.class, "getWithThis", withThis);
            GET_WITH_THIS_OPTIONAL =
                    lookup.findStatic(PropertyCache.class, "getWithThisOptional", withThis);
        } catch (NoSuchMethodException | IllegalAccessException e) {
            throw new ExceptionInInitializerError(e);
        }
    }

    @Override
    public boolean canLinkType(Class<?> type) {
        return ScriptableObject.class.isAssignableFrom(type);
    }

    @Override
    public GuardedInvocation getGuardedInvocation(LinkRequest req, LinkerServices svc) {
        if (req.isCallSiteUnstable()) {
            return null;
        }

        ParsedOperation op = new ParsedOperation(req.getCallSiteDescriptor().getOperation());
        if (!op.isNamespace(StandardNamespace.PROPERTY)) {
            return null;
        }
        MethodHandle read;
        if (op.isOperation(StandardOperation.GET)) {
            read = GET;
        } else if (op.isOperation(RhinoOperation.GETNOWARN)) {
            read = GET_NOWARN;
        } else if (op.isOperation(RhinoOperation.GETWITHTHIS)) {
            read = GET_WITH_THIS;
        } else if (op.isOperation(RhinoOperation.GETWITHTHISOPTIONAL)) {
            read = GET_WITH_THIS_OPTIONAL;
        } else {
            return null;
        }

        PropertyCache cache = PropertyCache.create(req.getReceiver(), op.getName());
        if (cache == null) {
            return null;
        }

        MethodType mType = req.getCallSiteDescriptor().getMethodType();
        MethodHandle guard = Guards.asType(MethodHandles.insertArguments(TEST, 0, cache), mType);
        MethodHandle mh = MethodHandles.insertArguments(read, 0, cache).asType(mType);
        if (DefaultLinker.DEBUG) {
            System.out.println(
                    op + ": cached property at prototype depth " + cache.getPrototypeDepth());
        }
        return new GuardedInvocation(mh, guard);
    }
}
