/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/. */

package org.mozilla.javascript;

import static org.mozilla.javascript.ClassDescriptor.Builder.value;
import static org.mozilla.javascript.ClassDescriptor.Destination.CTOR;
import static org.mozilla.javascript.ClassDescriptor.Destination.PROTO;

import java.util.ArrayList;
import java.util.function.Consumer;
import org.mozilla.javascript.TopLevel.NativeErrors;

public class NativePromise extends ScriptableObject {

    public enum State {
        PENDING,
        FULFILLED,
        REJECTED
    }

    enum ReactionType {
        FULFILL,
        REJECT
    }

    private static final ClassDescriptor DESCRIPTOR;

    static {
        DESCRIPTOR =
                new ClassDescriptor.Builder(
                                "Promise",
                                1,
                                ClassDescriptor.typeError(),
                                NativePromise::constructor)
                        .withMethod(CTOR, "resolve", 1, NativePromise::resolve)
                        .withMethod(CTOR, "reject", 1, NativePromise::reject)
                        .withMethod(CTOR, "all", 1, NativePromise::all)
                        .withMethod(CTOR, "allSettled", 1, NativePromise::allSettled)
                        .withMethod(CTOR, "race", 1, NativePromise::race)
                        .withMethod(CTOR, "any", 1, NativePromise::any)
                        .withMethod(CTOR, "withResolvers", 0, NativePromise::withResolvers)
                        .withMethod(CTOR, "try", 1, NativePromise::promiseTry)
                        .withMethod(PROTO, "then", 2, NativePromise::doThen)
                        .withMethod(PROTO, "catch", 1, NativePromise::doCatch)
                        .withMethod(PROTO, "finally", 1, NativePromise::doFinally)
                        .withProp(
                                PROTO,
                                SymbolKey.TO_STRING_TAG,
                                value("Promise", DONTENUM | READONLY))
                        .withProp(CTOR, SymbolKey.SPECIES, ScriptRuntimeES6::symbolSpecies)
                        .build();
    }

    private State state = State.PENDING;
    private Object result = null;
    private boolean handled = false;
    // True once settlement has begun, including while a thenable is being adopted
    private boolean settling = false;

    private ArrayList<ReactionCall> fulfillReactions = new ArrayList<>();
    private ArrayList<ReactionCall> rejectReactions = new ArrayList<>();

    public static Object init(Context cx, VarScope scope, boolean sealed) {
        return DESCRIPTOR.buildConstructor(cx, scope, new NativeObject(), sealed);
    }

    private static Scriptable constructor(
            Context cx, JSFunction f, Object nt, VarScope s, Object thisObj, Object[] args) {
        if (args.length < 1 || !(args[0] instanceof Callable)) {
            throw ScriptRuntime.typeErrorById("msg.function.expected");
        }
        Callable executor = (Callable) args[0];
        NativePromise promise = new NativePromise();
        ResolvingFunctions resolving = new ResolvingFunctions(f.getDeclarationScope(), promise);

        thisObj = Undefined.SCRIPTABLE_UNDEFINED;
        if (!cx.isStrictMode()) {
            TopLevel tcs = cx.topCallScope;
            if (tcs != null) {
                thisObj = tcs.getGlobalThis();
            }
        }

        var thisArg = (Scriptable) thisObj;

        try {
            executor.call(cx, s, thisArg, new Object[] {resolving.resolve, resolving.reject});
        } catch (RhinoException re) {
            resolving.reject.call(
                    cx, s, thisArg, new Object[] {getErrorObject(cx, f.getDeclarationScope(), re)});
        }

        ScriptRuntime.setBuiltinProtoAndParent(promise, f, nt, s, TopLevel.Builtins.Promise);
        return promise;
    }

    /**
     * Create a new, uninitialized promise that will be owned by the Java method that created it.
     * The caller will be responsible for resolving or rejecting the promise as appropriate. The
     * resulting object is a valid JavaScript object with a proper prototype.
     */
    public static NativePromise create(VarScope s) {
        var p = new NativePromise();
        ScriptRuntime.setBuiltinProtoAndParent(p, s, TopLevel.Builtins.Promise);
        return p;
    }

    /**
     * Settle the promise with "value", following the same rules as the "resolve" method passed from
     * the constructor in JavaScript: resolving with the promise itself rejects it with a TypeError,
     * and resolving with a thenable adopts the thenable's state.
     *
     * @throws IllegalStateException if the promise has already been settled, or a settlement is
     *     already in progress
     */
    public void resolve(Context cx, VarScope s, Object value) {
        if (state != State.PENDING || settling) {
            throw new IllegalStateException("Promise already resolved");
        }
        resolveWith(cx, s, value);
    }

    /**
     * Reject the promise with "value". This is the same as calling the "reject" method passed from
     * the constructor in JavaScript.
     *
     * @throws IllegalStateException if the promise has already been settled, or a settlement is
     *     already in progress
     */
    public void reject(Context cx, VarScope s, Object value) {
        if (state != State.PENDING || settling) {
            throw new IllegalStateException("Promise already resolved");
        }
        rejectPromise(cx, s, value);
    }

    /**
     * Call the callback when the promise is fulfilled. If the promise has already been fulfilled,
     * call it right away. The callback will be executed on the microtask queue.
     */
    public void onFulfill(Context cx, Consumer<Object> cb) {
        switch (state) {
            case PENDING:
                fulfillReactions.add((lcx, ls, r) -> cb.accept(r));
                break;
            case FULFILLED:
                cx.enqueueMicrotask(() -> cb.accept(result));
                break;
            case REJECTED:
                break;
        }
    }

    /**
     * Call the callback when the promise is rejected. If the promise has already been rejected,
     * call it right away. The callback will be executed on the microtask queue. Registering a
     * callback marks a rejected promise as handled.
     */
    public void onReject(Context cx, Consumer<Object> cb) {
        switch (state) {
            case PENDING:
                rejectReactions.add((lcx, ls, r) -> cb.accept(r));
                break;
            case FULFILLED:
                break;
            case REJECTED:
                markHandled(cx);
                cx.enqueueMicrotask(() -> cb.accept(result));
                break;
        }
    }

    /**
     * Call the callback when the promise is fulfilled or rejected. If the promise has already been
     * settled, call it right away. The callback will be executed on the microtask queue.
     * Registering a callback marks a rejected promise as handled.
     */
    public void onResolution(Context cx, Consumer<Object> cb) {
        switch (state) {
            case PENDING:
                rejectReactions.add((lcx, ls, r) -> cb.accept(r));
                fulfillReactions.add((lcx, ls, r) -> cb.accept(r));
                break;
            case FULFILLED:
                cx.enqueueMicrotask(() -> cb.accept(result));
                break;
            case REJECTED:
                markHandled(cx);
                cx.enqueueMicrotask(() -> cb.accept(result));
                break;
        }
    }

    @Override
    public String getClassName() {
        return "Promise";
    }

    public State getState() {
        return state;
    }

    public Object getResult() {
        return result;
    }

    public boolean isHandled() {
        return handled;
    }

    // Promise.resolve
    private static Object resolve(
            Context cx, JSFunction f, Object nt, VarScope s, Object thisObj, Object[] args) {
        if (!ScriptRuntime.isObject(thisObj)) {
            throw ScriptRuntime.typeErrorById("msg.arg.not.object", ScriptRuntime.typeof(thisObj));
        }
        Object arg = (args.length > 0 ? args[0] : Undefined.instance);
        return resolveInternal(cx, s, thisObj, arg);
    }

    // PromiseResolve abstract operation
    private static Object resolveInternal(
            Context cx, VarScope scope, Object constructor, Object arg) {
        if (arg instanceof NativePromise) {
            Object argConstructor = ScriptRuntime.getObjectProp(arg, "constructor", cx, scope);
            if (argConstructor == constructor) {
                return arg;
            }
        }
        Capability cap = new Capability(cx, scope, constructor);
        cap.resolve.call(cx, scope, Undefined.SCRIPTABLE_UNDEFINED, new Object[] {arg});
        return cap.promise;
    }

    // Promise.reject
    private static Object reject(
            Context cx, JSFunction f, Object nt, VarScope s, Object thisObj, Object[] args) {
        if (!ScriptRuntime.isObject(thisObj)) {
            throw ScriptRuntime.typeErrorById("msg.arg.not.object", ScriptRuntime.typeof(thisObj));
        }
        Object arg = (args.length > 0 ? args[0] : Undefined.instance);
        Capability cap = new Capability(cx, f.getDeclarationScope(), thisObj);
        cap.reject.call(
                cx, f.getDeclarationScope(), Undefined.SCRIPTABLE_UNDEFINED, new Object[] {arg});
        return cap.promise;
    }

    private static Object doAll(
            Context cx, VarScope scope, Object thisObj, Object[] args, boolean failFast) {
        Capability cap = new Capability(cx, scope, thisObj);
        Object arg = (args.length > 0 ? args[0] : Undefined.instance);

        IteratorLikeIterable iterable;
        try {
            Object maybeIterable = ScriptRuntime.callIterator(arg, cx, scope);
            iterable = new IteratorLikeIterable(cx, scope, maybeIterable);
        } catch (RhinoException re) {
            cap.reject.call(
                    cx,
                    scope,
                    Undefined.SCRIPTABLE_UNDEFINED,
                    new Object[] {getErrorObject(cx, scope, re)});
            return cap.promise;
        }

        IteratorLikeIterable.Itr iterator = iterable.iterator();
        try {
            PromiseAllResolver resolver =
                    new PromiseAllResolver(iterator, (Scriptable) thisObj, cap, failFast);
            try {
                return resolver.resolve(cx, scope);
            } catch (RuntimeException | Error e) {
                closeAfterError(iterable, iterator, e);
                throw e;
            }
        } catch (RhinoException re) {
            cap.reject.call(
                    cx,
                    scope,
                    Undefined.SCRIPTABLE_UNDEFINED,
                    new Object[] {getErrorObject(cx, scope, re)});
            return cap.promise;
        }
    }

    /**
     * Close the iterator after an error, as IteratorClose does: an error from closing it is not
     * thrown instead of the original one. This is done for every exception and error, as the
     * finally block it replaces did, so that a stack overflow still closes the iterator.
     */
    private static void closeAfterError(
            IteratorLikeIterable iterable, IteratorLikeIterable.Itr iterator, Throwable error) {
        if (!iterator.isDone()) {
            try {
                iterable.close();
            } catch (RuntimeException | Error closeError) {
                error.addSuppressed(closeError);
            }
        }
    }

    // Promise.all
    private static Object all(
            Context cx, JSFunction f, Object nt, VarScope s, Object thisObj, Object[] args) {
        return doAll(cx, f.getDeclarationScope(), thisObj, args, true);
    }

    // Promise.allSettled
    private static Object allSettled(
            Context cx, JSFunction f, Object nt, VarScope s, Object thisObj, Object[] args) {
        return doAll(cx, f.getDeclarationScope(), thisObj, args, false);
    }

    // Promise.race
    private static Object race(
            Context cx, JSFunction f, Object nt, VarScope s, Object thisObj, Object[] args) {
        var fscope = f.getDeclarationScope();
        Capability cap = new Capability(cx, fscope, thisObj);
        Object arg = (args.length > 0 ? args[0] : Undefined.instance);

        IteratorLikeIterable iterable;
        try {
            Object maybeIterable = ScriptRuntime.callIterator(arg, cx, f.getDeclarationScope());
            iterable = new IteratorLikeIterable(cx, fscope, maybeIterable);
        } catch (RhinoException re) {
            cap.reject.call(
                    cx,
                    fscope,
                    Undefined.SCRIPTABLE_UNDEFINED,
                    new Object[] {getErrorObject(cx, fscope, re)});
            return cap.promise;
        }

        IteratorLikeIterable.Itr iterator = iterable.iterator();
        try {
            try {
                return performRace(cx, fscope, iterator, thisObj, cap);
            } catch (RuntimeException | Error e) {
                closeAfterError(iterable, iterator, e);
                throw e;
            }
        } catch (RhinoException re) {
            cap.reject.call(
                    cx,
                    fscope,
                    Undefined.SCRIPTABLE_UNDEFINED,
                    new Object[] {getErrorObject(cx, fscope, re)});
            return cap.promise;
        }
    }

    private static Object performRace(
            Context cx,
            VarScope scope,
            IteratorLikeIterable.Itr iterator,
            Object thisObj,
            Capability cap) {
        var resolve = ScriptRuntime.getPropAndThis(thisObj, "resolve", cx, scope);

        // Manually iterate for exception handling purposes
        while (true) {
            boolean hasNext;
            Object nextVal = Undefined.instance;
            boolean nextOk = false;
            try {
                hasNext = iterator.hasNext();
                if (hasNext) {
                    nextVal = iterator.next();
                }
                nextOk = true;
            } finally {
                if (!nextOk) {
                    iterator.setDone(true);
                }
            }

            if (!hasNext) {
                return cap.promise;
            }

            // Call "resolve" to get the next promise in the chain
            Object nextPromise = resolve.call(cx, scope, new Object[] {nextVal});

            // And then call "then" on it.
            // Logic in the resolution function ensures we don't deliver duplicate results
            var thenFunc = ScriptRuntime.getPropAndThis(nextPromise, "then", cx, scope);
            thenFunc.call(cx, scope, new Object[] {cap.resolve, cap.reject});
        }
    }

    private static Object any(
            Context cx, JSFunction f, Object nt, VarScope s, Object thisObj, Object[] args) {
        var fscope = f.getDeclarationScope();
        Capability cap = new Capability(cx, fscope, thisObj);
        Object arg = (args.length > 0 ? args[0] : Undefined.instance);

        IteratorLikeIterable iterable;
        try {
            Object maybeIterable = ScriptRuntime.callIterator(arg, cx, fscope);
            iterable = new IteratorLikeIterable(cx, fscope, maybeIterable);
        } catch (RhinoException re) {
            cap.reject.call(
                    cx,
                    fscope,
                    Undefined.SCRIPTABLE_UNDEFINED,
                    new Object[] {getErrorObject(cx, fscope, re)});
            return cap.promise;
        }

        IteratorLikeIterable.Itr iterator = iterable.iterator();
        try {
            PromiseAnyRejector rejector =
                    new PromiseAnyRejector(iterator, (Scriptable) thisObj, cap);
            try {
                return rejector.reject(cx, fscope);
            } catch (RuntimeException | Error e) {
                closeAfterError(iterable, iterator, e);
                throw e;
            }
        } catch (RhinoException re) {
            cap.reject.call(
                    cx,
                    fscope,
                    Undefined.SCRIPTABLE_UNDEFINED,
                    new Object[] {getErrorObject(cx, fscope, re)});
            return cap.promise;
        }
    }

    // Promise.withResolvers
    private static Object withResolvers(
            Context cx, JSFunction f, Object nt, VarScope s, Object thisObj, Object[] args) {
        var fscope = f.getDeclarationScope();
        if (!ScriptRuntime.isObject(thisObj)) {
            throw ScriptRuntime.typeErrorById("msg.arg.not.object", ScriptRuntime.typeof(thisObj));
        }

        // Create a capability which properly constructs a promise with resolve/reject functions
        Capability cap = new Capability(cx, fscope, thisObj);

        // Create the result object with promise, resolve, and reject properties
        Scriptable result = cx.newObject(fscope);
        result.put("promise", result, cap.promise);
        result.put("resolve", result, cap.resolve);
        result.put("reject", result, cap.reject);

        return result;
    }

    // Promise.try
    private static Object promiseTry(
            Context cx, JSFunction f, Object nt, VarScope s, Object thisObj, Object[] args) {
        var fscope = f.getDeclarationScope();
        if (!ScriptRuntime.isObject(thisObj)) {
            throw ScriptRuntime.typeErrorById("msg.arg.not.object", ScriptRuntime.typeof(thisObj));
        }

        if (args.length < 1 || !(args[0] instanceof Callable)) {
            throw ScriptRuntime.typeErrorById("msg.function.expected");
        }

        Callable func = (Callable) args[0];

        // Create a new promise capability using the constructor
        Capability cap = new Capability(cx, fscope, thisObj);

        // Prepare the arguments to pass to the function (all args after the function)
        Object[] funcArgs = new Object[args.length - 1];
        System.arraycopy(args, 1, funcArgs, 0, funcArgs.length);

        try {
            // Call the function synchronously
            Object result = func.call(cx, fscope, Undefined.SCRIPTABLE_UNDEFINED, funcArgs);

            // Resolve the promise with the result
            cap.resolve.call(cx, fscope, Undefined.SCRIPTABLE_UNDEFINED, new Object[] {result});
        } catch (RhinoException re) {
            // If the function throws, reject the promise with the error
            cap.reject.call(
                    cx,
                    fscope,
                    Undefined.SCRIPTABLE_UNDEFINED,
                    new Object[] {getErrorObject(cx, fscope, re)});
        }

        return cap.promise;
    }

    // Promise.prototype.then
    private Object then(Context cx, VarScope scope, Object[] args) {
        Constructable constructable =
                AbstractEcmaObjectOperations.speciesConstructor(
                        cx,
                        this,
                        TopLevel.getBuiltinCtor(
                                cx,
                                ScriptableObject.getTopLevelScope(scope),
                                TopLevel.Builtins.Promise));
        Capability capability = new Capability(cx, scope, constructable);

        Callable onFulfilled = null;
        if (args.length >= 1 && args[0] instanceof Callable) {
            onFulfilled = (Callable) args[0];
        }
        Callable onRejected = null;
        if (args.length >= 2 && args[1] instanceof Callable) {
            onRejected = (Callable) args[1];
        }

        Reaction fulfillReaction = new Reaction(capability, ReactionType.FULFILL, onFulfilled);
        Reaction rejectReaction = new Reaction(capability, ReactionType.REJECT, onRejected);

        if (state == State.PENDING) {
            fulfillReactions.add(fulfillReaction);
            rejectReactions.add(rejectReaction);
        } else if (state == State.FULFILLED) {
            cx.enqueueMicrotask(() -> fulfillReaction.invoke(cx, scope, result));
        } else {
            assert (state == State.REJECTED);
            markHandled(cx);
            cx.enqueueMicrotask(() -> rejectReaction.invoke(cx, scope, result));
        }
        return capability.promise;
    }

    private void markHandled(Context cx) {
        if (!handled) {
            cx.getUnhandledPromiseTracker().promiseHandled(this);
            handled = true;
        }
    }

    private static Object doThen(
            Context cx, JSFunction f, Object nt, VarScope s, Object thisObj, Object[] args) {
        NativePromise self = LambdaConstructor.convertThisObject(thisObj, NativePromise.class);
        return self.then(cx, f.getDeclarationScope(), args);
    }

    // Promise.prototype.catch
    private static Object doCatch(
            Context cx, JSFunction f, Object nt, VarScope s, Object thisObj, Object[] args) {
        var fscope = f.getDeclarationScope();
        Object arg = (args.length > 0 ? args[0] : Undefined.instance);
        Scriptable coercedThis = ScriptRuntime.toObject(cx, fscope, thisObj);
        // No guarantee that the caller didn't change the prototype of "then"!
        var thenFunc = ScriptRuntime.getPropAndThis(coercedThis, "then", cx, fscope);
        return thenFunc.call(cx, fscope, new Object[] {Undefined.instance, arg});
    }

    // Promise.prototype.finally
    private static Object doFinally(
            Context cx, JSFunction f, Object nt, VarScope s, Object thisObj, Object[] args) {
        var fscope = f.getDeclarationScope();
        if (!ScriptRuntime.isObject(thisObj)) {
            throw ScriptRuntime.typeErrorById("msg.arg.not.object", ScriptRuntime.typeof(thisObj));
        }
        Object onFinally = args.length > 0 ? args[0] : Undefined.SCRIPTABLE_UNDEFINED;
        Object thenFinally = onFinally;
        Object catchFinally = onFinally;
        var ctor =
                TopLevel.getBuiltinCtor(
                        cx, ScriptableObject.getTopLevelScope(fscope), TopLevel.Builtins.Promise);
        Constructable constructor =
                AbstractEcmaObjectOperations.speciesConstructor(cx, (Scriptable) thisObj, ctor);
        if (onFinally instanceof Callable) {
            Callable callableOnFinally = (Callable) thenFinally;
            thenFinally = makeThenFinally(fscope, constructor, callableOnFinally);
            catchFinally = makeCatchFinally(fscope, constructor, callableOnFinally);
        }
        var thenFunc = ScriptRuntime.getPropAndThis(thisObj, "then", cx, fscope);
        return thenFunc.call(cx, fscope, new Object[] {thenFinally, catchFinally});
    }

    // Abstract "Then Finally Function"
    private static Callable makeThenFinally(
            VarScope scope, Object constructor, Callable onFinally) {
        return new LambdaFunction(
                scope,
                1,
                (Context cx, VarScope ls, Object thisObj, Object[] args) -> {
                    Object value = args.length > 0 ? args[0] : Undefined.instance;
                    LambdaFunction valueThunk =
                            new LambdaFunction(
                                    scope,
                                    0,
                                    (Context vc, VarScope vs, Object vt, Object[] va) -> value);
                    Object result =
                            onFinally.call(
                                    cx,
                                    ls,
                                    Undefined.SCRIPTABLE_UNDEFINED,
                                    ScriptRuntime.emptyArgs);
                    Object promise = resolveInternal(cx, scope, constructor, result);
                    var thenFunc = ScriptRuntime.getPropAndThis(promise, "then", cx, scope);
                    return thenFunc.call(cx, scope, new Object[] {valueThunk});
                });
    }

    // Abstract "Catch Finally Thrower"
    private static Callable makeCatchFinally(
            VarScope scope, Object constructor, Callable onFinally) {
        return new LambdaFunction(
                scope,
                1,
                (Context cx, VarScope ls, Object thisObj, Object[] args) -> {
                    Object reason = args.length > 0 ? args[0] : Undefined.instance;
                    LambdaFunction reasonThrower =
                            new LambdaFunction(
                                    scope,
                                    0,
                                    (Context vc, VarScope vs, Object vt, Object[] va) -> {
                                        throw new JavaScriptException(reason, null, 0);
                                    });
                    Object result =
                            onFinally.call(
                                    cx,
                                    ls,
                                    Undefined.SCRIPTABLE_UNDEFINED,
                                    ScriptRuntime.emptyArgs);
                    Object promise = resolveInternal(cx, scope, constructor, result);
                    var thenFunc = ScriptRuntime.getPropAndThis(promise, "then", cx, scope);
                    return thenFunc.call(cx, scope, new Object[] {reasonThrower});
                });
    }

    // Implementation of the "PromiseResolve" abstract operation for this promise.
    // Resolving with the promise itself rejects it with a TypeError, resolving with a
    // thenable adopts the thenable's state, and anything else fulfills the promise.
    // If a thenable is being adopted, the promise remains pending until the adoption
    // completes.
    private Object resolveWith(Context cx, VarScope scope, Object resolution) {
        settling = true;
        if (resolution == this) {
            Object err =
                    ScriptRuntime.newNativeError(
                            cx,
                            scope,
                            NativeErrors.TypeError,
                            new Object[] {"No promise self-resolution"});
            return rejectPromise(cx, scope, err);
        }

        if (!ScriptRuntime.isObject(resolution)) {
            return fulfillPromise(cx, scope, resolution);
        }

        Scriptable sresolution = ScriptableObject.ensureScriptable(resolution);
        Object thenObj = ScriptableObject.getProperty(sresolution, "then");
        if (!(thenObj instanceof Callable)) {
            return fulfillPromise(cx, scope, resolution);
        }

        cx.enqueueMicrotask(() -> callThenable(cx, scope, resolution, (Callable) thenObj));
        return Undefined.instance;
    }

    // Abstract operation to fulfill a promise
    private Object fulfillPromise(Context cx, VarScope scope, Object value) {
        assert (state == State.PENDING);
        result = value;
        ArrayList<ReactionCall> reactions = fulfillReactions;
        fulfillReactions = new ArrayList<>();
        if (!rejectReactions.isEmpty()) {
            rejectReactions = new ArrayList<>();
        }
        state = State.FULFILLED;
        for (ReactionCall r : reactions) {
            cx.enqueueMicrotask(() -> r.invoke(cx, scope, value));
        }
        return Undefined.instance;
    }

    // Abstract operation to reject a promise.
    private Object rejectPromise(Context cx, VarScope scope, Object reason) {
        assert (state == State.PENDING);
        settling = true;
        result = reason;
        ArrayList<ReactionCall> reactions = rejectReactions;
        rejectReactions = new ArrayList<>();
        if (!fulfillReactions.isEmpty()) {
            fulfillReactions = new ArrayList<>();
        }
        state = State.REJECTED;
        cx.getUnhandledPromiseTracker().promiseRejected(this);
        for (ReactionCall r : reactions) {
            cx.enqueueMicrotask(() -> r.invoke(cx, scope, reason));
        }
        if (!reactions.isEmpty()) {
            markHandled(cx);
        }
        return Undefined.instance;
    }

    // Promise Resolve Thenable Job.
    // This gets called by the "resolving func" as a microtask.
    private void callThenable(Context cx, VarScope scope, Object resolution, Callable thenFunc) {
        ResolvingFunctions resolving = new ResolvingFunctions(scope, this);
        Scriptable thisObj =
                (resolution instanceof Scriptable
                        ? (Scriptable) resolution
                        : Undefined.SCRIPTABLE_UNDEFINED);
        try {
            thenFunc.call(cx, scope, thisObj, new Object[] {resolving.resolve, resolving.reject});
        } catch (RhinoException re) {
            resolving.reject.call(
                    cx,
                    scope,
                    Undefined.SCRIPTABLE_UNDEFINED,
                    new Object[] {getErrorObject(cx, scope, re)});
        }
    }

    private static Object getErrorObject(Context cx, VarScope scope, RhinoException re) {
        if (re instanceof JavaScriptException) {
            return ((JavaScriptException) re).getValue();
        }

        TopLevel.NativeErrors constructor = NativeErrors.Error;
        if (re instanceof EcmaError) {
            EcmaError ee = (EcmaError) re;
            switch (ee.getName()) {
                case "EvalError":
                    constructor = NativeErrors.EvalError;
                    break;
                case "RangeError":
                    constructor = NativeErrors.RangeError;
                    break;
                case "ReferenceError":
                    constructor = NativeErrors.ReferenceError;
                    break;
                case "SyntaxError":
                    constructor = NativeErrors.SyntaxError;
                    break;
                case "TypeError":
                    constructor = NativeErrors.TypeError;
                    break;
                case "URIError":
                    constructor = NativeErrors.URIError;
                    break;
                case "InternalError":
                    constructor = NativeErrors.InternalError;
                    break;
                case "JavaException":
                    constructor = NativeErrors.JavaException;
                    break;
                default:
                    break;
            }
        }
        return ScriptRuntime.newNativeError(cx, scope, constructor, new Object[] {re.getMessage()});
    }

    // Output of "CreateResolvingFunctions." Carries with it an "alreadyResolved" state,
    // so we make it a separate object. This actually fires resolution functions on
    // the passed callbacks.
    private static class ResolvingFunctions {
        private boolean alreadyResolved = false;
        private final NativePromise promise;
        final LambdaFunction resolve;
        final LambdaFunction reject;

        ResolvingFunctions(VarScope topScope, NativePromise promise) {
            this.promise = promise;
            resolve = new LambdaFunction(topScope, 1, this::resolve);
            reject = new LambdaFunction(topScope, 1, this::reject);
        }

        private Object resolve(Context cx, VarScope s, Object to, Object[] args) {
            if (alreadyResolved || promise.state != State.PENDING) {
                return Undefined.instance;
            }
            alreadyResolved = true;
            return promise.resolveWith(cx, s, (args.length > 0 ? args[0] : Undefined.instance));
        }

        private Object reject(Context cx, VarScope s, Object to, Object[] args) {
            if (alreadyResolved || promise.state != State.PENDING) {
                return Undefined.instance;
            }
            alreadyResolved = true;
            return promise.rejectPromise(cx, s, (args.length > 0 ? args[0] : Undefined.instance));
        }
    }

    interface ReactionCall {
        void invoke(Context cx, VarScope scope, Object arg);
    }

    // "Promise Reaction" record. This is an input to the microtask.
    private static class Reaction implements ReactionCall {
        Capability capability;
        ReactionType reaction = ReactionType.REJECT;
        Callable handler;

        Reaction(Capability cap, ReactionType type, Callable handler) {
            this.capability = cap;
            this.reaction = type;
            this.handler = handler;
        }

        // Implementation of NewPromiseReactionJob
        @Override
        public void invoke(Context cx, VarScope scope, Object arg) {
            try {
                Object result = null;
                if (handler == null) {
                    switch (reaction) {
                        case FULFILL:
                            result = arg;
                            break;
                        case REJECT:
                            capability.reject.call(
                                    cx, scope, Undefined.SCRIPTABLE_UNDEFINED, new Object[] {arg});
                            return;
                    }
                } else {
                    result =
                            handler.call(
                                    cx, scope, Undefined.SCRIPTABLE_UNDEFINED, new Object[] {arg});
                }
                capability.resolve.call(
                        cx, scope, Undefined.SCRIPTABLE_UNDEFINED, new Object[] {result});

            } catch (RhinoException re) {
                capability.reject.call(
                        cx,
                        scope,
                        Undefined.SCRIPTABLE_UNDEFINED,
                        new Object[] {getErrorObject(cx, scope, re)});
            }
        }
    }

    // "Promise Capability Record"
    // This abstracts a promise from the specific native implementation by keeping track
    // of the "resolve" and "reject" functions.
    private static class Capability {
        Object promise;
        private Object rawResolve = Undefined.instance;
        Callable resolve;
        private Object rawReject = Undefined.instance;
        Callable reject;

        // Given an object that represents a constructor function, execute it as if it
        // meets the "Promise" constructor pattern, which takes a function that will
        // be called with "resolve" and "reject" functions.
        Capability(Context topCx, VarScope topScope, Object pc) {
            if (!(pc instanceof Constructable)) {
                throw ScriptRuntime.typeErrorById("msg.constructor.expected");
            }
            LambdaFunction executorFunc = new LambdaFunction(topScope, 2, this::executor);

            promise = ((Constructable) pc).construct(topCx, topScope, new Object[] {executorFunc});

            if (!(rawResolve instanceof Callable)) {
                throw ScriptRuntime.typeErrorById("msg.function.expected");
            }
            resolve = (Callable) rawResolve;

            if (!(rawReject instanceof Callable)) {
                throw ScriptRuntime.typeErrorById("msg.function.expected");
            }
            reject = (Callable) rawReject;
        }

        private Object executor(Context cx, VarScope s, Object to, Object[] args) {
            if (!Undefined.isUndefined(rawResolve) || !Undefined.isUndefined(rawReject)) {
                throw ScriptRuntime.typeErrorById("msg.promise.capability.state");
            }
            if (args.length > 0) {
                rawResolve = args[0];
            }
            if (args.length > 1) {
                rawReject = args[1];
            }
            return Undefined.instance;
        }
    }

    // This object keeps track of the state necessary to execute Promise.all
    private static class PromiseAllResolver {
        // Limit the number of promises in Promise.all the same as it is in V8.
        private static final int MAX_PROMISES = 1 << 21;

        final ArrayList<Object> values = new ArrayList<>();
        int remainingElements = 1;

        IteratorLikeIterable.Itr iterator;
        Object thisObj;
        Capability capability;
        boolean failFast;

        PromiseAllResolver(
                IteratorLikeIterable.Itr iter, Object thisObj, Capability cap, boolean failFast) {
            this.iterator = iter;
            this.thisObj = thisObj;
            this.capability = cap;
            this.failFast = failFast;
        }

        Object resolve(Context topCx, VarScope topScope) {
            int index = 0;
            // Do this first because we should catch any exception before
            // invoking the iterator.
            var resolve = ScriptRuntime.getPropAndThis(thisObj, "resolve", topCx, topScope);

            // Iterate manually because we need to catch exceptions in a special way.
            while (true) {
                if (index == MAX_PROMISES) {
                    throw ScriptRuntime.rangeErrorById("msg.promise.all.toobig");
                }
                boolean hasNext;
                Object nextVal = Undefined.instance;
                boolean nextOk = false;
                try {
                    hasNext = iterator.hasNext();
                    if (hasNext) {
                        nextVal = iterator.next();
                    }
                    nextOk = true;
                } finally {
                    if (!nextOk) {
                        iterator.setDone(true);
                    }
                }

                if (!hasNext) {
                    if (--remainingElements == 0) {
                        finalResolution(topCx, topScope);
                    }
                    return capability.promise;
                }

                values.add(Undefined.instance);

                // Call "resolve" to get the next promise in the chain
                Object nextPromise = resolve.call(topCx, topScope, new Object[] {nextVal});

                // Create a resolution func that will stash its result in the right place
                PromiseElementResolver eltResolver = new PromiseElementResolver(index);
                LambdaFunction resolveFunc =
                        new LambdaFunction(
                                topScope,
                                1,
                                (cx, scope, thisObj, args) -> {
                                    Object value = (args.length > 0 ? args[0] : Undefined.instance);
                                    if (!failFast) {
                                        Scriptable elementResult = cx.newObject(scope);
                                        elementResult.put("status", elementResult, "fulfilled");
                                        elementResult.put("value", elementResult, value);
                                        value = elementResult;
                                    }
                                    return eltResolver.resolve(cx, scope, value, this);
                                });

                Callable rejectFunc = capability.reject;
                if (!failFast) {
                    rejectFunc = createResolveSettledRejection(topScope, eltResolver);
                }
                remainingElements++;

                // Call "then" on the promise with the resolution func
                var thenFunc = ScriptRuntime.getPropAndThis(nextPromise, "then", topCx, topScope);
                thenFunc.call(topCx, topScope, new Object[] {resolveFunc, rejectFunc});
                index++;
            }
        }

        private LambdaFunction createResolveSettledRejection(
                VarScope topScope, PromiseElementResolver eltResolver) {
            LambdaFunction resolveSettledRejection =
                    new LambdaFunction(
                            topScope,
                            1,
                            (cx, scope, thisObj, args) -> {
                                Scriptable result = cx.newObject(scope);
                                result.put("status", result, "rejected");
                                result.put(
                                        "reason",
                                        result,
                                        (args.length > 0 ? args[0] : Undefined.instance));
                                return eltResolver.resolve(cx, scope, result, this);
                            });
            resolveSettledRejection.setStandardPropertyAttributes(DONTENUM | READONLY);
            return resolveSettledRejection;
        }

        void finalResolution(Context cx, VarScope scope) {
            Scriptable newArray = cx.newArray(scope, values.toArray());
            capability.resolve.call(
                    cx, scope, Undefined.SCRIPTABLE_UNDEFINED, new Object[] {newArray});
        }
    }

    // This object keeps track of the state necessary to execute Promise.any
    private static class PromiseAnyRejector {
        // Limit the number of promises in Promise.any the same as it is in V8.
        private static final int MAX_PROMISES = 1 << 21;

        final ArrayList<Object> errors = new ArrayList<>();
        int remainingElements = 1;

        IteratorLikeIterable.Itr iterator;
        Scriptable thisObj;
        Capability capability;

        PromiseAnyRejector(IteratorLikeIterable.Itr iter, Scriptable thisObj, Capability cap) {
            this.iterator = iter;
            this.thisObj = thisObj;
            this.capability = cap;
        }

        Object reject(Context topCx, VarScope topScope) {
            int index = 0;
            // Do this first because we should catch any exception before
            // invoking the iterator.
            var resolve = ScriptRuntime.getPropAndThis(thisObj, "resolve", topCx, topScope);

            // Iterate manually because we need to catch exceptions in a special way.
            while (true) {
                if (index == MAX_PROMISES) {
                    throw ScriptRuntime.rangeErrorById("msg.promise.any.toobig");
                }
                boolean hasNext;
                Object nextVal = Undefined.instance;
                boolean nextOk = false;
                try {
                    hasNext = iterator.hasNext();
                    if (hasNext) {
                        nextVal = iterator.next();
                    }
                    nextOk = true;
                } finally {
                    if (!nextOk) {
                        iterator.setDone(true);
                    }
                }

                if (!hasNext) {
                    if (--remainingElements == 0) {
                        Scriptable newArray = topCx.newArray(topScope, errors.toArray());
                        NativeError error =
                                (NativeError)
                                        topCx.newObject(
                                                topScope,
                                                "AggregateError",
                                                new Object[] {newArray});
                        throw new JavaScriptException(error, null, 0);
                    }
                    return capability.promise;
                }

                errors.add(Undefined.instance);

                // Call "resolve" to get the next promise in the chain
                Object nextPromise = resolve.call(topCx, topScope, new Object[] {nextVal});

                // Create a resolution func that will stash its result in the right place
                LambdaFunction rejectFunc = getRejectFunc(topScope, index);
                remainingElements++;

                // Call "then" on the promise with the resolution func
                var thenFunc = ScriptRuntime.getPropAndThis(nextPromise, "then", topCx, topScope);
                thenFunc.call(topCx, topScope, new Object[] {capability.resolve, rejectFunc});
                index++;
            }
        }

        private LambdaFunction getRejectFunc(VarScope topScope, int index) {
            // This needs to be bound to the function because it tracks whether a
            // rejection call is made more than once.
            PromiseElementResolver eltResolver = new PromiseElementResolver(index);
            return new LambdaFunction(
                    topScope,
                    1,
                    (cx, scope, thisObj, args) -> {
                        Object value = (args.length > 0 ? args[0] : Undefined.instance);
                        return eltResolver.reject(cx, scope, value, this);
                    });
        }

        void finalRejection(Context cx, VarScope scope) {
            Scriptable newArray = cx.newArray(scope, errors.toArray());
            NativeError error =
                    (NativeError) cx.newObject(scope, "AggregateError", new Object[] {newArray});
            capability.reject.call(cx, scope, Undefined.SCRIPTABLE_UNDEFINED, new Object[] {error});
        }
    }

    // This object keeps track of the state necessary to resolve one element in Promise.all
    // and Promise.any
    private static class PromiseElementResolver {

        private boolean alreadyCalled = false;
        private final int index;

        PromiseElementResolver(int ix) {
            this.index = ix;
        }

        Object resolve(Context cx, VarScope scope, Object result, PromiseAllResolver resolver) {
            if (alreadyCalled) {
                return Undefined.instance;
            }
            alreadyCalled = true;
            resolver.values.set(index, result);
            if (--resolver.remainingElements == 0) {
                resolver.finalResolution(cx, scope);
            }
            return Undefined.instance;
        }

        Object reject(Context cx, VarScope scope, Object result, PromiseAnyRejector rejector) {
            if (alreadyCalled) {
                return Undefined.instance;
            }
            alreadyCalled = true;
            rejector.errors.set(index, result);
            if (--rejector.remainingElements == 0) {
                rejector.finalRejection(cx, scope);
            }
            return Undefined.instance;
        }
    }
}
