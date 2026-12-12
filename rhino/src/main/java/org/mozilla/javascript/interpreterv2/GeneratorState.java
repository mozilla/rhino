package org.mozilla.javascript.interpreterv2;

import org.mozilla.javascript.ES6Generator;

public class GeneratorState {
    public GeneratorState(int operation, Object value) {
        this.operation = operation;
        this.value = value;
    }

    public int operation;
    public Object value;
    public ES6Generator.GeneratorReturnResult generatorReturnResult;
}
