// This Source Code Form is subject to the terms of the Mozilla Public
// License, v. 2.0. If a copy of the MPL was not distributed with this
// file, You can obtain one at http://mozilla.org/MPL/2.0/.

load("testsrc/assert.js");

(function TestIsEnumerable() {
  var obj = new Object("z");

  assertTrue(obj.propertyIsEnumerable('0'));
})();

(function TestReplaceNotUsedArguments() {
  assertEquals("axdefg", "abcdefg".replace("bc", "x", "not used"));
})();

(function TestMatchNotUsedArguments() {
  assertNull("abcdefg".match("AB", "not used"));
})();

(function TestSearchNotUsedArguments() {
  assertEquals(2, "abcdEfg".search("cd", "not used"));
})();

(function TestFromCodePoint() {
    // Text: ☃★♲你
    assertEquals('\u2603\u2605\u2672\uD87E\uDC04', String.fromCodePoint(0x2603, 0x2605, 0x2672, 0x2F804))
})();

(function TestFromCodePointConvertsEachArgumentOnce() {
    var calls = 0;
    var letter = { valueOf: function () { calls++; return 0x61; } };
    assertEquals('aa', String.fromCodePoint(letter, letter));
    assertEquals(2, calls);

    var next = 0x60;
    assertEquals('a', String.fromCodePoint({ valueOf: function () { return ++next; } }));

    var values = [97.5, 97], i = 0;
    assertThrows(function () {
        String.fromCodePoint({ valueOf: function () { return values[i++]; } });
    }, RangeError);
})();

(function TestFromCodePointInvalidCodePointConvertsOnce() {
    var calls = 0;
    var fraction = {
        valueOf: function () { calls++; return 1.5; },
        toString: function () { calls++; throw new Error('toString called'); }
    };
    assertThrows(function () { String.fromCodePoint(fraction); }, RangeError);
    assertEquals(1, calls);

    var log = [];
    assertThrows(function () {
        String.fromCodePoint({ valueOf: function () { log.push(1); return -1; } },
                             { valueOf: function () { log.push(2); return 97; } });
    }, RangeError);
    assertEquals('1', log.join());
})();

(function TestFromCodePointValues() {
    assertEquals('ab\uD83D\uDE00', String.fromCodePoint(97, '98', 0x1F600));
    assertEquals('\0\0\u0001\uDBFF\uDFFF', String.fromCodePoint(-0, null, true, 0x10FFFF));
    [NaN, undefined, 'abc', 1.5, -1, 0x110000, Infinity, -Infinity, 1e10, 4294967393].forEach(
        function (value) {
            assertThrows(function () { String.fromCodePoint(value); }, RangeError);
        });
})();

(function TestTrimStart() {
    assertEquals("abc ", " abc ".trimStart())
    assertEquals("abc ", " abc ".trimLeft())
})();

(function TestTrimEnd() {
    assertEquals(" abc", " abc ".trimEnd())
    assertEquals(" abc", " abc ".trimRight())
})();

(function TestRawTooLarge() {
  assertThrows(()=>String.raw({raw: {length: Math.pow(2, 31) + 1}}), RangeError);
})();

(function TestRawPrototypeGet() {
  var _raw = ["1",,"3"];
  var raw = Object.create(_raw);
  raw[2] = "2*";
  raw.length = 4;
  assertEquals("1.undefined^2*undefined", String.raw(Object.create({raw}), ".", "^"));
})();

"success";
