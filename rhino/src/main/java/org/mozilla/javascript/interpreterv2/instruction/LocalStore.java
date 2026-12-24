package org.mozilla.javascript.interpreterv2.instruction;

import org.mozilla.javascript.CallFrameV2;
import org.mozilla.javascript.Context;
import org.mozilla.javascript.interpreterv2.InstructionFormatter;

/** Pops the top of the stack into a local block register. */
public class LocalStore extends Instruction {
    private final int localIndex;

    public LocalStore(int localIndex) {
        this.localIndex = localIndex;
    }

    @Override
    public void interpret(Context cx, CallFrameV2 frame) {
        frame.pc += 1;
        frame.popToLocal(localIndex);
    }

    @Override
    public int stackChange() {
        return -1;
    }

    @Override
    public String toDebugString() {
        return InstructionFormatter.formatInstruction(this, "slot", localIndex);
    }
}
