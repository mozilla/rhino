package org.mozilla.javascript.interpreterv2.instruction;

import org.mozilla.javascript.CallFrameV2;
import org.mozilla.javascript.Context;
import org.mozilla.javascript.ES6Generator;
import org.mozilla.javascript.Undefined;
import org.mozilla.javascript.interpreterv2.InstructionFormatter;

public class GeneratorEnd extends Instruction {
    private final short lineNumber;

    public GeneratorEnd(short lineNumber) {
        this.lineNumber = lineNumber;
    }

    @Override
    public void interpret(Context cx, CallFrameV2 frame) {
        frame.pc += 1;
        // Signal completion; the generator resume call site converts this into
        // the appropriate completion protocol.
        frame.frozen = true;
        frame.generatorState.generatorReturnResult =
                ES6Generator.GeneratorReturnResult.forValue(Undefined.instance);
        frame.shouldYieldToParent = true;
    }

    @Override
    public int stackChange() {
        return 0;
    }

    @Override
    public String toDebugString() {
        return InstructionFormatter.formatInstruction(this, "lineNumber", lineNumber);
    }
}
