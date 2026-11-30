package org.mozilla.javascript.tests;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;
import org.mozilla.javascript.Context;
import org.mozilla.javascript.NativeObject;
import org.mozilla.javascript.ScriptableObject;
import org.mozilla.javascript.TopLevel;
import org.mozilla.javascript.testutils.Utils;

/** Name assignments which compiled code caches by the shape of the objects involved. */
class NameSetCachingTest {

    @Test
    void assignsBlockBindingInLoop() {
        Utils.assertWithAllModes_ES6(
                "10",
                "function f() { let s = 0;"
                        + " for (var i = 0; i < 5; i++) { eval(''); s = s + i; }"
                        + " return s; }\n"
                        + "String(f())");
    }

    @Test
    void assignsGlobalVarInLoop() {
        Utils.assertWithAllModes_ES6(
                "10",
                "var g = 0; function f() { for (var i = 0; i < 5; i++) g = g + i; } f(); String(g)");
    }

    @Test
    void assignsTopLevelLexicalBinding() {
        Utils.assertWithAllModes_ES6(
                "10",
                "let g = 0; function f() { for (var i = 0; i < 5; i++) g = g + i; } f(); String(g)");
    }

    @Test
    void strictAssignsGlobalVar() {
        Utils.assertWithAllModes_ES6(
                "3",
                "'use strict'; var g = 0; function f() { for (var i = 0; i < 3; i++) g = g + 1; }"
                        + " f(); String(g)");
    }

    @Test
    void undeclaredAssignmentCreatesGlobal() {
        Utils.assertWithAllModes_ES6(
                "3,true",
                "function f(v) { created = v; } f(1); f(2); f(3);"
                        + " [created, globalThis.hasOwnProperty('created')].join()");
    }

    @Test
    void strictUndeclaredAssignmentThrows() {
        Utils.assertWithAllModes_ES6(
                "ReferenceError,ReferenceError",
                "'use strict'; function f() { try { notDeclared = 1; } catch (e) { return e.name; } }"
                        + " [f(), f()].join()");
    }

    @Test
    void constAssignmentThrows() {
        Utils.assertWithAllModes_ES6(
                "TypeError,TypeError,1",
                "const c = 1; function f() { try { c = 2; } catch (e) { return e.name; } }"
                        + " [f(), f(), c].join()");
    }

    @Test
    void assignmentBeforeInitializationThrows() {
        Utils.assertWithAllModes_ES6(
                "ReferenceError,ReferenceError",
                "function f() { var out = [];"
                        + " for (var i = 0; i < 2; i++) {"
                        + " try { x = i; } catch (e) { out.push(e.name); }"
                        + " let x = i; eval(''); }"
                        + " return out.join(); }\n"
                        + "f()");
    }

    @Test
    void readOnlyGlobalIsNotAssigned() {
        Utils.assertWithAllModes_ES6(
                "1,1",
                "Object.defineProperty(globalThis, 'ro', {value: 1, writable: true});"
                        + " function f(v) { ro = v; return ro; } var a = f(1);"
                        + " Object.defineProperty(globalThis, 'ro', {writable: false});"
                        + " [a, f(2)].join()");
    }

    @Test
    void setterOnGlobalIsCalled() {
        Utils.assertWithAllModes_ES6(
                "1,2",
                "var seen = []; Object.defineProperty(globalThis, 's', {set(v) { seen.push(v); }});"
                        + " function f(v) { s = v; } f(1); f(2); seen.join()");
    }

    @Test
    void sameScriptAddsToEachGlobal() {
        Utils.runWithAllModes(
                cx -> {
                    cx.setLanguageVersion(Context.VERSION_ES6);
                    var script =
                            cx.compileString(
                                    "function f(v) { added = v; } f(seed); f(seed + 1); added",
                                    "test",
                                    1,
                                    null);
                    for (int i = 0; i < 3; i++) {
                        var top = sameShapeTopLevel();
                        top.getGlobalThis().put("seed", top.getGlobalThis(), i * 10);
                        assertEquals(i * 10 + 1, ((Number) script.exec(cx, top, top)).intValue());
                    }
                    var add = cx.compileString("added = 1; typeof added", "test", 1, null);
                    for (int i = 0; i < 3; i++) {
                        var top = sameShapeTopLevel();
                        assertEquals("number", add.exec(cx, top, top));
                    }
                    var frozen = sameShapeTopLevel();
                    frozen.getGlobalThis().preventExtensions();
                    assertEquals("undefined", add.exec(cx, frozen, frozen));
                    assertEquals(
                            ScriptableObject.NOT_FOUND,
                            frozen.getGlobalThis().get("added", frozen.getGlobalThis()));
                    return null;
                });
    }

    private static TopLevel sameShapeTopLevel() {
        var global = new NativeObject();
        global.put("x", global, 1);
        return new TopLevel(global);
    }
}
