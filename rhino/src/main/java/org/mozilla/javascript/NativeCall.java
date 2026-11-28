/* -*- Mode: java; tab-width: 8; indent-tabs-mode: nil; c-basic-offset: 4 -*-
 *
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/. */

package org.mozilla.javascript;

import static org.mozilla.javascript.ScriptableObject.CONST;
import static org.mozilla.javascript.ScriptableObject.LEGACY_CONST;
import static org.mozilla.javascript.ScriptableObject.PERMANENT;

import java.io.Serial;
import java.util.Arrays;
import java.util.concurrent.locks.StampedLock;
import org.mozilla.javascript.ast.FunctionNode;

/**
 * This class implements the activation object.
 *
 * <p>See ECMA 10.1.6
 *
 * @see org.mozilla.javascript.Arguments
 * @author Norris Boyd
 */
public final class NativeCall extends DeclarationScope {
    @Serial private static final long serialVersionUID = -7471457301304454454L;

    private static final Object CALL_TAG = "Call";

    NativeCall(
            JSFunction function,
            Context cx,
            VarScope scope,
            Object[] args,
            boolean isArrow,
            boolean argsHasRest,
            boolean requiresArgumentObject) {
        super(scope);
        this.function = function;
        // leave prototype null

        this.originalArgs = (args == null) ? ScriptRuntime.emptyArgs : args;

        var desc = function.getDescriptor();
        if (argsHasRest == desc.hasRestArg()
                && requiresArgumentObject == desc.requiresArgumentObject()
                && isArrow == (desc.getFunctionType() == FunctionNode.ARROW_FUNCTION)) {
            fixedLayout = true;
            initFromDescriptorMap(desc, cx, scope, originalArgs, argsHasRest);
        } else {
            fixedLayout = false;
            initFromProperties(
                    cx, scope, originalArgs, isArrow, argsHasRest, requiresArgumentObject);
        }
    }

    private void initFromDescriptorMap(
            JSDescriptor<JSFunction> desc,
            Context cx,
            VarScope scope,
            Object[] args,
            boolean argsHasRest) {
        var descriptors = desc.getActivationMap(cx.getLanguageVersion() >= Context.VERSION_ES6);
        if (descriptors.isEmpty()) {
            return;
        }
        Object[] values = new Object[descriptors.getStorageSize()];
        Arrays.fill(values, Undefined.instance);

        int paramCount = function.getParamCount();
        for (int i = 0; i < paramCount; ++i) {
            values[descriptors.query(function.getParamOrVarName(i), 0).getOffset()] =
                    i < args.length ? args[i] : Undefined.instance;
        }
        if (argsHasRest) {
            Object[] vals;
            if (args.length >= paramCount) {
                vals = new Object[args.length - paramCount];
                System.arraycopy(args, paramCount, vals, 0, args.length - paramCount);
            } else {
                vals = ScriptRuntime.emptyArgs;
            }
            values[descriptors.query(function.getParamOrVarName(paramCount), 0).getOffset()] =
                    cx.newArray(scope, vals);
        }
        for (int i = paramCount; i < function.getParamAndVarCount(); ++i) {
            if (function.getParamOrVarConst(i) || function.getParamOrVarLet(i)) {
                values[descriptors.query(function.getParamOrVarName(i), 0).getOffset()] =
                        VarScope.UNINITIALIZED;
            }
        }

        if (cx.hasFeature(Context.FEATURE_THREAD_SAFE_OBJECTS)) {
            setMap(new ThreadSafeCompactSlotMap<>(descriptors, this, values, new StampedLock()));
        } else {
            setMap(new CompactSlotMap<>(descriptors, this, values));
        }

        if (desc.activationHasArgumentsObject()) {
            values[descriptors.query("arguments", 0).getOffset()] = new Arguments(this, cx);
        }
    }

    private void initFromProperties(
            Context cx,
            VarScope scope,
            Object[] args,
            boolean isArrow,
            boolean argsHasRest,
            boolean requiresArgumentObject) {
        // initialize values of arguments
        int paramAndVarCount = function.getParamAndVarCount();
        int paramCount = function.getParamCount();
        if (paramAndVarCount != 0) {
            if (argsHasRest) {
                Object[] vals;
                if (args.length >= paramCount) {
                    vals = new Object[args.length - paramCount];
                    System.arraycopy(args, paramCount, vals, 0, args.length - paramCount);
                } else {
                    vals = ScriptRuntime.emptyArgs;
                }

                for (int i = 0; i < paramCount; ++i) {
                    String name = function.getParamOrVarName(i);
                    Object val = i < args.length ? args[i] : Undefined.instance;
                    defineProperty(name, val, PERMANENT);
                }
                defineProperty(
                        function.getParamOrVarName(paramCount),
                        cx.newArray(scope, vals),
                        PERMANENT);
            } else {
                for (int i = 0; i < paramCount; ++i) {
                    String name = function.getParamOrVarName(i);
                    Object val = i < args.length ? args[i] : Undefined.instance;
                    defineProperty(name, val, PERMANENT);
                }
            }
        }

        // initialize "arguments" property but only if it was not overridden by
        // the parameter with the same name
        if (requiresArgumentObject && !isArrow && !super.has("arguments", this)) {
            defineProperty("arguments", new Arguments(this, cx), PERMANENT);
        }

        if (paramAndVarCount != 0) {
            for (int i = paramCount; i < paramAndVarCount; ++i) {
                String name = function.getParamOrVarName(i);
                if (!super.has(name, this)) {
                    if (function.getParamOrVarConst(i)) {
                        defineProperty(
                                name,
                                VarScope.UNINITIALIZED,
                                cx.getLanguageVersion() >= Context.VERSION_ES6
                                        ? CONST
                                        : LEGACY_CONST);
                    } else if (function.getParamOrVarLet(i)) {
                        defineProperty(name, VarScope.UNINITIALIZED, PERMANENT);
                    } else if (function.hasNoFunctionStatementNamed(name)) {
                        // Properties for FUNCTION_STATEMENTs are created in
                        // Interpreter.CallFrame.initializeArgs().
                        defineProperty(name, Undefined.instance, PERMANENT);
                    }
                }
            }
        }
    }

    @Override
    public Object getAtOffset(int offset, String name, VarScope start) {
        if (fixedLayout) {
            return getMap().getAtOffset(start, offset, name);
        }
        return get(name, start);
    }

    @Override
    public void putAtOffset(int offset, String name, VarScope start, Object value) {
        if (fixedLayout) {
            getMap().putAtOffset(start, this, offset, name, value);
        } else {
            put(name, start, value);
        }
    }

    public Scriptable getHomeObject() {
        return function.getHomeObject();
    }

    final JSFunction function;
    final Object[] originalArgs;

    /**
     * Whether the properties were laid out from {@link JSDescriptor#getActivationMap}, so that the
     * offsets compilers derive from {@link CodeGenUtils#activationLayout} are valid.
     */
    private final boolean fixedLayout;

    transient NativeCall parentActivationCall;
}
