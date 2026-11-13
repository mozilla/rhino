package org.mozilla.javascript;

import static org.mozilla.javascript.ScriptableObject.CONST;
import static org.mozilla.javascript.ScriptableObject.LEGACY_CONST;
import static org.mozilla.javascript.ScriptableObject.PERMANENT;

import java.io.IOException;
import java.io.InvalidObjectException;
import java.io.ObjectInputStream;
import java.io.ObjectOutputStream;
import java.io.Serial;
import java.io.Serializable;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.function.Consumer;
import java.util.stream.Collectors;
import org.mozilla.javascript.ast.FunctionNode;
import org.mozilla.javascript.debug.DebuggableScript;

/**
 * This class holds all the meta-data associated with a function in as an immutable form as
 * possible, along with the executable things associated with the function. The idea here is to push
 * all the expensive parts of creating this to an object that can be cached and reused, while
 * function objects represented by {@link JSFunction}s become more lightweight in their creation.
 */
public final class JSDescriptor<T extends ScriptOrFn<T>> implements Serializable, DebuggableScript {
    private static final long serialVersionUID = 5067677351589230234L;

    private static final int IS_STRICT_FLAG = 1;
    private static final int IS_SCRIPT_FLAG = 1 << 1;
    private static final int IS_TOP_LEVEL_FLAG = 1 << 2;
    private static final int IS_ES6_GENERATOR_FLAG = 1 << 3;
    private static final int IS_SHORTHAND_FLAG = 1 << 4;
    private static final int HAS_PROTOTYPE_FLAG = 1 << 5;
    private static final int HAS_LEXICAL_THIS_FLAG = 1 << 6;
    private static final int IS_EVAL_FUNCTION_FLAG = 1 << 7;
    private static final int HAS_REST_ARG_FLAG = 1 << 8;
    private static final int HAS_DEFAULT_PARAMETERS_FLAG = 1 << 9;
    private static final int REQUIRES_ACTIVATION_FRAME_FLAG = 1 << 10;
    private static final int REQUIRES_ARGUMENT_OBJECT_FLAG = 1 << 11;
    private static final int DECLARED_AS_FUNCTION_EXPRESSION_FLAG = 1 << 12;
    private static final int DERIVED_CONSTRUCTOR_FLAG = 1 << 13;

    private final JSCode<T> code;
    private final JSCode<T> constructor;
    private final JSDescriptor<?> parent;
    public List<JSDescriptor<JSFunction>> nestedFunctions;
    private final String[] paramAndVarNames;
    private final boolean[] paramIsConst;
    private final boolean[] paramIsLet;
    private final int flags;
    private final String sourceFile;
    private volatile SourceCodeProvider sourceCodeProvider;
    private final int sourceStart;
    private final int sourceEnd;
    private final String name;
    private final int languageVersion;
    private final int paramAndVarCount;
    private final int paramCount;
    private final int arity; // number of params before first default for reporting as length
    private final SecurityController securityController;
    private final Object securityDomain;
    private final int functionType;
    private final boolean activationHasArgumentsObject;

    private transient volatile CompactDescriptorMap<VarScope, NativeCall> activationMap;
    private transient volatile CompactDescriptorMap<VarScope, NativeCall> legacyActivationMap;

    public JSDescriptor(
            JSCode<T> code,
            JSCode<T> constructor,
            JSDescriptor<?> parent,
            String[] paramAndVarNames,
            boolean[] paramIsConst,
            boolean[] paramIsLet,
            boolean isStrict,
            boolean isScript,
            boolean isTopLevel,
            boolean isES6Generator,
            boolean isShorthand,
            boolean hasPrototype,
            boolean hasLexicalThis,
            boolean isEvalFunction,
            boolean hasRestArg,
            String sourceFile,
            SourceCodeProvider sourceCodeProvider,
            int sourceStart,
            int sourceEnd,
            String name,
            int languageVersion,
            int paramAndVarCount,
            int paramCount,
            int arity,
            boolean hasDefaultParameters,
            boolean requiresActivationFrame,
            boolean requiresArgumentObject,
            boolean declaredAsFunctionExpression,
            boolean derivedConstructor,
            SecurityController securityController,
            Object securityDomain,
            int functionType) {
        this.code = code;
        this.constructor = constructor;
        this.parent = parent;
        this.paramAndVarNames = paramAndVarNames;
        this.paramIsConst = paramIsConst;
        this.paramIsLet = paramIsLet;

        int flags = 0;
        flags = flags | (isStrict ? IS_STRICT_FLAG : 0);
        flags = flags | (isScript ? IS_SCRIPT_FLAG : 0);
        flags = flags | (isTopLevel ? IS_TOP_LEVEL_FLAG : 0);
        flags = flags | (isES6Generator ? IS_ES6_GENERATOR_FLAG : 0);
        flags = flags | (isShorthand ? IS_SHORTHAND_FLAG : 0);
        flags = flags | (hasPrototype ? HAS_PROTOTYPE_FLAG : 0);
        flags = flags | (hasLexicalThis ? HAS_LEXICAL_THIS_FLAG : 0);
        flags = flags | (isEvalFunction ? IS_EVAL_FUNCTION_FLAG : 0);
        flags = flags | (hasRestArg ? HAS_REST_ARG_FLAG : 0);
        flags = flags | (hasDefaultParameters ? HAS_DEFAULT_PARAMETERS_FLAG : 0);
        flags = flags | (requiresActivationFrame ? REQUIRES_ACTIVATION_FRAME_FLAG : 0);
        flags = flags | (requiresArgumentObject ? REQUIRES_ARGUMENT_OBJECT_FLAG : 0);
        flags = flags | (declaredAsFunctionExpression ? DECLARED_AS_FUNCTION_EXPRESSION_FLAG : 0);
        flags = flags | (derivedConstructor ? DERIVED_CONSTRUCTOR_FLAG : 0);
        this.flags = flags;

        this.sourceFile = sourceFile;
        this.sourceCodeProvider =
                sourceCodeProvider != null
                        ? sourceCodeProvider
                        : NullSourceCodeProvider.NULL_PROVIDER;
        this.sourceStart = sourceStart;
        this.sourceEnd = sourceEnd;
        this.name = name == null ? "" : name;
        this.languageVersion = languageVersion;
        this.paramAndVarCount = paramAndVarCount;
        this.paramCount = paramCount;
        this.arity = arity;
        this.securityController = securityController;
        this.securityDomain = securityDomain;
        this.functionType = functionType;
        this.activationHasArgumentsObject =
                computeActivationHasArgumentsObject(
                        requiresArgumentObject, functionType, paramAndVarNames, paramCount);
    }

    public JSCode<T> getCode() {
        return code;
    }

    public JSCode<T> getConstructor() {
        return constructor;
    }

    public List<JSDescriptor<JSFunction>> getNestedFunctions() {
        return nestedFunctions;
    }

    public boolean isStrict() {
        return (flags & IS_STRICT_FLAG) != 0;
    }

    public boolean isScript() {
        return (flags & IS_SCRIPT_FLAG) != 0;
    }

    @Override
    public boolean isTopLevel() {
        return (flags & IS_TOP_LEVEL_FLAG) != 0;
    }

    @Override
    public boolean isFunction() {
        return functionType != 0;
    }

    public boolean isES6Generator() {
        return (flags & IS_ES6_GENERATOR_FLAG) != 0;
    }

    public boolean isShorthand() {
        return (flags & IS_SHORTHAND_FLAG) != 0;
    }

    public boolean hasPrototype() {
        return (flags & HAS_PROTOTYPE_FLAG) != 0;
    }

    public boolean hasLexicalThis() {
        return (flags & HAS_LEXICAL_THIS_FLAG) != 0;
    }

    public boolean isEvalFunction() {
        return (flags & IS_EVAL_FUNCTION_FLAG) != 0;
    }

    public boolean hasRestArg() {
        return (flags & HAS_REST_ARG_FLAG) != 0;
    }

    @Override
    public String getSourceName() {
        return sourceFile;
    }

    public String getSource() {
        return sourceCodeProvider.getSource(this, sourceStart, sourceEnd);
    }

    // For testing purposes.
    SourceCodeProvider getSourceProvider() {
        return sourceCodeProvider;
    }

    void replaceSourceProvider(SourceCodeProvider newProvider) {
        sourceCodeProvider = newProvider;
    }

    public String getName() {
        return name;
    }

    public int getLanguageVersion() {
        return languageVersion;
    }

    @Override
    public int getParamAndVarCount() {
        return paramAndVarCount;
    }

    @Override
    public int getParamCount() {
        return paramCount;
    }

    public int getArity() {
        return arity;
    }

    public boolean getParamOrVarConst(int index) {
        return paramIsConst[index];
    }

    /** Returns whether the param or var is a {@code let} binding that starts out uninitialized. */
    public boolean getParamOrVarLet(int index) {
        return paramIsLet[index];
    }

    @Override
    public String getParamOrVarName(int index) {
        return paramAndVarNames[index];
    }

    /**
     * Returns the descriptors for the properties of an activation ({@link NativeCall}) of this
     * function, laid out as described by {@link #forEachActivationProperty}.
     */
    CompactDescriptorMap<VarScope, NativeCall> getActivationMap(boolean es6Const) {
        var map = es6Const ? activationMap : legacyActivationMap;
        if (map == null) {
            map = buildActivationMap(es6Const);
            if (es6Const) {
                activationMap = map;
            } else {
                legacyActivationMap = map;
            }
        }
        return map;
    }

    /**
     * Whether an activation of this function defines {@code arguments} as the arguments object,
     * rather than it being absent or shadowed by a parameter.
     */
    boolean activationHasArgumentsObject() {
        return activationHasArgumentsObject;
    }

    static boolean computeActivationHasArgumentsObject(
            boolean requiresArgumentObject,
            int functionType,
            String[] paramAndVarNames,
            int paramCount) {
        if (!requiresArgumentObject || functionType == FunctionNode.ARROW_FUNCTION) {
            return false;
        }
        for (int i = 0; i < paramCount; i++) {
            if ("arguments".equals(paramAndVarNames[i])) {
                return false;
            }
        }
        return true;
    }

    interface ActivationPropertyVisitor {
        /**
         * @param name the property name
         * @param varIndex the index of the parameter or variable, or -1 for the arguments object
         * @param offset the property's offset in the activation's storage
         */
        void visit(String name, int varIndex, int offset);
    }

    /**
     * Visit the properties of an activation in storage order: the parameters, then {@code
     * arguments} if required, then the variables (including function statement names). Only the
     * first occurrence of a name defines a property. Every property takes one storage slot, and the
     * layout does not depend on const attributes, so compilers can use it to address an
     * activation's properties by offset.
     */
    static void forEachActivationProperty(
            String[] paramAndVarNames,
            int paramCount,
            int paramAndVarCount,
            boolean hasArgumentsObject,
            ActivationPropertyVisitor visitor) {
        var defined = new HashSet<String>();
        int offset = 0;
        for (int i = 0; i < paramCount; i++) {
            if (defined.add(paramAndVarNames[i])) {
                visitor.visit(paramAndVarNames[i], i, offset++);
            }
        }
        if (hasArgumentsObject && defined.add("arguments")) {
            visitor.visit("arguments", -1, offset++);
        }
        for (int i = paramCount; i < paramAndVarCount; i++) {
            if (defined.add(paramAndVarNames[i])) {
                visitor.visit(paramAndVarNames[i], i, offset++);
            }
        }
    }

    private CompactDescriptorMap<VarScope, NativeCall> buildActivationMap(boolean es6Const) {
        var builder = new CompactDescriptorMap.Builder<VarScope, NativeCall>();
        int constAttrs = es6Const ? CONST : LEGACY_CONST;
        forEachActivationProperty(
                paramAndVarNames,
                paramCount,
                paramAndVarCount,
                activationHasArgumentsObject,
                (name, varIndex, offset) -> {
                    int attrs =
                            varIndex >= paramCount && paramIsConst[varIndex]
                                    ? constAttrs
                                    : PERMANENT;
                    builder.withDescriptor(new SimpleDescriptor<>(name, 0, (short) attrs));
                });
        return builder.build();
    }

    public boolean hasDefaultParameters() {
        return (flags & HAS_DEFAULT_PARAMETERS_FLAG) != 0;
    }

    public boolean hasNoFunctionStatementNamed(String name) {
        for (int f = 0; f < getFunctionCount(); f++) {
            var functionData = getFunction(f);
            if (functionData.getFunctionType() == FunctionNode.FUNCTION_STATEMENT
                    && name.equals(functionData.getFunctionName())) {
                return false;
            }
        }
        return true;
    }

    @Override
    public int getFunctionCount() {
        return (nestedFunctions == null) ? 0 : nestedFunctions.size();
    }

    @Override
    public JSDescriptor<JSFunction> getFunction(int index) {
        return nestedFunctions.get(index);
    }

    @Override
    public String getFunctionName() {
        return name;
    }

    @Override
    public boolean isGeneratedScript() {
        return ScriptRuntime.isGeneratedScript(sourceFile);
    }

    @Override
    public int[] getLineNumbers() {
        return Interpreter.getLineNumbers(this);
    }

    public boolean requiresActivationFrame() {
        return (flags & REQUIRES_ACTIVATION_FRAME_FLAG) != 0;
    }

    public boolean requiresArgumentObject() {
        return (flags & REQUIRES_ARGUMENT_OBJECT_FLAG) != 0;
    }

    public boolean declaredAsFunctionExpression() {
        return (flags & DECLARED_AS_FUNCTION_EXPRESSION_FLAG) != 0;
    }

    public SecurityController getSecurityController() {
        return securityController;
    }

    public Object getSecurityDomain() {
        return securityDomain;
    }

    public int getFunctionType() {
        return functionType;
    }

    @Override
    public DebuggableScript getParent() {
        return parent;
    }

    /**
     * A mutable object for creating the final immutable {@link JSDescriptor}. This is populated
     * during the compilation process, and then {@link Builder#build(Consumer)} is called at the end
     * of the process to gneeate the final objects.
     */
    public static class Builder<T extends ScriptOrFn<T>> {
        public JSCode.Builder<T> code;
        public JSCode.Builder<T> constructor;
        public Builder<?> parent;
        public final ArrayList<Builder<JSFunction>> nestedFunctions = new ArrayList<>();
        public String[] paramAndVarNames;
        public boolean[] paramIsConst;
        public boolean[] paramIsLet;
        public boolean isStrict;
        public boolean isScript;
        public boolean isTopLevel;
        public boolean isES6Generator;
        public boolean isShorthand;
        public boolean hasPrototype;
        public boolean hasLexicalThis;
        public boolean isEvalFunction;
        public boolean hasRestArg;
        public String sourceFile;
        public SourceCodeProvider sourceCodeProvider;
        public int sourceStart;
        public int sourceEnd;
        public String name;
        public int languageVersion;
        public int paramAndVarCount;
        public int paramCount;
        public int arity; // number of params before first default for reporting as length
        public boolean hasDefaultParameters;
        public boolean requiresActivationFrame;
        public boolean requiresArgumentObject;
        public boolean declaredAsFunctionExpression;
        public SecurityController securityController;
        public Object securityDomain;
        public int functionType;

        public Builder() {}

        private Builder(Builder<?> parent) {
            this.parent = parent;
            this.languageVersion = parent.languageVersion;
            this.sourceCodeProvider = parent.sourceCodeProvider;
            this.sourceFile = parent.sourceFile;
            this.isStrict = parent.isStrict;
            this.securityController = parent.securityController;
            this.securityDomain = parent.securityDomain;
        }

        /**
         * Create a builder for the descriptor of a nested function. This will inherit language
         * version and other traits from its parent.
         */
        public Builder<JSFunction> createChildBuilder() {
            Builder<JSFunction> child = new Builder<>(this);
            nestedFunctions.add(child);
            return child;
        }

        /**
         * Build the final object, calling the consumer as each {@link JSDescriptor} is generated.
         */
        public JSDescriptor<T> build(Consumer<JSDescriptor<?>> consumer) {
            if (parent != null) {
                throw new Error();
            }
            return build(null, consumer);
        }

        private JSDescriptor<T> build(JSDescriptor<?> parent, Consumer<JSDescriptor<?>> consumer) {
            for (int i = 0; i < paramAndVarNames.length; i++) {
                paramAndVarNames[i] = paramAndVarNames[i].intern();
            }

            var result =
                    new JSDescriptor<T>(
                            code.build(),
                            constructor.build(),
                            parent,
                            paramAndVarNames,
                            paramIsConst,
                            paramIsLet,
                            isStrict,
                            isScript,
                            isTopLevel,
                            isES6Generator,
                            isShorthand,
                            hasPrototype,
                            hasLexicalThis,
                            isEvalFunction,
                            hasRestArg,
                            sourceFile,
                            sourceCodeProvider,
                            sourceStart,
                            sourceEnd,
                            name == null ? null : name.intern(),
                            languageVersion,
                            paramAndVarCount,
                            paramCount,
                            arity,
                            hasDefaultParameters,
                            requiresActivationFrame,
                            requiresArgumentObject,
                            declaredAsFunctionExpression,
                            false,
                            securityController,
                            securityDomain,
                            functionType);
            consumer.accept(result);
            result.nestedFunctions =
                    Collections.unmodifiableList(
                            nestedFunctions.stream()
                                    .map(x -> x.build(result, consumer))
                                    .collect(Collectors.toList()));
            return result;
        }

        public void setCode(JSCode.Builder<T> code) {
            this.code = (JSCode.Builder<T>) code;
        }
    }

    @Serial
    private void readObject(ObjectInputStream stream) throws IOException, ClassNotFoundException {
        Context.checkDeserializationEnabled();
        stream.defaultReadObject();
    }

    @Serial
    private void writeObject(ObjectOutputStream stream) throws IOException {
        Context.checkSerializationEnabled();
        stream.defaultWriteObject();
    }

    @Serial
    private void readObjectNoData() throws InvalidObjectException {
        throw new InvalidObjectException("Missing serialized Rhino object data");
    }
}
