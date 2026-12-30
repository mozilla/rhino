/* -*- Mode: java; tab-width: 8; indent-tabs-mode: nil; c-basic-offset: 4 -*-
 *
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/. */

package org.mozilla.javascript;

import static org.mozilla.javascript.SymbolKey.TO_PRIMITIVE;
import static org.mozilla.javascript.SymbolKey.TO_STRING_TAG;

import java.io.Serial;
import java.util.Collections;
import java.util.Map;
import java.util.WeakHashMap;

/**
 * This is the boxed form of a symbol: the object created by {@code Object(sym)}, which has the
 * properties of the standard "Symbol" prototype. The symbol value itself is a {@link SymbolKey}.
 */
public final class NativeSymbol extends ScriptableObject {
    @Serial private static final long serialVersionUID = -589539749749830003L;

    public static final String CLASS_NAME = "Symbol";
    public static final String TYPE_NAME = "symbol";

    private final SymbolKey key;

    public static void init(Context cx, VarScope scope, boolean sealed) {
        LambdaConstructor ctor =
                new LambdaConstructor(scope, CLASS_NAME, 0, NativeSymbol::js_constructorCall, null);

        ctor.setPrototypePropertyAttributes(DONTENUM | READONLY | PERMANENT);

        ctor.defineConstructorMethod(scope, "for", 1, NativeSymbol::js_for);
        ctor.defineConstructorMethod(scope, "keyFor", 1, NativeSymbol::js_keyFor);

        ctor.definePrototypeMethod(scope, "toString", 0, NativeSymbol::js_toString);
        ctor.definePrototypeMethod(scope, "valueOf", 0, NativeSymbol::js_valueOf);
        ctor.definePrototypeMethod(
                scope, TO_PRIMITIVE, 1, NativeSymbol::js_valueOf, DONTENUM | READONLY);
        ctor.definePrototypeProperty(TO_STRING_TAG, CLASS_NAME, DONTENUM | READONLY);
        var descriptionGetter =
                new LambdaFunction(
                        scope, "get description", 0, NativeSymbol::js_description, false);
        ((ScriptableObject) ctor.getPrototypeProperty())
                .defineOwnProperty(
                        cx,
                        "description",
                        new DescriptorInfo(
                                false,
                                NOT_FOUND,
                                true,
                                descriptionGetter,
                                Undefined.instance,
                                NOT_FOUND),
                        false);

        ScriptableObject.defineProperty(scope, CLASS_NAME, ctor, DONTENUM);

        // Create all the predefined symbols and bind them to the scope.
        createStandardSymbol(scope, ctor, "iterator", SymbolKey.ITERATOR);
        createStandardSymbol(scope, ctor, "species", SymbolKey.SPECIES);
        createStandardSymbol(scope, ctor, "toStringTag", SymbolKey.TO_STRING_TAG);
        createStandardSymbol(scope, ctor, "hasInstance", SymbolKey.HAS_INSTANCE);
        createStandardSymbol(scope, ctor, "isConcatSpreadable", SymbolKey.IS_CONCAT_SPREADABLE);
        createStandardSymbol(scope, ctor, "isRegExp", SymbolKey.IS_REGEXP);
        createStandardSymbol(scope, ctor, "toPrimitive", SymbolKey.TO_PRIMITIVE);
        createStandardSymbol(scope, ctor, "match", SymbolKey.MATCH);
        createStandardSymbol(scope, ctor, "matchAll", SymbolKey.MATCH_ALL);
        createStandardSymbol(scope, ctor, "replace", SymbolKey.REPLACE);
        createStandardSymbol(scope, ctor, "search", SymbolKey.SEARCH);
        createStandardSymbol(scope, ctor, "split", SymbolKey.SPLIT);
        createStandardSymbol(scope, ctor, "unscopables", SymbolKey.UNSCOPABLES);

        if (sealed) {
            // Can't seal until we have created all the stuff above!
            ctor.sealObject();
        }
    }

    NativeSymbol(SymbolKey key) {
        this.key = key;
    }

    @Override
    public String getClassName() {
        return CLASS_NAME;
    }

    private static void createStandardSymbol(
            VarScope scope, LambdaConstructor ctor, String name, SymbolKey key) {
        ctor.defineProperty(name, key, DONTENUM | READONLY | PERMANENT);
    }

    private static SymbolKey getSymbol(Object thisObj) {
        return thisObj instanceof SymbolKey
                ? (SymbolKey) thisObj
                : LambdaConstructor.convertThisObject(thisObj, NativeSymbol.class).key;
    }

    private static NativeSymbol getSelf(Object thisObj) {
        return LambdaConstructor.convertThisObject(thisObj, NativeSymbol.class);
    }

    private static SymbolKey js_constructorCall(
            Context cx, VarScope scope, Object thisObj, Object[] args) {
        String desc;
        if (args.length > 0 && !Undefined.isUndefined(args[0])) {
            desc = ScriptRuntime.toString(args[0]);
        } else {
            desc = null;
        }
        return new SymbolKey(desc, SymbolKey.Kind.REGULAR);
    }

    private static String js_toString(Context cx, VarScope scope, Object thisObj, Object[] args) {
        return getSymbol(thisObj).toString();
    }

    private static Object js_valueOf(Context cx, VarScope scope, Object thisObj, Object[] args) {
        return getSymbol(thisObj);
    }

    private static Object js_description(
            Context cx, VarScope scope, Object thisObj, Object[] args) {
        return getSymbol(thisObj).getDescription();
    }

    private static Object js_for(Context cx, VarScope scope, Object thisObj, Object[] args) {
        String name =
                (args.length > 0
                        ? ScriptRuntime.toString(args[0])
                        : ScriptRuntime.toString(Undefined.instance));

        Map<String, SymbolKey> table = getGlobalMap();
        return table.computeIfAbsent(name, (k) -> new SymbolKey(k, SymbolKey.Kind.REGISTERED));
    }

    @SuppressWarnings("ReferenceEquality")
    private static Object js_keyFor(Context cx, VarScope scope, Object thisObj, Object[] args) {
        Object s = (args.length > 0 ? args[0] : Undefined.instance);
        SymbolKey sym;
        if (s instanceof SymbolKey) {
            sym = (SymbolKey) s;
        } else {
            throw ScriptRuntime.throwCustomError(cx, scope, "TypeError", "Not a Symbol");
        }

        if (getGlobalMap().get(sym.getName()) == sym) {
            return sym.getName();
        }

        return Undefined.instance;
    }

    @Override
    public String toString() {
        return key.toString();
    }

    // Symbol wrapper objects (the result of Object(sym)) are objects, not symbol values: they
    // compare by identity like any other object.

    SymbolKey getKey() {
        return key;
    }

    private static final Map<String, SymbolKey> globalMap =
            Collections.synchronizedMap(new WeakHashMap<>());

    /**
     * Return the Map that stores global symbols for the 'for' and 'keyFor' operations. It must work
     * across "realms" in the same top-level Rhino scope, so we store it there as an associated
     * property.
     */
    @SuppressWarnings("unchecked")
    private static Map<String, SymbolKey> getGlobalMap() {
        return globalMap;
    }
}
