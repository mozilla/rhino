/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/. */

package org.mozilla.javascript.tests.es6;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNull;

import org.junit.jupiter.api.Test;
import org.mozilla.javascript.CompilerEnvirons;
import org.mozilla.javascript.Context;
import org.mozilla.javascript.Node;
import org.mozilla.javascript.Parser;
import org.mozilla.javascript.Token;
import org.mozilla.javascript.ast.AstNode;
import org.mozilla.javascript.ast.AstRoot;
import org.mozilla.javascript.ast.ConditionalExpression;
import org.mozilla.javascript.ast.ErrorCollector;
import org.mozilla.javascript.ast.ExpressionStatement;
import org.mozilla.javascript.ast.FunctionCall;
import org.mozilla.javascript.ast.FunctionNode;
import org.mozilla.javascript.ast.InfixExpression;
import org.mozilla.javascript.ast.ParseProblem;
import org.mozilla.javascript.ast.Yield;

/** The AST generated for yield, including the positions and the recovery from errors. */
public class YieldParserTest {

    @Test
    public void operandIsAssignmentExpression() {
        InfixExpression comma =
                assertInstanceOf(InfixExpression.class, expression("yield a, yield b;"));
        assertEquals(Token.COMMA, comma.getType());
        assertYield(comma.getLeft(), Token.YIELD, "a", 0, 7);
        assertYield(comma.getRight(), Token.YIELD, "b", 9, 7);
    }

    @Test
    public void legacyOperandIsExpression() {
        Yield yield =
                assertInstanceOf(
                        Yield.class,
                        parse("function g() { ", "yield a, b;", Context.VERSION_1_8, null));
        assertEquals(Token.COMMA, yield.getValue().getType());
    }

    @Test
    public void withoutOperand() {
        assertYield(expression("yield;"), Token.YIELD, null, 0, 5);
    }

    @Test
    public void withoutOperandBeforeComma() {
        InfixExpression comma = assertInstanceOf(InfixExpression.class, expression("yield, b;"));
        assertYield(comma.getLeft(), Token.YIELD, null, 0, 5);
        assertEquals("b", comma.getRight().toSource());
    }

    @Test
    public void withoutOperandInConditional() {
        ConditionalExpression cond =
                assertInstanceOf(ConditionalExpression.class, expression("a ? yield : yield;"));
        assertYield(cond.getTrueExpression(), Token.YIELD, null, 4, 5);
        assertYield(cond.getFalseExpression(), Token.YIELD, null, 12, 5);
    }

    @Test
    public void conditionalOperand() {
        Yield yield = assertInstanceOf(Yield.class, expression("yield a ? b : c;"));
        assertInstanceOf(ConditionalExpression.class, yield.getValue());
        assertEquals(15, yield.getLength());
    }

    @Test
    public void arguments() {
        FunctionCall call =
                assertInstanceOf(FunctionCall.class, expression("f(yield a, yield, yield* b);"));
        assertEquals(3, call.getArguments().size());
        assertYield(call.getArguments().get(0), Token.YIELD, "a", 2, 7);
        assertYield(call.getArguments().get(1), Token.YIELD, null, 11, 5);
        assertYield(call.getArguments().get(2), Token.YIELD_STAR, "b", 18, 8);
    }

    @Test
    public void nestedYield() {
        Yield outer = assertInstanceOf(Yield.class, expression("yield yield* a;"));
        assertEquals(Token.YIELD, outer.getType());
        assertYield(outer.getValue(), Token.YIELD_STAR, "a", 6, 8);
    }

    @Test
    public void yieldStarOperandOnNextLine() {
        Yield yield = assertInstanceOf(Yield.class, expression("yield*\n a;"));
        assertYield(yield, Token.YIELD_STAR, "a", 0, 9);
        assertEquals(1, yield.getLineno());
        assertEquals(2, yield.getValue().getLineno());
    }

    @Test
    public void yieldNewlineIsSeparateStatement() {
        assertYield(expression("yield\na;"), Token.YIELD, null, 0, 5);
    }

    @Test
    public void lineAndColumn() {
        Yield yield = assertInstanceOf(Yield.class, expression("\n  yield 1;"));
        assertEquals(2, yield.getLineno());
        assertEquals(3, yield.getColumn());
        assertEquals(2, yield.getParent().getLineno());
        assertEquals(3, yield.getParent().getColumn());
    }

    @Test
    public void recoverFromMissingYieldStarOperand() {
        ErrorCollector errors = new ErrorCollector();
        Yield yield =
                assertInstanceOf(
                        Yield.class,
                        parse("function* g() { ", "yield*; }", Context.VERSION_ES6, errors));
        assertEquals(Token.YIELD_STAR, yield.getType());
        assertEquals(Token.ERROR, yield.getValue().getType());
        assertFirstError("syntax error", 22, errors);
    }

    @Test
    public void recoverFromYieldNewlineStar() {
        ErrorCollector errors = new ErrorCollector();
        AstNode yield = parse("function* g() { ", "yield\n* a; }", Context.VERSION_ES6, errors);
        assertYield(yield, Token.YIELD, null, 0, 5);
        assertFirstError("syntax error", 22, errors);
    }

    @Test
    public void recoverFromYieldInArrowFunctionParameter() {
        ErrorCollector errors = new ErrorCollector();
        parse("function* g() { ", "(a = yield 1) => a; }", Context.VERSION_ES6, errors);
        assertFirstError("yield must be in a function.", 21, errors);
    }

    @Test
    public void recoverFromYieldInFunctionParameter() {
        ErrorCollector errors = new ErrorCollector();
        String code = "(function(a = yield) { }); }";
        parse("function* g() { ", code, Context.VERSION_ES6, errors);
        assertFirstError("yield must be in a function.", 30, errors);
    }

    @Test
    public void recoverFromMissingMethodName() {
        ErrorCollector errors = new ErrorCollector();
        parse("function* g() { ", "({* }); }", Context.VERSION_ES6, errors);
        assertFirstError("invalid property id", 20, errors);
    }

    private static void assertFirstError(String message, int offset, ErrorCollector errors) {
        ParseProblem first = null;
        for (ParseProblem problem : errors.getErrors()) {
            if (problem.getType() == ParseProblem.Type.Error) {
                first = problem;
                break;
            }
        }
        assertEquals(message + "@" + offset, first.getMessage() + "@" + first.getFileOffset());
    }

    private static void assertYield(
            Node node, int type, String operand, int position, int length) {
        Yield yield = assertInstanceOf(Yield.class, node);
        assertEquals(type, yield.getType());
        if (operand == null) {
            assertNull(yield.getValue());
        } else {
            assertEquals(operand, yield.getValue().toSource());
        }
        // relative to the first statement of the function
        AstNode statement = yield;
        while (!(statement instanceof ExpressionStatement)) {
            statement = statement.getParent();
        }
        assertEquals(position, yield.getAbsolutePosition() - statement.getAbsolutePosition());
        assertEquals(length, yield.getLength());
    }

    private static AstNode expression(String code) {
        return parse("function* g() { ", code + " }", Context.VERSION_ES6, null);
    }

    /** Returns the expression of the first statement of the function. */
    private static AstNode parse(String start, String code, int version, ErrorCollector errors) {
        CompilerEnvirons env = new CompilerEnvirons();
        env.setLanguageVersion(version);
        if (errors != null) {
            env = CompilerEnvirons.ideEnvirons();
            env.setLanguageVersion(version);
            env.setErrorReporter(errors);
        }
        String source = start + code + (version < Context.VERSION_ES6 ? " }" : "");
        AstRoot root = new Parser(env, env.getErrorReporter()).parse(source, "test", 1);
        FunctionNode function = (FunctionNode) root.getFirstChild();
        return ((ExpressionStatement) function.getBody().getFirstChild()).getExpression();
    }
}
