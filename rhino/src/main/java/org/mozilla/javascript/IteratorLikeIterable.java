/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/. */

package org.mozilla.javascript;

import java.io.Closeable;
import java.util.Iterator;
import java.util.NoSuchElementException;

/**
 * This is a class that makes it easier to iterate over "iterator-like" objects as defined in the
 * ECMAScript spec. The caller is responsible for retrieving an object that implements the
 * "iterator" pattern. This class will follow that pattern and throw appropriate JavaScript
 * exceptions.
 *
 * <p>The pattern that the target class should follow is: * It must have a function property called
 * "next" * The function must return an object with a boolean value called "done". * If "done" is
 * true, then the returned object should also contain a "value" property. * If it has a function
 * property called "return" then it will be called when the caller is done iterating.
 */
public class IteratorLikeIterable implements Iterable<Object>, Closeable {
    private final Context cx;
    private final VarScope scope;
    private final Callable next;
    private final Scriptable iterator;
    private boolean closed;
    private boolean exhausted;

    public IteratorLikeIterable(Context cx, VarScope scope, Object target) {
        this.cx = cx;
        this.scope = scope;
        // This will throw if "next" is not a function or undefined
        var nextCall = ScriptRuntime.getPropAndThis(target, ES6Iterator.NEXT_METHOD, cx, scope);
        next = nextCall.getCallable();
        iterator = nextCall.getThis();
    }

    /**
     * Close the iterator by calling its return method, if it has one. As in IteratorClose, the
     * method is only looked up now, and nothing is done when next has thrown or reported done.
     */
    @Override
    public void close() {
        if (closed || exhausted) {
            return;
        }
        closed = true;
        Object retObj =
                ScriptRuntime.getObjectPropNoWarn(iterator, ES6Iterator.RETURN_PROPERTY, cx, scope);
        if (retObj == null || Undefined.isUndefined(retObj)) {
            return;
        }
        if (!(retObj instanceof Callable)) {
            throw ScriptRuntime.notFunctionError(iterator, retObj, ES6Iterator.RETURN_PROPERTY);
        }
        ((Callable) retObj).call(cx, scope, iterator, ScriptRuntime.emptyArgs);
    }

    @Override
    public Itr iterator() {
        return new Itr();
    }

    public final class Itr implements Iterator<Object> {
        private Object nextVal;
        private boolean isDone;

        @Override
        public boolean hasNext() {
            if (isDone) {
                return false;
            }
            // Until a value is read, the iterator must not be closed: if next throws or reports
            // done, there is nothing to close.
            exhausted = true;
            Object val = next.call(cx, scope, iterator, ScriptRuntime.emptyArgs);
            // This will throw if "val" is not an object.
            // "getObjectPropNoWarn" won't, so do this as follows.
            Object doneval =
                    ScriptableObject.getProperty(
                            ScriptableObject.ensureScriptable(val), ES6Iterator.DONE_PROPERTY);
            if (doneval == Scriptable.NOT_FOUND) {
                doneval = Undefined.instance;
            }
            // It's OK if done is undefined.
            if (ScriptRuntime.toBoolean(doneval)) {
                isDone = true;
                return false;
            }
            nextVal = ScriptRuntime.getObjectPropNoWarn(val, ES6Iterator.VALUE_PROPERTY, cx, scope);
            exhausted = false;
            return true;
        }

        @Override
        public Object next() {
            if (isDone) {
                throw new NoSuchElementException();
            }
            return nextVal;
        }

        /** Find out if "hasNext" returned done without invoking the function again. */
        public boolean isDone() {
            return isDone;
        }

        /** Manually set "done." Used for exception handling in promises. */
        public void setDone(boolean done) {
            this.isDone = done;
        }
    }
}
