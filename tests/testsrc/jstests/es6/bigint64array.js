/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/. */

load("testsrc/assert.js");

(function TestSymbolSpecies() {
  var symbolSpeciesValue = BigInt64Array[Symbol.species];
  assertEquals(BigInt64Array, symbolSpeciesValue);
})();

(function TestSymbolToString() {
  var a = new BigInt64Array(4);
  assertEquals('BigInt64Array', a[Symbol.toStringTag]);
  assertEquals(false, a.hasOwnProperty(Symbol.toStringTag));

  assertEquals(undefined, BigInt64Array[Symbol.toStringTag]);
  assertEquals(false, BigInt64Array.hasOwnProperty(Symbol.toStringTag));
  assertEquals(false, BigInt64Array.prototype.hasOwnProperty(Symbol.toStringTag));
})();

(function TestPrototypeSymbolToString() {
  var a = new BigInt64Array(4).__proto__;
  assertEquals(undefined, a[Symbol.toStringTag]);
  assertEquals(false, a.hasOwnProperty(Symbol.toStringTag));
})();

(function TestDefaultSortIsExact() {
  var cases = [
    [BigInt64Array, [9007199254740993n, 9007199254740992n], "9007199254740992,9007199254740993"],
    [BigInt64Array, [-9007199254740992n, -9007199254740993n], "-9007199254740993,-9007199254740992"],
    [BigInt64Array, [9223372036854775807n, 9223372036854775806n, 0n, -9223372036854775807n, -9223372036854775808n],
      "-9223372036854775808,-9223372036854775807,0,9223372036854775806,9223372036854775807"],
    [BigUint64Array, [9007199254740993n, 9007199254740992n], "9007199254740992,9007199254740993"],
    [BigUint64Array, [18446744073709551615n, 18446744073709551614n, 1n], "1,18446744073709551614,18446744073709551615"]
  ];
  for (var [type, values, expected] of cases) {
    var a = new type(values);
    assertEquals(expected, a.toSorted().join());
    assertEquals(values.join(), a.join());
    assertSame(a, a.sort());
    assertEquals(expected, a.join());
  }
})();

"success";
