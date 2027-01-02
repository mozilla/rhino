// This Source Code Form is subject to the terms of the Mozilla Public
// License, v. 2.0. If a copy of the MPL was not distributed with this
// file, You can obtain one at http://mozilla.org/MPL/2.0/.

load("testsrc/assert.js");

res = "";

function logElement(value, key) {
    res += "set[" + key + "] (" + (this === globalThis ? "globalThis" : this) + ") ";
}

(function TestForEach() {
  res = "a) ";
  var mySet = new Set(['key1', 17]);
  mySet.forEach(logElement);

  assertEquals("a) set[key1] (globalThis) set[17] (globalThis) ", res);
})();

(function TestForEachStrict() {
  'use strict'
  res = "a) ";
  var mySet = new Set(['key1', 17]);
  mySet.forEach(logElement);

  // `logElement` is not strict, so will resolve `this` to be `globalThis`.
  assertEquals("a) set[key1] (globalThis) set[17] (globalThis) ", res);
})();

(function TestForEachNoKey() {
  res = "b) ";
  var mySet = new Set(['', undefined, null, 19]);
  mySet.forEach(logElement);

  assertEquals("b) set[] (globalThis) set[undefined] (globalThis) set[null] (globalThis) set[19] (globalThis) ", res);
})();

(function TestForEachNoKeyStrict() {
  'use strict'
  res = "b) ";
  var mySet = new Set(['', undefined, null, 19]);
  mySet.forEach(logElement);

  // `logElement` is not strict, so will resolve `this` to be `globalThis`.
  assertEquals("b) set[] (globalThis) set[undefined] (globalThis) set[null] (globalThis) set[19] (globalThis) ", res);
})();

(function TestAddConcatenatedStrings() {
  var mySet = new Set(['key1']);
  var mySet2 = new Set(['key2']);
  for(let i = 1; i <= 1; i++) {
    let key = 'key' + i;

    assertEquals(1, mySet.size);
    mySet.add(key)
    assertEquals(1, mySet.size);

    assertEquals(1, mySet2.size);
    mySet2.add(key)
    assertEquals(2, mySet2.size);
  }
})();

(function TestHasConcatenatedStrings() {
  var mySet = new Set(['key1', 'key2']);
  for(let i = 1; i <= 1; i++) {
    let key = 'key' + i;

    assertTrue(mySet.has(key));
    assertTrue(mySet.has('key1'));
  }
})();

(function TestDeleteConcatenatedStrings() {
  var mySet = new Set(['key1', 'key2']);
  for(let i = 1; i <= 1; i++) {
    let key = 'key' + i;

    assertEquals(2, mySet.size);
    mySet.delete(key)
    assertEquals(1, mySet.size);
  }
})();

(function TestSetAddJavaEnums() {
  var mySet = new Set();
  mySet.add(java.nio.file.AccessMode.READ);
  mySet.add(java.nio.file.AccessMode.READ);
  assertEquals(1, mySet.size);
})();

(function TestSymbolSpecies() {
  var symbolSpeciesValue = Set[Symbol.species];
  assertEquals(Set, symbolSpeciesValue);
})();

(function TestBigIntZeroAndZeroAreDifferentValues() {
  var mySet = new Set([0n]);
  assertTrue(mySet.has(0n));
  assertFalse(mySet.has(0));
  assertFalse(mySet.has(-0));
  assertEquals('bigint', typeof mySet.values().next().value);

  mySet.add(-0);
  assertEquals(2, mySet.size);
  assertTrue(mySet.delete(0n));
  assertTrue(Object.is(mySet.values().next().value, 0));
})();

"success";
