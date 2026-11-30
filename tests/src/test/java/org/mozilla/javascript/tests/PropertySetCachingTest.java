package org.mozilla.javascript.tests;

import org.junit.jupiter.api.Test;
import org.mozilla.javascript.testutils.Utils;

/**
 * Property assignments which compiled code caches by the shapes of an object and its prototypes.
 */
class PropertySetCachingTest {

    @Test
    void assignOwnPropertyInLoop() {
        Utils.assertWithAllModes_ES6(
                "5", "var o = {n: 0}; for (var i = 0; i < 5; i++) { o.n = o.n + 1; } String(o.n)");
    }

    @Test
    void constructorAddsProperties() {
        Utils.assertWithAllModes_ES6(
                "1:a,2:b,3:c|x,y",
                "function P(x, y) { this.x = x; this.y = y; }\n"
                        + "var ps = [new P(1, 'a'), new P(2, 'b'), new P(3, 'c')];\n"
                        + "ps.map(function(p) { return p.x + ':' + p.y; }).join()"
                        + " + '|' + Object.keys(ps[2]).join()");
    }

    @Test
    void addToEmptyObjectLiterals() {
        Utils.assertWithAllModes_ES6(
                "0,1,2",
                "function f(v) { var o = {}; o.a = v; return o; } var out = [];"
                        + " for (var i = 0; i < 3; i++) out.push(f(i).a); out.join()");
    }

    @Test
    void shadowsPrototypeProperty() {
        Utils.assertWithAllModes_ES6(
                "own,proto,true",
                "var proto = {a: 'proto'}; function f(o) { o.a = 'own'; }\n"
                        + "var o = Object.create(proto); f(o); f(Object.create(proto));"
                        + " [o.a, proto.a, o.hasOwnProperty('a')].join()");
    }

    @Test
    void setterAddedToPrototypeIsCalled() {
        Utils.assertWithAllModes_ES6(
                "false,setter:2",
                "var proto = {}; var log = []; function f(o, v) { o.a = v; }\n"
                        + "f(Object.create(proto), 1);"
                        + " Object.defineProperty(proto, 'a', {set(v) { log.push('setter:' + v); }});"
                        + " var o = Object.create(proto); f(o, 2);"
                        + " [o.hasOwnProperty('a'), log.join()].join()");
    }

    @Test
    void setterOnObjectPrototypeIsCalled() {
        Utils.assertWithAllModes_ES6(
                ",s",
                "function f(o) { o.zz = 1; } f({}); var log = [];"
                        + " Object.defineProperty(Object.prototype, 'zz',"
                        + " {set(v) { log.push('s'); }, configurable: true});"
                        + " var o = {}; f(o); var r = [o.zz, log.join()].join();"
                        + " delete Object.prototype.zz; r");
    }

    @Test
    void readOnlyPrototypePropertyBlocksAssignment() {
        Utils.assertWithAllModes_ES6(
                "1,1",
                "var proto = {}; function f(o) { o.a = 2; } f(Object.create(proto));"
                        + " Object.defineProperty(proto, 'a', {value: 1, writable: false});"
                        + " var o = Object.create(proto); f(o); [o.a, proto.a].join()");
    }

    @Test
    void readOnlyPrototypePropertyThrowsInStrictMode() {
        Utils.assertWithAllModes_ES6(
                "TypeError",
                "'use strict'; var proto = {}; function f(o) { o.a = 2; }"
                        + " f(Object.create(proto));"
                        + " Object.defineProperty(proto, 'a', {value: 1, writable: false});"
                        + " try { f(Object.create(proto)); 'no error' } catch (e) { e.name }");
    }

    @Test
    void propertyMadeReadOnly() {
        Utils.assertWithAllModes_ES6(
                "2,2",
                "var o = {a: 1}; function f(v) { o.a = v; } f(2); var out = [o.a];"
                        + " Object.defineProperty(o, 'a', {writable: false}); f(3); out.push(o.a);"
                        + " out.join()");
    }

    @Test
    void frozenAndNonExtensibleObjects() {
        Utils.assertWithAllModes_ES6(
                "1,,TypeError",
                "function f(o) { o.a = 1; return o.a; } function g(o) { o.b = 1; return o.b; }\n"
                        + "f({}); g({});\n"
                        + "var out = [f({a: 0}), g(Object.preventExtensions({}))];\n"
                        + "try { (function() { 'use strict'; var o = Object.freeze({a: 0});"
                        + " o.a = 1; })(); out.push('no error'); } catch (e) { out.push(e.name); }\n"
                        + "out.join()");
    }

    @Test
    void assignmentValueIsResult() {
        Utils.assertWithAllModes_ES6("3,3", "var o = {a: 1}; var r = (o.a = 3); [r, o.a].join()");
    }

    @Test
    void arraysAndStringsStillWork() {
        Utils.assertWithAllModes_ES6(
                "1,2,x",
                "function f(o) { o.length = 1; return o.length; } function g(o) { o.p = 'x'; return o.p; }\n"
                        + "[f([1, 2, 3]), f({length: 2}) + 1, g([])].join()");
    }

    @Test
    void megamorphicSiteFallsBackToGenericAssignment() {
        Utils.assertWithAllModes_ES6(
                "0,1,2,3,4,5,6,7",
                "function f(o, v) { o.x = v; return o; } var out = [];\n"
                        + "for (var i = 0; i < 8; i++) { var o = {}; o['p' + i] = 0;"
                        + " out.push(f(o, i).x); } out.join()");
    }
}
