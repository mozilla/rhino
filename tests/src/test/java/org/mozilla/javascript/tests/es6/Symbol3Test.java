/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/. */

package org.mozilla.javascript.tests.es6;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;
import org.mozilla.javascript.Context;
import org.mozilla.javascript.ScriptableObject;
import org.mozilla.javascript.SymbolKey;
import org.mozilla.javascript.TopLevel;
import org.mozilla.javascript.testutils.Utils;

/** Tests for Symbol support. */
public class Symbol3Test {

    @Test
    public void scriptRuntimeTypeofSymbolKey() {
        final String code =
                "function foo() {"
                        + "  var sym = Object.getOwnPropertySymbols(arguments);"
                        + "  return '' + sym.length + ' ' + typeof sym[0];"
                        + "}"
                        + "foo()";
        Utils.assertWithAllModes_ES6("1 symbol", code);
    }

    @Test
    public void scriptRuntimeTypeofSymbol() {
        final String code = "typeof Symbol.toStringTag";
        Utils.assertWithAllModes_ES6("symbol", code);
    }

    @Test
    public void hasOwnProperty() {
        final String code =
                "let sym = Symbol('myKey');\n"
                        + "let wrappedSym = Object(sym);\n"
                        + "let obj = {\n"
                        + "  [sym]: 'primSymVal',"
                        + "  regularKey: 'regular value'\n"
                        + "};\n"
                        + "let res = '' + obj.hasOwnProperty(sym);\n"
                        + "res += ' ' + obj.hasOwnProperty(wrappedSym);\n"
                        + "res";
        Utils.assertWithAllModes_ES6("true true", code);
    }

    @Test
    public void setPrototypeOf() {
        final String code =
                "let sym = Symbol('myKey');\n"
                        + "let wrappedSym = Object(sym);\n"
                        + "let obj = { name: 'test object' };\n"
                        + "res = '';\n"
                        + "try {\n"
                        + "  Object.setPrototypeOf(obj, sym);\n"
                        + "  res += 'works';\n"
                        + "} catch (e) { res += 'failed'; }\n"
                        + "try {\n"
                        + "  Object.setPrototypeOf(obj, wrappedSym);\n"
                        + "  res += ' works';\n"
                        + "  res += ' ' + (Object.getPrototypeOf(obj) === wrappedSym);\n"
                        + "} catch (e) { res += ' failed'; }\n"
                        + "res";
        Utils.assertWithAllModes_ES6("failed works true", code);
    }

    @Test
    public void fromEntries() {
        final String code =
                "let sym = Symbol('myKey');\n"
                        + "let wrappedSym = Object(sym);\n"
                        + "let obj = Object.fromEntries([[sym, 'symVal'], ['strKey', 'strVal']]);\n"
                        + "obj = Object.fromEntries([[wrappedSym, 'symVal'], ['strKey', 'strVal']]);\n"
                        + "'done'";
        Utils.assertWithAllModes_ES6("done", code);
    }

    @Test
    public void keyForSymbolObject() {
        final String code =
                "try {\n"
                        + "  Symbol.keyFor(Object(Symbol.for('key')));\n"
                        + "} catch (e) { e.name; }";
        Utils.assertWithAllModes_ES6("TypeError", code);
    }

    @Test
    public void symbolProperty() throws Exception {
        Utils.runWithAllModes(
                cx -> {
                    cx.setLanguageVersion(Context.VERSION_ES6);
                    TopLevel scope = cx.initStandardObjects();

                    final String script =
                            "var sym = Object.getOwnPropertySymbols(MyHostObject);"
                                    + "var str = sym[0].toString();"
                                    + "var result = sym[0].toString();"
                                    + "result += ' ' + sym.length + ' ' + typeof sym[0];"
                                    + "result += ' ' + MyHostObject[sym[0]]";

                    try {
                        final ScriptableObject jsObj = new MyHostObject();
                        jsObj.setParentScope(scope);

                        jsObj.defineProperty(
                                SymbolKey.TO_STRING_TAG, "foo", ScriptableObject.DONTENUM);

                        scope.put("MyHostObject", scope, jsObj);
                    } catch (Exception e) {
                    }

                    final String result =
                            (String) cx.evaluateString(scope, script, "myScript", 1, null);

                    assertEquals("Symbol(Symbol.toStringTag) 1 symbol foo", result);

                    return null;
                });
    }

    @Test
    public void boxedSymbolAsComputedKey() {
        final String code =
                "let sym = Symbol('myKey');\n"
                        + "let wrappedSym = Object(sym);\n"
                        + "let obj = {};\n"
                        + "obj[sym] = 'a';\n"
                        + "obj[wrappedSym] = 'b';\n"
                        + "let res = obj[sym];\n"
                        + "res += ' ' + (wrappedSym in obj);\n"
                        + "res += ' ' + (wrappedSym in {});\n"
                        + "delete obj[wrappedSym];\n"
                        + "res += ' ' + (sym in obj);\n"
                        + "res";
        Utils.assertWithAllModes_ES6("b true false false", code);
    }

    @Test
    public void boxedSymbolAsComputedKeyCall() {
        final String code =
                "let sym = Symbol('myKey');\n"
                        + "let wrappedSym = Object(sym);\n"
                        + "let holder = {};\n"
                        + "holder[sym] = { m: function() { return 42; } };\n"
                        + "'' + holder[wrappedSym].m()";
        Utils.assertWithAllModes_ES6("42", code);
    }

    @Test
    public void proxyWithBoxedSymbol() {
        // A boxed symbol (Object(sym)) is an object, so it is a valid Proxy target;
        // a symbol value is not. The proxy itself is distinct from its target.
        final String code =
                "let sym = Symbol('x');\n"
                        + "let wrappedSym = Object(sym);\n"
                        + "let p = new Proxy(wrappedSym, {});\n"
                        + "let res = (p === wrappedSym ? 'same' : 'diff') + ' ' + typeof p;\n"
                        + "try {\n"
                        + "  new Proxy(sym, {});\n"
                        + "  res += ' no-throw';\n"
                        + "} catch (e) {\n"
                        + "  res += ' ' + e.name;\n"
                        + "}\n"
                        + "res";
        Utils.assertWithAllModes_ES6("diff object TypeError", code);
    }

    @Test
    public void boxedSymbolIdentityInWeakCollections() {
        // Each Object(sym) creates a distinct wrapper, so weak collections must compare
        // boxed symbols by identity, not by the symbol they wrap.
        final String code =
                "let sym = Symbol('x');\n"
                        + "let w1 = Object(sym);\n"
                        + "let w2 = Object(sym);\n"
                        + "let ws = new WeakSet();\n"
                        + "ws.add(w1);\n"
                        + "let wm = new WeakMap();\n"
                        + "wm.set(w1, 'v');\n"
                        + "(ws.has(w2) ? 'has' : 'hasNot')\n"
                        + "  + ' ' + wm.get(w2)\n"
                        + "  + ' ' + wm.get(w1)";
        Utils.assertWithAllModes_ES6("hasNot undefined v", code);
    }

    @Test
    public void boxedSymbolAsIterableEntry() {
        // A boxed symbol (Object(sym)) is an object, so Map/WeakMap/Object.fromEntries
        // must accept it as an entry object, whereas a primitive symbol throws TypeError.
        final String code =
                "let sym = Symbol('entry');\n"
                        + "let entry = Object(sym);\n"
                        + "let keyObj = {};\n"
                        + "entry[0] = keyObj;\n"
                        + "entry[1] = 42;\n"
                        + "let m = new Map([entry]);\n"
                        + "let wm = new WeakMap([entry]);\n"
                        + "entry[0] = 'k';\n"
                        + "let obj = Object.fromEntries([entry]);\n"
                        + "let res = m.get(keyObj) + ' ' + wm.get(keyObj) + ' ' + obj.k;\n"
                        + "for (let fn of [() => new Map([sym]), () => new WeakMap([sym]), () => Object.fromEntries([sym])]) {\n"
                        + "  try {\n"
                        + "    fn();\n"
                        + "    res += ' no-throw';\n"
                        + "  } catch (e) {\n"
                        + "    res += ' ' + e.name;\n"
                        + "  }\n"
                        + "}\n"
                        + "res";
        Utils.assertWithAllModes_ES6("42 42 42 TypeError TypeError TypeError", code);
    }

    public static class MyHostObject extends ScriptableObject {

        @Override
        public String getClassName() {
            return "MyHostObject";
        }
    }
}
