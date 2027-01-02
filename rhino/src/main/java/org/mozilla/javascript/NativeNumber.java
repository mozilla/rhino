/* -*- Mode: java; tab-width: 8; indent-tabs-mode: nil; c-basic-offset: 4 -*-
 *
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/. */

package org.mozilla.javascript;

import static org.mozilla.javascript.ClassDescriptor.Builder.value;
import static org.mozilla.javascript.ClassDescriptor.Destination.CTOR;
import static org.mozilla.javascript.ClassDescriptor.Destination.PROTO;
import static org.mozilla.javascript.ScriptRuntime.wrapNumber;

import java.io.Serial;
import java.math.BigInteger;
import java.text.NumberFormat;
import java.util.IllformedLocaleException;
import java.util.Locale;
import org.mozilla.javascript.dtoa.DecimalFormatter;

/**
 * This class implements the Number native object.
 *
 * <p>See ECMA 15.7.
 *
 * @author Norris Boyd
 */
final class NativeNumber extends ScriptableObject {
    @Serial private static final long serialVersionUID = 3504516769741512101L;

    /**
     * @see <a
     *     href="https://www.ecma-international.org/ecma-262/6.0/#sec-number.max_safe_integer">20.1.2.6
     *     Number.MAX_SAFE_INTEGER</a>
     */
    public static final double MAX_SAFE_INTEGER = 9007199254740991.0; // Math.pow(2, 53) - 1

    private static final String CLASS_NAME = "Number";

    private static final int MAX_PRECISION = 100;
    private static final double MIN_SAFE_INTEGER = -MAX_SAFE_INTEGER;
    private static final double EPSILON = 2.220446049250313e-16;

    private static final ClassDescriptor DESCRIPTOR;

    static {
        DESCRIPTOR =
                new ClassDescriptor.Builder(
                                CLASS_NAME,
                                1,
                                NativeNumber::js_constructorFunc,
                                NativeNumber::js_constructor)
                        .withProp(CTOR, "NaN", value(ScriptRuntime.NaNobj))
                        .withProp(
                                CTOR,
                                "POSITIVE_INFINITY",
                                value(wrapNumber(Double.POSITIVE_INFINITY)))
                        .withProp(
                                CTOR,
                                "NEGATIVE_INFINITY",
                                value(wrapNumber(Double.NEGATIVE_INFINITY)))
                        .withProp(CTOR, "MAX_VALUE", value(wrapNumber(Double.MAX_VALUE)))
                        .withProp(CTOR, "MIN_VALUE", value(wrapNumber(Double.MIN_VALUE)))
                        .withProp(CTOR, "MAX_SAFE_INTEGER", value(wrapNumber(MAX_SAFE_INTEGER)))
                        .withProp(CTOR, "MIN_SAFE_INTEGER", value(wrapNumber(MIN_SAFE_INTEGER)))
                        .withProp(CTOR, "EPSILON", value(wrapNumber(EPSILON)))
                        .withMethod(CTOR, "isFinite", 1, NativeNumber::js_isFinite)
                        .withMethod(CTOR, "isNaN", 1, NativeNumber::js_isNaN)
                        .withMethod(CTOR, "isInteger", 1, NativeNumber::js_isInteger)
                        .withMethod(CTOR, "isSafeInteger", 1, NativeNumber::js_isSafeInteger)
                        .withProp(
                                CTOR,
                                "parseFloat",
                                (c, s, o) ->
                                        new PropertyDescriptor(
                                                s.get("parseFloat", s), DONTENUM, true))
                        .withProp(
                                CTOR,
                                "parseInt",
                                (c, s, o) ->
                                        new PropertyDescriptor(
                                                s.get("parseInt", s), DONTENUM, true))
                        .withMethod(PROTO, "toString", 1, NativeNumber::js_toString)
                        .withMethod(PROTO, "toLocaleString", 0, NativeNumber::js_toLocaleString)
                        .withMethod(PROTO, "toSource", 0, NativeNumber::js_toSource)
                        .withMethod(PROTO, "valueOf", 0, NativeNumber::js_valueOf)
                        .withMethod(PROTO, "toFixed", 1, NativeNumber::js_toFixed)
                        .withMethod(PROTO, "toExponential", 1, NativeNumber::js_toExponential)
                        .withMethod(PROTO, "toPrecision", 1, NativeNumber::js_toPrecision)
                        .build();
    }

    private final double doubleValue;

    static void init(Context cx, VarScope scope, boolean sealed) {
        DESCRIPTOR.buildConstructor(cx, scope, new NativeNumber(0.0), sealed);
    }

    NativeNumber(double number) {
        doubleValue = number;
    }

    @Override
    public String getClassName() {
        return CLASS_NAME;
    }

    private static Scriptable js_constructor(
            Context cx, JSFunction f, Object nt, VarScope s, Object thisObj, Object[] args) {
        double val = (args.length > 0) ? ScriptRuntime.toNumeric(args[0]).doubleValue() : 0.0;
        var res = new NativeNumber(val);
        ScriptRuntime.setBuiltinProtoAndParent(res, f, nt, s, TopLevel.Builtins.Number);
        return res;
    }

    private static Object js_constructorFunc(
            Context cx, JSFunction f, Object nt, VarScope s, Object thisObj, Object[] args) {
        return (args.length > 0) ? ScriptRuntime.toNumeric(args[0]).doubleValue() : 0.0;
    }

    private static Object js_valueOf(
            Context cx, JSFunction f, Object nt, VarScope s, Object thisObj, Object[] args) {
        return toDbl(thisObj);
    }

    private static Object js_toFixed(
            Context cx, JSFunction f, Object nt, VarScope s, Object thisObj, Object[] args) {
        double value = toDbl(thisObj);

        int fractionDigits;
        if (args.length > 0 && !Undefined.isUndefined(args[0])) {
            double p = ScriptRuntime.toInteger(args[0]);
            int precisionMin = cx.version < Context.VERSION_ES6 ? -20 : 0;
            /* We allow a larger range of precision than
            ECMA requires; this is permitted by ECMA. */
            checkPrecision(p, precisionMin, args[0]);
            fractionDigits = ScriptRuntime.toInt32(p);
        } else {
            fractionDigits = 0;
        }

        if (!Double.isFinite(value)) {
            return ScriptRuntime.toString(value);
        }
        return DecimalFormatter.toFixed(value, fractionDigits);
    }

    private static Object js_toExponential(
            Context cx, JSFunction f, Object nt, VarScope s, Object thisObj, Object[] args) {
        double value = toDbl(thisObj);

        double p;
        boolean wasUndefined;
        if (args.length > 0 && !Undefined.isUndefined(args[0])) {
            wasUndefined = false;
            p = ScriptRuntime.toInteger(args[0]);
        } else {
            wasUndefined = true;
            p = 0.0;
        }

        if (!Double.isFinite(value)) {
            return ScriptRuntime.toString(value);
        }
        checkPrecision(p, 0.0, args.length > 0 ? args[0] : Undefined.instance);

        // Trigger the special handling for undefined, which requires that
        // we hold off on this bit until the checks above,.
        int fractionDigits = wasUndefined ? -1 : ScriptRuntime.toInt32(p);

        return DecimalFormatter.toExponential(value, fractionDigits);
    }

    private static Object js_toPrecision(
            Context cx, JSFunction f, Object nt, VarScope s, Object thisObj, Object[] args) {
        double value = toDbl(thisObj);
        // Undefined precision, fall back to ToString()
        if (args.length == 0 || Undefined.isUndefined(args[0])) {
            return ScriptRuntime.toString(value);
        }

        double p = ScriptRuntime.toInteger(args[0]);
        if (!Double.isFinite(value)) {
            return ScriptRuntime.toString(value);
        }
        checkPrecision(p, 1.0, args[0]);
        int precision = ScriptRuntime.toInt32(p);

        return DecimalFormatter.toPrecision(value, precision);
    }

    private static void checkPrecision(double p, double min, Object arg) {
        if (p < min || p > MAX_PRECISION) {
            String msg =
                    ScriptRuntime.getMessageById("msg.bad.precision", ScriptRuntime.toString(arg));
            throw ScriptRuntime.rangeError(msg);
        }
    }

    private static double toDbl(Object thisObj) {
        if (thisObj instanceof BigInteger) {
            // JS big integers don't convert to JS numbers.
            throw ScriptRuntime.typeErrorById("msg.cannot.convert.bigint");
        } else if (thisObj instanceof Double) {
            return (Double) thisObj;
        } else if (thisObj instanceof Integer) {
            return (Integer) thisObj;
        } else if (thisObj instanceof Number) {
            return ((Number) thisObj).doubleValue();
        } else {
            return LambdaConstructor.convertThisObject(thisObj, NativeNumber.class).doubleValue;
        }
    }

    private static Object js_toString(
            Context cx, JSFunction f, Object nt, VarScope s, Object thisObj, Object[] args) {
        int base =
                (args.length == 0 || Undefined.isUndefined(args[0]))
                        ? 10
                        : ScriptRuntime.toInt32(args[0]);
        return ScriptRuntime.numberToString(toDbl(thisObj), base);
    }

    private static Object js_toLocaleString(
            Context cx, JSFunction f, Object nt, VarScope s, Object thisObj, Object[] args) {
        if (!cx.hasFeature(Context.FEATURE_INTL_402)) {
            return js_toString(cx, f, nt, s, thisObj, ScriptRuntime.emptyArgs);
        }

        return getLocaleNumberFormat(cx, args).format(toDbl(thisObj));
    }

    /**
     * Returns the NumberFormat used by toLocaleString() when ECMA-402 is enabled: for the locale
     * string passed as first argument, or else for the locale of the context.
     */
    static NumberFormat getLocaleNumberFormat(Context cx, Object[] args) {
        if (args.length != 0 && args[0] instanceof String) {
            final String localeStr = (String) args[0];
            try {
                final Locale locale = new Locale.Builder().setLanguageTag(localeStr).build();
                return NumberFormat.getInstance(locale);
            } catch (final IllformedLocaleException e) {
                throw ScriptRuntime.rangeError("Invalid language tag: " + localeStr);
            }
        }

        return NumberFormat.getInstance(cx.getLocale());
    }

    private static Object js_toSource(
            Context cx, JSFunction f, Object nt, VarScope s, Object thisObj, Object[] args) {
        return "(new Number(" + ScriptRuntime.toString(toDbl(thisObj)) + "))";
    }

    private static Number argToNumber(Object[] args) {
        if (args.length > 0) {
            if (args[0] instanceof Number) {
                return (Number) args[0];
            }
        }
        return null;
    }

    @Override
    public String toString() {
        return ScriptRuntime.numberToString(doubleValue, 10);
    }

    private static Object js_isFinite(
            Context cx, JSFunction f, Object nt, VarScope s, Object thisObj, Object[] args) {
        Number n = argToNumber(args);
        return n == null ? Boolean.FALSE : isFinite(n);
    }

    static Object isFinite(Object val) {
        double nd = ScriptRuntime.toNumber(val);
        return Double.isFinite(nd);
    }

    private static Object js_isNaN(
            Context cx, JSFunction f, Object nt, VarScope s, Object thisObj, Object[] args) {
        Number val = argToNumber(args);
        if (val == null) {
            return false;
        }
        if (val instanceof Double) {
            return ((Double) val).isNaN();
        }
        double d = val.doubleValue();
        return Double.isNaN(d);
    }

    private static Object js_isInteger(
            Context cx, JSFunction f, Object nt, VarScope s, Object thisObj, Object[] args) {
        Number val = argToNumber(args);
        if (val == null) {
            return false;
        }
        if (val instanceof Double) {
            return isDoubleInteger((Double) val);
        }
        return isDoubleInteger(val.doubleValue());
    }

    private static Object js_isSafeInteger(
            Context cx, JSFunction f, Object nt, VarScope s, Object thisObj, Object[] args) {
        Number val = argToNumber(args);
        if (val == null) {
            return false;
        }
        if (val instanceof Double) {
            return isDoubleSafeInteger((Double) val);
        }
        return isDoubleSafeInteger(val.doubleValue());
    }

    private static boolean isDoubleInteger(Double d) {
        return !d.isInfinite() && !d.isNaN() && (Math.floor(d) == d);
    }

    private static boolean isDoubleInteger(double d) {
        return Double.isFinite(d) && (Math.floor(d) == d);
    }

    private static boolean isDoubleSafeInteger(Double d) {
        return isDoubleInteger(d) && (d <= MAX_SAFE_INTEGER) && (d >= MIN_SAFE_INTEGER);
    }

    private static boolean isDoubleSafeInteger(double d) {
        return isDoubleInteger(d) && (d <= MAX_SAFE_INTEGER) && (d >= MIN_SAFE_INTEGER);
    }
}
