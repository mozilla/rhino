/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/. */

/*
 * Tests for the Object.getOwnPropertyDescriptor(obj, prop) method
 */
package org.mozilla.javascript.tests.es6;

import static org.junit.jupiter.api.Assertions.*;

import java.util.TimeZone;
import org.junit.jupiter.api.Test;
import org.mozilla.javascript.Context;
import org.mozilla.javascript.EcmaError;
import org.mozilla.javascript.TopLevel;
import org.mozilla.javascript.testutils.Utils;

/** Test for NativeDate. */
public class NativeDateTest {

    @Test
    public void ctorDateTimeStringEmpty() {
        ctorDateTimeStringThrows(
                EcmaError.class, "RangeError: Date is invalid.", "new Date('').toISOString()");
    }

    @Test
    public void ctorDateTimeStringGMT() {
        ctorDateTimeString(
                "2021-12-18T22:23:00.000Z",
                "new Date('2021-12-18T22:23:00.000+00:00').toISOString()");
        ctorDateTimeString(
                "2021-12-18T22:23:00.000Z",
                "new Date('Sat, 18 Dec 2021 22:23:00 GMT').toISOString()");
    }

    @Test
    public void ctorDateTimeStringUTC() {
        ctorDateTimeString(
                "2021-12-18T22:23:00.000Z",
                "new Date('2021-12-18T22:23:00.000+00:00').toISOString()");
        ctorDateTimeString(
                "2021-12-18T22:23:00.000Z",
                "new Date('Sat, 18 Dec 2021 22:23:00 UTC').toISOString()");
    }

    @Test
    public void ctorDateTimeStringUT() {
        ctorDateTimeString(
                "2021-12-18T22:23:00.000Z",
                "new Date('Sat, 18 Dec 2021 22:23:00 UT').toISOString()");
    }

    @Test
    public void ctorDateTimeStringEST() {
        ctorDateTimeString(
                "2021-12-18T12:23:00.000Z",
                "new Date('2021-12-18T17:23:00.000+05:00').toISOString()");
        ctorDateTimeString(
                "2021-12-19T03:23:00.000Z",
                "new Date('Sat, 18 Dec 2021 22:23:00 EST').toISOString()");
    }

    @Test
    public void ctorDateTimeStringEDT() {
        ctorDateTimeString(
                "2021-12-19T02:23:00.000Z",
                "new Date('Sat, 18 Dec 2021 22:23:00 EDT').toISOString()");
    }

    @Test
    public void ctorDateTimeStringCST() {
        ctorDateTimeString(
                "2021-12-19T04:23:00.000Z",
                "new Date('Sat, 18 Dec 2021 22:23:00 CST').toISOString()");
    }

    @Test
    public void ctorDateTimeStringCDT() {
        ctorDateTimeString(
                "2021-12-19T03:23:00.000Z",
                "new Date('Sat, 18 Dec 2021 22:23:00 CDT').toISOString()");
    }

    @Test
    public void ctorDateTimeStringMST() {
        ctorDateTimeString(
                "2021-12-19T05:23:00.000Z",
                "new Date('Sat, 18 Dec 2021 22:23:00 MST').toISOString()");
    }

    @Test
    public void ctorDateTimeStringMDT() {
        ctorDateTimeString(
                "2021-12-19T04:23:00.000Z",
                "new Date('Sat, 18 Dec 2021 22:23:00 MDT').toISOString()");
    }

    @Test
    public void ctorDateTimeStringPST() {
        ctorDateTimeString(
                "2021-12-19T06:23:00.000Z",
                "new Date('Sat, 18 Dec 2021 22:23:00 PST').toISOString()");
    }

    @Test
    public void ctorDateTimeStringPDT() {
        ctorDateTimeString(
                "2021-12-19T05:23:00.000Z",
                "new Date('Sat, 18 Dec 2021 22:23:00 PDT').toISOString()");
    }

    @Test
    public void ctorDateTimeStringBerlin() {
        ctorDateTimeString(
                "2021-12-18T18:23:00.000Z",
                "new Date('2021-12-18T17:23:00.000-01:00').toISOString()");
    }

    @Test
    public void ctorDateTimeStringTokyo() {
        ctorDateTimeString(
                "2021-12-19T02:23:00.000Z",
                "new Date('2021-12-18T17:23:00.000-09:00').toISOString()");
    }

    @Test
    public void ctorDateTimeStringJST() {
        ctorDateTimeString(
                "2021-12-19T02:23:00.000Z",
                "new Date('2021-12-18T17:23:00.000-09:00').toISOString()");
    }

    @Test
    public void ctorDateTimeStringNewYork() {
        ctorDateTimeString(
                "2021-12-18T12:23:00.000Z",
                "new Date('2021-12-18T17:23:00.000+05:00').toISOString()");
    }

    @Test
    public void ctorDateTimeInvalidCharInMonth() {
        ctorDateTimeStringThrows(
                EcmaError.class,
                "RangeError: Date is invalid.",
                "new Date('2021-1o-18T17:23:00.000+05:00').toISOString()");
    }

    @Test
    public void ctorDateTimeMillisecondsOnlyTwoDigitsZ() {
        ctorDateTimeString(
                "2025-05-07T09:05:20.780Z", "new Date('2025-05-07T09:05:20.78Z').toISOString()");
    }

    @Test
    public void ctorDateTimeMillisecondsOnlyTwoDigitsPlus() {
        ctorDateTimeString(
                "2025-05-07T05:05:20.780Z",
                "new Date('2025-05-07T09:05:20.78+04:00').toISOString()");
    }

    @Test
    public void ctorDateTimeMillisecondsOnlyTwoDigitsMinus() {
        ctorDateTimeString(
                "2025-05-07T13:05:20.780Z",
                "new Date('2025-05-07T09:05:20.78-04:00').toISOString()");
    }

    @Test
    public void ctorDateTimeMillisecondsOnlyTwoDigits() {
        ctorDateTimeString(
                "2025-05-07T09:05:20.780Z", "new Date('2025-05-07T09:05:20.78').toISOString()");
    }

    @Test
    public void ctorDateTimeMillisecondsOnlyOneDigitZ() {
        ctorDateTimeString(
                "2025-05-07T09:05:20.700Z", "new Date('2025-05-07T09:05:20.7Z').toISOString()");
    }

    @Test
    public void ctorDateTimeMillisecondsOnlyOneDigitPlus() {
        ctorDateTimeString(
                "2025-05-07T05:05:20.700Z",
                "new Date('2025-05-07T09:05:20.7+04:00').toISOString()");
    }

    @Test
    public void ctorDateTimeMillisecondsOnlyOneDigitMinus() {
        ctorDateTimeString(
                "2025-05-07T13:05:20.700Z",
                "new Date('2025-05-07T09:05:20.7-04:00').toISOString()");
    }

    @Test
    public void ctorDateTimeMillisecondsOnlyOneDigit() {
        ctorDateTimeString(
                "2025-05-07T09:05:20.700Z", "new Date('2025-05-07T09:05:20.7').toISOString()");
    }

    @Test
    public void ctorDateTimeMillisecondsMissing() {
        // 15.9.1.15.1 Extended years
        ctorDateTimeStringThrows(
                EcmaError.class,
                "RangeError: Date is invalid.",
                "new Date('2025-05-07T09:05:20.').toISOString()");
    }

    @Test
    public void ctorDateTimeMillisecondsFourDigts() {
        ctorDateTimeString(
                "2025-05-07T09:05:20.123Z", "new Date('2025-05-07T09:05:20.1234Z').toISOString()");
    }

    @Test
    public void ctorDateTimeMillisecondsTruncation() {
        // Test truncation (not rounding) for high precision inputs - matches browser behavior
        ctorDateTimeString(
                "2025-05-07T09:05:20.123Z", "new Date('2025-05-07T09:05:20.1235Z').toISOString()");
        ctorDateTimeString(
                "2025-05-07T09:05:20.123Z",
                "new Date('2025-05-07T09:05:20.123567Z').toISOString()");
    }

    @Test
    public void ctorDateTimeMillisecondsTruncationEdgeCases() {
        // Test truncation at edge cases - no overflow with truncation
        ctorDateTimeString(
                "2025-05-07T09:05:20.999Z", "new Date('2025-05-07T09:05:20.9995Z').toISOString()");

        // Test high millisecond values are truncated, not rounded
        ctorDateTimeString(
                "2025-05-07T09:05:59.999Z", "new Date('2025-05-07T09:05:59.9999Z').toISOString()");

        // Test end of day truncation
        ctorDateTimeString(
                "2025-05-07T23:59:59.999Z", "new Date('2025-05-07T23:59:59.9995Z').toISOString()");
    }

    @Test
    public void ctorDateTimeMillisecondsFourDigtsWrongZone() {
        ctorDateTimeStringThrows(
                EcmaError.class,
                "RangeError: Date is invalid.",
                "new Date('2025-05-07T09:05:20.1234X').toISOString()");
    }

    @Test
    public void ctorDateTimeExtendedYears() {
        // 15.9.1.15.1 Extended years
        ctorDateTimeStringThrows(
                EcmaError.class,
                "RangeError: Date is invalid.",
                "new Date('-283457-03-21T15:00:59.008Z').toISOString()");

        ctorDateTimeString(
                "-000001-01-01T00:00:00.000Z", "new Date('-000001-01-01T00:00:00Z').toISOString()");

        ctorDateTimeString(
                "0000-01-01T00:00:00.000Z", "new Date('+000000-01-01T00:00:00Z').toISOString()");

        ctorDateTimeString(
                "1970-01-01T00:00:00.000Z", "new Date('+001970-01-01T00:00:00Z').toISOString()");

        ctorDateTimeString(
                "2009-12-15T00:00:00.000Z", "new Date('+002009-12-15T00:00:00Z').toISOString()");

        ctorDateTimeStringThrows(
                EcmaError.class,
                "RangeError: Date is invalid.",
                "new Date('+287396-10-12T08:59:00.992Z').toISOString()");
    }

    @Test
    public void ctorDateTimeTimeOnly() {
        // 15.9.1.15 Date Time String Format
        // no longer supported in ES6
        ctorDateTimeStringThrows(
                EcmaError.class,
                "RangeError: Date is invalid.",
                "new Date('T08:59:00.992Z').toISOString()");
    }

    @Test
    public void ctorDateTimeNoMinutes() {
        ctorDateTimeStringThrows(
                EcmaError.class,
                "RangeError: Date is invalid.",
                "new Date('2025-05-07T09').toISOString()");
    }

    @Test
    public void ctorDateTimeNoMinutesZ() {
        ctorDateTimeStringThrows(
                EcmaError.class,
                "RangeError: Date is invalid.",
                "new Date('2025-05-07T09Z').toISOString()");
    }

    @Test
    public void ctorDateTimeTimezoneNoMinutes() {
        ctorDateTimeStringThrows(
                EcmaError.class,
                "RangeError: Date is invalid.",
                "new Date('2025-05-07T09:05:20.789+04').toISOString()");
    }

    @Test
    public void ctorDateTimeNoTime() {
        ctorDateTimeString("2025-05-07T00:00:00.000Z", "new Date('2025-05-07').toISOString()");
    }

    @Test
    public void ctorDateTimeNoTimeZ() {
        ctorDateTimeString("2025-05-07T00:00:00.000Z", "new Date('2025-05-07Z').toISOString()");
    }

    @Test
    public void ctorDateTimeNoTimePlus() {
        ctorDateTimeStringThrows(
                EcmaError.class,
                "RangeError: Date is invalid.",
                "new Date('2025-05-07+01:00').toISOString()");
    }

    @Test
    public void ctorDateTimeNoTimeMinus() {
        ctorDateTimeStringThrows(
                EcmaError.class,
                "RangeError: Date is invalid.",
                "new Date('2025-05-07-01:00').toISOString()");
    }

    @Test
    public void ctorDateTimeNoTimeNoDay() {
        ctorDateTimeString("2025-05-01T00:00:00.000Z", "new Date('2025-05').toISOString()");
    }

    @Test
    public void ctorDateTimeNoTimeNoDayZ() {
        ctorDateTimeString("2025-05-01T00:00:00.000Z", "new Date('2025-05Z').toISOString()");
    }

    @Test
    public void ctorDateTimeNoTimeNoDayPlus() {
        ctorDateTimeStringThrows(
                EcmaError.class,
                "RangeError: Date is invalid.",
                "new Date('2025-05+01:00').toISOString()");
    }

    @Test
    public void ctorDateTimeNoTimeNoDayMinus() {
        ctorDateTimeStringThrows(
                EcmaError.class,
                "RangeError: Date is invalid.",
                "new Date('2025-05-01:00').toISOString()");
    }

    @Test
    public void ctorDateTimeNoTimeNoMonth() {
        ctorDateTimeString("2025-01-01T00:00:00.000Z", "new Date('2025').toISOString()");
    }

    @Test
    public void ctorDateTimeNoTimeNoMonthZ() {
        ctorDateTimeString("2025-01-01T00:00:00.000Z", "new Date('2025Z').toISOString()");
    }

    @Test
    public void ctorDateTimeNoTimeNoMonthPlus() {
        ctorDateTimeStringThrows(
                EcmaError.class,
                "RangeError: Date is invalid.",
                "new Date('2025+01:00').toISOString()");
    }

    @Test
    public void ctorDateTimeNoTimeNoMonthMinus() {
        ctorDateTimeStringThrows(
                EcmaError.class,
                "RangeError: Date is invalid.",
                "new Date('2025-01:00').toISOString()");
    }

    @Test
    public void ctorDateTimeColonMissingFromTimezonePlus() {
        ctorDateTimeString(
                "2009-07-23T17:00:00.000Z",
                "new Date('2009-07-23T24:00:00.000+0700').toISOString()");
    }

    @Test
    public void ctorDateTimeColonMissingFromTimezoneMinus() {
        ctorDateTimeString(
                "2009-07-24T07:00:00.000Z",
                "new Date('2009-07-23T24:00:00.000-0700').toISOString()");
    }

    @Test
    public void ctorDateTimeWrongMinuteSeparator() {
        ctorDateTimeStringThrows(
                EcmaError.class,
                "RangeError: Date is invalid.",
                "new Date('2025-05-07T09-05').toISOString()");
    }

    @Test
    public void ctorDateTimeWrongMonthSeparator() {
        ctorDateTimeStringThrows(
                EcmaError.class,
                "RangeError: Date is invalid.",
                "new Date('2025 05-07T09:05').toISOString()");
    }

    private static void ctorDateTimeString(final String expected, final String js) {
        Utils.runWithAllModes(
                cx -> {
                    TopLevel scope = cx.initStandardObjects();
                    cx.setLanguageVersion(Context.VERSION_ES6);
                    cx.setTimeZone(TimeZone.getTimeZone("GMT"));

                    final Object res = cx.evaluateString(scope, js, "test.js", 0, null);
                    assertEquals(expected, res);
                    return null;
                });
    }

    private static <T extends Exception> void ctorDateTimeStringThrows(
            final Class<T> expectedThrowable, final String expectedMessage, final String js) {
        Utils.runWithAllModes(
                cx -> {
                    TopLevel scope = cx.initStandardObjects();
                    cx.setLanguageVersion(Context.VERSION_ES6);
                    cx.setTimeZone(TimeZone.getTimeZone("GMT"));

                    T e =
                            assertThrows(
                                    expectedThrowable,
                                    () -> cx.evaluateString(scope, js, "test", 1, null));

                    assertTrue(
                            e.getMessage().startsWith(expectedMessage),
                            "'"
                                    + e.getMessage()
                                    + "' does not start with '"
                                    + expectedMessage
                                    + "'");
                    return null;
                });
    }

    @Test
    public void ctorDateTimeGMT() {
        ctorDateTime("2021-12-18T22:23:00.000Z", "GMT");
    }

    @Test
    public void ctorDateTimeUTC() {
        ctorDateTime("2021-12-18T22:23:00.000Z", "UTC");
    }

    @Test
    public void ctorDateTimeEST() {
        ctorDateTime("2021-12-19T03:23:00.000Z", "EST");
    }

    @Test
    public void ctorDateTimeBerlin() {
        ctorDateTime("2021-12-18T21:23:00.000Z", "Europe/Berlin");
    }

    @Test
    public void ctorDateTimeBerlinDaylightSavingTime() {
        String js = "new Date('2021-07-18T22:23').toISOString()";

        Utils.runWithAllModes(
                cx -> {
                    TopLevel scope = cx.initStandardObjects();
                    cx.setLanguageVersion(Context.VERSION_ES6);
                    cx.setTimeZone(TimeZone.getTimeZone("Europe/Berlin"));

                    final Object res = cx.evaluateString(scope, js, "test.js", 0, null);
                    assertEquals("2021-07-18T20:23:00.000Z", res);
                    return null;
                });
    }

    @Test
    public void ctorDateTimeTokyo() {
        ctorDateTime("2021-12-18T13:23:00.000Z", "Asia/Tokyo");
    }

    @Test
    public void ctorDateTimeJST() {
        ctorDateTime("2021-12-18T13:23:00.000Z", "JST");
    }

    @Test
    public void ctorDateTimeNewYork() {
        ctorDateTime("2021-12-19T03:23:00.000Z", "America/New_York");
    }

    private static void ctorDateTime(final String expected, final String tz) {
        final String js = "new Date('2021-12-18T22:23').toISOString()";
        Utils.runWithAllModes(
                cx -> {
                    TopLevel scope = cx.initStandardObjects();
                    cx.setLanguageVersion(Context.VERSION_ES6);
                    cx.setTimeZone(TimeZone.getTimeZone(tz));

                    final Object res = cx.evaluateString(scope, js, "test.js", 0, null);
                    assertEquals(expected, res);
                    return null;
                });
    }

    @Test
    public void ctorDateGMT() {
        ctorDate("2021-12-18T00:00:00.000Z", "GMT");
    }

    @Test
    public void ctorDateUTC() {
        ctorDate("2021-12-18T00:00:00.000Z", "UTC");
    }

    @Test
    public void ctorDateEST() {
        ctorDate("2021-12-18T00:00:00.000Z", "EST");
    }

    @Test
    public void ctorDateBerlin() {
        ctorDate("2021-12-18T00:00:00.000Z", "Europe/Berlin");
    }

    @Test
    public void ctorDateNewYork() {
        ctorDate("2021-12-18T00:00:00.000Z", "America/New_York");
    }

    @Test
    public void ctorDateTokyo() {
        ctorDate("2021-12-18T00:00:00.000Z", "Asia/Tokyo");
    }

    @Test
    public void ctorDateJST() {
        ctorDate("2021-12-18T00:00:00.000Z", "JST");
    }

    private static void ctorDate(final String expected, final String tz) {
        final String js = "new Date('2021-12-18').toISOString()";
        Utils.runWithAllModes(
                cx -> {
                    TopLevel scope = cx.initStandardObjects();
                    cx.setLanguageVersion(Context.VERSION_ES6);
                    cx.setTimeZone(TimeZone.getTimeZone(tz));

                    final Object res = cx.evaluateString(scope, js, "test.js", 0, null);
                    assertEquals(expected, res);
                    return null;
                });
    }

    @Test
    public void ctorInt() {
        Utils.assertWithAllModes(
                "2000-02-28T23:59:59.000Z", "new Date(951782399000).toISOString()");
    }

    @Test
    public void ctorDouble() {
        Utils.assertWithAllModes("2035-11-30T01:46:40.000Z", "new Date(208e10).toISOString()");
    }

    @Test
    public void ctorFieldsOutOfRange() {
        // issue #568
        ctorDateTimeString("1939-12-31T00:00:00.000Z", "new Date(40, 0, 0).toISOString()");
        ctorDateTimeString("Invalid Date", "String(new Date(40, 0, new Date(40, 0, 0)))");
        ctorDateTimeString("Invalid Date", "String(new Date(-3e9, 0))");
        ctorDateTimeString("Invalid Date", "String(new Date(1e308, 0))");
        ctorDateTimeString("Invalid Date", "String(new Date(-1e308, 0))");
        ctorDateTimeString("NaN", "String(new Date(1e308, 0).getTime())");
    }

    @Test
    public void settersOutOfRange() {
        ctorDateTimeString("NaN", "String(new Date(2020, 0, 1).setDate(-1e12))");
        ctorDateTimeString("NaN", "String(new Date(2020, 0, 1).setMonth(-3e10))");
        ctorDateTimeString("NaN", "String(new Date(2020, 0, 1).setFullYear(-3e9))");
        ctorDateTimeString("NaN", "String(new Date(2020, 0, 1).setFullYear(-1e308))");
        ctorDateTimeString("NaN", "String(new Date(2020, 0, 1).setYear(-3e9))");
        ctorDateTimeString("NaN", "String(new Date(2020, 0, 1).setHours(-1e16))");
        ctorDateTimeString(
                "Invalid Date", "var d = new Date(2020, 0, 1); d.setDate(-1e12); String(d)");
    }

    @Test
    public void parseLegacyMonthOutOfRange() {
        // 20 is not a valid month in month/day/year order (issue #2411)
        // Previously it used to roll over and give a number - needs NaN now.
        ctorDateTimeString("NaN", "String(Date.parse('20/15/2026'))");
        ctorDateTimeString("NaN", "String(Date.parse('13/01/2026'))");
        ctorDateTimeString("NaN", "String(Date.parse('20/13/2024'))");
        ctorDateTimeString("NaN", "String(Date.parse('29/02/2024'))");
    }

    @Test
    public void parseLegacyDayOutOfRange() {
        // Same - Needs to give NaN if the day is out of range
        ctorDateTimeString("NaN", "String(Date.parse('12/32/2026'))");
        ctorDateTimeString("NaN", "String(Date.parse('02/30/2026'))");
        ctorDateTimeString("NaN", "String(Date.parse('04/31/2026'))");
    }

    @Test
    public void parseLegacyLeapDay() {
        // Parsing a leap year.
        ctorDateTimeString("2024-02-29T00:00:00.000Z", "new Date('02/29/2024').toISOString()");
        ctorDateTimeString("NaN", "String(Date.parse('02/29/2025'))");
    }

    @Test
    public void parseLegacyTimeOutOfRange() {
        // Parsing a time that is out of range - Needs to give an NaN.
        ctorDateTimeString("NaN", "String(Date.parse('01/01/2026 25:00'))");
        ctorDateTimeString("NaN", "String(Date.parse('01/01/2026 10:75'))");
        ctorDateTimeString("NaN", "String(Date.parse('01/01/2026 10:30:75'))");
    }

    @Test
    public void parseLegacyMinuteOutOfRange() {
        // min=59 is the top of the valid range.
        ctorDateTimeString(
                "2026-01-01T10:59:00.000Z", "new Date('01/01/2026 10:59:00').toISOString()");
        // min=60 must be rejected rather than rolling over into the next hour.
        ctorDateTimeString("NaN", "String(Date.parse('01/01/2026 10:60:00'))");
    }

    @Test
    public void parseLegacySecondOutOfRange() {
        // sec=59 is the top of the valid range.
        ctorDateTimeString(
                "2026-01-01T10:30:59.000Z", "new Date('01/01/2026 10:30:59').toISOString()");
        // sec=60 must be rejected rather than rolling over into the next minute.
        ctorDateTimeString("NaN", "String(Date.parse('01/01/2026 10:30:60'))");
    }

    @Test
    public void parseLegacyHourOutOfRange() {
        // hour=23 is a normal, valid hour.
        ctorDateTimeString(
                "2026-01-01T23:00:00.000Z", "new Date('01/01/2026 23:00:00').toISOString()");
        // hour=24 is only valid as the ECMA/ISO midnight special case, i.e. when
        // minutes and seconds are both 0; it then rolls to the next day's midnight.
        ctorDateTimeString(
                "2026-01-02T00:00:00.000Z", "new Date('01/01/2026 24:00:00').toISOString()");
        // hour=24 combined with a nonzero minute or second is not the midnight
        // special case and must be rejected.
        ctorDateTimeString("NaN", "String(Date.parse('01/01/2026 24:01:00'))");
        ctorDateTimeString("NaN", "String(Date.parse('01/01/2026 24:00:01'))");
        // hour=25 is out of range outright.
        ctorDateTimeString("NaN", "String(Date.parse('01/01/2026 25:00:00'))");
    }

    @Test
    public void parseLegacyValidDatesStillWork() {
        // Ensure that the old valid dates are still parsed effectively.
        ctorDateTimeString("2026-12-31T00:00:00.000Z", "new Date('12/31/2026').toISOString()");
        ctorDateTimeString("1995-12-25T00:00:00.000Z", "new Date('Dec 25, 1995').toISOString()");
    }

    @Test
    public void ctorInvalidLegacyStringGivesInvalidDate() {
        ctorDateTimeStringThrows(
                EcmaError.class,
                "RangeError: Date is invalid.",
                "new Date('20/15/2026').toISOString()");
    }

    @Test
    public void toLocaleEnUs() {
        toLocale("12/18/2021, 10:23:00 PM", "new Date('2021-12-18T22:23').toLocaleString('en-US')");
        toLocale("12/18/2021", "new Date('2021-12-18T22:23').toLocaleDateString('en-US')");
        toLocale("10:23:00 PM", "new Date('2021-12-18T22:23').toLocaleTimeString('en-US')");
    }

    @Test
    public void toLocaleDeDe() {
        toLocale("18.12.2021, 22:23:00", "new Date('2021-12-18T22:23').toLocaleString('de-DE')");
        toLocale("18.12.2021", "new Date('2021-12-18T22:23').toLocaleDateString('de-DE')");
        toLocale("22:23:00", "new Date('2021-12-18T22:23').toLocaleTimeString('de-DE')");
    }

    @Test
    public void toLocaleJaJp() {
        toLocale("2021/12/18 22:23:00", "new Date('2021-12-18T22:23').toLocaleString('ja-JP')");
        toLocale("2021/12/18", "new Date('2021-12-18T22:23').toLocaleDateString('ja-JP')");
        toLocale("22:23:00", "new Date('2021-12-18T22:23').toLocaleTimeString('ja-JP')");
    }

    @Test
    public void toLocaleFrFr() {
        toLocale("18/12/2021 22:23:00", "new Date('2021-12-18T22:23').toLocaleString('fr-FR')");
        toLocale("18/12/2021", "new Date('2021-12-18T22:23').toLocaleDateString('fr-FR')");
        toLocale("22:23:00", "new Date('2021-12-18T22:23').toLocaleTimeString('fr-FR')");
    }

    @Test
    public void toLocaleFiFi() {
        // real browser: "18.12.2021 klo 22.23.00" (includes "klo" between date and time)
        toLocale("18.12.2021 22.23.00", "new Date('2021-12-18T22:23').toLocaleString('fi-FI')");
        toLocale("18.12.2021", "new Date('2021-12-18T22:23').toLocaleDateString('fi-FI')");
        toLocale("22.23.00", "new Date('2021-12-18T22:23').toLocaleTimeString('fi-FI')");
    }

    @Test
    public void toLocaleArray() {
        toLocale(
                "2021/12/18 22:23:00",
                "new Date('2021-12-18T22:23').toLocaleString(['foo', 'ja-JP', 'en-US'])");
        toLocale(
                "2021/12/18",
                "new Date('2021-12-18T22:23').toLocaleDateString(['foo', 'ja-JP', 'en-US'])");
        toLocale(
                "22:23:00",
                "new Date('2021-12-18T22:23').toLocaleTimeString(['foo', 'ja-JP', 'en-US'])");
    }

    private static void toLocale(final String expected, final String js) {
        Utils.runWithAllModes(
                cx -> {
                    TopLevel scope = cx.initStandardObjects();
                    cx.setLanguageVersion(Context.VERSION_ES6);
                    cx.setTimeZone(TimeZone.getTimeZone("GMT"));

                    final Object res = cx.evaluateString(scope, js, "test.js", 0, null);
                    assertEquals(expected, res);
                    return null;
                });
    }

    @Test
    public void toLocaleEpochDate() {
        toLocale("1/1/1970, 12:00:00 AM", "new Date(0).toLocaleString('en-US')");
        // real browser: "1.1.1970, 00:00:00" (without zero-padding)
        toLocale("01.01.1970, 00:00:00", "new Date(0).toLocaleString('de-DE')");
        // real browser: "1970/1/1 0:00:00" (without zero-padding)
        toLocale("1970/01/01 0:00:00", "new Date(0).toLocaleString('ja-JP')");
        toLocale("1/1/1970", "new Date(0).toLocaleDateString('en-US')");
        // real browser: "1.1.1970" (without zero-padding)
        toLocale("01.01.1970", "new Date(0).toLocaleDateString('de-DE')");
        toLocale("12:00:00 AM", "new Date(0).toLocaleTimeString('en-US')");
        toLocale("00:00:00", "new Date(0).toLocaleTimeString('de-DE')");
    }

    @Test
    public void toLocaleWithSeconds() {
        toLocale(
                "12/18/2021, 10:23:45 PM",
                "new Date('2021-12-18T22:23:45').toLocaleString('en-US')");
        toLocale("10:23:45 PM", "new Date('2021-12-18T22:23:45').toLocaleTimeString('en-US')");
        toLocale("22:23:45", "new Date('2021-12-18T22:23:45').toLocaleTimeString('ja-JP')");
    }

    @Test
    public void toDateStringGMT() {
        toDateString("Sat Dec 18 2021", "GMT");
    }

    @Test
    public void toDateStringUTC() {
        toDateString("Sat Dec 18 2021", "UTC");
    }

    @Test
    public void toDateStringEST() {
        toDateString("Sat Dec 18 2021", "EST");
    }

    @Test
    public void toDateStringBerlin() {
        toDateString("Sat Dec 18 2021", "Europe/Berlin");
    }

    @Test
    public void toDateStringNewYork() {
        toDateString("Sat Dec 18 2021", "America/New_York");
    }

    @Test
    public void toDateStringTokyo() {
        toDateString("Sun Dec 19 2021", "Asia/Tokyo");
    }

    @Test
    public void toDateStringJST() {
        toDateString("Sun Dec 19 2021", "JST");
    }

    private static void toDateString(final String expected, final String tz) {
        final String js = "new Date('Sat, 18 Dec 2021 22:23:00 UTC').toDateString()";
        Utils.runWithAllModes(
                cx -> {
                    TopLevel scope = cx.initStandardObjects();
                    cx.setLanguageVersion(Context.VERSION_ES6);
                    cx.setTimeZone(TimeZone.getTimeZone(tz));

                    final Object res = cx.evaluateString(scope, js, "test.js", 0, null);
                    assertEquals(expected, res);
                    return null;
                });
    }

    @Test
    public void toTimeStringGMT() {
        toTimeString("22:23:00 GMT-0000 (GMT)", "GMT");
    }

    @Test
    public void toTimeStringUTC() {
        toTimeString("22:23:00 GMT-0000 (UTC)", "UTC");
    }

    /*
    * The time zone that comes back from this platform differs between Java versions,
    * and ECMAScript says that this functionality may be platform-dependent.
    @Test
    public void toTimeStringEST() {
        toTimeString("17:23:00 GMT-0500 (EST)", "EST");
    }*/

    @Test
    public void toTimeStringBerlin() {
        // real browser toTimeString("22:23:00 GMT+0100 (Central European Standard Time)",
        // "Europe/Berlin");
        toTimeString("23:23:00 GMT+0100 (CET)", "Europe/Berlin");
    }

    @Test
    public void toTimeStringNewYork() {
        toTimeString("17:23:00 GMT-0500 (EST)", "America/New_York");
    }

    @Test
    public void toTimeStringTokyo() {
        toTimeString("07:23:00 GMT+0900 (JST)", "Asia/Tokyo");
    }

    @Test
    public void toTimeStringJST() {
        toTimeString("07:23:00 GMT+0900 (JST)", "JST");
    }

    private static void toTimeString(final String expected, final String tz) {
        final String js = "new Date('Sat, 18 Dec 2021 22:23:00 UTC').toTimeString()";
        Utils.runWithAllModes(
                cx -> {
                    TopLevel scope = cx.initStandardObjects();
                    cx.setLanguageVersion(Context.VERSION_ES6);
                    cx.setTimeZone(TimeZone.getTimeZone(tz));

                    final Object res = cx.evaluateString(scope, js, "test.js", 0, null);
                    assertEquals(expected, res);
                    return null;
                });
    }

    @Test
    public void toUTCStringGMT() {
        toUTCString("Sat, 18 Dec 2021 22:23:00 GMT", "GMT");
    }

    @Test
    public void toUTCStringUTC() {
        toUTCString("Sat, 18 Dec 2021 22:23:00 GMT", "UTC");
    }

    @Test
    public void toUTCStringEST() {
        toUTCString("Sat, 18 Dec 2021 22:23:00 GMT", "EST");
    }

    @Test
    public void toUTCStringBerlin() {
        toUTCString("Sat, 18 Dec 2021 22:23:00 GMT", "Europe/Berlin");
    }

    @Test
    public void toUTCStringNewYork() {
        toUTCString("Sat, 18 Dec 2021 22:23:00 GMT", "America/New_York");
    }

    @Test
    public void toUTCStringTokyo() {
        toUTCString("Sat, 18 Dec 2021 22:23:00 GMT", "Asia/Tokyo");
    }

    @Test
    public void toUTCStringJST() {
        toUTCString("Sat, 18 Dec 2021 22:23:00 GMT", "JST");
    }

    private static void toUTCString(final String expected, final String tz) {
        final String js = "new Date('Sat, 18 Dec 2021 22:23:00 UTC').toUTCString()";
        Utils.runWithAllModes(
                cx -> {
                    TopLevel scope = cx.initStandardObjects();
                    cx.setLanguageVersion(Context.VERSION_ES6);
                    cx.setTimeZone(TimeZone.getTimeZone(tz));

                    final Object res = cx.evaluateString(scope, js, "test.js", 0, null);
                    assertEquals(expected, res);
                    return null;
                });
    }

    @Test
    public void timezoneOffsetGMT() {
        timezoneOffset(0, "GMT");
    }

    @Test
    public void timezoneOffsetUTC() {
        timezoneOffset(0, "UTC");
    }

    @Test
    public void timezoneOffsetEST() {
        timezoneOffset(300, "EST");
    }

    @Test
    public void timezoneOffsetBerlin() {
        timezoneOffset(-60, "Europe/Berlin");
    }

    @Test
    public void timezoneOffsetNewYork() {
        timezoneOffset(300, "America/New_York");
    }

    @Test
    public void timezoneOffsetTokyo() {
        timezoneOffset(-540, "Asia/Tokyo");
    }

    @Test
    public void timezoneOffsetJST() {
        timezoneOffset(-540, "JST");
    }

    private static void timezoneOffset(final int expected, final String tz) {
        final String js = "new Date(0).getTimezoneOffset()";
        Utils.runWithAllModes(
                cx -> {
                    TopLevel scope = cx.initStandardObjects();
                    cx.setLanguageVersion(Context.VERSION_ES6);
                    cx.setTimeZone(TimeZone.getTimeZone(tz));

                    final Double res = (Double) cx.evaluateString(scope, js, "test.js", 0, null);
                    assertEquals(expected, res.doubleValue(), 0.0001);
                    return null;
                });
    }

    @Test
    public void timeZoneWithChangedStandardOffset() {
        // UTC+2 in January 2015, UTC+3 all year since September 2016
        String tz = "Europe/Istanbul";
        inTimeZone(tz, "2015-01-15T10:00:00.000Z", "new Date(2015, 0, 15, 12).toISOString()");
        inTimeZone(tz, "2015-01-15T10:00:00.000Z", "new Date('2015-01-15T12:00').toISOString()");
        inTimeZone(tz, "2015-01-15T10:00:00.000Z", "new Date('Jan 15 2015 12:00').toISOString()");
        inTimeZone(tz, "12", "String(new Date('2015-01-15T10:00Z').getHours())");
        inTimeZone(tz, "-120", "String(new Date('2015-01-15T10:00Z').getTimezoneOffset())");
        inTimeZone(
                tz,
                "Thu Jan 15 2015 12:00:00 GMT+0200",
                "new Date('2015-01-15T10:00Z').toString().slice(0, 33)");
        inTimeZone(
                tz,
                "2015-01-15T06:00:00.000Z",
                "var d = new Date('2015-01-15T10:00Z'); d.setHours(8); d.toISOString()");
        inTimeZone(tz, "2024-01-15T09:00:00.000Z", "new Date(2024, 0, 15, 12).toISOString()");

        // UTC+4 from 2011 to 2014, UTC+3 since then
        inTimeZone(
                "Europe/Moscow",
                "2012-01-15T08:00:00.000Z",
                "new Date(2012, 0, 15, 12).toISOString()");

        // skipped 30 December 2011
        tz = "Pacific/Apia";
        inTimeZone(tz, "2011-12-30T09:00:00.000Z", "new Date(2011, 11, 29, 23).toISOString()");
        inTimeZone(tz, "2011-12-30T11:00:00.000Z", "new Date(2011, 11, 31, 1).toISOString()");
    }

    @Test
    public void timeZoneWithHalfHourDaylightSaving() {
        inTimeZone(
                "Australia/Lord_Howe",
                "2020-01-15T01:00:00.000Z",
                "new Date(2020, 0, 15, 12).toISOString()");
    }

    @Test
    public void daylightSavingBefore1970() {
        // issue #384
        inTimeZone(
                "Asia/Shanghai",
                "Sun May 04 1969 12:00:00 GMT+0800",
                "new Date(1969, 4, 4, 12).toString().slice(0, 33)");
        inTimeZone(
                "Europe/Berlin",
                "Sun May 04 1969 00:00:00 GMT+0100",
                "new Date(1969, 4, 4).toString().slice(0, 33)");
        inTimeZone(
                "America/New_York",
                "Fri Jul 04 1969 00:00:00 GMT-0400",
                "new Date(1969, 6, 4).toString().slice(0, 33)");
    }

    @Test
    public void localTimeSkippedOrRepeated() {
        String tz = "America/New_York";
        inTimeZone(tz, "2020-03-08T06:59:00.000Z", "new Date(2020, 2, 8, 1, 59).toISOString()");
        inTimeZone(tz, "2020-03-08T07:30:00.000Z", "new Date(2020, 2, 8, 2, 30).toISOString()");
        inTimeZone(tz, "2020-03-08T07:30:00.000Z", "new Date('2020-03-08T02:30').toISOString()");
        inTimeZone(tz, "2020-03-08T07:00:00.000Z", "new Date(2020, 2, 8, 3).toISOString()");
        inTimeZone(tz, "2020-11-01T05:30:00.000Z", "new Date(2020, 10, 1, 1, 30).toISOString()");
        inTimeZone(tz, "2020-11-01T07:00:00.000Z", "new Date(2020, 10, 1, 2).toISOString()");
    }

    private static void inTimeZone(final String tz, final String expected, final String js) {
        Utils.runWithAllModes(
                cx -> {
                    TopLevel scope = cx.initStandardObjects();
                    cx.setLanguageVersion(Context.VERSION_ES6);
                    cx.setTimeZone(TimeZone.getTimeZone(tz));

                    final Object res = cx.evaluateString(scope, js, "test.js", 0, null);
                    assertEquals(expected, res);
                    return null;
                });
    }
}
