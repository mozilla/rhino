package org.mozilla.javascript.tests;

import org.junit.jupiter.api.Test;
import org.mozilla.javascript.testutils.Utils;

/** Name bindings which compiled code caches by the shapes of the scopes it looks in. */
class BindCachingTest {

    @Test
    void assignGlobalInLoop() {
        Utils.assertWithAllModes_ES6(
                "5", "var n = 0; function f() { n++; } for (var i = 0; i < 5; i++) f(); String(n)");
    }

    @Test
    void assignClosureVariable() {
        Utils.assertWithAllModes_ES6(
                "3",
                "function counter() { var n = 0; return function() { n = n + 1; return n; }; }\n"
                        + "var c = counter(); c(); c(); String(c())");
    }

    @Test
    void assignUnboundNameCreatesGlobal() {
        Utils.assertWithAllModes_ES6(
                "0,1,2",
                "function f(v) { created = v; } var out = [];"
                        + " for (var i = 0; i < 3; i++) { f(i); out.push(globalThis.created); }"
                        + " out.join()");
    }

    @Test
    void unboundNameInStrictModeThrows() {
        Utils.assertWithAllModes_ES6(
                "ReferenceError,ReferenceError",
                "'use strict'; function f() { try { neverDeclared = 1; return 'ok'; }"
                        + " catch (e) { return e.name; } }\n"
                        + "[f(), f()].join()");
    }

    @Test
    void bindingAddedByEvalShadowsGlobal() {
        Utils.assertWithAllModes_ES6(
                "1,2,1",
                "var g = 0; function f(i) { if (i == 1) eval('var g'); g = i + 1; return g; }\n"
                        + "f(0); var out = [g]; out.push(f(1)); out.push(g); out.join()");
    }

    @Test
    void assignToLetInTdzThrows() {
        Utils.assertWithAllModes_ES6(
                "ReferenceError,ReferenceError",
                "function f() { var out = []; for (var i = 0; i < 2; i++) {"
                        + " try { x = i; } catch (e) { out.push(e.name); } let x; eval(''); }"
                        + " return out.join(); }\n"
                        + "f()");
    }

    @Test
    void assignToPropertyOnObjectPrototype() {
        Utils.assertWithAllModes_ES6(
                "true,false",
                "Object.prototype.inherited = 1; function f() { inherited = 2; }\n"
                        + "f(); f(); [globalThis.hasOwnProperty('inherited'),"
                        + " Object.prototype.inherited === 2].join()");
    }

    @Test
    void globalDeletedBetweenAssignments() {
        Utils.assertWithAllModes_ES6(
                "1,2",
                "globalThis.d = 0; function f(v) { d = v; } f(1); var out = [d];"
                        + " delete globalThis.d; f(2); out.push(d); out.join()");
    }

    @Test
    void withScopeIsNotCached() {
        Utils.assertWithAllModes(
                "1,0",
                "var x = 0; var o = {x: 0};"
                        + " function f() { with (o) { x = 1; } } f(); f(); [o.x, x].join()");
    }
}
