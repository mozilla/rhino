/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/. */

package org.mozilla.javascript.tests.es6;

import org.junit.jupiter.api.Test;
import org.mozilla.javascript.Context;
import org.mozilla.javascript.testutils.Utils;

/**
 * The parser has to report an error for every invalid use of yield (and not to accept it or to fail
 * later on with an internal error); the valid border cases have to compile.
 */
public class YieldSyntaxTest {

    @Test
    public void yieldAsUnaryOperand() {
        Utils.assertEvaluatorExceptionES6("syntax error", "function* g() { void yield; }");
    }

    @Test
    public void yieldAsTypeofOperand() {
        Utils.assertEvaluatorExceptionES6("syntax error", "function* g() { typeof yield 1; }");
    }

    @Test
    public void yieldAsNotOperand() {
        Utils.assertEvaluatorExceptionES6("syntax error", "function* g() { !yield 1; }");
    }

    @Test
    public void yieldAsNegationOperand() {
        Utils.assertEvaluatorExceptionES6("syntax error", "function* g() { -yield 1; }");
    }

    @Test
    public void yieldAsDeleteOperand() {
        Utils.assertEvaluatorExceptionES6("syntax error", "function* g() { delete yield 1; }");
    }

    @Test
    public void yieldAsNewOperand() {
        Utils.assertEvaluatorExceptionES6("syntax error", "function* g() { new yield; }");
    }

    @Test
    public void yieldAsAdditionOperand() {
        Utils.assertEvaluatorExceptionES6("syntax error", "function* g() { 1 + yield 2; }");
    }

    @Test
    public void yieldAsMultiplicationOperand() {
        Utils.assertEvaluatorExceptionES6("syntax error", "function* g() { 2 * yield; }");
    }

    @Test
    public void yieldAsComparisonOperand() {
        Utils.assertEvaluatorExceptionES6("syntax error", "function* g() { a == yield 1; }");
    }

    @Test
    public void yieldAsLogicalAndOperand() {
        Utils.assertEvaluatorExceptionES6("syntax error", "function* g() { a && yield 1; }");
    }

    @Test
    public void yieldAsLogicalOrOperand() {
        Utils.assertEvaluatorExceptionES6("syntax error", "function* g() { a || yield; }");
    }

    @Test
    public void yieldAsNullishOperand() {
        Utils.assertEvaluatorExceptionES6("syntax error", "function* g() { a ?? yield 1; }");
    }

    @Test
    public void yieldAsExponentOperand() {
        Utils.assertEvaluatorExceptionES6("syntax error", "function* g() { a ** yield 1; }");
    }

    @Test
    public void yieldAsInOperand() {
        Utils.assertEvaluatorExceptionES6("syntax error", "function* g() { a in yield; }");
    }

    @Test
    public void yieldPropertyAccess() {
        Utils.assertEvaluatorExceptionES6("syntax error", "function* g() { yield.x; }");
    }

    @Test
    public void yieldPostfixIncrement() {
        Utils.assertEvaluatorExceptionES6("syntax error", "function* g() { yield++; }");
    }

    @Test
    public void yieldPrefixIncrement() {
        Utils.assertEvaluatorExceptionES6("syntax error", "function* g() { ++yield; }");
    }

    @Test
    public void yieldIncrementParenthesized() {
        Utils.assertEvaluatorExceptionES6(
                "Invalid increment operand.", "function* g() { (yield)++; }");
    }

    @Test
    public void assignToYield() {
        Utils.assertEvaluatorExceptionES6("syntax error", "function* g() { yield = 1; }");
    }

    @Test
    public void compoundAssignToYield() {
        Utils.assertEvaluatorExceptionES6("syntax error", "function* g() { yield += 1; }");
    }

    @Test
    public void assignToYieldOperand() {
        Utils.assertEvaluatorExceptionES6(
                "Invalid assignment left-hand side.", "function* g() { yield 1 = 2; }");
    }

    @Test
    public void assignToParenthesizedYield() {
        Utils.assertEvaluatorExceptionES6(
                "Invalid assignment left-hand side.", "function* g() { (yield) = 1; }");
    }

    @Test
    public void assignToParenthesizedYieldWithOperand() {
        Utils.assertEvaluatorExceptionES6(
                "Invalid assignment left-hand side.", "function* g() { (yield 1) = 1; }");
    }

    @Test
    public void yieldAsDestructuringTarget() {
        Utils.assertEvaluatorExceptionES6(
                "Invalid assignment left-hand side.", "function* g() { [yield] = a; }");
    }

    @Test
    public void yieldAsObjectDestructuringTarget() {
        Utils.assertEvaluatorExceptionES6(
                "Invalid assignment left-hand side.", "function* g() { ({a: yield} = b); }");
    }

    @Test
    public void yieldAsForInTarget() {
        Utils.assertEvaluatorExceptionES6("syntax error", "function* g() { for (yield in a); }");
    }

    @Test
    public void yieldAsForOfTarget() {
        Utils.assertEvaluatorExceptionES6(
                "missing ; after for-loop initializer", "function* g() { for (yield of a); }");
    }

    @Test
    public void yieldAsShorthandProperty() {
        Utils.assertEvaluatorExceptionES6(
                "missing : after property id", "function* g() { ({yield}); }");
    }

    @Test
    public void yieldAsVariable() {
        Utils.assertEvaluatorExceptionES6("missing variable name", "function* g() { var yield; }");
    }

    @Test
    public void yieldAsLetVariable() {
        Utils.assertEvaluatorExceptionES6(
                "missing variable name", "function* g() { let yield = 1; }");
    }

    @Test
    public void yieldAsConstVariable() {
        Utils.assertEvaluatorExceptionES6(
                "missing variable name", "function* g() { const yield = 1; }");
    }

    @Test
    public void yieldAsDestructuredVariable() {
        Utils.assertEvaluatorExceptionES6(
                "Invalid assignment left-hand side.", "function* g() { var {a: yield} = b; }");
    }

    @Test
    public void yieldAsCatchVariable() {
        Utils.assertEvaluatorExceptionES6(
                "invalid catch block condition", "function* g() { try { } catch (yield) { } }");
    }

    @Test
    public void yieldAsLabel() {
        Utils.assertEvaluatorExceptionES6(
                "missing ; before statement", "function* g() { yield: 1; }");
    }

    @Test
    public void yieldAsArrowParameter() {
        Utils.assertEvaluatorExceptionES6(
                "yield must be in a function.", "function* g() { (yield) => 1; }");
    }

    @Test
    public void yieldAsArrowParameterWithoutParens() {
        Utils.assertEvaluatorExceptionES6("syntax error", "function* g() { yield => 1; }");
    }

    @Test
    public void yieldAsGeneratorParameter() {
        Utils.assertEvaluatorExceptionES6("missing formal parameter", "function* g(yield) { }");
    }

    @Test
    public void yieldAsGeneratorExpressionName() {
        Utils.assertEvaluatorExceptionES6(
                "missing ( before function parameters.",
                "function* g() { (function* yield() { }); }");
    }

    @Test
    public void yieldInDefaultParameter() {
        Utils.assertEvaluatorExceptionES6(
                "yield must be in a function.", "function* g(a = yield) { }");
    }

    @Test
    public void yieldWithOperandInDefaultParameter() {
        Utils.assertEvaluatorExceptionES6(
                "yield must be in a function.", "function* g(a = yield 1) { }");
    }

    @Test
    public void yieldInDestructuredDefaultParameter() {
        Utils.assertEvaluatorExceptionES6(
                "yield must be in a function.", "function* g([a = yield 1]) { }");
    }

    @Test
    public void yieldInComputedKeyOfParameter() {
        Utils.assertEvaluatorExceptionES6(
                "yield must be in a function.", "function* g({[yield 1]: a}) { }");
    }

    @Test
    public void yieldInDefaultParameterOfNestedGenerator() {
        Utils.assertEvaluatorExceptionES6(
                "yield must be in a function.", "function* g() { function* h(a = yield 1) { } }");
    }

    @Test
    public void yieldInDefaultParameterAfterFunctionAsDefault() {
        Utils.assertEvaluatorExceptionES6(
                "yield must be in a function.",
                "function* g() { function h(a = function() { }, b = yield 1) { } }");
    }

    @Test
    public void yieldInDefaultParameterOfNestedFunction() {
        Utils.assertEvaluatorExceptionES6(
                "yield must be in a function.", "function* g() { function h(a = yield 1) { } }");
    }

    @Test
    public void yieldInDefaultParameterOfGeneratorMethod() {
        Utils.assertEvaluatorExceptionES6(
                "yield must be in a function.", "function* g() { ({*m(a = yield 1) { }}); }");
    }

    @Test
    public void yieldInDefaultParameterOfMethod() {
        Utils.assertEvaluatorExceptionES6(
                "yield must be in a function.", "function* g() { ({m(a = yield 1) { }}); }");
    }

    @Test
    public void yieldInDefaultParameterOfArrowFunction() {
        Utils.assertEvaluatorExceptionES6(
                "yield must be in a function.", "function* g() { (a = yield 1) => 1; }");
    }

    @Test
    public void yieldInSecondDefaultParameterOfArrowFunction() {
        Utils.assertEvaluatorExceptionES6(
                "yield must be in a function.", "function* g() { (a, b = yield) => 1; }");
    }

    @Test
    public void yieldInDestructuredParameterOfArrowFunction() {
        Utils.assertEvaluatorExceptionES6(
                "yield must be in a function.", "function* g() { ([a = yield 1]) => 1; }");
    }

    @Test
    public void yieldInNestedCallOfArrowParameter() {
        Utils.assertEvaluatorExceptionES6(
                "yield must be in a function.", "function* g() { (a = f(yield 1)) => 1; }");
    }

    @Test
    public void yieldInArrowFunctionBody() {
        Utils.assertEvaluatorExceptionES6(
                "arrow function can not become generator", "function* g() { () => yield 1; }");
    }

    @Test
    public void yieldInArrowFunctionBlock() {
        Utils.assertEvaluatorExceptionES6(
                "arrow function can not become generator", "function* g() { () => { yield 1; }; }");
    }

    @Test
    public void yieldOutsideOfFunction() {
        Utils.assertEvaluatorExceptionES6("yield must be in a function.", "yield 1;");
    }

    @Test
    public void yieldStarOutsideOfFunctionStrict() {
        Utils.assertEvaluatorExceptionES6(
                "yield must be in a function.", "\"use strict\"; yield* a;");
    }

    @Test
    public void yieldOutsideOfFunctionStrict() {
        Utils.assertEvaluatorExceptionES6(
                "yield must be in a function.", "\"use strict\"; yield 1;");
    }

    @Test
    public void yieldStarOnly() {
        Utils.assertEvaluatorExceptionES6("syntax error", "function* g() { yield*; }");
    }

    @Test
    public void yieldStarBeforeComma() {
        Utils.assertEvaluatorExceptionES6("syntax error", "function* g() { yield*, 1; }");
    }

    @Test
    public void yieldStarAsLastArgument() {
        Utils.assertEvaluatorExceptionES6("syntax error", "function* g() { f(1, yield*); }");
    }

    @Test
    public void yieldStarInArray() {
        Utils.assertEvaluatorExceptionES6("syntax error", "function* g() { [yield*]; }");
    }

    @Test
    public void yieldStarInArraySpread() {
        Utils.assertEvaluatorExceptionES6("syntax error", "function* g() { [...yield*]; }");
    }

    @Test
    public void yieldStarInObjectLiteral() {
        Utils.assertEvaluatorExceptionES6("syntax error", "function* g() { ({a: yield*}); }");
    }

    @Test
    public void yieldStarInTemplateLiteral() {
        Utils.assertEvaluatorExceptionES6("syntax error", "function* g() { `${yield*}`; }");
    }

    @Test
    public void yieldStarInConditional() {
        Utils.assertEvaluatorExceptionES6("syntax error", "function* g() { a ? yield* : 1; }");
    }

    @Test
    public void yieldStarInCondition() {
        Utils.assertEvaluatorExceptionES6("syntax error", "function* g() { if (yield*) { } }");
    }

    @Test
    public void yieldStarStar() {
        Utils.assertEvaluatorExceptionES6("syntax error", "function* g() { yield** a; }");
    }

    @Test
    public void yieldStarSpaceStar() {
        Utils.assertEvaluatorExceptionES6("syntax error", "function* g() { yield* * a; }");
    }

    @Test
    public void yieldStarAssign() {
        Utils.assertEvaluatorExceptionES6("syntax error", "function* g() { yield *= 2; }");
    }

    @Test
    public void yieldNewlineStar() {
        Utils.assertEvaluatorExceptionES6("syntax error", "function* g() { yield\n* a; }");
    }

    @Test
    public void yieldLineCommentStar() {
        Utils.assertEvaluatorExceptionES6("syntax error", "function* g() { yield // c\n* a; }");
    }

    @Test
    public void yieldBeforeUnexpectedParen() {
        Utils.assertEvaluatorExceptionES6(
                "missing ; before statement", "function* g() { yield ); }");
    }

    @Test
    public void yieldBeforeUnexpectedBracket() {
        Utils.assertEvaluatorExceptionES6(
                "missing ; before statement", "function* g() { yield ]; }");
    }

    @Test
    public void yieldBeforeUnexpectedColon() {
        Utils.assertEvaluatorExceptionES6(
                "missing ; before statement", "function* g() { yield 1 : 2; }");
    }

    @Test
    public void yieldMissingClosingParen() {
        Utils.assertEvaluatorExceptionES6(
                "missing ) in parenthetical", "function* g() { (yield 1; }");
    }

    @Test
    public void yieldMissingArgumentClosingParen() {
        Utils.assertEvaluatorExceptionES6(
                "missing ) after argument list", "function* g() { f(yield 1; }");
    }

    @Test
    public void yieldMissingArgument() {
        Utils.assertEvaluatorExceptionES6("syntax error", "function* g() { f(, yield); }");
    }

    @Test
    public void yieldDoubleCommaInArguments() {
        Utils.assertEvaluatorExceptionES6("syntax error", "function* g() { f(yield,, 1); }");
    }

    @Test
    public void yieldDoubleCommaInCommaExpression() {
        Utils.assertEvaluatorExceptionES6("syntax error", "function* g() { yield,, 1; }");
    }

    @Test
    public void yieldTrailingCommaInCommaExpression() {
        Utils.assertEvaluatorExceptionES6("syntax error", "function* g() { yield 1,; }");
    }

    @Test
    public void yieldTrailingCommaInParens() {
        Utils.assertEvaluatorExceptionES6("syntax error", "function* g() { (yield 1,); }");
    }

    @Test
    public void yieldMissingArrayClosingBracket() {
        Utils.assertEvaluatorExceptionES6(
                "missing ] after element list", "function* g() { [yield 1; }");
    }

    @Test
    public void yieldMissingColonInConditional() {
        Utils.assertEvaluatorExceptionES6(
                "missing : in conditional expression", "function* g() { a ? yield; }");
    }

    @Test
    public void yieldMissingElseInConditional() {
        Utils.assertEvaluatorExceptionES6("syntax error", "function* g() { a ? yield : ; }");
    }

    @Test
    public void yieldCommaInConditional() {
        Utils.assertEvaluatorExceptionES6(
                "missing : in conditional expression", "function* g() { a ? yield, 1 : 2; }");
    }

    @Test
    public void yieldMissingComputedKeyBracket() {
        Utils.assertEvaluatorExceptionES6(
                "invalid property id", "function* g() { ({[yield 1: 2}); }");
    }

    @Test
    public void yieldAsPropertyInObjectLiteral() {
        Utils.assertEvaluatorExceptionES6(
                "missing ( before function parameters.", "function* g() { ({yield 1}); }");
    }

    @Test
    public void twoOperands() {
        Utils.assertEvaluatorExceptionES6(
                "missing ; before statement", "function* g() { yield 1 2; }");
    }

    @Test
    public void twoOperandsInArgument() {
        Utils.assertEvaluatorExceptionES6(
                "missing ) after argument list", "function* g() { f(yield 1 2); }");
    }

    @Test
    public void yieldAsOperandWithoutParens() {
        Utils.assertEvaluatorExceptionES6("syntax error", "function* g() { yield 1 + yield 2; }");
    }

    @Test
    public void statementAsOperand() {
        Utils.assertEvaluatorExceptionES6("syntax error", "function* g() { yield return; }");
    }

    @Test
    public void varAsOperand() {
        Utils.assertEvaluatorExceptionES6("syntax error", "function* g() { yield var a; }");
    }

    @Test
    public void unterminatedStringOperand() {
        Utils.assertEvaluatorExceptionES6(
                "unterminated string literal", "function* g() { yield 'abc; }");
    }

    @Test
    public void unterminatedTemplateOperand() {
        Utils.assertEvaluatorExceptionES6(
                "Unexpected end of file", "function* g() { yield `abc; }");
    }

    @Test
    public void illegalCharacterOperand() {
        Utils.assertEvaluatorExceptionES6("missing name after .@", "function* g() { yield @; }");
    }

    @Test
    public void yieldMissingFunctionEnd() {
        Utils.assertEvaluatorExceptionES6("missing } after function body", "function* g() { yield");
    }

    @Test
    public void yieldWithOperandMissingFunctionEnd() {
        Utils.assertEvaluatorExceptionES6(
                "missing } after function body", "function* g() { yield 1");
    }

    @Test
    public void yieldStarMissingFunctionEnd() {
        Utils.assertEvaluatorExceptionES6("Unexpected end of file", "function* g() { yield*");
    }

    @Test
    public void yieldArgumentMissingFunctionEnd() {
        Utils.assertEvaluatorExceptionES6(
                "missing ) after argument list", "function* g() { f(yield");
    }

    @Test
    public void yieldTooManyClosingBraces() {
        Utils.assertEvaluatorExceptionES6("syntax error", "function* g() { yield 1 } }");
    }

    @Test
    public void generatorMethodWithoutName() {
        Utils.assertEvaluatorExceptionES6("invalid property id", "({* });");
    }

    @Test
    public void generatorMethodWithoutNameAndParams() {
        Utils.assertEvaluatorExceptionES6("invalid property id", "({*() { yield 1; }});");
    }

    @Test
    public void generatorMethodWithoutBody() {
        Utils.assertEvaluatorExceptionES6("missing : after property id", "({*a});");
    }

    @Test
    public void generatorMethodAsProperty() {
        Utils.assertEvaluatorExceptionES6("invalid property id", "({*a: 1});");
    }

    @Test
    public void generatorGetter() {
        Utils.assertEvaluatorExceptionES6("invalid property id", "({get *a() { }});");
    }

    // --- valid border cases

    @Test
    public void yieldAsReturnValueOperand() {
        assertCompiles("function* g() { return yield; }");
    }

    @Test
    public void yieldAsThrowOperand() {
        assertCompiles("function* g() { throw yield 1; }");
    }

    @Test
    public void yieldInAllForClauses() {
        assertCompiles("function* g() { for (yield 1; yield 2; yield 3); }");
    }

    @Test
    public void yieldInForInObject() {
        assertCompiles("function* g() { for (var x in yield 1); }");
    }

    @Test
    public void yieldInForOfObject() {
        assertCompiles("function* g() { for (var x of yield 1); }");
    }

    @Test
    public void yieldInWhileCondition() {
        assertCompiles("function* g() { while (yield 1); }");
    }

    @Test
    public void yieldInDoWhileCondition() {
        assertCompiles("function* g() { do { } while (yield) }");
    }

    @Test
    public void yieldInSwitch() {
        assertCompiles(
                "function* g() { switch (yield 1) { case yield 2: yield; default: yield } }");
    }

    @Test
    public void yieldInWithObject() {
        assertCompiles("function* g() { with (yield 1) yield 2; }");
    }

    @Test
    public void yieldBeforeElse() {
        assertCompiles("function* g() { if (yield) yield 1; else yield; }");
    }

    @Test
    public void yieldAfterLabel() {
        assertCompiles("function* g() { a: yield 1; }");
    }

    @Test
    public void yieldYieldYield() {
        assertCompiles("function* g() { yield yield yield 1; }");
    }

    @Test
    public void yieldStarYieldStar() {
        assertCompiles("function* g() { yield* yield* a; }");
    }

    @Test
    public void yieldRegExpOperand() {
        assertCompiles("function* g() { yield /re/g; }");
    }

    @Test
    public void yieldFunctionOperand() {
        assertCompiles("function* g() { yield function() { }; }");
    }

    @Test
    public void yieldObjectLiteralOperand() {
        assertCompiles("function* g() { yield {a: 1}; }");
    }

    @Test
    public void yieldArrowFunctionOperand() {
        assertCompiles("function* g() { yield a => a; }");
    }

    @Test
    public void yieldArrowFunctionWithParensOperand() {
        assertCompiles("function* g() { yield (a, b = 1) => a; }");
    }

    @Test
    public void yieldInOperand() {
        assertCompiles("function* g() { yield 1 in a; }");
    }

    @Test
    public void yieldAssignmentOperand() {
        assertCompiles("function* g() { yield a = yield b = 1; }");
    }

    @Test
    public void yieldTrailingCommaInArguments() {
        assertCompiles("function* g() { f(yield, ); }");
    }

    @Test
    public void yieldInArrayHoles() {
        assertCompiles("function* g() { [yield, , yield, ]; }");
    }

    @Test
    public void yieldWithoutOperandInTemplateLiteral() {
        assertCompiles("function* g() { `${yield}`; }");
    }

    @Test
    public void yieldWithoutOperandAsComputedKey() {
        assertCompiles("function* g() { ({[yield]: 1}); }");
    }

    @Test
    public void yieldAsPropertyName() {
        assertCompiles("function* g() { ({yield: 1}).yield; }");
    }

    @Test
    public void yieldAsMethodName() {
        assertCompiles("({yield() { }, *yield1() { }});");
    }

    @Test
    public void yieldInDestructuringDefault() {
        assertCompiles("function* g() { var [a = yield 1, {b = yield}] = c; }");
    }

    @Test
    public void yieldStarNewlineOperand() {
        assertCompiles("function* g() { yield*\na; }");
    }

    @Test
    public void yieldNewlineOperandIsSeparateStatement() {
        assertCompiles("function* g() { yield\na; }");
    }

    @Test
    public void yieldWithCommentBeforeOperand() {
        assertCompiles("function* g() { yield /* c */ 1; }");
    }

    @Test
    public void yieldStarWithCommentBeforeStar() {
        assertCompiles("function* g() { yield /* c */ * a; }");
    }

    @Test
    public void generatorInDefaultParameter() {
        assertCompiles("function* g(a = function*() { yield 1; }) { }");
    }

    @Test
    public void generatorInArrowFunctionParameter() {
        assertCompiles("function* g() { (a = function*() { yield 1; }) => a; }");
    }

    @Test
    public void yieldAfterDefaultParameter() {
        assertCompiles("function* g(a = 1, [b] = [2]) { yield a; }");
    }

    @Test
    public void yieldInCallNextToArrowFunction() {
        assertCompiles("function* g() { f((a = 1) => a, yield 2); }");
    }

    @Test
    public void emptyGenerator() {
        assertCompiles("function* g() { }");
    }

    private static void assertCompiles(String code) {
        Utils.runWithAllModes(
                cx -> {
                    cx.setLanguageVersion(Context.VERSION_ES6);
                    cx.compileString(code, "test", 1, null);
                    return null;
                });
    }
}
