package org.mozilla.javascript.tests;

import org.junit.jupiter.api.Test;
import org.mozilla.javascript.testutils.Utils;

/** Name lookups which compiled code caches by the shape of the scope holding the name. */
class NameCachingTest {

    @Test
    void blockScopesShareShape() {
        Utils.assertWithAllModes_ES6(
                "10",
                "function f() { var s = 0;"
                        + " for (var i = 0; i < 5; i++) { let x = i; eval(''); s += x; }"
                        + " return s; }\n"
                        + "String(f())");
    }

    @Test
    void uninitializedBindingInLoop() {
        Utils.assertWithAllModes_ES6(
                "ReferenceError,0,ReferenceError,1",
                "function f() { var out = [];"
                        + " for (var i = 0; i < 2; i++) {"
                        + " try { out.push(x); } catch (e) { out.push(e.name); }"
                        + " let x = i; eval(''); out.push(x); }"
                        + " return out.join(); }\n"
                        + "f()");
    }

    @Test
    void bindingAddedAndDeletedByEval() {
        Utils.assertWithAllModes_ES6(
                "0,1,ReferenceError,3",
                "function f() { var out = [];"
                        + " for (var i = 0; i < 4; i++) {"
                        + " if (i == 2) delete z; else eval('var z = ' + i);"
                        + " try { out.push(z); } catch (e) { out.push(e.name); } }"
                        + " return out.join(); }\n"
                        + "f()");
    }

    @Test
    void repeatedCallsSeeTheirOwnActivation() {
        Utils.assertWithAllModes_ES6(
                "1,2,3",
                "function f(v) { eval('var z = v'); return z; }\n" + "[f(1), f(2), f(3)].join()");
    }

    @Test
    void topLevelLexicalBinding() {
        Utils.assertWithAllModes_ES6(
                "15", "let a = 3; var s = 0; for (var i = 0; i < 5; i++) { s += a; } String(s)");
    }

    @Test
    void topLevelLexicalBindingChanges() {
        Utils.assertWithAllModes_ES6(
                "0,1,2", "let a = 0; var out = []; while (a < 3) { out.push(a); a++; } out.join()");
    }

    @Test
    void withScopeIsNotCached() {
        Utils.assertWithAllModes(
                "1,2",
                "function f(o) { var out = []; with (o) { eval(''); out.push(x); } return out; }\n"
                        + "f({x: 1}).concat(f({x: 2})).join()");
    }

    @Test
    void shadowingBlockBindingIsFound() {
        Utils.assertWithAllModes_ES6(
                "inner,outer",
                "function f() { var out = []; let x = 'outer';"
                        + " { let x = 'inner'; eval(''); out.push(x); }"
                        + " eval(''); out.push(x); return out.join(); }\n"
                        + "f()");
    }

    @Test
    void closureReadsOuterVariable() {
        Utils.assertWithAllModes_ES6(
                "1,2,3",
                "function counter() { var n = 0;"
                        + " return [function() { n++; }, function() { return n; }]; }\n"
                        + "var out = []; var c = counter();"
                        + " for (var i = 0; i < 3; i++) { c[0](); out.push(c[1]()); }"
                        + " out.join()");
    }

    @Test
    void closuresOverDifferentActivations() {
        Utils.assertWithAllModes_ES6(
                "a,b,a",
                "function make(v) { return function() { return v; }; }\n"
                        + "var fs = [make('a'), make('b')]; [fs[0](), fs[1](), fs[0]()].join()");
    }

    @Test
    void shadowingAddedByEval() {
        Utils.assertWithAllModes_ES6(
                "global,local,global",
                "var x = 'global';\n"
                        + "function f(shadow) { if (shadow) eval('var x = \"local\"');"
                        + " return (function() { return x; })(); }\n"
                        + "[f(false), f(true), f(false)].join()");
    }

    @Test
    void globalReassignedAndDeleted() {
        Utils.assertWithAllModes_ES6(
                "1,2,ReferenceError,4",
                "globalThis.q = 1;\n"
                        + "function f() { var out = [];"
                        + " for (var i = 0; i < 4; i++) {"
                        + " if (i == 1) q = 2; if (i == 2) delete globalThis.q;"
                        + " if (i == 3) globalThis.q = 4;"
                        + " try { out.push(q); } catch (e) { out.push(e.name); } }"
                        + " return out.join(); }\n"
                        + "f()");
    }

    @Test
    void globalAccessorIsCalledEachTime() {
        Utils.assertWithAllModes_ES6(
                "0,1,2",
                "var n = 0; Object.defineProperty(globalThis, 'acc', {get() { return n++; }});\n"
                        + "function f() { var out = [];"
                        + " for (var i = 0; i < 3; i++) out.push(acc); return out.join(); }\n"
                        + "f()");
    }

    @Test
    void lazyBuiltins() {
        Utils.assertWithAllModes_ES6(
                "3,3,true",
                "function f() { var out = [];"
                        + " for (var i = 0; i < 2; i++) out.push(Math.max(1, 3));"
                        + " out.push(JSON.parse('true')); return out.join(); }\n"
                        + "f()");
    }

    @Test
    void globalOnObjectPrototype() {
        Utils.assertWithAllModes_ES6(
                "true,true",
                "function f() { var out = [];"
                        + " for (var i = 0; i < 2; i++) out.push(typeof hasOwnProperty === 'function');"
                        + " return out.join(); }\n"
                        + "f()");
    }

    @Test
    void closureInsideWith() {
        Utils.assertWithAllModes(
                "1,2",
                "var x = 0; function f(o) { with (o) { return (function() { return x; })(); } }\n"
                        + "[f({x: 1}), f({x: 2})].join()");
    }

    @Test
    void topLevelLetShadowsGlobalProperty() {
        Utils.assertWithAllModes_ES6(
                "lex,lex",
                "globalThis.y = 'prop'; let y = 'lex';\n"
                        + "function f() { return y; } [f(), f()].join()");
    }

    @Test
    void megamorphicSiteFallsBackToGenericLookup() {
        Utils.assertWithAllModes_ES6(
                "0,1,2,3,4,5|0,1,2,3,4,5|changed",
                "function make(k) { eval('var v' + k + ' = 0'); var x = k;"
                        + " return [function() { return x; }, function(v) { x = v; }]; }\n"
                        + "var fs = []; for (var i = 0; i < 6; i++) fs.push(make(i));\n"
                        + "function readAll() { return fs.map(function(f) { return f[0](); }).join(); }\n"
                        + "var first = readAll(); var second = readAll(); fs[2][1]('changed');"
                        + " first + '|' + second + '|' + fs[2][0]()");
    }

    @Test
    void callGlobalFunctionInLoop() {
        Utils.assertWithAllModes_ES6(
                "1,2,3,10",
                "function g(x) { return x; }\n"
                        + "function f() { var out = [];"
                        + " for (var i = 1; i < 5; i++) { if (i == 4) g = function(x) { return x * 10; };"
                        + " out.push(g(i == 4 ? 1 : i)); } return out.join(); }\n"
                        + "f()");
    }

    @Test
    void callClosureFunction() {
        Utils.assertWithAllModes_ES6(
                "3",
                "function outer() { function inc(v) { return v + 1; }"
                        + " return function() { var t = 0; for (var i = 0; i < 3; i++) t = inc(t);"
                        + " return t; }; }\n"
                        + "String(outer()())");
    }

    @Test
    void thisForCachedCall() {
        Utils.assertWithAllModes_ES6(
                "true,true",
                "function sloppy() { return this === globalThis; }\n"
                        + "function strict() { 'use strict'; return this === undefined; }\n"
                        + "function f() { var out;"
                        + " for (var i = 0; i < 2; i++) out = [sloppy(), strict()]; return out.join(); }\n"
                        + "f()");
    }

    @Test
    void callNonFunctionThrows() {
        Utils.assertWithAllModes_ES6(
                "ok,TypeError",
                "var h = function() { return 'ok'; };\n"
                        + "function f() { var out = [];"
                        + " for (var i = 0; i < 2; i++) { try { out.push(h()); } catch (e) { out.push(e.name); }"
                        + " h = 3; } return out.join(); }\n"
                        + "f()");
    }

    @Test
    void optionalCall() {
        Utils.assertWithAllModes_ES6(
                "undefined,7,undefined",
                "var m; function f() { var out = [];"
                        + " for (var i = 0; i < 3; i++) { out.push(String(m?.()));"
                        + " m = i == 0 ? function() { return 7; } : null; } return out.join(); }\n"
                        + "f()");
    }

    @Test
    void callInsideWithUsesWithObjectAsThis() {
        Utils.assertWithAllModes(
                "true,true",
                "function f(o) { with (o) { return (function() { return m(); })(); } }\n"
                        + "var a = {m: function() { return this === a; }};"
                        + " var b = {m: function() { return this === b; }};"
                        + " [f(a), f(b)].join()");
    }

    @Test
    void callUninitializedThrows() {
        Utils.assertEcmaErrorES6(
                "ReferenceError:",
                "function f() { for (var i = 0; i < 2; i++) { let g = function() {};"
                        + " (function() { return h(); })(); let h = g; } }\n"
                        + "f()");
    }
}
