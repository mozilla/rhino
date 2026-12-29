/* -*- Mode: java; tab-width: 4; indent-tabs-mode: 1; c-basic-offset: 4 -*-
 *
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/. */

package org.mozilla.javascript.json;

import java.util.List;
import org.mozilla.javascript.Context;
import org.mozilla.javascript.ScriptRuntime;
import org.mozilla.javascript.ScriptRuntime.StringIdOrIndex;
import org.mozilla.javascript.Scriptable;
import org.mozilla.javascript.VarScope;

/**
 * This class converts a stream of JSON tokens into a JavaScript value.
 *
 * <p>See ECMA 15.12.
 *
 * @author Raphael Speyer
 * @author Hannes Wallnoefer
 */
public class JsonParser {

    private final JsonCoreParser parser;

    public JsonParser(Context cx, VarScope scope) {
        this.parser = new JsonCoreParser(new ScriptableValueFactory(cx, scope));
    }

    public Object parseValue(String json) throws ParseException {
        return parser.parseValue(json);
    }

    private static final class ScriptableValueFactory implements JsonCoreParser.ValueFactory {
        private final Context cx;
        private final VarScope scope;

        ScriptableValueFactory(Context cx, VarScope scope) {
            this.cx = cx;
            this.scope = scope;
        }

        @Override
        public Object newObject() {
            return cx.newObject(scope);
        }

        @Override
        public void put(Object object, String key, Object value) {
            Scriptable s = (Scriptable) object;
            StringIdOrIndex indexObj = ScriptRuntime.toStringIdOrIndex(key);
            if (indexObj.getStringId() == null) {
                s.put(indexObj.getIndex(), s, value);
            } else {
                s.put(indexObj.getStringId(), s, value);
            }
        }

        @Override
        public Object newArray(List<Object> elements) {
            return cx.newArray(scope, elements.toArray());
        }
    }

    public static class ParseException extends Exception {

        private static final long serialVersionUID = 4804542791749920772L;

        ParseException(String message) {
            super(message);
        }

        ParseException(Exception cause) {
            super(cause);
        }
    }
}
