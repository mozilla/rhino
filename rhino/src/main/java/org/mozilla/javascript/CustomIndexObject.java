package org.mozilla.javascript;

import java.util.ArrayList;

interface CustomIndexObject {

    Object pop(Context cx);

    Object push(Object... values);

    Object shift(Context cx);

    Object unshift(Object... values);

    ArrayList<Object> splice(
            Context cx, int offset, int deleteCount, int argsOffset, Object... args);
}
