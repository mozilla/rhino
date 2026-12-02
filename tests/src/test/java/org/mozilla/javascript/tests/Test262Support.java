/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/. */

package org.mozilla.javascript.tests;

import org.mozilla.javascript.Context;
import org.mozilla.javascript.ScopeObject;
import org.mozilla.javascript.ScriptRuntime;
import org.mozilla.javascript.Scriptable;
import org.mozilla.javascript.ScriptableObject;
import org.mozilla.javascript.SymbolKey;
import org.mozilla.javascript.TopLevel;
import org.mozilla.javascript.Undefined;
import org.mozilla.javascript.VarScope;
import org.mozilla.javascript.typedarrays.NativeArrayBuffer;

/**
 * The test262 {@code $262} host object.
 *
 * @see https://github.com/tc39/test262/blob/main/INTERPRETING.md#host-defined-functions
 */
public class Test262Support extends ScriptableObject {

    Test262Support() {
        super();
    }

    // The $262.agent object for this realm, installed by the host; null in realms that do
    // not support agents (e.g. sub-realms created via $262.createRealm).
    Object agent;

    Test262Support(VarScope scope, Scriptable prototype) {
        super(scope, prototype);
    }

    static Test262Support init(Context cx, VarScope scope) {
        Test262Support proto = new Test262Support();
        proto.setPrototype(getObjectPrototype(scope));
        proto.setParentScope(scope);

        proto.defineProperty(scope, "gc", 0, Test262Support::gc);
        proto.defineProperty(scope, "createRealm", 0, Test262Support::createRealm);
        proto.defineProperty(scope, "evalScript", 1, Test262Support::evalScript);
        proto.defineProperty(scope, "detachArrayBuffer", 0, Test262Support::detachArrayBuffer);

        proto.defineProperty(
                cx, scope, "global", Test262Support::getGlobal, null, DONTENUM | READONLY);
        proto.defineProperty(
                cx, scope, "agent", Test262Support::getAgent, null, DONTENUM | READONLY);

        proto.defineProperty(SymbolKey.TO_STRING_TAG, "__262__", DONTENUM | READONLY);

        ScriptableObject.defineProperty(scope, "__262__", proto, DONTENUM);
        return proto;
    }

    static Test262Support install(ScopeObject scope, Scriptable parentScope) {
        Test262Support instance = new Test262Support(scope, parentScope);

        scope.put("$262", scope, instance);
        scope.setAttributes("$262", ScriptableObject.DONTENUM);

        return instance;
    }

    private static Object gc(Context cx, VarScope scope, Object thisObj, Object[] args) {
        System.gc();
        return Undefined.instance;
    }

    public static Object evalScript(Context cx, VarScope scope, Object thisObj, Object[] args) {
        if (args.length == 0) {
            throw ScriptRuntime.throwError(cx, scope, "not enough args");
        }
        String source = Context.toString(args[0]);
        return cx.evaluateString(scope, source, "<evalScript>", 1, null);
    }

    public static Object getGlobal(Scriptable scriptable) {
        return ((TopLevel) scriptable.getParentScope()).getGlobalThis();
    }

    public static Test262Support createRealm(
            Context cx, VarScope scope, Object thisObj, Object[] args) {
        TopLevel realm = cx.initSafeStandardObjects(new TopLevel());
        return install(realm, ScriptRuntime.toObject(realm, thisObj).getPrototype());
    }

    public static Object detachArrayBuffer(
            Context cx, VarScope scope, Object thisObj, Object[] args) {
        Scriptable buf = ScriptRuntime.toObject(scope, args[0]);
        if (buf instanceof NativeArrayBuffer) {
            ((NativeArrayBuffer) buf).detach();
        }
        return Undefined.instance;
    }

    public static Object getAgent(Scriptable scriptable) {
        Object agent = ((Test262Support) scriptable).agent;
        if (agent == null) {
            throw new UnsupportedOperationException("$262.agent property not available here");
        }
        return agent;
    }

    @Override
    public String getClassName() {
        return "__262__";
    }
}
