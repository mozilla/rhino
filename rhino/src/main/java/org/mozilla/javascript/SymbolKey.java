package org.mozilla.javascript;

import java.io.Serial;
import java.io.Serializable;
import java.lang.invoke.MethodHandles;

/**
 * A SymbolKey is the internal representation of a JavaScript symbol value: all symbol values and
 * symbol property keys are represented by a SymbolKey, which makes it easy to use pre-defined
 * symbols as keys in native code. Symbols are compared by identity.
 */
public final class SymbolKey implements Serializable {
    @Serial private static final long serialVersionUID = -6019782713330994754L;

    /** Represents the kind of the symbol, built in, registered, or normal. */
    public enum Kind {
        REGULAR, // A regular symbol is created using the constructor
        BUILT_IN, // A built-in symbol is one of the properties of the "Symbol" constructor
        REGISTERED // A registered symbol was created using "Symbol.for"
    }

    // These are common SymbolKeys that are equivalent to well-known symbols
    // defined in ECMAScript.
    public static final SymbolKey ITERATOR = new SymbolKey("Symbol.iterator", Kind.BUILT_IN);
    public static final SymbolKey TO_STRING_TAG =
            new SymbolKey("Symbol.toStringTag", Kind.BUILT_IN);
    public static final SymbolKey SPECIES = new SymbolKey("Symbol.species", Kind.BUILT_IN);
    public static final SymbolKey HAS_INSTANCE = new SymbolKey("Symbol.hasInstance", Kind.BUILT_IN);
    public static final SymbolKey IS_CONCAT_SPREADABLE =
            new SymbolKey("Symbol.isConcatSpreadable", Kind.BUILT_IN);
    public static final SymbolKey IS_REGEXP = new SymbolKey("Symbol.isRegExp", Kind.BUILT_IN);
    public static final SymbolKey TO_PRIMITIVE = new SymbolKey("Symbol.toPrimitive", Kind.BUILT_IN);
    public static final SymbolKey MATCH = new SymbolKey("Symbol.match", Kind.BUILT_IN);
    public static final SymbolKey MATCH_ALL = new SymbolKey("Symbol.matchAll", Kind.BUILT_IN);
    public static final SymbolKey REPLACE = new SymbolKey("Symbol.replace", Kind.BUILT_IN);
    public static final SymbolKey SEARCH = new SymbolKey("Symbol.search", Kind.BUILT_IN);
    public static final SymbolKey SPLIT = new SymbolKey("Symbol.split", Kind.BUILT_IN);
    public static final SymbolKey UNSCOPABLES = new SymbolKey("Symbol.unscopables", Kind.BUILT_IN);

    // If passed a javascript undefined, this will be a (java) null
    private final String name;
    private final Kind kind;

    public SymbolKey(String name, Kind kind) {
        this.name = name;
        this.kind = kind;
    }

    /** Returns the symbol's kind. */
    public Kind getKind() {
        return kind;
    }

    /**
     * Returns the symbol's name. Returns empty string for anonymous symbol (i.e. something created
     * with {@code Symbol()}).
     */
    public String getName() {
        return name != null ? name : "";
    }

    /**
     * Returns the symbol's description - will return {@link Undefined#instance} if we have an
     * anonymous symbol (i.e. something created with {@code Symbol()}).
     */
    public Object getDescription() {
        return name != null ? name : Undefined.instance;
    }

    @Override
    public int hashCode() {
        return System.identityHashCode(this);
    }

    @Override
    public boolean equals(Object o) {
        // Symbols are compared by identity: a symbol is always the same instance.
        return o == this;
    }

    @Override
    public String toString() {
        if (name == null) {
            return "Symbol()";
        }
        return "Symbol(" + name + ')';
    }

    public static SymbolKey symbolConstant(
            MethodHandles.Lookup lookup, String name, Class<?> type, int dedupHash) {
        return new SymbolKey(name, Kind.REGULAR);
    }
}
