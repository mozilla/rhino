/* -*- Mode: java; tab-width: 8; indent-tabs-mode: nil; c-basic-offset: 4 -*-
 *
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/. */

package org.mozilla.javascript;

import java.math.BigInteger;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.mozilla.javascript.ast.FunctionNode;
import org.mozilla.javascript.ast.Jump;
import org.mozilla.javascript.ast.ScriptNode;
import org.mozilla.javascript.sourcemap.Position;
import org.mozilla.javascript.sourcemap.SourceMapper;

/** Generates bytecode for the Interpreter. */
class CodeGenerator<T extends ScriptOrFn<T>> {

    private static final int MIN_LABEL_TABLE_SIZE = 32;
    private static final int MIN_FIXUP_TABLE_SIZE = 40;

    private CompilerEnvirons compilerEnv;

    private boolean itsInFunctionFlag;
    private boolean itsInTryFlag;

    private InterpreterData.Builder<T> itsData;
    private JSDescriptor.Builder<T> builder;

    private ScriptNode scriptOrFn;
    private int iCodeTop;
    private int stackDepth;
    private int lineNumber = -1;
    private int doubleTableTop;

    private final HashMap<String, Integer> strings = new HashMap<>();
    private final HashMap<BigInteger, Integer> bigInts = new HashMap<>();
    private int localTop;
    private int[] labelTable;
    private int labelTableTop;

    // fixupTable[i] = (label_index << 32) | fixup_site
    private long[] fixupTable;
    private int fixupTableTop;
    // For each FINALLY node, the copy of it for each stack depth
    private final IdentityHashMap<Node, Map<Integer, FinallyCopy>> finallyCopies =
            new IdentityHashMap<>();
    private final ArrayList<Object> literalIds = new ArrayList<>();

    private int exceptionTableTop;

    // ECF_ or Expression Context Flags constants: for now only TAIL
    private static final int ECF_TAIL = 1 << 0;

    public JSDescriptor<T> compile(
            CompilerEnvirons compilerEnv,
            ScriptNode tree,
            String rawSource,
            boolean returnFunction) {
        var event =
                InstrumentEmitter.emitter.startEvent(InstrumentEmitter.Type.COMPILE_INTERPRETER);
        try {
            return compileInt(compilerEnv, tree, rawSource, returnFunction);
        } finally {
            InstrumentEmitter.emitter.endEvent(event, tree.getSourceName());
        }
    }

    private JSDescriptor<T> compileInt(
            CompilerEnvirons compilerEnv,
            ScriptNode tree,
            String rawSource,
            boolean returnFunction) {
        this.compilerEnv = compilerEnv;

        if (Token.printTrees) {
            System.out.println("before transform:");
            System.out.println(tree.toStringTree(tree));
        }

        new NodeTransformer().transform(tree, compilerEnv);

        if (Token.printTrees) {
            System.out.println("after transform:");
            System.out.println(tree.toStringTree(tree));
        }

        if (returnFunction) {
            scriptOrFn = tree.getFunctionNode(0);
        } else {
            scriptOrFn = tree;
        }

        builder = new JSDescriptor.Builder<T>();
        itsData = new InterpreterData.Builder<T>();
        builder.code = itsData;

        if (returnFunction) {
            CodeGenUtils.fillInForTopLevelFunction(
                    builder, (FunctionNode) scriptOrFn, rawSource, compilerEnv);
            generateFunctionICode();
        } else {
            CodeGenUtils.fillInForScript(builder, scriptOrFn, rawSource, compilerEnv);
            CodeGenUtils.setConstructor(builder, scriptOrFn);
            generateICodeFromTree(scriptOrFn);
        }
        return builder.build(x -> {});
    }

    private void generateFunctionICode() {
        itsInFunctionFlag = true;

        FunctionNode theFunction = (FunctionNode) scriptOrFn;

        CodeGenUtils.setConstructor(builder, theFunction);

        if (theFunction.isGenerator()) {
            // For generators with default parameters, generate parameter initialization
            // bytecode BEFORE Icode.GENERATOR so defaults are evaluated before generator
            // object creation. Ref: Ecma 2026, 10.2.11 FunctionDeclarationInstantiation
            Node paramInitBlock = theFunction.getGeneratorParamInitBlock();
            if (paramInitBlock != null) {
                // Generate bytecode for each parameter initialization statement
                Node paramInit = paramInitBlock.getFirstChild();
                while (paramInit != null) {
                    visitStatement(paramInit, 0);
                    paramInit = paramInit.getNext();
                }
            }

            // For generators, nested function declarations must be instantiated after
            // parameter initialization to prevent them from shadowing the 'arguments' object
            // during default parameter evaluation. See test262 arguments-with-arguments-fn.js
            int functionCount = theFunction.getFunctionCount();
            if (functionCount > 0) {
                for (int i = 0; i < functionCount; i++) {
                    FunctionNode fn = theFunction.getFunctionNode(i);
                    if (fn.getFunctionType() == FunctionNode.FUNCTION_STATEMENT) {
                        addIndexOp(Icode.CLOSURE_STMT, i);
                        addUint8(0);
                    }
                }
            }

            addIcode(Icode.GENERATOR);
            addUint16(theFunction.getBaseLineno() & 0xFFFF);
        }

        generateICodeFromTree(theFunction.getLastChild());
    }

    private void generateICodeFromTree(Node tree) {
        generateNestedFunctions();

        generateRegExpLiterals();

        generateTemplateLiterals();

        visitStatement(tree, 0);
        fixLabelGotos();
        // add RETURN_RESULT only to scripts as function always ends with RETURN
        if (builder.functionType == 0) {
            addToken(Token.RETURN_RESULT);
        }

        if (itsData.itsICode.length != iCodeTop) {
            // Make builder.itsICode length exactly iCodeTop to save memory
            // and catch bugs with jumps beyond icode as early as possible
            byte[] tmp = new byte[iCodeTop];
            System.arraycopy(itsData.itsICode, 0, tmp, 0, iCodeTop);
            itsData.itsICode = tmp;
        }
        if (strings.size() == 0) {
            itsData.itsStringTable = null;
        } else {
            itsData.itsStringTable = new String[strings.size()];
            for (Map.Entry<String, Integer> e : strings.entrySet()) {
                String str = e.getKey();
                int index = e.getValue();
                if (itsData.itsStringTable[index] != null) Kit.codeBug();
                itsData.itsStringTable[index] = str;
            }
        }
        if (doubleTableTop == 0) {
            itsData.itsDoubleTable = null;
        } else if (itsData.itsDoubleTable.length != doubleTableTop) {
            double[] tmp = new double[doubleTableTop];
            System.arraycopy(itsData.itsDoubleTable, 0, tmp, 0, doubleTableTop);
            itsData.itsDoubleTable = tmp;
        }
        if (bigInts.size() == 0) {
            itsData.itsBigIntTable = null;
        } else {
            itsData.itsBigIntTable = new BigInteger[bigInts.size()];
            for (Map.Entry<BigInteger, Integer> e : bigInts.entrySet()) {
                BigInteger bigInt = e.getKey();
                int index = e.getValue();
                if (itsData.itsBigIntTable[index] != null) Kit.codeBug();
                itsData.itsBigIntTable[index] = bigInt;
            }
        }
        if (exceptionTableTop != 0 && itsData.exceptionTable.length != exceptionTableTop) {
            int[] tmp = new int[exceptionTableTop];
            System.arraycopy(itsData.exceptionTable, 0, tmp, 0, exceptionTableTop);
            itsData.exceptionTable = tmp;
        }

        itsData.maxVars = scriptOrFn.getParamAndVarCount();
        // maxFrameArray: interpret method needs this amount for its
        // stack and sDbl arrays
        itsData.maxFrameArray = itsData.maxVars + itsData.maxLocals + itsData.maxStack;

        if (literalIds.size() != 0) {
            itsData.literalIds = literalIds.toArray();
        }

        if (Token.printICode) Interpreter.dumpICode(itsData, builder);
    }

    private void generateNestedFunctions() {
        int functionCount = scriptOrFn.getFunctionCount();
        if (functionCount == 0) return;

        for (int i = 0; i != functionCount; i++) {
            FunctionNode fn = scriptOrFn.getFunctionNode(i);
            CodeGenerator<JSFunction> gen = new CodeGenerator<JSFunction>();
            gen.compilerEnv = compilerEnv;
            gen.scriptOrFn = fn;
            gen.builder = builder.createChildBuilder();
            gen.itsData = new InterpreterData.Builder<JSFunction>();
            gen.builder.code = gen.itsData;
            CodeGenUtils.fillInForNestedFunction(gen.builder, builder, fn);
            gen.generateFunctionICode();
        }
    }

    private void generateRegExpLiterals() {
        int N = scriptOrFn.getRegexpCount();
        if (N == 0) return;

        Context cx = Context.getContext();
        RegExpProxy rep = ScriptRuntime.checkRegExpProxy(cx);
        Object[] array = new Object[N];
        for (int i = 0; i != N; i++) {
            String string = scriptOrFn.getRegexpString(i);
            String flags = scriptOrFn.getRegexpFlags(i);
            array[i] = rep.compileRegExp(cx, string, flags);
        }
        itsData.itsRegExpLiterals = array;
    }

    private void generateTemplateLiterals() {
        int N = scriptOrFn.getTemplateLiteralCount();
        if (N == 0) return;

        TemplateLiteralCallSite[] array = new TemplateLiteralCallSite[N];
        for (int i = 0; i != N; i++) {
            array[i] = scriptOrFn.getTemplateLiteralObj(i);
        }
        itsData.itsTemplateLiterals = array;
    }

    private void updateLineNumber(Node node) {
        int lineno = node.getLineno();
        if (lineno < 0) return;
        SourceMapper mapper = compilerEnv.getSourceMapper();
        if (mapper != null) {
            Position mapped = mapper.mapPosition(lineno, node.getColumn());
            if (mapped == null) return;
            lineno = mapped.getLine();
        }
        if (lineno == lineNumber) return;
        if (itsData.firstLinePC < 0) {
            itsData.firstLinePC = lineno;
        }
        lineNumber = lineno;
        addIcode(Icode.LINE);
        addUint16(lineno & 0xFFFF);
    }

    private static RuntimeException badTree(Node node) {
        throw new RuntimeException(node.toString());
    }

    private void visitStatement(Node node, int initialStackDepth) {
        int type = node.getType();
        Node child = node.getFirstChild();
        switch (type) {
            case Token.FUNCTION:
                {
                    int fnIndex = node.getExistingIntProp(Node.FUNCTION_PROP);
                    var fnNode = scriptOrFn.getFunctionNode(fnIndex);
                    int fnType = fnNode.getFunctionType();
                    // Only function expressions or function expression
                    // statements need closure code creating new function
                    // object on stack as function statements are initialized
                    // at script/function start.
                    // In addition, function expressions can not be present here
                    // at statement level, they must only be present as expressions.
                    if (fnType == FunctionNode.FUNCTION_EXPRESSION_STATEMENT
                            || fnType == FunctionNode.FUNCTION_BLOCK_SCOPED) {
                        addIndexOp(Icode.CLOSURE_STMT, fnIndex);
                        if (fnNode.isAnnexBHoisted()) {
                            addUint8(1);
                        } else {
                            addUint8(0);
                        }
                    } else {
                        if (fnType != FunctionNode.FUNCTION_STATEMENT) {
                            throw Kit.codeBug();
                        }
                    }

                    // This is for backward compatibility only!
                    if (compilerEnv.getLanguageVersion() < Context.VERSION_ES6) {
                        // For function statements or function expression statements
                        // in scripts, we need to ensure that the result of the script
                        // is the function if it is the last statement in the script.
                        // For example, eval("function () {}") should return a
                        // function, not undefined.
                        if (!itsInFunctionFlag) {
                            addIndexOp(Icode.CLOSURE_EXPR, fnIndex);
                            stackChange(1);
                            addIcode(Icode.POP_RESULT);
                            stackChange(-1);
                        }
                    }
                }
                break;

            case Token.LABEL:
            case Token.LOOP:
            case Token.BLOCK:
            case Token.SCOPE_BLOCK:
            case Token.EMPTY:
            case Token.WITH:
                updateLineNumber(node);
            // fall through
            case Token.SCRIPT:
                while (child != null) {
                    visitStatement(child, initialStackDepth);
                    child = child.getNext();
                }
                break;

            case Token.RESETVAR:
                {
                    if (builder.requiresActivationFrame) Kit.codeBug();
                    addVarOp(Token.RESETVAR, scriptOrFn.getIndexForNameNode(child));
                }
                break;

            case Token.ENTERWITH:
                visitExpression(child, 0);
                addToken(Token.ENTERWITH);
                stackChange(-1);
                break;

            case Token.ENTER_SCOPE:
                visitEnterScope(node, child);
                break;

            case Token.LEAVE_SCOPE:
                addToken(Token.LEAVE_SCOPE);
                break;

            case Token.SCOPE_REPLACE:
                addIcode(Icode.SCOPE_REPLACE);
                break;

            case Token.LOCAL_BLOCK:
                {
                    int local = allocLocal();
                    node.putIntProp(Node.LOCAL_PROP, local);
                    updateLineNumber(node);
                    while (child != null) {
                        visitStatement(child, initialStackDepth);
                        child = child.getNext();
                    }
                    addIndexOp(Icode.LOCAL_CLEAR, local);
                    releaseLocal(local);
                }
                break;

            case Token.DEBUGGER:
                addIcode(Icode.DEBUGGER);
                break;

            case Token.SWITCH:
                updateLineNumber(node);
                // See comments in IRFactory.createSwitch() for description
                // of SWITCH node
                {
                    visitExpression(child, 0);
                    for (Jump caseNode = (Jump) child.getNext();
                            caseNode != null;
                            caseNode = (Jump) caseNode.getNext()) {
                        if (caseNode.getType() != Token.CASE) throw badTree(caseNode);
                        Node test = caseNode.getFirstChild();
                        addIcode(Icode.DUP);
                        stackChange(1);
                        visitExpression(test, 0);
                        addToken(Token.SHEQ);
                        stackChange(-1);
                        // If true, Icode.IFEQ_POP will jump and remove case
                        // value from stack
                        addGoto(caseNode.target, Icode.IFEQ_POP);
                        stackChange(-1);
                    }
                    addIcode(Icode.POP);
                    stackChange(-1);
                }
                break;

            case Token.TARGET:
                markTargetLabel(node);
                break;

            case Token.IFEQ:
            case Token.IFNE:
                {
                    Node target = ((Jump) node).target;
                    visitExpression(child, 0);
                    addGoto(target, type);
                    stackChange(-1);
                }
                break;

            case Token.GOTO:
                {
                    Node target = ((Jump) node).target;
                    addGoto(target, type);
                }
                break;

            case Token.JSR:
                {
                    Node fBlock = getFinallyAtTarget(((Jump) node).target);
                    addGoto(getFinallyEntry(fBlock, stackDepth), Icode.GOSUB);
                }
                break;

            case Token.FINALLY:
                {
                    int exceptionRegister = getLocalBlockRef(node);
                    int savedStackDepth = stackDepth;

                    // The exception handler enters here with an empty stack and
                    // the exception stored in the register, and runs the copy for
                    // an empty stack.
                    stackDepth = 0;
                    addGoto(getFinallyEntry(node, 0), Icode.GOSUB);
                    addIndexOp(Token.RETHROW, exceptionRegister);

                    // One copy for each stack depth a JSR reached this finally from
                    int savedLocalTop = localTop;
                    for (Map.Entry<Integer, FinallyCopy> entry :
                            finallyCopies.remove(node).entrySet()) {
                        FinallyCopy copy = entry.getValue();
                        node.resetTargets();
                        markTargetLabel(copy.entry);
                        // Keep clear of locals that are live at any of the JSRs
                        localTop = Math.max(savedLocalTop, copy.localTop);
                        int returnRegister = allocLocal();
                        stackDepth = entry.getKey();
                        // Account for incoming GOSUB address
                        stackChange(1);
                        addIndexOp(Icode.STARTSUB, returnRegister);
                        stackChange(-1);
                        visitFinallyBody(child);
                        addIndexOp(Icode.RETSUB, returnRegister);
                        releaseLocal(returnRegister);
                    }
                    localTop = savedLocalTop;
                    stackDepth = savedStackDepth;
                }
                break;

            case Token.EXPR_VOID:
            case Token.EXPR_RESULT:
                updateLineNumber(node);
                visitExpression(child, 0);
                addIcode((type == Token.EXPR_VOID) ? Icode.POP : Icode.POP_RESULT);
                stackChange(-1);
                break;

            case Token.TRY:
                {
                    Jump tryNode = (Jump) node;
                    int exceptionObjectLocal = getLocalBlockRef(tryNode);
                    int scopeLocal = allocLocal();

                    addIndexOp(Icode.SCOPE_SAVE, scopeLocal);

                    int tryStart = iCodeTop;
                    boolean savedFlag = itsInTryFlag;
                    itsInTryFlag = true;
                    while (child != null) {
                        visitStatement(child, initialStackDepth);
                        child = child.getNext();
                    }
                    itsInTryFlag = savedFlag;

                    Node catchTarget = tryNode.target;
                    if (catchTarget != null) {
                        int catchStartPC = labelTable[getTargetLabel(catchTarget)];
                        addExceptionHandler(
                                tryStart,
                                catchStartPC,
                                catchStartPC,
                                false,
                                exceptionObjectLocal,
                                scopeLocal);
                    }
                    Node finallyTarget = tryNode.getFinally();
                    if (finallyTarget != null) {
                        int finallyStartPC = labelTable[getTargetLabel(finallyTarget)];
                        addExceptionHandler(
                                tryStart,
                                finallyStartPC,
                                finallyStartPC,
                                true,
                                exceptionObjectLocal,
                                scopeLocal);
                    }

                    addIndexOp(Icode.LOCAL_CLEAR, scopeLocal);
                    releaseLocal(scopeLocal);
                }
                break;

            case Token.CATCH_SCOPE:
                {
                    int localIndex = getLocalBlockRef(node);
                    int scopeIndex = node.getExistingIntProp(Node.CATCH_SCOPE_PROP);
                    String name = child.getType() == Token.NAME ? child.getString() : "";
                    child = child.getNext();
                    visitExpression(child, 0); // load expression object
                    addStringPrefix(name);
                    addIndexPrefix(localIndex);
                    addToken(Token.CATCH_SCOPE);
                    addUint8(scopeIndex != 0 ? 1 : 0);
                    stackChange(-1);
                }
                break;

            case Token.THROW:
                updateLineNumber(node);
                visitExpression(child, 0);
                addToken(Token.THROW);
                addUint16(lineNumber & 0xFFFF);
                stackChange(-1);
                break;

            case Token.RETHROW:
                updateLineNumber(node);
                addIndexOp(Token.RETHROW, getLocalBlockRef(node));
                break;

            case Token.RETURN:
                updateLineNumber(node);
                if (node.getIntProp(Node.GENERATOR_END_PROP, 0) != 0) {
                    if ((child == null)
                            || (compilerEnv.getLanguageVersion() < Context.VERSION_ES6)) {
                        // End generator function with no result, or old language version
                        // in which generators never return a result.
                        addIcode(Icode.GENERATOR_END);
                        addUint16(lineNumber & 0xFFFF);
                    } else {
                        visitExpression(child, ECF_TAIL);
                        addIcode(Icode.GENERATOR_RETURN);
                        addUint16(lineNumber & 0xFFFF);
                        stackChange(-1);
                    }

                } else {
                    if (child == null) {
                        addIcode(Icode.RETUNDEF);
                    } else {
                        visitExpression(child, ECF_TAIL);
                        addToken(Token.RETURN);
                        stackChange(-1);
                    }
                }
                break;

            case Token.RETURN_RESULT:
                updateLineNumber(node);
                addToken(Token.RETURN_RESULT);
                break;

            case Token.ENUM_INIT_KEYS:
            case Token.ENUM_INIT_VALUES:
            case Token.ENUM_INIT_ARRAY:
            case Token.ENUM_INIT_VALUES_IN_ORDER:
                visitExpression(child, 0);
                addIndexOp(type, getLocalBlockRef(node));
                stackChange(-1);
                break;

            case Icode.GENERATOR:
                break;

            default:
                throw badTree(node);
        }

        if (stackDepth != initialStackDepth) {
            throw Kit.codeBug();
        }
    }

    private void visitEnterScope(Node node, Node child) {
        addToken(Token.ENTER_SCOPE);
        stackChange(1);
        Object[] names = (Object[]) node.getProp(Node.OBJECT_IDS_PROP);
        boolean[] consts = (boolean[]) node.getProp(Node.CONST_IDS_PROP);
        int i = 0;
        while (child != null) {
            if (consts != null && consts[i]) {
                // The declaration in the body of the scope initializes this one,
                // so there is no initializer to evaluate here.
                addStringOp(Icode.DEF_CONST, (String) names[i]);
            } else {
                addIcode(Icode.DUP);
                stackChange(1);
                visitExpression(child, 0);
                addStringOp(Token.SETNAME, (String) names[i]);
                addIcode(Icode.POP);
                stackChange(-2);
            }
            child = child.getNext();
            i++;
        }
        addIcode(Icode.POP);
        stackChange(-1);
    }

    private void visitExpression(Node node, int contextFlags) {
        int type = node.getType();
        Node child = node.getFirstChild();
        int savedStackDepth = stackDepth;
        switch (type) {
            case Token.FUNCTION:
                {
                    int fnIndex = node.getExistingIntProp(Node.FUNCTION_PROP);
                    FunctionNode fn = scriptOrFn.getFunctionNode(fnIndex);
                    // See comments in visitStatement for Token.FUNCTION case
                    if (fn.getFunctionType() != FunctionNode.FUNCTION_EXPRESSION
                            && fn.getFunctionType() != FunctionNode.ARROW_FUNCTION) {
                        throw Kit.codeBug();
                    }
                    if (fn.isMethodDefinition()) {
                        addIndexOp(Icode.METHOD_EXPR, fnIndex);
                    } else {
                        addIndexOp(Icode.CLOSURE_EXPR, fnIndex);
                    }
                    stackChange(1);
                }
                break;

            case Token.LOCAL_LOAD:
                {
                    int localIndex = getLocalBlockRef(node);
                    addIndexOp(Token.LOCAL_LOAD, localIndex);
                    stackChange(1);
                }
                break;

            case Token.COMMA:
                {
                    Node lastChild = node.getLastChild();
                    while (child != lastChild) {
                        visitExpression(child, 0);
                        addIcode(Icode.POP);
                        stackChange(-1);
                        child = child.getNext();
                    }
                    // Preserve tail context flag if any
                    visitExpression(child, contextFlags & ECF_TAIL);
                }
                break;

            case Token.USE_STACK:
                // Indicates that stack was modified externally,
                // like placed catch object
                stackChange(1);
                break;

            case Token.OBJECT_REST:
                {
                    // Handle object rest operation: {...rest} in destructuring
                    visitExpression(child, 0); // source object
                    Object[] excludedKeys = (Object[]) node.getProp(Node.OBJECT_IDS_PROP);

                    // Count static vs computed keys and build static key indices array
                    int computedKeyCount = 0;
                    java.util.List<Integer> staticKeyIndices = new java.util.ArrayList<>();
                    for (Object key : excludedKeys) {
                        if (key instanceof Node) {
                            computedKeyCount++;
                        } else {
                            String keyStr = key.toString();
                            int keyIndex = strings.getOrDefault(keyStr, -1);
                            if (keyIndex == -1) {
                                keyIndex = strings.size();
                                strings.put(keyStr, keyIndex);
                            }
                            staticKeyIndices.add(keyIndex);
                        }
                    }

                    // Store static key indices in literalIds
                    int staticKeysLiteralId = literalIds.size();
                    int[] staticKeyArray = staticKeyIndices.stream().mapToInt(i -> i).toArray();
                    literalIds.add(staticKeyArray);

                    // Evaluate & push computed keys onto stack
                    for (Object key : excludedKeys) {
                        if (key instanceof Node) {
                            visitExpression((Node) key, 0); // Evaluate computed key expression
                        }
                    }

                    // Bytecode: [Icode.OBJECT_REST] [literalId:index] [computedKeyCount:uint8]
                    addIndexOp(Icode.OBJECT_REST, staticKeysLiteralId);
                    addUint8(computedKeyCount);

                    stackChange(-computedKeyCount); // Computed keys removed from stack
                }
                break;

            case Token.REF_CALL:
            case Token.CALL:
            case Token.NEW:
                {
                    boolean isOptionalChainingCall =
                            node.getIntProp(Node.OPTIONAL_CHAINING, 0) == 1;
                    CompleteOptionalCallJump completeOptionalCallJump = null;
                    if (type == Token.NEW) {
                        visitExpression(child, 0);
                    } else {
                        completeOptionalCallJump =
                                generateCallFunAndThis(child, isOptionalChainingCall);
                        if (completeOptionalCallJump != null) {
                            resolveForwardGoto(completeOptionalCallJump.putArgsAndDoCallLabel);
                        }
                    }
                    int argCount = 0;
                    while ((child = child.getNext()) != null) {
                        visitExpression(child, 0);
                        ++argCount;
                    }
                    int callType = node.getIntProp(Node.SPECIALCALL_PROP, Node.NON_SPECIALCALL);
                    if (type != Token.REF_CALL && callType != Node.NON_SPECIALCALL) {
                        // embed line number and source filename
                        addIndexOp(Icode.CALLSPECIAL, argCount);
                        addUint8(callType);
                        addUint8(type == Token.NEW ? 1 : 0);
                        addUint16(lineNumber & 0xFFFF);
                    } else if (node.getIntProp(Node.SUPER_PROPERTY_ACCESS, 0) == 1) {
                        addIndexOp(Icode.CALL_ON_SUPER, argCount);
                    } else {
                        // Only use the tail call optimization if we're not in a try
                        // or we're not generating debug info (since the
                        // optimization will confuse the debugger)
                        if (type == Token.CALL
                                && (contextFlags & ECF_TAIL) != 0
                                && !compilerEnv.isGenerateDebugInfo()
                                && !itsInTryFlag) {
                            type = Icode.TAIL_CALL;
                        }
                        addIndexOp(type, argCount);
                    }
                    // adjust stack
                    if (type == Token.NEW) {
                        // new: f, args -> result
                        stackChange(-argCount);
                    } else {
                        // call: f, thisObj, args -> result
                        // ref_call: f, thisObj, args -> ref
                        stackChange(-1 - argCount);
                    }
                    if (argCount > itsData.maxCalleeArgs) {
                        itsData.maxCalleeArgs = argCount;
                    }

                    if (completeOptionalCallJump != null) {
                        resolveForwardGoto(completeOptionalCallJump.afterLabel);
                    }
                }
                break;

            case Token.AND:
            case Token.OR:
                {
                    visitExpression(child, 0);
                    addIcode(Icode.DUP);
                    stackChange(1);
                    int afterSecondJumpStart = iCodeTop;
                    int jump = (type == Token.AND) ? Token.IFNE : Token.IFEQ;
                    addGotoOp(jump);
                    stackChange(-1);
                    addIcode(Icode.POP);
                    stackChange(-1);
                    child = child.getNext();
                    // Preserve tail context flag if any
                    visitExpression(child, contextFlags & ECF_TAIL);
                    resolveForwardGoto(afterSecondJumpStart);
                }
                break;

            case Token.HOOK:
                {
                    Node ifThen = child.getNext();
                    Node ifElse = ifThen.getNext();
                    visitExpression(child, 0);
                    int elseJumpStart = iCodeTop;
                    addGotoOp(Token.IFNE);
                    stackChange(-1);
                    // Preserve tail context flag if any
                    visitExpression(ifThen, contextFlags & ECF_TAIL);
                    int afterElseJumpStart = iCodeTop;
                    addGotoOp(Token.GOTO);
                    resolveForwardGoto(elseJumpStart);
                    stackDepth = savedStackDepth;
                    // Preserve tail context flag if any
                    visitExpression(ifElse, contextFlags & ECF_TAIL);
                    resolveForwardGoto(afterElseJumpStart);
                }
                break;

            case Token.GETPROP:
            case Token.GETPROPNOWARN:
                visitExpression(child, 0);
                child = child.getNext();
                if (node.getIntProp(Node.OPTIONAL_CHAINING, 0) == 1) {
                    // Jump if null or undefined
                    addIcode(Icode.DUP);
                    stackChange(1);
                    int putUndefinedLabel = iCodeTop;
                    addGotoOp(Icode.IF_NULL_UNDEF);
                    stackChange(-1);

                    // Access property
                    addStringOp(type, child.getString());
                    int afterLabel = iCodeTop;
                    addGotoOp(Token.GOTO);

                    // Put undefined
                    resolveForwardGoto(putUndefinedLabel);
                    addIcode(Icode.POP);
                    addIcode(Icode.UNDEF);
                    resolveForwardGoto(afterLabel);
                } else if (node.getIntProp(Node.SUPER_PROPERTY_ACCESS, 0) == 1) {
                    addStringOp(
                            type == Token.GETPROP ? Token.GETPROP_SUPER : Token.GETPROPNOWARN_SUPER,
                            child.getString());
                } else {
                    addStringOp(type, child.getString());
                }
                break;

            case Token.DELPROP:
                boolean isName = child.getType() == Token.BINDNAME;
                visitExpression(child, 0);
                child = child.getNext();
                if (node.getIntProp(Node.OPTIONAL_CHAINING, 0) == 1) {
                    addIcode(Icode.DUP);
                    stackChange(1);
                    int putTrueLabel = iCodeTop;
                    addGotoOp(Icode.IF_NULL_UNDEF);
                    stackChange(-1);

                    visitExpression(child, 0);
                    addToken(Token.DELPROP);
                    stackChange(-1);
                    int afterLabel = iCodeTop;
                    addGotoOp(Token.GOTO);

                    // Nothing to delete, the property expression is not evaluated
                    resolveForwardGoto(putTrueLabel);
                    addIcode(Icode.POP);
                    addToken(Token.TRUE);
                    resolveForwardGoto(afterLabel);
                    break;
                }
                visitExpression(child, 0);
                if (node.getIntProp(Node.SUPER_PROPERTY_ACCESS, 0) == 1) {
                    addIcode(Icode.DELPROP_SUPER);
                } else if (isName) {
                    // special handling for delete name
                    addIcode(Icode.DELNAME);
                } else {
                    addToken(Token.DELPROP);
                }
                stackChange(-1);
                break;

            case Token.GETELEM:
                visitExpression(child, 0);
                child = child.getNext();
                if (node.getIntProp(Node.OPTIONAL_CHAINING, 0) == 1) {
                    addIcode(Icode.DUP);
                    stackChange(1);
                    int putUndefinedLabel = iCodeTop;
                    addGotoOp(Icode.IF_NULL_UNDEF);
                    stackChange(-1);

                    // Infix op
                    finishGetElemGeneration(child);
                    int afterLabel = iCodeTop;
                    addGotoOp(Token.GOTO);

                    // Put undefined
                    resolveForwardGoto(putUndefinedLabel);
                    addIcode(Icode.POP);
                    addIcode(Icode.UNDEF);
                    resolveForwardGoto(afterLabel);
                } else if (node.getIntProp(Node.SUPER_PROPERTY_ACCESS, 0) == 1) {
                    visitExpression(child, 0);
                    addToken(Token.GETELEM_SUPER);
                    stackChange(-1);
                } else {
                    finishGetElemGeneration(child);
                }
                break;

            case Token.BITAND:
            case Token.BITOR:
            case Token.BITXOR:
            case Token.LSH:
            case Token.RSH:
            case Token.URSH:
            case Token.ADD:
            case Token.SUB:
            case Token.MOD:
            case Token.DIV:
            case Token.MUL:
            case Token.EXP:
            case Token.EQ:
            case Token.NE:
            case Token.SHEQ:
            case Token.SHNE:
            case Token.IN:
            case Token.INSTANCEOF:
            case Token.LE:
            case Token.LT:
            case Token.GE:
            case Token.GT:
                visitExpression(child, 0);
                child = child.getNext();
                visitExpression(child, 0);
                addToken(type);
                stackChange(-1);
                break;

            case Token.STRING_CONCAT:
                visitExpression(child, 0);
                child = child.getNext();
                visitExpression(child, 0);
                addToken(type);
                stackChange(-1);
                break;

            case Token.POS:
            case Token.NEG:
            case Token.NOT:
            case Token.BITNOT:
            case Token.TYPEOF:
            case Token.VOID:
                visitExpression(child, 0);
                if (type == Token.VOID) {
                    addIcode(Icode.POP);
                    addIcode(Icode.UNDEF);
                } else {
                    addToken(type);
                }
                break;

            case Token.GET_REF:
            case Token.DEL_REF:
                visitExpression(child, 0);
                if (node.getIntProp(Node.OPTIONAL_CHAINING, 0) == 1) {
                    // On the stack we'll have either the Ref or undefined
                    addIcode(Icode.DUP);
                    stackChange(1);

                    // If it's null or undefined, just jump ahead
                    int afterLabel = iCodeTop;
                    addGotoOp(Icode.IF_NULL_UNDEF);
                    stackChange(-1);

                    // Otherwise do the GET_REF
                    addToken(type);

                    resolveForwardGoto(afterLabel);
                } else {
                    addToken(type);
                }
                break;

            case Token.SETPROP:
            case Token.SETPROP_OP:
                {
                    visitExpression(child, 0);
                    child = child.getNext();
                    String property = child.getString();
                    child = child.getNext();
                    if (type == Token.SETPROP_OP) {
                        addIcode(Icode.DUP);
                        stackChange(1);
                        addStringOp(
                                node.getIntProp(Node.SUPER_PROPERTY_ACCESS, 0) == 1
                                        ? Token.GETPROP_SUPER
                                        : Token.GETPROP,
                                property);
                        // Compensate for the following USE_STACK
                        stackChange(-1);
                    }
                    visitExpression(child, 0);
                    addStringOp(
                            node.getIntProp(Node.SUPER_PROPERTY_ACCESS, 0) == 1
                                    ? Token.SETPROP_SUPER
                                    : Token.SETPROP,
                            property);
                    stackChange(-1);
                }
                break;

            case Token.SETELEM:
            case Token.SETELEM_OP:
                visitExpression(child, 0);
                child = child.getNext();
                visitExpression(child, 0);
                child = child.getNext();
                if (type == Token.SETELEM_OP) {
                    addIcode(Icode.DUP2);
                    stackChange(2);
                    addToken(Token.GETELEM);
                    stackChange(-1);
                    // Compensate for the following USE_STACK
                    stackChange(-1);
                }
                visitExpression(child, 0);
                addToken(
                        node.getIntProp(Node.SUPER_PROPERTY_ACCESS, 0) == 1
                                ? Token.SETELEM_SUPER
                                : Token.SETELEM);
                stackChange(-2);
                break;

            case Token.SET_REF:
            case Token.SET_REF_OP:
                visitExpression(child, 0);
                child = child.getNext();
                if (type == Token.SET_REF_OP) {
                    addIcode(Icode.DUP);
                    stackChange(1);
                    addToken(Token.GET_REF);
                    // Compensate for the following USE_STACK
                    stackChange(-1);
                }
                visitExpression(child, 0);
                addToken(Token.SET_REF);
                stackChange(-1);
                break;

            case Token.STRICT_SETNAME:
            case Token.SETNAME:
                {
                    String name = child.getString();
                    visitExpression(child, 0);
                    child = child.getNext();
                    visitExpression(child, 0);
                    addStringOp(type, name);
                    stackChange(-1);
                }
                break;

            case Token.SETCONST:
                {
                    String name = child.getString();
                    visitExpression(child, 0);
                    child = child.getNext();
                    visitExpression(child, 0);
                    addStringOp(Icode.SETCONST, name);
                    stackChange(-1);
                }
                break;

            case Token.TYPEOFNAME:
                {
                    int index = -1;
                    // use typeofname if an activation frame exists
                    // since the vars all exist there instead of in jregs
                    if (itsInFunctionFlag && !builder.requiresActivationFrame)
                        index = scriptOrFn.getIndexForNameNode(node);
                    if (index == -1) {
                        addStringOp(Icode.TYPEOFNAME, node.getString());
                        stackChange(1);
                    } else {
                        addVarOp(Token.GETVAR, index);
                        stackChange(1);
                        addToken(Token.TYPEOF);
                    }
                }
                break;

            case Token.BINDNAME:
            case Token.NAME:
            case Token.STRING:
                addStringOp(type, node.getString());
                stackChange(1);
                break;

            case Token.INC:
            case Token.DEC:
                visitIncDec(node, child);
                break;

            case Token.NUMBER:
                {
                    double num = node.getDouble();
                    addNumber(num);
                }
                break;

            case Token.GETVAR:
                {
                    if (builder.requiresActivationFrame) Kit.codeBug();
                    int index = scriptOrFn.getIndexForNameNode(node);
                    addVarOp(Token.GETVAR, index);
                    stackChange(1);
                }
                break;

            case Token.SETVAR:
                {
                    if (builder.requiresActivationFrame) Kit.codeBug();
                    int index = scriptOrFn.getIndexForNameNode(child);
                    child = child.getNext();
                    visitExpression(child, 0);
                    addVarOp(Token.SETVAR, index);
                }
                break;

            case Token.SETCONSTVAR:
            case Token.INITCONSTVAR:
                {
                    if (builder.requiresActivationFrame) Kit.codeBug();
                    int index = scriptOrFn.getIndexForNameNode(child);
                    child = child.getNext();
                    visitExpression(child, 0);
                    addVarOp(type, index);
                }
                break;

            case Token.NULL:
            case Token.THIS:
            case Token.SUPER:
            case Token.THISFN:
            case Token.NEW_TARGET:
            case Token.FALSE:
            case Token.TRUE:
                addToken(type);
                stackChange(1);
                break;

            case Token.UNDEFINED:
                addIcode(Icode.UNDEF);
                stackChange(1);
                break;

            case Token.ENUM_NEXT:
            case Token.ENUM_ID:
                addIndexOp(type, getLocalBlockRef(node));
                stackChange(1);
                break;

            case Token.BIGINT:
                addBigInt(node.getBigInt());
                stackChange(1);
                break;

            case Token.REGEXP:
                {
                    int index = node.getExistingIntProp(Node.REGEXP_PROP);
                    addIndexOp(Token.REGEXP, index);
                    stackChange(1);
                }
                break;

            case Token.ARRAYLIT:
            case Token.OBJECTLIT:
                visitLiteral(node, child);
                break;

            case Token.ARRAYCOMP:
                visitArrayComprehension(node, child, child.getNext());
                break;

            case Token.REF_SPECIAL:
                visitExpression(child, 0);
                if (node.getIntProp(Node.OPTIONAL_CHAINING, 0) == 1) {
                    // Jump if null or undefined
                    addIcode(Icode.DUP);
                    stackChange(1);
                    int putUndefinedLabel = iCodeTop;
                    addGotoOp(Icode.IF_NULL_UNDEF);
                    stackChange(-1);

                    // Access property
                    addStringOp(type, (String) node.getProp(Node.NAME_PROP));
                    int afterLabel = iCodeTop;
                    addGotoOp(Token.GOTO);

                    // Put undefined
                    resolveForwardGoto(putUndefinedLabel);
                    addIcode(Icode.POP);
                    addIcode(Icode.UNDEF);
                    resolveForwardGoto(afterLabel);
                } else {
                    addStringOp(type, (String) node.getProp(Node.NAME_PROP));
                }
                break;

            case Token.REF_MEMBER:
            case Token.REF_NS_MEMBER:
            case Token.REF_NAME:
            case Token.REF_NS_NAME:
                {
                    int memberTypeFlags = node.getIntProp(Node.MEMBER_TYPE_PROP, 0);
                    // generate possible target, possible namespace and member
                    int childCount = 0;
                    do {
                        visitExpression(child, 0);
                        ++childCount;
                        child = child.getNext();
                    } while (child != null);
                    addIndexOp(type, memberTypeFlags);
                    stackChange(1 - childCount);
                }
                break;

            case Token.DOTQUERY:
                {
                    int queryPC;
                    updateLineNumber(node);
                    visitExpression(child, 0);
                    addIcode(Icode.ENTERDQ);
                    stackChange(-1);
                    queryPC = iCodeTop;
                    visitExpression(child.getNext(), 0);
                    addBackwardGoto(Icode.LEAVEDQ, queryPC);
                }
                break;

            case Token.DEFAULTNAMESPACE:
            case Token.ESCXMLATTR:
            case Token.ESCXMLTEXT:
                visitExpression(child, 0);
                addToken(type);
                break;

            case Token.YIELD:
            case Token.YIELD_STAR:
                if (child != null) {
                    visitExpression(child, 0);
                } else {
                    addIcode(Icode.UNDEF);
                    stackChange(1);
                }
                if (type == Token.YIELD) {
                    addToken(Token.YIELD);
                } else {
                    addIcode(Icode.YIELD_STAR);
                }
                addUint16(node.getLineno() & 0xFFFF);
                break;

            case Token.WITHEXPR:
                {
                    Node enterWith = node.getFirstChild();
                    Node with = enterWith.getNext();
                    visitExpression(enterWith.getFirstChild(), 0);
                    addToken(Token.ENTERWITH);
                    stackChange(-1);
                    visitExpression(with.getFirstChild(), 0);
                    addToken(Token.LEAVE_SCOPE);
                    break;
                }

            case Token.SCOPEEXPR:
                {
                    Node enterScope = node.getFirstChild();
                    Node expr = enterScope.getNext();
                    visitEnterScope(enterScope, enterScope.getFirstChild());
                    visitExpression(expr.getFirstChild(), 0);
                    addToken(Token.LEAVE_SCOPE);
                    break;
                }

            case Token.TEMPLATE_LITERAL:
                visitTemplateLiteral(node);
                break;

            case Token.NULLISH_COALESCING:
                {
                    visitExpression(child, 0);
                    child = child.getNext();

                    addIcode(Icode.DUP);
                    stackChange(1);
                    int end = iCodeTop;
                    addGotoOp(Icode.IF_NOT_NULL_UNDEF);
                    stackChange(-1);

                    addIcode(Icode.POP);
                    visitExpression(child, 0);
                    stackChange(-1);

                    resolveForwardGoto(end);
                    break;
                }

            default:
                throw badTree(node);
        }
        if (savedStackDepth + 1 != stackDepth) {
            Kit.codeBug();
        }
    }

    private void addNumber(double num) {
        int inum = (int) num;
        if (inum == num) {
            if (inum == 0) {
                addIcode(Icode.ZERO);
                // Check for negative zero
                if (1.0 / num < 0.0) {
                    addToken(Token.NEG);
                }
            } else if (inum == 1) {
                addIcode(Icode.ONE);
            } else if ((short) inum == inum) {
                addIcode(Icode.SHORTNUMBER);
                // write short as uin16 bit pattern
                addUint16(inum & 0xFFFF);
            } else {
                addIcode(Icode.INTNUMBER);
                addInt(inum);
            }
        } else {
            int index = getDoubleIndex(num);
            addIndexOp(Token.NUMBER, index);
        }
        stackChange(1);
    }

    private void finishGetElemGeneration(Node child) {
        visitExpression(child, 0);
        addToken(Token.GETELEM);
        stackChange(-1);
    }

    private CompleteOptionalCallJump generateCallFunAndThis(
            Node left, boolean isOptionalChainingCall) {
        // Generate code to place on stack function and thisObj
        int type = left.getType();
        switch (type) {
            case Token.NAME:
                {
                    String name = left.getString();
                    // stack: ... -> ... function thisObj
                    if (isOptionalChainingCall) {
                        addStringOp(Icode.NAME_AND_THIS_OPTIONAL, name);
                        stackChange(2);
                        return completeOptionalCallJump();
                    } else {
                        addStringOp(Icode.NAME_AND_THIS, name);
                        stackChange(2);
                    }
                    break;
                }
            case Token.GETPROP:
            case Token.GETELEM:
                {
                    Node target = left.getFirstChild();
                    visitExpression(target, 0);
                    Node id = target.getNext();
                    if (type == Token.GETPROP) {
                        String property = id.getString();
                        // stack: ... target -> ... function thisObj
                        if (isOptionalChainingCall) {
                            addStringOp(Icode.PROP_AND_THIS_OPTIONAL, property);
                            stackChange(1);
                            return completeOptionalCallJump();
                        } else {
                            addStringOp(Icode.PROP_AND_THIS, property);
                            stackChange(1);
                        }
                    } else {
                        visitExpression(id, 0);
                        // stack: ... target id -> ... function thisObj
                        if (isOptionalChainingCall) {
                            addIcode(Icode.ELEM_AND_THIS_OPTIONAL);
                            return completeOptionalCallJump();
                        } else {
                            addIcode(Icode.ELEM_AND_THIS);
                        }
                    }
                    break;
                }
            default:
                // Including Token.GETVAR
                visitExpression(left, 0);
                // stack: ... value -> ... function thisObj
                if (isOptionalChainingCall) {
                    addIcode(Icode.VALUE_AND_THIS_OPTIONAL);
                    stackChange(1);
                    return completeOptionalCallJump();
                } else {
                    addIcode(Icode.VALUE_AND_THIS);
                    stackChange(1);
                }
                break;
        }
        return null;
    }

    private CompleteOptionalCallJump completeOptionalCallJump() {
        // If it's null or undefined, pop undefined and skip the arguments and call
        addIcode(Icode.DUP);
        stackChange(1);
        int putArgsAndDoCallLabel = iCodeTop;
        addGotoOp(Icode.IF_NOT_NULL_UNDEF);
        stackChange(-1);

        // Put undefined
        addIcode(Icode.POP);
        addIcode(Icode.UNDEF);
        int afterLabel = iCodeTop;
        addGotoOp(Token.GOTO);

        return new CompleteOptionalCallJump(putArgsAndDoCallLabel, afterLabel);
    }

    private void visitIncDec(Node node, Node child) {
        int incrDecrMask = node.getExistingIntProp(Node.INCRDECR_PROP);
        int childType = child.getType();

        if (child.getIntProp(Node.SUPER_PROPERTY_ACCESS, 0) == 1) {
            visitSuperIncDec(node, child, childType, incrDecrMask);
            return;
        }

        switch (childType) {
            case Token.GETVAR:
                {
                    if (builder.requiresActivationFrame) Kit.codeBug();
                    int i = scriptOrFn.getIndexForNameNode(child);
                    addVarOp(Icode.VAR_INC_DEC, i);
                    addUint8(incrDecrMask);
                    stackChange(1);
                    break;
                }
            case Token.NAME:
                {
                    String name = child.getString();
                    addStringOp(Icode.NAME_INC_DEC, name);
                    addUint8(incrDecrMask);
                    stackChange(1);
                    break;
                }
            case Token.GETPROP:
                {
                    Node object = child.getFirstChild();
                    visitExpression(object, 0);
                    String property = object.getNext().getString();
                    addStringOp(Icode.PROP_INC_DEC, property);
                    addUint8(incrDecrMask);
                    break;
                }
            case Token.GETELEM:
                {
                    Node object = child.getFirstChild();
                    visitExpression(object, 0);
                    Node index = object.getNext();
                    visitExpression(index, 0);
                    addIcode(Icode.ELEM_INC_DEC);
                    addUint8(incrDecrMask);
                    stackChange(-1);
                    break;
                }
            case Token.GET_REF:
                {
                    Node ref = child.getFirstChild();
                    visitExpression(ref, 0);
                    addIcode(Icode.REF_INC_DEC);
                    addUint8(incrDecrMask);
                    break;
                }
            default:
                {
                    throw badTree(node);
                }
        }
    }

    // Handles super.x++ and variants thereof. We don't want to create new icode in the interpreter
    // for this edge case, so we will transform this into something like super.x = super.x + 1
    private void visitSuperIncDec(Node node, Node child, int childType, int incrDecrMask) {
        Node object = child.getFirstChild();

        if (childType == Token.GETELEM) {
            visitSuperElemIncDec(object, incrDecrMask);
            return;
        }
        if (childType != Token.GETPROP) {
            throw badTree(node);
        }
        String property = object.getNext().getString();

        // Push the old value on the stack
        visitExpression(object, 0); // stack: [super]
        addIcode(Icode.DUP); // stack: [super, super]
        stackChange(+1);
        addStringOp(Token.GETPROP_SUPER, property); // stack: [super, p]

        // ToNumeric the old value: a postfix expression evaluates to the converted value
        addIcode(Icode.TO_NUMERIC); // stack: [super, p]

        // If it's a postfix expression, we copy the old value
        // If it's postfix, we only need the _new_ value on the stack
        if ((incrDecrMask & Node.POST_FLAG) != 0) {
            addIcode(Icode.DUP_X1); // stack: postfix [p, super, p], prefix: [super, p]
            stackChange(+1);
        }

        // Increment or decrement the new value
        addIcode(Icode.NUMERIC_INC_DEC); // stack: prefix [p, super, p+-1], postfix: [super, p+-1]
        addUint8(incrDecrMask);

        // Assign the new value to the property
        addStringOp(Token.SETPROP_SUPER, property); // stack: prefix [p, p+-1], postfix: [p+-1]
        stackChange(-1);

        // If it was a postfix, just drop the new value
        if ((incrDecrMask & Node.POST_FLAG) != 0) {
            addIcode(Icode.POP); // stack: [p]
            stackChange(-1);
        }
    }

    // Handles super[k]++ and variants thereof, evaluating k only once
    private void visitSuperElemIncDec(Node object, int incrDecrMask) {
        visitExpression(object, 0); // stack: [super]
        visitExpression(object.getNext(), 0); // stack: [super, k]
        addIcode(Icode.DUP2); // stack: [super, k, super, k]
        stackChange(+2);
        addToken(Token.GETELEM_SUPER); // stack: [super, k, p]
        stackChange(-1);

        // ToNumeric the old value: a postfix expression evaluates to the converted value
        addIcode(Icode.TO_NUMERIC);

        if ((incrDecrMask & Node.POST_FLAG) != 0) {
            addIcode(Icode.DUP_X2); // stack: [p, super, k, p]
            stackChange(+1);
        }

        addIcode(Icode.NUMERIC_INC_DEC); // stack: [..., super, k, p+-1]
        addUint8(incrDecrMask);
        addToken(Token.SETELEM_SUPER); // stack: postfix [p, p+-1], prefix: [p+-1]
        stackChange(-2);

        if ((incrDecrMask & Node.POST_FLAG) != 0) {
            addIcode(Icode.POP); // stack: [p]
            stackChange(-1);
        }
    }

    private void visitLiteral(Node node, Node child) {
        int type = node.getType();
        if (type == Token.ARRAYLIT) {
            visitArrayLiteral(node, child);
        } else if (type == Token.OBJECTLIT) {
            visitObjectLiteral(node, child);
        } else {
            throw badTree(node);
        }
    }

    private void visitObjectLiteralWithSpread(
            Node node, Node child, Object[] propertyIds, int count) {
        addIcode(Icode.REG_IND4);
        addInt(-count - 1); // -1 to enforce it's negative even for {...x}
        addIcode(Icode.LITERAL_NEW_OBJECT);
        addUint8(0); // unused
        stackChange(+2);

        int i = 0;
        while (child != null) {
            Object propertyId = propertyIds == null ? null : propertyIds[i];

            if (propertyId instanceof Node) {
                // Might be a node of type Token.COMPUTED_PROPERTY wrapping the actual expression,
                // or a spread node.
                Node propNode = (Node) propertyId;
                visitExpression(propNode.getFirstChild(), 0);

                if (((Node) propertyId).type == Token.DOTDOTDOT) {
                    // It's actually a spread! We need to do a "continue" to avoid setting it as key
                    addIcode(Icode.SPREAD);
                    // Always emit a 2-byte operand so Icode.SPREAD is fixed-width (3 bytes).
                    // Object-literal spread never uses sourcePositions, so emit 0.
                    addUint16(0);
                    stackChange(-1);
                    child = child.getNext();
                    i++;
                    continue;
                }
            } else if (propertyId instanceof String) {
                addStringOp(Token.STRING, (String) propertyId);
                stackChange(1);
            } else if (propertyId instanceof Integer) {
                addNumber((Integer) propertyId);
            } else {
                throw badTree(node);
            }
            addIcode(Icode.LITERAL_KEY_SET);
            stackChange(-1);
            // Value
            visitLiteralValue(child);
            child = child.getNext();
            i++;
        }

        addToken(Token.OBJECTLIT);
        stackChange(-1);
    }

    private void visitObjectLiteral(Node node, Node child) {
        Object[] propertyIds = (Object[]) node.getProp(Node.OBJECT_IDS_PROP);
        int count = propertyIds == null ? 0 : propertyIds.length;

        int numberOfSpread = node.getIntProp(Node.NUMBER_OF_SPREAD, 0);
        if (numberOfSpread > 0) {
            visitObjectLiteralWithSpread(node, child, propertyIds, count - numberOfSpread);
            return;
        }

        boolean hasAnyComputedProperty =
                propertyIds != null
                        && Arrays.stream(propertyIds).anyMatch(id -> id instanceof Node);
        int nextLiteralIndex = literalIds.size();
        literalIds.add(propertyIds);

        addIndexOp(Icode.LITERAL_NEW_OBJECT, nextLiteralIndex);
        addUint8(hasAnyComputedProperty ? 1 : 0);
        stackChange(2);

        int i = 0;
        while (child != null) {
            // Computed key
            Object propertyId = propertyIds == null ? null : propertyIds[i];
            if (propertyId instanceof Node) {
                // Will be a node of type Token.COMPUTED_PROPERTY wrapping the actual expression
                Node computedPropertyNode = (Node) propertyId;
                visitExpression(computedPropertyNode.first, 0);
                addIcode(Icode.LITERAL_KEY_SET);
                stackChange(-1);
            }

            // Value
            visitLiteralValue(child);
            child = child.getNext();
            i++;
        }

        addToken(Token.OBJECTLIT);

        stackChange(-1);
    }

    private void visitArrayLiteral(Node node, Node child) {
        int count = 0;
        for (Node n = child; n != null; n = n.getNext()) {
            ++count;
        }

        int numberOfSpread = node.getIntProp(Node.NUMBER_OF_SPREAD, 0);
        int[] skipIndexes = (int[]) node.getProp(Node.SKIP_INDEXES_PROP);

        // compute source positions if we have skip indexes
        int[] sourcePositions = null;
        if (skipIndexes != null) {
            sourcePositions = new int[count];
            int sourcePos = 0;
            int skipIdx = 0;
            for (int i = 0; i < count; i++) {
                while (skipIdx < skipIndexes.length && skipIndexes[skipIdx] == sourcePos) {
                    sourcePos++;
                    skipIdx++;
                }
                sourcePositions[i] = sourcePos;
                sourcePos++;
            }
        }

        // Store skip indexes in literalIds if present
        int skipIndexesId = -1;
        if (skipIndexes != null) {
            skipIndexesId = literalIds.size();
            literalIds.add(skipIndexes);
        }

        addIndexOp(Icode.LITERAL_NEW_ARRAY, count - numberOfSpread);
        addUint16(skipIndexesId + 1);
        stackChange(1);

        int childIdx = 0;
        while (child != null) {
            if (child.getType() == Token.DOTDOTDOT) {
                visitExpression(child.getFirstChild(), 0);
                addIcode(Icode.SPREAD);
                if (skipIndexes != null) {
                    addUint16(sourcePositions[childIdx]);
                } else {
                    addUint16(0);
                }
                stackChange(-1);
            } else {
                visitLiteralValue(child);
            }
            child = child.getNext();
            childIdx++;
        }

        if (skipIndexes == null) {
            addToken(Token.ARRAYLIT);
        } else {
            addIndexOp(Icode.SPARE_ARRAYLIT, skipIndexesId);
        }
    }

    private void visitLiteralValue(Node child) {
        int childType = child.getType();
        if (childType == Token.GET) {
            visitExpression(child.getFirstChild(), 0);
            addIcode(Icode.LITERAL_GETTER);
        } else if (childType == Token.SET) {
            visitExpression(child.getFirstChild(), 0);
            addIcode(Icode.LITERAL_SETTER);
        } else if (childType == Token.METHOD) {
            visitExpression(child.getFirstChild(), 0);
            addIcode(Icode.LITERAL_SET);
        } else {
            visitExpression(child, 0);
            addIcode(Icode.LITERAL_SET);
        }
        stackChange(-1);
    }

    private void visitTemplateLiteral(Node node) {
        int index = node.getExistingIntProp(Node.TEMPLATE_LITERAL_PROP);
        addIndexOp(Icode.TEMPLATE_LITERAL_CALLSITE, index);
        stackChange(1);
    }

    private void visitArrayComprehension(Node node, Node initStmt, Node expr) {
        // A bit of a hack: array comprehensions are implemented using
        // statement nodes for the iteration, yet they appear in an
        // expression context. So we pass the current stack depth to
        // visitStatement so it can check that the depth is not altered
        // by statements.
        visitStatement(initStmt, stackDepth);
        visitExpression(expr, 0);
    }

    private static Node getFinallyAtTarget(Node finallyTarget) {
        Node fBlock = finallyTarget.getNext();
        if (fBlock == null || fBlock.getType() != Token.FINALLY) throw Kit.codeBug();
        return fBlock;
    }

    /**
     * Get the entry target for the copy of a finally block that is reached with the given stack
     * depth. Every JSR to a finally block precedes the FINALLY node, so all the copies needed are
     * known by the time it is generated.
     */
    private Node getFinallyEntry(Node fBlock, int depth) {
        FinallyCopy copy =
                finallyCopies
                        .computeIfAbsent(fBlock, k -> new LinkedHashMap<>())
                        .computeIfAbsent(depth, k -> new FinallyCopy());
        copy.localTop = Math.max(copy.localTop, localTop);
        return copy.entry;
    }

    private static final class FinallyCopy {
        final Node entry = Node.newTarget();
        // The highest local in use at any of the JSRs to this copy
        int localTop;
    }

    private void visitFinallyBody(Node child) {
        while (child != null) {
            visitStatement(child, stackDepth);
            child = child.getNext();
        }
    }

    private static int getLocalBlockRef(Node node) {
        Node localBlock = (Node) node.getProp(Node.LOCAL_BLOCK_PROP);
        return localBlock.getExistingIntProp(Node.LOCAL_PROP);
    }

    private int getTargetLabel(Node target) {
        int label = target.labelId();
        if (label != -1) {
            return label;
        }
        label = labelTableTop;
        if (labelTable == null || label == labelTable.length) {
            if (labelTable == null) {
                labelTable = new int[MIN_LABEL_TABLE_SIZE];
            } else {
                int[] tmp = new int[labelTable.length * 2];
                System.arraycopy(labelTable, 0, tmp, 0, label);
                labelTable = tmp;
            }
        }
        labelTableTop = label + 1;
        labelTable[label] = -1;

        target.labelId(label);
        return label;
    }

    private void markTargetLabel(Node target) {
        int label = getTargetLabel(target);
        if (labelTable[label] != -1) {
            // Can mark label only once
            Kit.codeBug();
        }
        labelTable[label] = iCodeTop;
    }

    private void addGoto(Node target, int gotoOp) {
        int label = getTargetLabel(target);
        if (!(label < labelTableTop)) Kit.codeBug();
        int targetPC = labelTable[label];

        if (targetPC != -1) {
            addBackwardGoto(gotoOp, targetPC);
        } else {
            int gotoPC = iCodeTop;
            addGotoOp(gotoOp);
            int top = fixupTableTop;
            if (fixupTable == null || top == fixupTable.length) {
                if (fixupTable == null) {
                    fixupTable = new long[MIN_FIXUP_TABLE_SIZE];
                } else {
                    long[] tmp = new long[fixupTable.length * 2];
                    System.arraycopy(fixupTable, 0, tmp, 0, top);
                    fixupTable = tmp;
                }
            }
            fixupTableTop = top + 1;
            fixupTable[top] = ((long) label << 32) | gotoPC;
        }
    }

    private void fixLabelGotos() {
        for (int i = 0; i < fixupTableTop; i++) {
            long fixup = fixupTable[i];
            int label = (int) (fixup >> 32);
            int jumpSource = (int) fixup;
            int pc = labelTable[label];
            if (pc == -1) {
                // Unlocated label
                throw Kit.codeBug();
            }
            resolveGoto(jumpSource, pc);
        }
        fixupTableTop = 0;
    }

    private void addBackwardGoto(int gotoOp, int jumpPC) {
        int fromPC = iCodeTop;
        // Ensure that this is a jump backward
        if (fromPC <= jumpPC) throw Kit.codeBug();
        addGotoOp(gotoOp);
        resolveGoto(fromPC, jumpPC);
    }

    private void resolveForwardGoto(int fromPC) {
        // Ensure that forward jump skips at least self bytecode
        if (iCodeTop < fromPC + 3) throw Kit.codeBug();
        resolveGoto(fromPC, iCodeTop);
    }

    private void resolveGoto(int fromPC, int jumpPC) {
        int offset = jumpPC - fromPC;
        // Ensure that jumps do not overlap
        if (0 <= offset && offset <= 2) throw Kit.codeBug();
        int offsetSite = fromPC + 1;
        if (offset != (short) offset) {
            if (itsData.longJumps == null) {
                itsData.longJumps = new HashMap<>();
            }
            itsData.longJumps.put(offsetSite, jumpPC);
            offset = 0;
        }
        byte[] array = itsData.itsICode;
        array[offsetSite] = (byte) (offset >> 8);
        array[offsetSite + 1] = (byte) offset;
    }

    private void addToken(int token) {
        if (!Icode.validTokenCode(token)) throw Kit.codeBug();
        addUint8(token);
    }

    private void addIcode(int icode) {
        if (!Icode.validIcode(icode)) throw Kit.codeBug();
        // Write negative icode as uint8 bits
        addUint8(icode & 0xFF);
    }

    private void addUint8(int value) {
        if ((value & ~0xFF) != 0) throw Kit.codeBug();
        byte[] array = itsData.itsICode;
        int top = iCodeTop;
        if (top == array.length) {
            array = increaseICodeCapacity(1);
        }
        array[top] = (byte) value;
        iCodeTop = top + 1;
    }

    private void addUint16(int value) {
        if ((value & ~0xFFFF) != 0) throw Kit.codeBug();
        byte[] array = itsData.itsICode;
        int top = iCodeTop;
        if (top + 2 > array.length) {
            array = increaseICodeCapacity(2);
        }
        array[top] = (byte) (value >>> 8);
        array[top + 1] = (byte) value;
        iCodeTop = top + 2;
    }

    private void addInt(int i) {
        byte[] array = itsData.itsICode;
        int top = iCodeTop;
        if (top + 4 > array.length) {
            array = increaseICodeCapacity(4);
        }
        array[top] = (byte) (i >>> 24);
        array[top + 1] = (byte) (i >>> 16);
        array[top + 2] = (byte) (i >>> 8);
        array[top + 3] = (byte) i;
        iCodeTop = top + 4;
    }

    private int getDoubleIndex(double num) {
        int index = doubleTableTop;
        if (index == 0) {
            itsData.itsDoubleTable = new double[64];
        } else if (itsData.itsDoubleTable.length == index) {
            double[] na = new double[index * 2];
            System.arraycopy(itsData.itsDoubleTable, 0, na, 0, index);
            itsData.itsDoubleTable = na;
        }
        itsData.itsDoubleTable[index] = num;
        doubleTableTop = index + 1;
        return index;
    }

    private void addGotoOp(int gotoOp) {
        byte[] array = itsData.itsICode;
        int top = iCodeTop;
        if (top + 3 > array.length) {
            array = increaseICodeCapacity(3);
        }
        array[top] = (byte) gotoOp;
        // Offset would written later
        iCodeTop = top + 1 + 2;
    }

    private void addVarOp(int op, int varIndex) {
        switch (op) {
            case Token.SETCONSTVAR:
                if (varIndex < 128) {
                    addIcode(Icode.SETCONSTVAR1);
                    addUint8(varIndex);
                    return;
                }
                addIndexOp(Icode.SETCONSTVAR, varIndex);
                return;
            case Token.INITCONSTVAR:
                addIndexOp(Icode.INITCONSTVAR, varIndex);
                return;
            case Token.RESETVAR:
                addIndexOp(Icode.RESETVAR, varIndex);
                return;
            case Token.GETVAR:
            case Token.SETVAR:
                if (varIndex < 128) {
                    addIcode(op == Token.GETVAR ? Icode.GETVAR1 : Icode.SETVAR1);
                    addUint8(varIndex);
                    return;
                }
            // fallthrough
            case Icode.VAR_INC_DEC:
                addIndexOp(op, varIndex);
                return;
        }
        throw Kit.codeBug();
    }

    private void addStringOp(int op, String str) {
        addStringPrefix(str);
        if (Icode.validIcode(op)) {
            addIcode(op);
        } else {
            addToken(op);
        }
    }

    private void addIndexOp(int op, int index) {
        addIndexPrefix(index);
        if (Icode.validIcode(op)) {
            addIcode(op);
        } else {
            addToken(op);
        }
    }

    private void addStringPrefix(String str) {
        int index = strings.getOrDefault(str, -1);
        if (index == -1) {
            index = strings.size();
            strings.put(str, index);
        }
        if (index < 4) {
            addIcode(Icode.REG_STR_C0 - index);
        } else if (index <= 0xFF) {
            addIcode(Icode.REG_STR1);
            addUint8(index);
        } else if (index <= 0xFFFF) {
            addIcode(Icode.REG_STR2);
            addUint16(index);
        } else {
            addIcode(Icode.REG_STR4);
            addInt(index);
        }
    }

    private void addBigInt(BigInteger n) {
        int index = bigInts.getOrDefault(n, -1);
        if (index == -1) {
            index = bigInts.size();
            bigInts.put(n, index);
        }
        if (index < 4) {
            addIcode(Icode.REG_BIGINT_C0 - index);
        } else if (index <= 0xFF) {
            addIcode(Icode.REG_BIGINT1);
            addUint8(index);
        } else if (index <= 0xFFFF) {
            addIcode(Icode.REG_BIGINT2);
            addUint16(index);
        } else {
            addIcode(Icode.REG_BIGINT4);
            addInt(index);
        }
        addToken(Token.BIGINT);
    }

    private void addIndexPrefix(int index) {
        if (index < 0) Kit.codeBug();
        if (index < 6) {
            addIcode(Icode.REG_IND_C0 - index);
        } else if (index <= 0xFF) {
            addIcode(Icode.REG_IND1);
            addUint8(index);
        } else if (index <= 0xFFFF) {
            addIcode(Icode.REG_IND2);
            addUint16(index);
        } else {
            addIcode(Icode.REG_IND4);
            addInt(index);
        }
    }

    private void addExceptionHandler(
            int icodeStart,
            int icodeEnd,
            int handlerStart,
            boolean isFinally,
            int exceptionObjectLocal,
            int scopeLocal) {
        int top = exceptionTableTop;
        int[] table = itsData.exceptionTable;
        if (table == null) {
            if (top != 0) Kit.codeBug();
            table = new int[Interpreter.EXCEPTION_SLOT_SIZE * 2];
            itsData.exceptionTable = table;
        } else if (table.length == top) {
            table = new int[table.length * 2];
            System.arraycopy(itsData.exceptionTable, 0, table, 0, top);
            itsData.exceptionTable = table;
        }
        table[top + Interpreter.EXCEPTION_TRY_START_SLOT] = icodeStart;
        table[top + Interpreter.EXCEPTION_TRY_END_SLOT] = icodeEnd;
        table[top + Interpreter.EXCEPTION_HANDLER_SLOT] = handlerStart;
        table[top + Interpreter.EXCEPTION_TYPE_SLOT] = isFinally ? 1 : 0;
        table[top + Interpreter.EXCEPTION_LOCAL_SLOT] = exceptionObjectLocal;
        table[top + Interpreter.EXCEPTION_SCOPE_SLOT] = scopeLocal;

        exceptionTableTop = top + Interpreter.EXCEPTION_SLOT_SIZE;
    }

    private byte[] increaseICodeCapacity(int extraSize) {
        int capacity = itsData.itsICode.length;
        int top = iCodeTop;
        if (top + extraSize <= capacity) throw Kit.codeBug();
        capacity *= 2;
        if (top + extraSize > capacity) {
            capacity = top + extraSize;
        }
        byte[] array = new byte[capacity];
        System.arraycopy(itsData.itsICode, 0, array, 0, top);
        itsData.itsICode = array;
        return array;
    }

    private void stackChange(int change) {
        if (change <= 0) {
            stackDepth += change;
        } else {
            int newDepth = stackDepth + change;
            if (newDepth > itsData.maxStack) {
                itsData.maxStack = newDepth;
            }
            stackDepth = newDepth;
        }
    }

    private int allocLocal() {
        int localSlot = localTop;
        ++localTop;
        if (localTop > itsData.maxLocals) {
            itsData.maxLocals = localTop;
        }
        return localSlot;
    }

    private void releaseLocal(int localSlot) {
        --localTop;
        if (localSlot != localTop) Kit.codeBug();
    }

    private static final class CompleteOptionalCallJump {
        private final int putArgsAndDoCallLabel;
        private final int afterLabel;

        public CompleteOptionalCallJump(int putArgsAndDoCallLabel, int afterLabel) {
            this.putArgsAndDoCallLabel = putArgsAndDoCallLabel;
            this.afterLabel = afterLabel;
        }
    }
}
