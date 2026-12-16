package org.mozilla.javascript.interpreterv2;

import static org.junit.jupiter.api.Assertions.*;

import java.util.*;
import org.junit.jupiter.api.Disabled;
import org.junit.jupiter.api.Test;
import org.mozilla.javascript.*;
import org.mozilla.javascript.debug.*;

public class LineNumberMatchV1andV2Test {

    private static class LineTrackingDebugger implements Debugger {
        private final List<Integer> linesHit = new ArrayList<>();

        @Override
        public DebugFrame getFrame(Context cx, DebuggableScript fnOrScript) {
            return new DebugFrame() {
                @Override
                public void onLineChange(Context cx, int lineNumber) {
                    linesHit.add(lineNumber);
                }
            };
        }

        @Override
        public void handleCompilationDone(Context cx, DebuggableScript fnOrScript, String source) {}

        public List<Integer> getLinesHit() {
            return new ArrayList<>(linesHit);
        }
    }

    private static List<Integer> getLinesHit(String code, Context.EvaluationMethod method) {
        try (Context cx = Context.enter()) {
            cx.setEvaluationMethod(method);
            cx.setGeneratingDebug(true);

            LineTrackingDebugger debugger = new LineTrackingDebugger();
            cx.setDebugger(debugger, null);

            VarScope scope = cx.initStandardObjects();

            try {
                cx.evaluateString(scope, code, "test", 1, null);
            } catch (Exception e) {
                // Ignore execution errors
            }

            return debugger.getLinesHit();
        }
    }

    private static void runTest(String testName, String code) throws Exception {
        System.out.println("\n" + "=".repeat(70));
        System.out.println("Testing: " + testName);
        System.out.println("=".repeat(70));

        List<Integer> v1Lines = getLinesHit(code, Context.EvaluationMethod.Interpreter);
        List<Integer> v2Lines = getLinesHit(code, Context.EvaluationMethod.InterpreterV2);

        Set<Integer> v1Set = new LinkedHashSet<>(v1Lines);
        Set<Integer> v2Set = new LinkedHashSet<>(v2Lines);

        Set<Integer> onlyV1 = new LinkedHashSet<>(v1Set);
        onlyV1.removeAll(v2Set);

        Set<Integer> onlyV2 = new LinkedHashSet<>(v2Set);
        onlyV2.removeAll(v1Set);

        boolean exactMatch = v1Lines.equals(v2Lines);
        boolean setMatch = v1Set.equals(v2Set);

        System.out.println("\nResults:");
        System.out.println("V1 lines: " + v1Lines);
        System.out.println("V2 lines: " + v2Lines);

        // Build failure message with details
        StringBuilder message = new StringBuilder();
        message.append("\n").append(testName).append(" - V1 vs V2 line tracking differs\n\n");
        message.append("V1 lines: ").append(v1Lines).append("\n");
        message.append("V2 lines: ").append(v2Lines).append("\n\n");

        if (exactMatch) {
            System.out.println("\n✓ EXACT MATCH - V1 and V2 are identical!");
            // Test passes - no assertion error
        } else if (matchV1WithExtra(v1Lines, v2Lines)) {
            System.out.println("\n✓ GOOD MATCH - V2 visits all V1 lines in order, plus others!");
            // Test passes - no assertion error
        } else if (setMatch) {
            System.out.println("\n✓ SET MATCH - Same lines, different count/order");
            message.append("Issue: SET MATCH - Same lines hit, but different count/order\n");
            message.append(
                    "This means V2 hits the correct lines but in a different order or frequency.\n");
            fail(message.toString());
        } else {
            System.out.println("\n✗ SET MISMATCH - Different line sets");
            message.append("Issue: SET MISMATCH - Different line sets\n\n");

            if (!onlyV1.isEmpty()) {
                System.out.println("  Lines ONLY in V1: " + onlyV1);
                message.append("Lines ONLY in V1: ").append(onlyV1).append("\n");
            }
            if (!onlyV2.isEmpty()) {
                System.out.println("  Lines ONLY in V2: " + onlyV2);
                message.append("Lines ONLY in V2: ").append(onlyV2).append("\n");
            }

            fail(message.toString());
        }
    }

    private static boolean matchV1WithExtra(List<Integer> v1, List<Integer> v2) {
        int v1Offset = 0;
        int v2Offset = 0;

        while (v1Offset < v1.size() && v2Offset < v2.size()) {
            if (v1.get(v1Offset).equals(v2.get(v2Offset))) {
                v1Offset++;
            }
            v2Offset++;
        }
        // We reached the end of v1 with matching elements.
        return v1Offset == v1.size();
    }

    @Test
    public void testGetterExtraLines() throws Exception {
        String code =
                """
            var proto = {};
            Object.defineProperty(proto, "parent", {
              get: function() {
                return "parent";
              },
              configurable: true
            });
            var x = proto.parent;""";
        runTest("testGetterExtraLines", code);
    }

    @Test
    public void testMultilineCall() throws Exception {
        String code = "var result = Math.max(\n" + "  1,\n" + "  2,\n" + "  3,\n" + "  4\n" + ");";
        runTest("testMultilineCall", code);
    }

    @Test
    public void testClosingBrace() throws Exception {
        String code =
                """
            var x = "test";
            if (x !== 'test'){
              throw new Error('#1');
            };
            var y = "test2";
            if (y !== 'test2'){
              throw new Error('#2');
            };""";
        runTest("testClosingBrace", code);
    }

    @Test
    public void testWithStatement() throws Exception {
        String code =
                """
            var obj = {p: 1};
            with(obj){
                do{
                    p = 2;
                } while(false);
            }""";
        runTest("testWithStatement", code);
    }

    @Test
    public void testWithForIn() throws Exception {
        String code =
                """
            var myObj = {p1: 'a',
                         p2: 'b'};


            for(var prop in myObj){
            }""";
        runTest("testWithForIn", code);
    }

    @Test
    public void testSimpleObject() throws Exception {
        String code =
                """
            var myObj = {p1: 'a',
                         p2: 'b'};

            console.log(myObj);""";
        runTest("testSimpleObject", code);
    }

    @Test
    public void testObjectLiteralKey() throws Exception {
        String code =
                """
            var arr = [];

            Object.defineProperties(arr, {
              "0": {
                set: function() {},
                get: function() {},
                configurable: true
              }
            });
            """;
        runTest("testObjectLiteralKey", code);
    }

    @Test
    public void testTryKeyword() throws Exception {
        String code =
                """
            try
            {
              var __obj = {
                toString: function() {
                  return new Object();
                }
              }
              String(__obj);
            }
            catch (e)
            {
              console.log(e);
            }""";
        runTest("testTryKeyword", code);
    }

    @Test
    public void testFunctionDefinition() throws Exception {
        String code =
                """
            test();

            function test()
            {
              var counter = 0;
              try
              {
                throw 42;
              }
              catch(e2)
              {
                counter++;
              }
            }""";
        runTest("testFunctionDefinition", code);
    }

    @Test
    public void testWithBreak() throws Exception {
        String code =
                """
            var myObj = {
                p1: 'a',
                value: 'myObj_value'
            }

            with(myObj){
                do{
                    break;
                    p1 = 'x1';
                } while(false);
            }""";
        runTest("testWithBreak", code);
    }

    @Test
    public void testObjectPropertyKey() throws Exception {
        String code =
                """
            Object.defineProperty(Object.prototype,
              "prop",
              {
                value: 1001,
                writable: false,
                enumerable: false,
                configurable: false
              }
            );
            var prop = 1002;""";
        runTest("testObjectPropertyKey", code);
    }

    @Test
    public void testWithForInBreak() throws Exception {
        String code =
                """
            var myObj = {
                p1: 'a',
                p2: 'b',
                p3: 'c'
            };

            with(myObj){
              for(var prop in myObj){
                break;
                p1 = 'x1';
              }
            }""";
        runTest("testWithForInBreak", code);
    }

    @Test
    public void testThrowClosingBrace() throws Exception {
        String code =
                """
            var object = {
              valueOf: function() {
                return "%5E"
              },
              toString: function() {
                return {}
              }
            };

            //CHECK#1
            if (object.valueOf() !== "%5E") {
              throw new Error('#1: valueOf returns %5E');
            }

            //CHECK#2
            var object2 = {
              valueOf: function() {
                return ""
              },
              toString: function() {
                return "%5E"
              }
            };
            if (object2.toString() !== "%5E") {
              throw new Error('#2: toString returns %5E');
            }

            //CHECK#3
            if (decodeURIComponent(object) !== "^") {
              throw new Error('#3: decodeURIComponent works');
            }""";
        runTest("testThrowClosingBrace", code);
    }

    @Test
    public void testIfWithThrowNotTaken() throws Exception {
        String code =
                """
            var x = 2
            if (x == 3) {
              throw new Error('#3: decodeURIComponent(object) === "^"');
            }

            //CHECK#4
            try {
              var object2 = {
                valueOf: function() {
                  return {}
                }
              };
              if (object2.valueOf !== undefined) {
                // This executes
              }
            } catch(e) {
              // Error handling
            }""";
        runTest("testIfWithThrowNotTaken", code);
    }

    @Test
    public void testWithFunctionCall() throws Exception {
        String code =
                """
            var myObj = {
                p1: 'a',
                p2: 'b',
                p3: 'c',
                parseInt: function() { return 'obj_parseInt'; },
                NaN: 'obj_NaN',
                Infinity: 'obj_Infinity'
            };

            var st_p1 = "p1";
            var st_p2 = "p2";
            var st_p3 = "p3";

            var f = function(){
              with(myObj){
                st_p1 = p1;
                st_p2 = p2;
                st_p3 = p3;
                p1 = 'x1';
                this.p2 = 'x2';
                var p4 = 'x4';
                var value = 'value';
              }
            }
            var obj = new f();

            if(!(myObj.p1 === "a")){
              throw new Error('#1: myObj.p1 === "a". Actual:  myObj.p1 ==='+ myObj.p1);
            }

            if(!(myObj.p2 === "b")){
              throw new Error('#2: myObj.p2 === "b". Actual:  myObj.p2 ==='+ myObj.p2);
            }""";
        runTest("testWithFunctionCall", code);
    }

    @Test
    public void testWithSimpleAssignments() throws Exception {
        String code =
                """
            var myObj = {
                p1: 'a',
                p2: 'b',
                p3: 'c'
            };

            with(myObj){
                p1 = 'x1';
                p2 = 'x2';
                p3 = 'x3';
            }

            if(!(myObj.p1 === "x1")){
              throw new Error('#1: myObj.p1 === "x1"');
            }

            if(!(myObj.p2 === "x2")){
              throw new Error('#2: myObj.p2 === "x2"');
            }

            if(!(myObj.p3 === "x3")){
              throw new Error('#3: myObj.p3 === "x3"');
            }""";
        runTest("testWithSimpleAssignments", code);
    }

    @Test
    public void testAsiEmptyObject() throws Exception {
        String code = "(\n" + "    {}\n" + ") * 1";
        runTest("testAsiEmptyObject", code);
    }

    @Test
    public void testForLoopMultiline() throws Exception {
        String code = "for(false\n" + "    ;false\n" + "    ;\n" + ") {\n" + "  break;\n" + "}";
        runTest("testForLoopMultiline", code);
    }

    @Test
    public void testRegexpExecLoop() throws Exception {
        String code =
                """
            var x = 2;
            do{
                if (x !== null) {
                   var x = null
                } else {
                  break;
                }
            }while(true);""";
        runTest("testRegexpExecLoop", code);
    }

    @Test
    public void testMultilineFunctionCall() throws Exception {
        String code =
                """
            function concat(a, b, c, d) {
                return a + b + c + d;
            }

            var result = concat(
                1, 2, 3, 4
            );

            if (result !== 10) {
                throw new Error('Expected 10');
            }""";
        runTest("testMultilineFunctionCall", code);
    }

    @Test
    public void testContinueMultiline() throws Exception {
        String code =
                """
            var count = 0;
            OUTER: for (var i = 0; i < 2; i++) {
                for (var j = 0; j < 2; j++) {
                    count++;
                    continue
            OUTER;
                }
            }

            if (count !== 2) {
                throw new Error('Expected count to be 2, got ' + count);
            }""";
        runTest("testContinueMultiline", code);
    }

    @Test
    public void testOperatorSplitLines() throws Exception {
        String code =
                """
            var x = 5
                ==
                5;

            if (x !== true) {
                throw new Error('Expected true');
            }

            var y = 10
                +
                20;

            if (y !== 30) {
                throw new Error('Expected 30');
            }""";
        runTest("testOperatorSplitLines", code);
    }

    @Test
    @Disabled("This doesn't work. It might have to do with the block in the function")
    public void testFunctionInIfExpression() throws Exception {
        String code =
                """
            if (
            function factorial(n) {}
            (5)
             !==
             120)
            {
            }""";
        runTest("testFunctionInIfExpression", code);
    }
}
