/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/. */

package org.mozilla.javascript.tests;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.Objects;
import org.junit.jupiter.api.Test;
import org.mozilla.javascript.Parser;
import org.mozilla.javascript.ast.AstNode;
import org.mozilla.javascript.ast.Block;
import org.mozilla.javascript.ast.FunctionNode;
import org.mozilla.javascript.ast.NodeVisitor;
import org.mozilla.javascript.ast.ReturnStatement;
import org.mozilla.javascript.ast.UnaryExpression;
import org.mozilla.javascript.testutils.Utils;

public class ArrowFunctionTest {
    /** Util class that sifts through nodes for first arrow function, then stores it and stops */
    private static class ArrowFnExtractor implements NodeVisitor {
        private FunctionNode functionNode;

        @Override
        public boolean visit(AstNode node) {
            if (functionNode != null) return false;
            if (node instanceof FunctionNode) {
                FunctionNode fn = (FunctionNode) node;
                if (fn.getFunctionType() == FunctionNode.ARROW_FUNCTION) {
                    functionNode = fn;
                    return false;
                }
            }
            return true;
        }
    }

    /** Parses given source line and extracts a first (top) arrow function node */
    private FunctionNode parseAndExtractArrowFn(String src) {
        ArrowFnExtractor arrowFnExtractor = new ArrowFnExtractor();
        Parser p = new Parser();
        p.parse(src, "eval", 1).visit(arrowFnExtractor);
        return Objects.requireNonNull(arrowFnExtractor.functionNode);
    }

    @Test
    public void arrowFnPositionInAssignment() {
        FunctionNode arrowFn = parseAndExtractArrowFn("var a = () => 1;");
        assertEquals(4, arrowFn.getPosition());
        assertEquals(8, arrowFn.getAbsolutePosition());
    }

    @Test
    public void arrowFnPositionInCall() {
        FunctionNode arrowFn = parseAndExtractArrowFn("test(() => { return 2; }, a);");
        assertEquals(5, arrowFn.getPosition());
        assertEquals(5, arrowFn.getAbsolutePosition());
    }

    @Test
    public void arrowFnWithArgsPosition() {
        FunctionNode arrowFn = parseAndExtractArrowFn("var a = (b, c) => b + c;");
        assertEquals(4, arrowFn.getPosition());
        assertEquals(8, arrowFn.getAbsolutePosition());
    }

    @Test
    public void arrowFnReturnPosition() {
        FunctionNode arrowFn = parseAndExtractArrowFn("test((cb) => cb() + 1);");
        ReturnStatement returnStatement = (ReturnStatement) arrowFn.getBody().getFirstChild();
        assertEquals(0, returnStatement.getPosition());
        assertEquals(13, returnStatement.getAbsolutePosition());
        assertEquals(8, returnStatement.getLength());
    }

    @Test
    public void arrowFnEvalToString() {
        String source = "eval(\"()=>this\").toString()";
        Utils.assertWithAllModes("()=>this", source);
    }

    @Test
    public void testArrowRhinoWithLineEndingOnlyThis() {
        FunctionNode arrowFn = parseAndExtractArrowFn("()=>this");

        assertEquals(0, arrowFn.getPosition());
        assertEquals(0, arrowFn.getAbsolutePosition());
        assertEquals(8, arrowFn.getLength());

        Block body = (Block) arrowFn.getBody();
        assertEquals(4, body.getPosition());
        assertEquals(4, body.getAbsolutePosition());
        assertEquals(4, body.getLength());
    }

    @Test
    public void testArrowRhinoWithLineEndingOnlyThisNl() {
        FunctionNode arrowFn = parseAndExtractArrowFn("()=>this\n");

        assertEquals(0, arrowFn.getPosition());
        assertEquals(0, arrowFn.getAbsolutePosition());
        assertEquals(8, arrowFn.getLength());

        Block body = (Block) arrowFn.getBody();
        assertEquals(4, body.getPosition());
        assertEquals(4, body.getAbsolutePosition());
        assertEquals(4, body.getLength());
    }

    @Test
    public void testArrowRhinoWithLineEndingThisWithProperty() {
        FunctionNode arrowFn = parseAndExtractArrowFn("()=>this.xs");

        assertEquals(0, arrowFn.getPosition());
        assertEquals(0, arrowFn.getAbsolutePosition());
        assertEquals(11, arrowFn.getLength());

        Block body = (Block) arrowFn.getBody();
        assertEquals(4, body.getPosition());
        assertEquals(4, body.getAbsolutePosition());
        assertEquals(7, body.getLength());
    }

    @Test
    public void testArrowRhinoWithLineEndingThisWithPropertyNl() {
        FunctionNode arrowFn = parseAndExtractArrowFn("()=>this.xs\n");

        assertEquals(0, arrowFn.getPosition());
        assertEquals(0, arrowFn.getAbsolutePosition());
        assertEquals(11, arrowFn.getLength());

        Block body = (Block) arrowFn.getBody();
        assertEquals(4, body.getPosition());
        assertEquals(4, body.getAbsolutePosition());
        assertEquals(7, body.getLength());
    }

    @Test
    public void toStringKeepsUnaryBody() {
        for (String source :
                new String[] {
                    "x => typeof x",
                    "x => void 0",
                    "x => delete x.a",
                    "x => !x",
                    "x => ! /* not */ (x)",
                    "x => -x.a",
                    "x => +x + 1",
                    "x => ~~x",
                    "x => y => !y"
                }) {
            Utils.assertWithAllModes_ES6(source, "String(" + source + ")");
        }
    }

    @Test
    public void toStringKeepsTaggedTemplateBody() {
        for (String source :
                new String[] {
                    "x => x`a`",
                    "x => x.y `a${1}b`",
                    "x => (x).y`a`",
                    "x => x.y = (x).z`a`",
                    "x => x`a``b`.c"
                }) {
            Utils.assertWithAllModes_ES6(source, "String(" + source + ")");
        }
    }

    @Test
    public void unaryBodyPosition() {
        FunctionNode arrowFn = parseAndExtractArrowFn("var a = b => !b.c;");
        assertEquals(9, arrowFn.getLength());

        ReturnStatement returnStatement = (ReturnStatement) arrowFn.getBody().getFirstChild();
        UnaryExpression not = (UnaryExpression) returnStatement.getReturnValue();
        assertEquals(13, not.getAbsolutePosition());
        assertEquals(4, not.getLength());
        assertEquals(1, not.getOperand().getPosition());
        assertEquals(14, not.getOperand().getAbsolutePosition());
    }
}
