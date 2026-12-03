package org.mozilla.javascript.tests;

import org.junit.jupiter.api.Test;
import org.mozilla.javascript.testutils.Utils;

/** Property reads which compiled code caches by the shapes of an object and its prototypes. */
class PropertyCachingTest {

    @Test
    void ownPropertyInLoop() {
        Utils.assertWithAllModes_ES6(
                "10",
                "var o = {a: 2}; var s = 0; for (var i = 0; i < 5; i++) { s += o.a; } String(s)");
    }

    @Test
    void objectsWithSameShape() {
        Utils.assertWithAllModes_ES6(
                "1,2,3",
                "function f(o) { return o.x; }\n"
                        + "[{x: 1, y: 0}, {x: 2, y: 0}, {x: 3, y: 0}].map(f).join()");
    }

    @Test
    void propertyChangesAndIsDeleted() {
        Utils.assertWithAllModes_ES6(
                "1,2,,4",
                "function f(o) { return o.x; }\n"
                        + "var o = {x: 1}; var out = [f(o)]; o.x = 2; out.push(f(o));"
                        + " delete o.x; out.push(f(o)); o.x = 4; out.push(f(o)); out.join()");
    }

    @Test
    void prototypePropertyChanges() {
        Utils.assertWithAllModes_ES6(
                "1,2,own,3",
                "var proto = {x: 1}; var o = Object.create(proto);\n"
                        + "function f() { return o.x; }\n"
                        + "var out = [f()]; proto.x = 2; out.push(f());"
                        + " o.x = 'own'; out.push(f()); delete o.x;"
                        + " Object.setPrototypeOf(o, {x: 3}); out.push(f()); out.join()");
    }

    @Test
    void methodCallOnPrototype() {
        Utils.assertWithAllModes_ES6(
                "1,2,3",
                "function C(v) { this.v = v; } C.prototype.get = function() { return this.v; };\n"
                        + "[new C(1), new C(2), new C(3)].map(function(c) { return c.get(); })"
                        + ".join()");
    }

    @Test
    void methodReplacedOnPrototype() {
        Utils.assertWithAllModes_ES6(
                "a,b",
                "var proto = {m() { return 'a'; }}; var o = Object.create(proto);\n"
                        + "function f() { return o.m(); }\n"
                        + "var out = [f()]; proto.m = function() { return 'b'; }; out.push(f());"
                        + " out.join()");
    }

    @Test
    void builtinMethodCall() {
        Utils.assertWithAllModes_ES6(
                "true,false",
                "function f(o) { return o.hasOwnProperty('a'); }\n"
                        + "[f({a: 1}), f({b: 1})].join()");
    }

    @Test
    void optionalCall() {
        Utils.assertWithAllModes_ES6(
                "1,,",
                "function f(o) { return o.m?.(); }\n"
                        + "[f({m() { return 1; }}), f({m: undefined}), f({m: null})].join()");
    }

    @Test
    void callNonFunctionThrows() {
        Utils.assertWithAllModes_ES6(
                "TypeError", "var o = {m: 1}; try { o.m(); 'no error' } catch (e) { e.name }");
    }

    @Test
    void accessorIsCalledEachTime() {
        Utils.assertWithAllModes_ES6(
                "1,2,3",
                "var n = 0; var o = {get a() { return ++n; }};\n"
                        + "var out = []; for (var i = 0; i < 3; i++) { out.push(o.a); } out.join()");
    }

    @Test
    void propertyChangedToAccessor() {
        Utils.assertWithAllModes_ES6(
                "1,getter",
                "var o = {a: 1}; function f() { return o.a; }\n"
                        + "var out = [f()];"
                        + " Object.defineProperty(o, 'a', {get() { return 'getter'; }});"
                        + " out.push(f()); out.join()");
    }

    @Test
    void lazyBuiltinOnGlobal() {
        Utils.assertWithAllModes_ES6(
                "function,function",
                "function f() { return typeof globalThis.Map; } [f(), f()].join()");
    }

    @Test
    void arraysAndStringsStillWork() {
        Utils.assertWithAllModes_ES6(
                "2,3,1",
                "function f(o) { return o.length; } [f([1, 2]), f('abc'), f({length: 1})].join()");
    }

    @Test
    void megamorphicSiteFallsBackToGenericLookup() {
        Utils.assertWithAllModes_ES6(
                "0,1,2,3,4,5,6,7",
                "function f(o) { return o.x; } var out = [];\n"
                        + "for (var i = 0; i < 8; i++) { var o = {}; o['p' + i] = 0; o.x = i;"
                        + " out.push(f(o)); } out.join()");
    }
}
