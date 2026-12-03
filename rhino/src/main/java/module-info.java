module org.mozilla.rhino {
    uses org.mozilla.javascript.NullabilityDetector;

    exports org.mozilla.classfile;
    exports org.mozilla.javascript;
    exports org.mozilla.javascript.annotations;
    exports org.mozilla.javascript.ast;
    exports org.mozilla.javascript.commonjs.module;
    exports org.mozilla.javascript.commonjs.module.provider;
    exports org.mozilla.javascript.debug;
    exports org.mozilla.javascript.optimizer;
    exports org.mozilla.javascript.regexp;
    exports org.mozilla.javascript.serialize;
    exports org.mozilla.javascript.sourcemap;
    exports org.mozilla.javascript.typedarrays;
    exports org.mozilla.javascript.xml;
    exports org.mozilla.javascript.config;
    exports org.mozilla.javascript.lc.type;

    uses org.mozilla.javascript.RegExpLoader;
    uses org.mozilla.javascript.xml.XMLLoader;
    uses org.mozilla.javascript.config.RhinoPropertiesLoader;

    provides org.mozilla.javascript.RegExpLoader with
            org.mozilla.javascript.regexp.RegExpLoaderImpl;

    requires java.compiler;
    requires jdk.dynalink;
    requires jdk.jfr;
    requires transitive java.desktop;
    requires java.logging;

    exports org.mozilla.javascript.interpreterv2;
    exports org.mozilla.javascript.interpreterv2.instruction;
    exports org.mozilla.javascript.interpreterv2.operand;
}
