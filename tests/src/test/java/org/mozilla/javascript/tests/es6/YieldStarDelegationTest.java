/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/. */

package org.mozilla.javascript.tests.es6;

import org.junit.jupiter.api.Test;
import org.mozilla.javascript.testutils.Utils;

/**
 * The interaction of yield* with the iterator, see YieldExpression : yield * AssignmentExpression
 * in https://tc39.es/ecma262/
 */
public class YieldStarDelegationTest {

    @Test
    public void inCatchAfterThrow() {
        String code =
                "function* g() {\n"
                        + "  try { yield 1; } catch (e) { yield* ['a', 'b' + e]; }\n"
                        + "}\n"
                        + "var it = g();\n"
                        + "it.next();\n"
                        + "[it.throw('x').value, it.next().value, it.next().done].join();";
        Utils.assertWithAllModes_ES6("a,bx,true", code);
    }

    @Test
    public void inFinallyAfterReturn() {
        String code =
                "function* g() { try { yield 1; } finally { yield* ['a', 'b']; } }\n"
                        + "var it = g();\n"
                        + "it.next();\n"
                        + "var log = [it.return('R').value, it.next().value];\n"
                        + "var r = it.next();\n"
                        + "log.push(r.value, r.done);\n"
                        + "log.join();";
        Utils.assertWithAllModes_ES6("a,b,R,true", code);
    }

    @Test
    public void inFinallyAfterThrow() {
        String code =
                "function* g() { try { yield 1; } finally { yield* ['a']; } }\n"
                        + "var it = g();\n"
                        + "it.next();\n"
                        + "var log = [it.throw('T').value];\n"
                        + "try { it.next(); } catch (e) { log.push('c' + e); }\n"
                        + "log.push(it.next().done);\n"
                        + "log.join();";
        Utils.assertWithAllModes_ES6("a,cT,true", code);
    }

    @Test
    public void emptyIteratorInCatchAfterThrow() {
        String code =
                "function* g() {\n"
                        + "  try { yield 1; } catch (e) { yield* []; }\n"
                        + "  yield 2;\n"
                        + "}\n"
                        + "var it = g();\n"
                        + "it.next();\n"
                        + "String(it.throw('x').value);";
        Utils.assertWithAllModes_ES6("2", code);
    }

    @Test
    public void emptyIteratorInFinallyAfterReturn() {
        String code =
                "function* g() { try { yield 1; } finally { yield* []; } }\n"
                        + "var it = g();\n"
                        + "it.next();\n"
                        + "var r = it.return('R');\n"
                        + "r.value + ' ' + r.done;";
        Utils.assertWithAllModes_ES6("R true", code);
    }

    @Test
    public void notIterableInCatchAfterThrow() {
        String code =
                "var log = [];\n"
                        + "function* g() {\n"
                        + "  try {\n"
                        + "    yield 1;\n"
                        + "  } catch (e) {\n"
                        + "    try { yield* 5; } catch (e2) { log.push(e2.name); }\n"
                        + "  }\n"
                        + "  yield 2;\n"
                        + "}\n"
                        + "var it = g();\n"
                        + "it.next();\n"
                        + "log.push(it.throw('x').value);\n"
                        + "log.join();";
        Utils.assertWithAllModes_ES6("TypeError,2", code);
    }

    @Test
    public void generatorsInCatchAndFinally() {
        String code =
                "function* h(n) {\n"
                        + "  try {\n"
                        + "    var r = yield 'h' + n;\n"
                        + "    return 'v' + r;\n"
                        + "  } finally {\n"
                        + "    yield 'f' + n;\n"
                        + "  }\n"
                        + "}\n"
                        + "var log = [];\n"
                        + "function* g() {\n"
                        + "  try {\n"
                        + "    yield* h(1);\n"
                        + "  } catch (e) {\n"
                        + "    log.push(yield* h(2));\n"
                        + "  } finally {\n"
                        + "    log.push(yield* h(3));\n"
                        + "  }\n"
                        + "}\n"
                        + "var it = g();\n"
                        + "for (var a of [\n"
                        + "  it.next(),\n"
                        + "  it.throw('x'),\n"
                        + "  it.next(),\n"
                        + "  it.next('A'),\n"
                        + "  it.next(),\n"
                        + "  it.next('B'),\n"
                        + "  it.next()\n"
                        + "]) log.push(a.value);\n"
                        + "log.join();";
        Utils.assertWithAllModes_ES6("vA,vB,h1,f1,h2,f2,h3,f3,", code);
    }

    @Test
    public void throwAfterDelegateIsDone() {
        String code =
                "function* h() { return 'v'; }\n"
                        + "function* g() { yield* h(); throw 'E'; }\n"
                        + "var it = g();\n"
                        + "var log = [];\n"
                        + "try { it.next(); } catch (e) { log.push(e); }\n"
                        + "log.push(it.next().done);\n"
                        + "log.join();";
        Utils.assertWithAllModes_ES6("E,true", code);
    }

    @Test
    public void errorAfterDelegateIsDone() {
        String code =
                "function* g() { yield* [1]; nope(); }\n"
                        + "var it = g();\n"
                        + "var log = [it.next().value];\n"
                        + "try { it.next(); } catch (e) { log.push(e.name); }\n"
                        + "log.push(it.next().done);\n"
                        + "log.join();";
        Utils.assertWithAllModes_ES6("1,ReferenceError,true", code);
    }

    @Test
    public void throwAfterDelegateHandledThrow() {
        String code =
                "function* h() { try { yield 1; } catch (e) { } }\n"
                        + "function* g() { yield* h(); throw 'E'; }\n"
                        + "var it = g();\n"
                        + "it.next();\n"
                        + "var log = [];\n"
                        + "try { it.throw('x'); } catch (e) { log.push(e); }\n"
                        + "log.push(it.next().done);\n"
                        + "log.join();";
        Utils.assertWithAllModes_ES6("E,true", code);
    }

    @Test
    public void throwInFinallyAfterDelegateReturned() {
        String code =
                "function* h() { yield 1; }\n"
                        + "function* g() { try { yield* h(); } finally { throw 'F'; } }\n"
                        + "var it = g();\n"
                        + "it.next();\n"
                        + "var log = [];\n"
                        + "try { it.return('R'); } catch (e) { log.push(e); }\n"
                        + "log.push(it.next().done);\n"
                        + "log.join();";
        Utils.assertWithAllModes_ES6("F,true", code);
    }

    @Test
    public void manyEmptyIterators() {
        String code =
                "function* g() {\n"
                        + "  for (var i = 0; i < 20000; i++) yield* [];\n"
                        + "  yield 'ok';\n"
                        + "}\n"
                        + "g().next().value;";
        Utils.assertWithAllModes_ES6("ok", code);
    }

    @Test
    public void manyNotIterables() {
        String code =
                "function* g() {\n"
                        + "  for (var i = 0; i < 5000; i++) {\n"
                        + "    try { yield* 1; } catch (e) { }\n"
                        + "  }\n"
                        + "  yield 'ok';\n"
                        + "}\n"
                        + "g().next().value;";
        Utils.assertWithAllModes_ES6("ok", code);
    }

    @Test
    public void notIterables() {
        String code =
                "var log = [];\n"
                        + "function* g() {\n"
                        + "  for (var x of [5, undefined, null, {}, true]) {\n"
                        + "    try { yield* x; } catch (e) { log.push(e.name); }\n"
                        + "  }\n"
                        + "}\n"
                        + "g().next();\n"
                        + "log.join();";
        Utils.assertWithAllModes_ES6("TypeError,TypeError,TypeError,TypeError,TypeError", code);
    }

    @Test
    public void iteratorMethodNotCallable() {
        String code =
                "var log = [];\n"
                        + "var o = {};\n"
                        + "o[Symbol.iterator] = 5;\n"
                        + "function* g() {\n"
                        + "  try { yield* o; } catch (e) { log.push(e.name); }\n"
                        + "}\n"
                        + "log.push(g().next().done);\n"
                        + "log.join();";
        Utils.assertWithAllModes_ES6("TypeError,true", code);
    }

    @Test
    public void iteratorMethodThrows() {
        String code =
                "var o = {};\n"
                        + "o[Symbol.iterator] = function() { throw 'E'; };\n"
                        + "function* g() { try { yield* o; } catch (e) { yield e; } }\n"
                        + "g().next().value;";
        Utils.assertWithAllModes_ES6("E", code);
    }

    @Test
    public void iteratorIsNotAnObject() {
        String code =
                "var o = {};\n"
                        + "o[Symbol.iterator] = function() { return 5; };\n"
                        + "function* g() { try { yield* o; } catch (e) { yield e.name; } }\n"
                        + "g().next().value;";
        Utils.assertWithAllModes_ES6("TypeError", code);
    }

    @Test
    public void iteratorWithoutNext() {
        String code =
                "var o = {};\n"
                        + "o[Symbol.iterator] = function() { return {}; };\n"
                        + "function* g() { try { yield* o; } catch (e) { yield e.name; } }\n"
                        + "g().next().value;";
        Utils.assertWithAllModes_ES6("TypeError", code);
    }

    @Test
    public void nextGetterThrows() {
        String code =
                "var it2 = {get next() { throw 'E'; }};\n"
                        + "it2[Symbol.iterator] = function() { return this; };\n"
                        + "function* g() { try { yield* it2; } catch (e) { yield e; } }\n"
                        + "g().next().value;";
        Utils.assertWithAllModes_ES6("E", code);
    }

    @Test
    public void nextIsReadOnce() {
        String code =
                "var log = [];\n"
                        + "var it2 = {\n"
                        + "  get next() {\n"
                        + "    log.push('get');\n"
                        + "    return function() { return {value: 1, done: false}; };\n"
                        + "  }\n"
                        + "};\n"
                        + "it2[Symbol.iterator] = function() { return this; };\n"
                        + "function* g() { yield* it2; }\n"
                        + "var it = g();\n"
                        + "it.next();\n"
                        + "it.next();\n"
                        + "it.next();\n"
                        + "log.join();";
        Utils.assertWithAllModes_ES6("get", code);
    }

    @Test
    public void nextReturnsNoObject() {
        String code =
                "var it2 = {next() { return 1; }};\n"
                        + "it2[Symbol.iterator] = function() { return this; };\n"
                        + "function* g() { try { yield* it2; } catch (e) { yield e.name; } }\n"
                        + "g().next().value;";
        Utils.assertWithAllModes_ES6("TypeError", code);
    }

    @Test
    public void doneGetterThrows() {
        String code =
                "var it2 = {next() { return {get done() { throw 'D'; }}; }};\n"
                        + "it2[Symbol.iterator] = function() { return this; };\n"
                        + "function* g() { try { yield* it2; } catch (e) { yield e; } }\n"
                        + "g().next().value;";
        Utils.assertWithAllModes_ES6("D", code);
    }

    @Test
    public void valueGetterThrows() {
        String code =
                "var it2 = {\n"
                        + "  next() { return {done: true, get value() { throw 'V'; }}; }\n"
                        + "};\n"
                        + "it2[Symbol.iterator] = function() { return this; };\n"
                        + "function* g() { try { yield* it2; } catch (e) { yield e; } }\n"
                        + "g().next().value;";
        Utils.assertWithAllModes_ES6("V", code);
    }

    @Test
    public void doneIsReadOnceAndValueNotAtAll() {
        String code =
                "var log = [];\n"
                        + "var it2 = {\n"
                        + "  next() {\n"
                        + "    return {\n"
                        + "      get done() { log.push('d'); return false; },\n"
                        + "      get value() { log.push('v'); return 1; }\n"
                        + "    };\n"
                        + "  }\n"
                        + "};\n"
                        + "it2[Symbol.iterator] = function() { return this; };\n"
                        + "function* g() { yield* it2; }\n"
                        + "var it = g();\n"
                        + "it.next();\n"
                        + "it.next();\n"
                        + "log.join();";
        Utils.assertWithAllModes_ES6("d,d", code);
    }

    @Test
    public void resultObjectIsPassedThrough() {
        String code =
                "var res = {value: 1, done: false};\n"
                        + "var it2 = {next() { return res; }};\n"
                        + "it2[Symbol.iterator] = function() { return this; };\n"
                        + "function* g() { yield* it2; }\n"
                        + "String(g().next() === res);";
        Utils.assertWithAllModes_ES6("true", code);
    }

    @Test
    public void doneWithoutValue() {
        String code =
                "var it2 = {next() { return {done: true}; }};\n"
                        + "it2[Symbol.iterator] = function() { return this; };\n"
                        + "function* g() { var x = yield* it2; yield typeof x; }\n"
                        + "g().next().value;";
        Utils.assertWithAllModes_ES6("undefined", code);
    }

    @Test
    public void argumentsOfNextThrowReturn() {
        String code =
                "var log = [];\n"
                        + "var it2 = {\n"
                        + "  next(v) { log.push('n' + arguments.length + v); return {}; },\n"
                        + "  throw(v) { log.push('t' + arguments.length + v); return {}; },\n"
                        + "  return(v) { log.push('r' + arguments.length + v); return {}; }\n"
                        + "};\n"
                        + "it2[Symbol.iterator] = function() { return this; };\n"
                        + "function* g() { yield* it2; }\n"
                        + "var it = g();\n"
                        + "it.next('ignored');\n"
                        + "it.next('b');\n"
                        + "it.next();\n"
                        + "it.throw('T');\n"
                        + "it.return('R');\n"
                        + "log.join();";
        Utils.assertWithAllModes_ES6("n1undefined,n1b,n1undefined,t1T,r1R", code);
    }

    @Test
    public void throwMethodReturnsDone() {
        String code =
                "var log = [];\n"
                        + "var it2 = {\n"
                        + "  next() { return {}; },\n"
                        + "  throw(v) {\n"
                        + "    log.push('t' + v);\n"
                        + "    return {value: 'tv', done: true};\n"
                        + "  },\n"
                        + "  return() { log.push('r'); return {}; }\n"
                        + "};\n"
                        + "it2[Symbol.iterator] = function() { return this; };\n"
                        + "function* g() { log.push('x' + (yield* it2)); }\n"
                        + "var it = g();\n"
                        + "it.next();\n"
                        + "log.push(it.throw('T').done);\n"
                        + "log.join();";
        Utils.assertWithAllModes_ES6("tT,xtv,true", code);
    }

    @Test
    public void throwMethodThrows() {
        String code =
                "var log = [];\n"
                        + "var it2 = {\n"
                        + "  next() { return {}; },\n"
                        + "  throw(v) { throw 'E'; },\n"
                        + "  return() { log.push('r'); return {}; }\n"
                        + "};\n"
                        + "it2[Symbol.iterator] = function() { return this; };\n"
                        + "function* g() {\n"
                        + "  try { yield* it2; } catch (e) { log.push('c' + e); }\n"
                        + "}\n"
                        + "var it = g();\n"
                        + "it.next();\n"
                        + "log.push(it.throw('T').done);\n"
                        + "log.join();";
        Utils.assertWithAllModes_ES6("cE,true", code);
    }

    @Test
    public void throwMethodMissing() {
        String code =
                "var log = [];\n"
                        + "var it2 = {\n"
                        + "  next() { return {}; },\n"
                        + "  return() { log.push('r' + arguments.length); return {}; }\n"
                        + "};\n"
                        + "it2[Symbol.iterator] = function() { return this; };\n"
                        + "function* g() {\n"
                        + "  try { yield* it2; } catch (e) { log.push('c' + e.name); }\n"
                        + "}\n"
                        + "var it = g();\n"
                        + "it.next();\n"
                        + "log.push(it.throw('T').done);\n"
                        + "log.join();";
        Utils.assertWithAllModes_ES6("r0,cTypeError,true", code);
    }

    @Test
    public void throwAndReturnMethodMissing() {
        String code =
                "var log = [];\n"
                        + "var it2 = {next() { return {}; }};\n"
                        + "it2[Symbol.iterator] = function() { return this; };\n"
                        + "function* g() {\n"
                        + "  try { yield* it2; } catch (e) { log.push('c' + e.name); }\n"
                        + "}\n"
                        + "var it = g();\n"
                        + "it.next();\n"
                        + "log.push(it.throw('T').done);\n"
                        + "log.join();";
        Utils.assertWithAllModes_ES6("cTypeError,true", code);
    }

    @Test
    public void throwMethodMissingReturnThrows() {
        String code =
                "var log = [];\n"
                        + "var it2 = {next() { return {}; }, return() { throw 'RE'; }};\n"
                        + "it2[Symbol.iterator] = function() { return this; };\n"
                        + "function* g() {\n"
                        + "  try { yield* it2; } catch (e) { log.push('c' + e); }\n"
                        + "}\n"
                        + "var it = g();\n"
                        + "it.next();\n"
                        + "log.push(it.throw('T').done);\n"
                        + "log.join();";
        Utils.assertWithAllModes_ES6("cRE,true", code);
    }

    @Test
    public void throwMethodMissingDoesNotConvertIterator() {
        String code =
                "var log = [];\n"
                        + "var it2 = {\n"
                        + "  next() { return {}; },\n"
                        + "  toString() { log.push('toString'); return ''; }\n"
                        + "};\n"
                        + "it2[Symbol.iterator] = function() { return this; };\n"
                        + "function* g() {\n"
                        + "  try { yield* it2; } catch (e) { log.push('c' + e.name); }\n"
                        + "}\n"
                        + "var it = g();\n"
                        + "it.next();\n"
                        + "it.throw('T');\n"
                        + "log.join();";
        Utils.assertWithAllModes_ES6("cTypeError", code);
    }

    @Test
    public void throwMethodNotCallable() {
        String code =
                "var log = [];\n"
                        + "var it2 = {\n"
                        + "  next() { return {}; },\n"
                        + "  throw: 5,\n"
                        + "  return() { log.push('r'); return {}; }\n"
                        + "};\n"
                        + "it2[Symbol.iterator] = function() { return this; };\n"
                        + "function* g() {\n"
                        + "  try { yield* it2; } catch (e) { log.push('c' + e.name); }\n"
                        + "}\n"
                        + "var it = g();\n"
                        + "it.next();\n"
                        + "it.throw('T');\n"
                        + "log.join();";
        Utils.assertWithAllModes_ES6("cTypeError", code);
    }

    @Test
    public void throwMethodReturnsNoObject() {
        String code =
                "var it2 = {next() { return {}; }, throw() { return 1; }};\n"
                        + "it2[Symbol.iterator] = function() { return this; };\n"
                        + "function* g() { try { yield* it2; } catch (e) { yield e.name; } }\n"
                        + "var it = g();\n"
                        + "it.next();\n"
                        + "it.throw('T').value;";
        Utils.assertWithAllModes_ES6("TypeError", code);
    }

    @Test
    public void returnMethodReturnsNoObject() {
        String code =
                "var log = [];\n"
                        + "var it2 = {next() { return {}; }, return() { }};\n"
                        + "it2[Symbol.iterator] = function() { return this; };\n"
                        + "function* g() {\n"
                        + "  try {\n"
                        + "    yield* it2;\n"
                        + "  } catch (e) {\n"
                        + "    log.push('c' + e.name);\n"
                        + "  } finally {\n"
                        + "    log.push('f');\n"
                        + "  }\n"
                        + "}\n"
                        + "var it = g();\n"
                        + "it.next();\n"
                        + "var r = it.return('R');\n"
                        + "log.push(r.value, r.done);\n"
                        + "log.join();";
        Utils.assertWithAllModes_ES6("cTypeError,f,,true", code);
    }

    @Test
    public void returnMethodIsNull() {
        String code =
                "var it2 = {next() { return {}; }, return: null};\n"
                        + "it2[Symbol.iterator] = function() { return this; };\n"
                        + "function* g() { yield* it2; }\n"
                        + "var it = g();\n"
                        + "it.next();\n"
                        + "var r = it.return('R');\n"
                        + "r.value + ' ' + r.done;";
        Utils.assertWithAllModes_ES6("R true", code);
    }

    @Test
    public void returnMethodNotCallable() {
        String code =
                "var it2 = {next() { return {}; }, return: 5};\n"
                        + "it2[Symbol.iterator] = function() { return this; };\n"
                        + "function* g() { try { yield* it2; } catch (e) { yield e.name; } }\n"
                        + "var it = g();\n"
                        + "it.next();\n"
                        + "it.return('R').value;";
        Utils.assertWithAllModes_ES6("TypeError", code);
    }

    @Test
    public void returnMethodThrows() {
        String code =
                "var it2 = {next() { return {}; }, return() { throw 'RE'; }};\n"
                        + "it2[Symbol.iterator] = function() { return this; };\n"
                        + "function* g() { try { yield* it2; } catch (e) { yield 'c' + e; } }\n"
                        + "var it = g();\n"
                        + "it.next();\n"
                        + "it.return('R').value;";
        Utils.assertWithAllModes_ES6("cRE", code);
    }

    @Test
    public void returnMethodReturnsNotDone() {
        String code =
                "var log = [];\n"
                        + "var it2 = {\n"
                        + "  next() { return {value: 'n', done: false}; },\n"
                        + "  return(v) { return {value: 'r' + v, done: false}; }\n"
                        + "};\n"
                        + "it2[Symbol.iterator] = function() { return this; };\n"
                        + "function* g() { yield* it2; }\n"
                        + "var it = g();\n"
                        + "it.next();\n"
                        + "var r = it.return('R');\n"
                        + "log.push(r.value, r.done, it.next().value);\n"
                        + "log.join();";
        Utils.assertWithAllModes_ES6("rR,false,n", code);
    }

    @Test
    public void returnMethodChangesValue() {
        String code =
                "var it2 = {\n"
                        + "  next() { return {}; },\n"
                        + "  return(v) { return {value: 'new' + v, done: true}; }\n"
                        + "};\n"
                        + "it2[Symbol.iterator] = function() { return this; };\n"
                        + "function* g() { yield* it2; }\n"
                        + "var it = g();\n"
                        + "it.next();\n"
                        + "var r = it.return('R');\n"
                        + "r.value + ' ' + r.done;";
        Utils.assertWithAllModes_ES6("newR true", code);
    }

    @Test
    public void resumeWhileDelegateIsRunning() {
        String code =
                "var log = [];\n"
                        + "function* h() {\n"
                        + "  for (var m of ['next', 'throw', 'return']) {\n"
                        + "    try { it[m](1); } catch (e) { log.push(e.name); }\n"
                        + "  }\n"
                        + "  yield 5;\n"
                        + "}\n"
                        + "function* g() { yield* h(); }\n"
                        + "var it = g();\n"
                        + "log.push(it.next().value, it.next().done);\n"
                        + "log.join();";
        Utils.assertWithAllModes_ES6("TypeError,TypeError,TypeError,5,true", code);
    }

    @Test
    public void resumeWhileDelegateIsRunningCaughtOutside() {
        String code =
                "var log = [];\n"
                        + "function* h() { yield 1; it.next(); }\n"
                        + "function* g() { try { yield* h(); } catch (e) { yield e.name; } }\n"
                        + "var it = g();\n"
                        + "it.next();\n"
                        + "log.push(it.next().value, it.next().done);\n"
                        + "log.join();";
        Utils.assertWithAllModes_ES6("TypeError,true", code);
    }

    @Test
    public void nestedDelegates() {
        String code =
                "function* a() { try { yield 'a'; } finally { yield 'af'; } }\n"
                        + "function* b() { try { yield* a(); } finally { yield* ['bf']; } }\n"
                        + "function* c() { try { yield* b(); } finally { yield* ['cf']; } }\n"
                        + "var it = c();\n"
                        + "var log = [\n"
                        + "  it.next().value,\n"
                        + "  it.return('R').value,\n"
                        + "  it.next().value,\n"
                        + "  it.next().value\n"
                        + "];\n"
                        + "log.push(it.next().value, it.next().done);\n"
                        + "log.join();";
        Utils.assertWithAllModes_ES6("a,af,bf,cf,,true", code);
    }

    @Test
    public void string() {
        String code =
                "function* g() { yield* 'ab'; }\n"
                        + "var log = [];\n"
                        + "for (var x of g()) log.push(x);\n"
                        + "log.join();";
        Utils.assertWithAllModes_ES6("a,b", code);
    }

    @Test
    public void arguments() {
        String code =
                "function* g() { yield* arguments; }\n"
                        + "var log = [];\n"
                        + "for (var x of g(1, 2)) log.push(x);\n"
                        + "log.join();";
        Utils.assertWithAllModes_ES6("1,2", code);
    }

    @Test
    public void usedAsExpression() {
        String code =
                "function* h(x) { return x + (yield x); }\n"
                        + "function* g() {\n"
                        + "  return [yield* h(1), yield* h(2)].join('-') + (yield* h(3));\n"
                        + "}\n"
                        + "var it = g();\n"
                        + "it.next();\n"
                        + "it.next(10);\n"
                        + "it.next(20);\n"
                        + "it.next(30).value;";
        Utils.assertWithAllModes_ES6("11-2233", code);
    }

    @Test
    public void valueSentAfterDelegateIsDone() {
        String code =
                "function* g() { yield* [1]; var x = yield 2; return x; }\n"
                        + "var it = g();\n"
                        + "it.next();\n"
                        + "it.next();\n"
                        + "it.next('v').value;";
        Utils.assertWithAllModes_ES6("v", code);
    }

    @Test
    public void valueSentAfterDelegateInCatchIsDone() {
        String code =
                "function* g() {\n"
                        + "  try { yield 0; } catch (e) { yield* [1]; }\n"
                        + "  var x = yield 2;\n"
                        + "  return x;\n"
                        + "}\n"
                        + "var it = g();\n"
                        + "it.next();\n"
                        + "it.throw('t');\n"
                        + "it.next();\n"
                        + "it.next('v').value;";
        Utils.assertWithAllModes_ES6("v", code);
    }

    @Test
    public void delegateIsNotUsedAfterDone() {
        String code =
                "var count = 0;\n"
                        + "var it2 = {\n"
                        + "  next() { count++; return {done: true}; },\n"
                        + "  return() { count += 10; return {}; }\n"
                        + "};\n"
                        + "it2[Symbol.iterator] = function() { return this; };\n"
                        + "function* g() { yield* it2; yield 1; yield 2; }\n"
                        + "var it = g();\n"
                        + "it.next();\n"
                        + "it.next();\n"
                        + "it.return();\n"
                        + "String(count);";
        Utils.assertWithAllModes_ES6("1", code);
    }
}
