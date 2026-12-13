/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/. */

// From SpiderMonkey: js/src/jit-test/tests/for-of/array-iterator-generic.js

// Array.prototype.iterator is generic.
// That is, it can be applied to arraylike objects and strings, not just arrays.

load("testsrc/assert.js");

// assertIteratorNext and assertIteratorDone of js/src/jit-test/lib/iteration.js,
// written with the assertions of assert.js.
function assertIteratorResult(result, value, done) {
    assertEquals("object", typeof result);
    assertEquals(['done', 'value'], Object.getOwnPropertyNames(result).sort());
    assertEquals(value, result.value);
    assertEquals(done, result.done);
}

function assertIteratorNext(iter, value) {
    assertIteratorResult(iter.next(), value, false);
}

function assertIteratorDone(iter, value) {
    assertIteratorResult(iter.next(), value, true);
}

function test(obj) {
    var it = Array.prototype[Symbol.iterator].call(obj);
    var ki = Array.prototype.keys.call(obj);
    var ei = Array.prototype.entries.call(obj);
    for (var i = 0; i < (obj.length >>> 0); i++) {
        assertIteratorNext(it, obj[i]);
        assertIteratorNext(ki, i);
        assertIteratorNext(ei, [i, obj[i]]);
    }
    assertIteratorDone(it, undefined);
    assertIteratorDone(ki, undefined);
    assertIteratorDone(ei, undefined);
}

test({length: 0});
test({length: 0, 0: 'x', 1: 'y'});
test({length: 2, 0: 'x', 1: 'y'});
test(Object.create(['x', 'y', 'z']));
test(Object.create({length: 2, 0: 'x', 1: 'y'}));
test("");
test("ponies");

// Perverse length values.
test({length: "011", 9: 9, 10: 10, 11: 11});
test({length: -0});
test({length: 2.7, 0: 0, 1: 1, 2: 2});
test({length: {valueOf: function () { return 3; }}, 0: 0, 1: 1, 2: 2});

"success";
