package org.mozilla.javascript.tests;

import static org.junit.jupiter.api.Assertions.*;
import static org.mozilla.javascript.ScriptableObject.*;

import org.junit.jupiter.api.Test;
import org.mozilla.javascript.Context;
import org.mozilla.javascript.EcmaError;
import org.mozilla.javascript.LambdaConstructor;
import org.mozilla.javascript.ScriptRuntime;
import org.mozilla.javascript.ScriptableObject;
import org.mozilla.javascript.SymbolKey;
import org.mozilla.javascript.TopLevel;
import org.mozilla.javascript.Undefined;
import org.mozilla.javascript.VarScope;
import org.mozilla.javascript.testutils.Utils;

public class LambdaConstructorAccessorTest {
    @Test
    public void getterAndSetterWorkFromJavaScript() {
        Utils.runWithAllModes(
                cx -> {
                    TopLevel scope = cx.initStandardObjects();
                    defineStatus(cx, scope, DONTENUM);
                    Object result =
                            cx.evaluateString(
                                    scope,
                                    "s = new StatusHolder('InProgress');"
                                            + "var before = s.status;"
                                            + "s.status = 'Done';"
                                            + "before + ' ' + s.status",
                                    "source",
                                    1,
                                    null);
                    assertEquals("InProgress NewStatus: Done", result);
                    return null;
                });
    }

    @Test
    public void descriptorShape() {
        Utils.runWithAllModes(
                cx -> {
                    TopLevel scope = cx.initStandardObjects();
                    defineStatus(cx, scope, DONTENUM);
                    Object result =
                            cx.evaluateString(
                                    scope,
                                    "var d = Object.getOwnPropertyDescriptor(StatusHolder.prototype, 'status');"
                                            + "[d.get.name, d.get.length, d.set.name, d.set.length,"
                                            + " d.enumerable, d.configurable, 'value' in d, 'writable' in d,"
                                            + " typeof d.get.prototype].join()",
                                    "source",
                                    1,
                                    null);
                    assertEquals(
                            "get status,0,set status,1,false,true,false,false,undefined", result);
                    return null;
                });
    }

    @Test
    public void attributesControlEnumerableAndConfigurable() {
        Utils.runWithAllModes(
                cx -> {
                    TopLevel scope = cx.initStandardObjects();
                    defineStatus(cx, scope, PERMANENT);
                    Object result =
                            cx.evaluateString(
                                    scope,
                                    "var d = Object.getOwnPropertyDescriptor(StatusHolder.prototype, 'status');"
                                            + "[d.enumerable, d.configurable].join()",
                                    "source",
                                    1,
                                    null);
                    assertEquals("true,false", result);
                    return null;
                });
    }

    @Test
    public void getterOnlyHasUndefinedSetter() {
        Utils.runWithAllModes(
                cx -> {
                    TopLevel scope = cx.initStandardObjects();
                    StatusHolder.init(scope)
                            .definePrototypeAccessor(
                                    cx,
                                    "status",
                                    (lcx, s, thisObj, args) -> StatusHolder.self(thisObj).status,
                                    null,
                                    DONTENUM);
                    Object result =
                            cx.evaluateString(
                                    scope,
                                    "var d = Object.getOwnPropertyDescriptor(StatusHolder.prototype, 'status');"
                                            + "typeof d.set + ' ' + new StatusHolder('x').status",
                                    "source",
                                    1,
                                    null);
                    assertEquals("undefined x", result);
                    return null;
                });
    }

    @Test
    public void getterReceivesContextAndDeclarationScope() {
        Utils.runWithAllModes(
                cx -> {
                    TopLevel scope = cx.initStandardObjects();
                    StatusHolder.init(scope)
                            .definePrototypeAccessor(
                                    cx,
                                    "boxed",
                                    (lcx, s, thisObj, args) ->
                                            ScriptRuntime.toObject(lcx, s, thisObj),
                                    null,
                                    DONTENUM);
                    Object result =
                            cx.evaluateString(
                                    scope,
                                    "var g = Object.getOwnPropertyDescriptor(StatusHolder.prototype, 'boxed').get;"
                                            + "var o = g.call(1);"
                                            + "typeof o + ' ' + (Object.getPrototypeOf(o) === Number.prototype)",
                                    "source",
                                    1,
                                    null);
                    assertEquals("object true", result);
                    return null;
                });
    }

    @Test
    public void setterReceivesValueAsFirstArgument() {
        Utils.runWithAllModes(
                cx -> {
                    TopLevel scope = cx.initStandardObjects();
                    defineStatus(cx, scope, DONTENUM);
                    Object result =
                            cx.evaluateString(
                                    scope,
                                    "var s = new StatusHolder('a');"
                                            + "var set = Object.getOwnPropertyDescriptor(StatusHolder.prototype, 'status').set;"
                                            + "set.call(s, 'b', 'c');"
                                            + "var first = s.status;"
                                            + "set.call(s);"
                                            + "first + ' ' + s.status",
                                    "source",
                                    1,
                                    null);
                    assertEquals("NewStatus: b NewStatus: undefined", result);
                    return null;
                });
    }

    @Test
    public void symbolKeyedPrototypeAccessor() {
        Utils.runWithAllModes(
                cx -> {
                    TopLevel scope = cx.initStandardObjects();
                    StatusHolder.init(scope)
                            .definePrototypeAccessor(
                                    cx,
                                    SymbolKey.TO_STRING_TAG,
                                    (lcx, s, thisObj, args) -> "Holder",
                                    null,
                                    DONTENUM);
                    Object result =
                            cx.evaluateString(
                                    scope,
                                    "var d = Object.getOwnPropertyDescriptor(StatusHolder.prototype, Symbol.toStringTag);"
                                            + "d.get.name + ' ' + Object.prototype.toString.call(new StatusHolder('x'))",
                                    "source",
                                    1,
                                    null);
                    assertEquals("get [Symbol.toStringTag] [object Holder]", result);
                    return null;
                });
    }

    @Test
    public void constructorAccessor() {
        Utils.runWithAllModes(
                cx -> {
                    TopLevel scope = cx.initStandardObjects();
                    LambdaConstructor ctor = StatusHolder.init(scope);
                    ctor.defineAccessor(
                            cx, "kind", (lcx, s, thisObj, args) -> "holder", null, DONTENUM);
                    ctor.defineAccessor(
                            cx,
                            SymbolKey.SPECIES,
                            (lcx, s, thisObj, args) -> thisObj,
                            null,
                            DONTENUM);
                    Object result =
                            cx.evaluateString(
                                    scope,
                                    "var d = Object.getOwnPropertyDescriptor(StatusHolder, 'kind');"
                                            + "var sp = Object.getOwnPropertyDescriptor(StatusHolder, Symbol.species);"
                                            + "[StatusHolder.kind, d.get.name, sp.get.name,"
                                            + " StatusHolder[Symbol.species] === StatusHolder].join()",
                                    "source",
                                    1,
                                    null);
                    assertEquals("holder,get kind,get [Symbol.species],true", result);
                    return null;
                });
    }

    @Test
    public void throwsIfNeitherGetterNorSetter() {
        Utils.runWithAllModes(
                cx -> {
                    TopLevel scope = cx.initStandardObjects();
                    LambdaConstructor ctor = StatusHolder.init(scope);
                    var error =
                            assertThrows(
                                    EcmaError.class,
                                    () ->
                                            ctor.definePrototypeAccessor(
                                                    cx, "status", null, null, DONTENUM));
                    assertTrue(
                            error.toString()
                                    .contains("at least one of {getter, setter} is required"));
                    error =
                            assertThrows(
                                    EcmaError.class,
                                    () ->
                                            ctor.defineAccessor(
                                                    cx, SymbolKey.SPECIES, null, null, DONTENUM));
                    assertTrue(
                            error.toString()
                                    .contains("at least one of {getter, setter} is required"));
                    return null;
                });
    }

    private static void defineStatus(Context cx, VarScope scope, int attributes) {
        StatusHolder.init(scope)
                .definePrototypeAccessor(
                        cx,
                        "status",
                        (lcx, s, thisObj, args) -> StatusHolder.self(thisObj).status,
                        (lcx, s, thisObj, args) -> {
                            StatusHolder.self(thisObj)
                                    .setStatus(args.length > 0 ? args[0] : Undefined.instance);
                            return Undefined.instance;
                        },
                        attributes);
    }

    static class StatusHolder extends ScriptableObject {
        private String status;

        static LambdaConstructor init(VarScope scope) {
            LambdaConstructor constructor =
                    new LambdaConstructor(
                            scope,
                            "StatusHolder",
                            1,
                            LambdaConstructor.CONSTRUCTOR_NEW,
                            (cx, nt, scope1, args) -> new StatusHolder((String) args[0]));

            ScriptableObject.defineProperty(scope, "StatusHolder", constructor, DONTENUM);
            return constructor;
        }

        static StatusHolder self(Object thisObj) {
            return LambdaConstructor.convertThisObject(thisObj, StatusHolder.class);
        }

        StatusHolder(String status) {
            this.status = status;
        }

        @Override
        public String getClassName() {
            return "StatusHolder";
        }

        void setStatus(Object value) {
            this.status = "NewStatus: " + (Undefined.isUndefined(value) ? "undefined" : value);
        }
    }
}
