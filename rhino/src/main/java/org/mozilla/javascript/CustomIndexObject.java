package org.mozilla.javascript;

import java.util.ArrayList;

interface CustomIndexObject {

    Object pop();

    Object push(Object... values);

    Object shift();

    Object unshift(Object... values);

    ArrayList<Object> splice(int offset, int deleteCount, int argsOffset, Object... args);
}
