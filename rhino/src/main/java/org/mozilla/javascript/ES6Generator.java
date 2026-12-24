/* -*- Mode: java; tab-width: 8; indent-tabs-mode: nil; c-basic-offset: 4 -*-
 *
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/. */

package org.mozilla.javascript;

import static org.mozilla.javascript.ClassDescriptor.Builder.value;
import static org.mozilla.javascript.ClassDescriptor.Destination.CTOR;
import static org.mozilla.javascript.SymbolKey.Kind.REGULAR;

import java.io.Serial;

public final class ES6Generator extends ScriptableObject {
    @Serial private static final long serialVersionUID = -1617667918827493330L;

    private static final String THROW_METHOD = "throw";

    static final SymbolKey GENERATOR_TAG = new SymbolKey("GeneratorPrototype", REGULAR);

    private static final ClassDescriptor DESCRIPTOR;

    static {
        DESCRIPTOR =
                new ClassDescriptor.Builder(GENERATOR_TAG)
                        .withMethod(CTOR, "next", 1, ES6Generator::js_next)
                        .withMethod(CTOR, "return", 1, ES6Generator::js_return)
                        .withMethod(CTOR, "throw", 1, ES6Generator::js_throw)
                        .withMethod(CTOR, SymbolKey.ITERATOR, 0, ES6Generator::js_iterator)
                        .withProp(
                                CTOR,
                                SymbolKey.TO_STRING_TAG,
                                value("Generator", DONTENUM | READONLY))
                        .build();
    }

    private JSFunction function;
    private Object savedState;
    private String lineSource;
    private int lineNumber;
    private State state = State.SUSPENDED_START;

    /** The iterator of the 'yield*' the generator is suspended at and its 'next' method */
    private Scriptable delegee;

    private ScriptRuntime.LookupResult delegeeNext;

    static ScriptableObject init(Context cx, TopLevel scope, boolean sealed) {

        NativeObject prototype = new NativeObject();
        DESCRIPTOR.populateGlobal(cx, scope, prototype, sealed);

        var iterCtor = (JSFunction) scope.get("Iterator", scope);
        prototype.setPrototype((Scriptable) iterCtor.getPrototypeProperty());

        // Need to access Generator prototype when constructing
        // Generator instances, but don't have a generator constructor
        // to use to find the prototype. Use the "associateValue"
        // approach instead.
        if (scope != null) {
            scope.associateValue(GENERATOR_TAG, prototype);
        }

        return prototype;
    }

    /** Only for constructing the prototype object. */
    private ES6Generator() {}

    public ES6Generator(VarScope scope, JSFunction function, Object savedState) {
        this.function = function;
        this.savedState = savedState;
        // Set parent and prototype properties.
        TopLevel top = ScriptableObject.getTopLevelScope(scope);
        this.setParentScope(top);
        // Per ES6 spec, generator instance's [[Prototype]] should be
        // the generator function's .prototype property.
        Object functionPrototype = ScriptableObject.getProperty(function, "prototype");
        if (functionPrototype instanceof Scriptable) {
            this.setPrototype((Scriptable) functionPrototype);
        } else {
            // If function.prototype is not an Object, use the intrinsic default prototype
            // Ref: Ecma 2026, 10.1.14 GetPrototypeFromConstructor step 4.
            // See test262: language/statements/generators/default-proto.js
            ScriptableObject prototype =
                    (ScriptableObject) ScriptableObject.getTopScopeValue(top, GENERATOR_TAG);
            this.setPrototype(prototype);
        }
    }

    @Override
    public String getClassName() {
        return "Generator";
    }

    private static ES6Generator realThis(Object thisObj) {
        return LambdaConstructor.convertThisObject(thisObj, ES6Generator.class);
    }

    private static Object js_return(
            Context cx, JSFunction f, Object nt, VarScope s, Object thisObj, Object[] args) {
        ES6Generator generator = realThis(thisObj);
        Object value = args.length >= 1 ? args[0] : Undefined.instance;
        return generator.resume(cx, s, NativeGenerator.GENERATOR_CLOSE, value);
    }

    private static Object js_next(
            Context cx, JSFunction f, Object nt, VarScope s, Object thisObj, Object[] args) {
        ES6Generator generator = realThis(thisObj);
        Object value = args.length >= 1 ? args[0] : Undefined.instance;
        return generator.resume(cx, s, NativeGenerator.GENERATOR_SEND, value);
    }

    private static Object js_throw(
            Context cx, JSFunction f, Object nt, VarScope s, Object thisObj, Object[] args) {
        ES6Generator generator = realThis(thisObj);
        Object value = args.length >= 1 ? args[0] : Undefined.instance;
        return generator.resume(cx, s, NativeGenerator.GENERATOR_THROW, value);
    }

    private static Object js_iterator(
            Context cx, JSFunction f, Object nt, VarScope s, Object thisObj, Object[] args) {
        return thisObj;
    }

    /**
     * Resumes the generator with a next (GENERATOR_SEND), throw (GENERATOR_THROW) or return
     * (GENERATOR_CLOSE) and runs it until the next yield or until it is completed.
     */
    private Scriptable resume(Context cx, VarScope scope, int operation, Object value) {
        if (state == State.EXECUTING) {
            throw ScriptRuntime.typeErrorById("msg.generator.executing");
        }
        if (state == State.SUSPENDED_START && operation != NativeGenerator.GENERATOR_SEND) {
            // the body never started
            state = State.COMPLETED;
        }
        if (state == State.COMPLETED) {
            if (operation == NativeGenerator.GENERATOR_THROW) {
                throw new JavaScriptException(value, lineSource, lineNumber);
            }
            return ES6Iterator.makeIteratorResult(
                    cx,
                    scope,
                    Boolean.TRUE,
                    operation == NativeGenerator.GENERATOR_CLOSE ? value : Undefined.instance);
        }

        // Every exception (also a Java one) that is not handled by the generator completes it
        State nextState = State.COMPLETED;
        state = State.EXECUTING;
        try {
            // A 'yield*' whose iterator is done (or fails) continues the body immediately; this has
            // to be a loop, the body may do this any number of times without a real yield.
            while (true) {
                if (delegee != null) {
                    try {
                        Scriptable delegeeResult = resumeDelegee(cx, scope, operation, value);
                        if (delegeeResult != null
                                && !ScriptRuntime.isIteratorDone(cx, delegeeResult)) {
                            nextState = State.SUSPENDED_YIELD;
                            return delegeeResult;
                        }
                        if (delegeeResult != null) {
                            value =
                                    ScriptRuntime.getObjectProp(
                                            delegeeResult, ES6Iterator.VALUE_PROPERTY, cx, scope);
                            if (operation == NativeGenerator.GENERATOR_THROW) {
                                // the iterator handled the exception
                                operation = NativeGenerator.GENERATOR_SEND;
                            }
                        }
                    } catch (RhinoException re) {
                        // Exceptions from the delegee (including missing methods) are thrown
                        // at the 'yield*' and can be handled by the generator.
                        operation = NativeGenerator.GENERATOR_THROW;
                        value = getThrownValue(cx, scope, re);
                    }
                    delegee = null;
                }

                Object result;
                try {
                    result =
                            function.resumeGenerator(
                                    cx,
                                    scope,
                                    operation,
                                    savedState,
                                    operation == NativeGenerator.GENERATOR_CLOSE
                                            ? new NativeGenerator.GeneratorClosedException(value)
                                            : value);
                } catch (NativeGenerator.GeneratorClosedException gce) {
                    return ES6Iterator.makeIteratorResult(cx, scope, Boolean.TRUE, gce.getValue());
                } catch (JavaScriptException jse) {
                    if (jse.getValue() instanceof NativeIterator.StopIteration) {
                        return ES6Iterator.makeIteratorResult(
                                cx,
                                scope,
                                Boolean.TRUE,
                                ((NativeIterator.StopIteration) jse.getValue()).getValue());
                    }
                    throw jse;
                }

                if (!(result instanceof YieldStarResult)) {
                    nextState = State.SUSPENDED_YIELD;
                    return ES6Iterator.makeIteratorResult(cx, scope, Boolean.FALSE, result);
                }

                // This special result tells us that we are executing a "yield *"
                try {
                    Object iterator =
                            ScriptRuntime.callIterator(
                                    ((YieldStarResult) result).getResult(), cx, scope);
                    delegeeNext =
                            ScriptRuntime.getPropAndThis(
                                    iterator, ES6Iterator.NEXT_METHOD, cx, scope);
                    delegee = ensureScriptable(iterator);
                    operation = NativeGenerator.GENERATOR_SEND;
                    value = Undefined.instance;
                } catch (RhinoException re) {
                    // Need to handle exceptions if the iterator cannot be called.
                    operation = NativeGenerator.GENERATOR_THROW;
                    value = getThrownValue(cx, scope, re);
                }
            }
        } catch (RhinoException re) {
            lineNumber = re.lineNumber();
            lineSource = re.lineSource();
            throw re;
        } finally {
            state = nextState;
            if (state == State.COMPLETED) {
                delegee = null;
                delegeeNext = null;
            }
        }
    }

    /**
     * Forwards the operation to the iterator of the current 'yield*'. See
     * https://tc39.es/ecma262/#sec-generator-function-definitions-runtime-semantics-evaluation
     * (YieldExpression : yield * AssignmentExpression).
     *
     * @return the result object of the iterator or null if the iterator has no 'return' method
     */
    private Scriptable resumeDelegee(Context cx, VarScope scope, int operation, Object value) {
        Object[] args = {value};
        if (operation == NativeGenerator.GENERATOR_SEND) {
            return ensureScriptable(delegeeNext.call(cx, scope, args));
        }

        if (operation == NativeGenerator.GENERATOR_CLOSE) {
            Callable returnFn = getDelegeeMethod(cx, scope, ES6Iterator.RETURN_METHOD);
            return returnFn == null
                    ? null
                    : ensureScriptable(returnFn.call(cx, scope, delegee, args));
        }

        Callable throwFn = getDelegeeMethod(cx, scope, THROW_METHOD);
        if (throwFn == null) {
            // The iterator violates the yield* protocol. Give it a chance to clean up; this may
            // throw as well.
            Callable returnFn = getDelegeeMethod(cx, scope, ES6Iterator.RETURN_METHOD);
            if (returnFn != null) {
                ensureScriptable(returnFn.call(cx, scope, delegee, ScriptRuntime.emptyArgs));
            }
            throw ScriptRuntime.typeErrorById("msg.function.not.found", THROW_METHOD);
        }
        return ensureScriptable(throwFn.call(cx, scope, delegee, args));
    }

    /** See https://tc39.es/ecma262/#sec-getmethod; returns null for undefined and null. */
    private Callable getDelegeeMethod(Context cx, VarScope scope, String name) {
        Object method = ScriptRuntime.getObjectPropNoWarn(delegee, name, cx, scope);
        if (method == null || Undefined.isUndefined(method)) {
            return null;
        }
        if (!(method instanceof Callable)) {
            throw ScriptRuntime.typeErrorById(
                    "msg.isnt.function", name, ScriptRuntime.typeof(method));
        }
        return (Callable) method;
    }

    private static Object getThrownValue(Context cx, VarScope scope, RhinoException re) {
        if (re instanceof JavaScriptException) {
            return ((JavaScriptException) re).getValue();
        }
        return ScriptRuntime.wrapException(re, scope, cx);
    }

    enum State {
        SUSPENDED_START,
        SUSPENDED_YIELD,
        EXECUTING,
        COMPLETED
    }

    public static final class YieldStarResult {
        private Object result;

        public YieldStarResult(Object result) {
            this.result = result;
        }

        Object getResult() {
            return result;
        }
    }
}
