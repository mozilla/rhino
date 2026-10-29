/* -*- Mode: java; tab-width: 8; indent-tabs-mode: nil; c-basic-offset: 4 -*-
 *
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/. */

package org.mozilla.javascript;

import java.io.IOException;
import java.io.ObjectInputStream;
import java.io.Serial;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

/**
 * This class reflects Java packages into the JavaScript environment. We lazily reflect classes and
 * subpackages, and use a caching/sharing system to ensure that members reflected into one
 * JavaPackage appear in all other references to the same package (as with Packages.java.lang and
 * java.lang).
 *
 * @author Mike Shaver
 * @see NativeJavaArray
 * @see NativeJavaObject
 * @see NativeJavaClass
 */
public class NativeJavaPackage extends ScriptableObject {
    @Serial private static final long serialVersionUID = 7445054382212031523L;

    NativeJavaPackage(boolean internalUsage, String packageName, ClassLoader classLoader) {
        this.packageName = packageName;
        this.classLoader = classLoader;
    }

    /**
     * @deprecated NativeJavaPackage is an internal class, do not use it directly.
     */
    @Deprecated
    public NativeJavaPackage(String packageName, ClassLoader classLoader) {
        this(false, packageName, classLoader);
    }

    /**
     * @deprecated NativeJavaPackage is an internal class, do not use it directly.
     */
    @Deprecated
    public NativeJavaPackage(String packageName) {
        this(false, packageName, Context.getCurrentContext().getApplicationClassLoader());
    }

    @Override
    public String getClassName() {
        return "JavaPackage";
    }

    @Override
    public boolean has(String id, Scriptable start) {
        return true;
    }

    @Override
    protected boolean mayHaveIndexedProperties() {
        return true;
    }

    @Override
    public boolean has(int index, Scriptable start) {
        return false;
    }

    @Override
    public boolean put(String id, Scriptable start, Object value) {
        // Can't add properties to Java packages.  Sorry.
        return false;
    }

    @Override
    public boolean put(int index, Scriptable start, Object value) {
        throw Context.reportRuntimeErrorById("msg.pkg.int");
    }

    @Override
    public Object get(String id, Scriptable start) {
        return getPkgProperty(id, true);
    }

    @Override
    public Object get(int index, Scriptable start) {
        return NOT_FOUND;
    }

    // set up a name which is known to be a package so we don't
    // need to look for a class by that name
    synchronized NativeJavaPackage forcePackage(String name, VarScope scope) {
        Scriptable cached = cache == null ? null : cache.get(name);
        if (cached instanceof NativeJavaPackage) {
            return (NativeJavaPackage) cached;
        }
        NativeJavaPackage pkg = unverifiedPackages == null ? null : unverifiedPackages.remove(name);
        if (pkg == null) {
            String newPackage = packageName.isEmpty() ? name : packageName + "." + name;
            pkg = new NativeJavaPackage(true, newPackage, classLoader);
            ScriptRuntime.setObjectProtoAndParent(pkg, scope);
        }
        if (cache == null) {
            cache = new HashMap<>();
        }
        cache.put(name, pkg);
        return pkg;
    }

    synchronized Object getPkgProperty(String name, boolean createPkg) {
        Scriptable cached = cache == null ? null : cache.get(name);
        if (cached != null) {
            if (cached instanceof NativeJavaPackage) {
                return cached;
            }
            Context cx = Context.getContext();
            ClassShutter shutter = cx.getClassShutter();
            if (shutter == null) {
                return cached;
            }
            String className = packageName.isEmpty() ? name : packageName + '.' + name;
            if (shutter.visibleToScripts(className)) {
                return cached;
            }
            return createPkg ? getOrCreateUnverifiedPackage(name, className) : null;
        }
        if (negativeCache != null && negativeCache.contains(name)) {
            // Performance optimization: see bug 421071
            return null;
        }

        String className = packageName.isEmpty() ? name : packageName + '.' + name;
        Context cx = Context.getContext();
        ClassShutter shutter = cx.getClassShutter();
        if (shutter != null && !shutter.visibleToScripts(className)) {
            return createPkg ? getOrCreateUnverifiedPackage(name, className) : null;
        }

        Scriptable newValue = null;
        Class<?> cl;
        if (classLoader != null) {
            cl = Kit.classOrNull(classLoader, className);
        } else {
            cl = Kit.classOrNull(className);
        }
        if (cl != null) {
            WrapFactory wrapFactory = cx.getWrapFactory();
            newValue = wrapFactory.wrapJavaClass(cx, getTopLevelScope(getParentScope()), cl);
            newValue.setPrototype(getPrototype());
            if (unverifiedPackages != null) {
                unverifiedPackages.remove(name);
            }
        } else if (createPkg) {
            NativeJavaPackage pkg =
                    unverifiedPackages == null ? null : unverifiedPackages.remove(name);
            newValue = pkg != null ? pkg : newSubPackage(className);
        } else {
            // add to negative cache
            if (negativeCache == null) negativeCache = new HashSet<>();
            negativeCache.add(name);
        }
        if (newValue != null) {
            // Make it available for fast lookup and sharing of
            // lazily-reflected constructors and static members.
            if (cache == null) {
                cache = new HashMap<>();
            }
            cache.put(name, newValue);
        }
        return newValue;
    }

    private NativeJavaPackage getOrCreateUnverifiedPackage(String name, String className) {
        if (unverifiedPackages == null) {
            unverifiedPackages = new HashMap<>();
        }
        return unverifiedPackages.computeIfAbsent(name, k -> newSubPackage(className));
    }

    private NativeJavaPackage newSubPackage(String className) {
        NativeJavaPackage pkg = new NativeJavaPackage(true, className, classLoader);
        ScriptRuntime.setObjectProtoAndParent(pkg, getParentScope());
        return pkg;
    }

    @Override
    public Object getDefaultValue(Class<?> ignored) {
        return toString();
    }

    @Serial
    private void readObject(ObjectInputStream in) throws IOException, ClassNotFoundException {
        in.defaultReadObject();
        this.classLoader = Context.getCurrentContext().getApplicationClassLoader();
    }

    @Override
    public String toString() {
        return "[JavaPackage " + packageName + "]";
    }

    @Override
    public boolean equals(Object obj) {
        if (obj instanceof NativeJavaPackage njp) {
            return packageName.equals(njp.packageName) && classLoader == njp.classLoader;
        }
        return false;
    }

    @Override
    public int hashCode() {
        return packageName.hashCode() ^ (classLoader == null ? 0 : classLoader.hashCode());
    }

    private final String packageName;
    private transient ClassLoader classLoader;
    private Map<String, Scriptable> cache = null;
    private transient Map<String, NativeJavaPackage> unverifiedPackages = null;
    private Set<String> negativeCache = null;
}
