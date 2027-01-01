/* -*- Mode: java; tab-width: 8; indent-tabs-mode: nil; c-basic-offset: 4 -*-
 *
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/. */

import java.io.Serial;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.util.Locale;
import org.mozilla.javascript.Context;
import org.mozilla.javascript.EvaluatorException;
import org.mozilla.javascript.LambdaConstructor;
import org.mozilla.javascript.LambdaFunction;
import org.mozilla.javascript.NativePromise;
import org.mozilla.javascript.RhinoException;
import org.mozilla.javascript.Scriptable;
import org.mozilla.javascript.ScriptableObject;
import org.mozilla.javascript.TaskQueue;
import org.mozilla.javascript.TopLevel;
import org.mozilla.javascript.Undefined;
import org.mozilla.javascript.VarScope;

/**
 * An example of a {@link LambdaFunction} that implements a simple subset of the JavaScript {@code
 * fetch} API, using the async API of the {@code java.net.http} package to perform the HTTP requests
 * without blocking the thread that runs the script.
 *
 * <p>The supported subset is:
 *
 * <ul>
 *   <li>{@code fetch(url)} performs a GET request
 *   <li>{@code fetch(url, init)} where {@code init} is an object with an optional {@code method}
 *       property (default {@code GET}) and an optional {@code body} property
 *   <li>if the request {@code body} is a string it is sent as is, otherwise it is converted with
 *       {@code JSON.stringify} and sent with an {@code application/json} content type
 *   <li>{@code fetch} returns a {@link NativePromise} that is fulfilled with a {@code Response}
 *       object or rejected with an {@code Error} if the request fails
 *   <li>a {@code Response} object has the {@code status} and {@code ok} properties, a {@code
 *       text()} method that returns the raw response body, and a {@code json()} method that returns
 *       the response body parsed with {@code JSON.parse}
 *   <li>{@code Response} is also available as a constructor: {@code new Response(body, status)}
 * </ul>
 *
 * <p>Like the real {@code fetch}, the function never blocks: the request is started with {@link
 * HttpClient#sendAsync} and the result is delivered to the promise's thread by posting it to the
 * context's {@link TaskQueue}. While a request is in flight the task queue is {@link TaskQueue#pin
 * pinned} so that an event loop running {@link TaskQueue#runAllTasks} does not exit before the
 * result is delivered; the pin is released as soon as the request has completed or has failed to
 * start.
 *
 * <p>Here's a shell session showing the fetch function in action:
 *
 * <pre>
 * js&gt; fetch("https://example.com").then(r => print(r.status + ": " + r.text()));
 * 200: "&lt;!doctype html&gt;..."
 * js&gt; fetch("https://httpbin.org/uuid").then(r => print(r.json().uuid));
 * "e69c265e-..."
 * js&gt; fetch("https://httpbin.org/post", { method: "POST", body: { a: 1 } })
 *        .then(r => print(r.json().json.a));
 * 1
 * js&gt; fetch("http://127.0.0.1:1").catch(e => print("failed: " + e.message));
 * "failed: fetch failed: Connection refused"
 * </pre>
 *
 * <p>The function is registered in a scope with {@link #install(VarScope)}, which must be called
 * with a {@link Context} entered:
 *
 * <pre>
 * Context cx = Context.enter();
 * try {
 *     TopLevel scope = cx.initStandardObjects();
 *     Fetch.install(scope);
 *     cx.evaluateString(scope, "fetch('https://example.com/').then(r => print(r.text()))", "&lt;cmd&gt;", 1, null);
 *     cx.getTaskQueue().runAllTasks();
 * } finally {
 *     Context.exit();
 * }
 * </pre>
 *
 * @see org.mozilla.javascript.LambdaFunction
 * @see org.mozilla.javascript.LambdaConstructor
 * @see org.mozilla.javascript.TaskQueue
 * @see <a href="https://developer.mozilla.org/en-US/docs/Web/API/Fetch_API">MDN: The Fetch API</a>
 */
public class Fetch {

    private static final HttpClient CLIENT = HttpClient.newHttpClient();

    /**
     * Install the "fetch" function and the "Response" class in the given scope.
     *
     * @param scope the scope in which the "fetch" function and the "Response" class should be
     *     defined. There must be a {@link Context} entered for the current thread.
     */
    public static void install(VarScope scope) {
        Context cx = Context.getCurrentContext();

        LambdaConstructor response =
                new LambdaConstructor(scope, "Response", 2, Fetch::newResponse);
        response.definePrototypeMethod(scope, "text", 0, Fetch::textMethod);
        response.definePrototypeMethod(scope, "json", 0, Fetch::jsonMethod);
        response.definePrototypeAccessor(
                cx, "status", Fetch::statusProperty, null, ScriptableObject.DONTENUM);
        response.definePrototypeAccessor(
                cx, "ok", Fetch::okProperty, null, ScriptableObject.DONTENUM);
        ScriptableObject.putProperty(scope, "Response", response);

        ScriptableObject.putProperty(
                scope, "fetch", new LambdaFunction(scope, "fetch", 2, Fetch::doFetch));
    }

    /**
     * Main entry point.
     *
     * <p>Registers the "fetch" function and the "Response" class in a new scope. Without arguments,
     * prints information about the registered function. With a URL argument, performs a GET request
     * and prints the status and the response body once the returned promise settles.
     *
     * <p>The promise keeps the {@link TaskQueue} pinned while the request is in flight, so this
     * method runs the task queue until the result has been delivered.
     *
     * @param args an optional URL to fetch
     * @throws InterruptedException if the task queue is interrupted while waiting for the response
     */
    public static void main(String[] args) throws InterruptedException {
        try (Context cx = Context.enter()) {
            cx.setLanguageVersion(Context.VERSION_ECMASCRIPT);
            TopLevel scope = cx.initStandardObjects();
            install(scope);

            String script;
            if (args.length > 0) {
                script =
                        """
                        result = 'pending';
                        fetch('"""
                                + args[0]
                                + "').then("
                                + "  r => { result = 'status: ' + r.status + ', ok: ' + r.ok + '\\n' + r.text(); },"
                                + "  e => { result = 'error: ' + e.message; });";
            } else {
                script =
                        "result = 'fetch is a ' + typeof fetch + ' with ' + fetch.length + ' arguments';";
            }
            cx.evaluateString(scope, script, "<fetch-example>", 1, null);

            // The in-flight fetch keeps the task queue pinned, so this blocks until the
            // response (or error) has been delivered to the promise.
            cx.getTaskQueue().runAllTasks();

            System.out.println(Context.toString(ScriptableObject.getProperty(scope, "result")));
        }
    }

    private static Object doFetch(Context cx, VarScope scope, Object thisObj, Object[] args) {
        NativePromise promise = NativePromise.create(scope);
        TaskQueue queue = cx.getTaskQueue();

        HttpRequest request;
        try {
            request = buildRequest(cx, scope, args);
        } catch (RhinoException e) {
            // Like the real fetch, problems with the arguments or the request body reject the
            // promise instead of throwing. The request has not been started, so the task queue
            // is not pinned and the promise is rejected directly on the task queue's thread.
            promise.reject(cx, scope, newError(cx, scope, e.getMessage()));
            return promise;
        }

        // Pin the task queue so that a main loop running "runAllTasks" does not exit while the
        // request is in flight. Every failure below releases the pin again.
        queue.pin();
        try {
            CLIENT.sendAsync(request, HttpResponse.BodyHandlers.ofString())
                    .whenComplete(
                            (response, failure) ->
                                    settle(queue, scope, promise, response, failure));
        } catch (RuntimeException e) {
            settle(queue, scope, promise, null, e);
        }
        return promise;
    }

    /**
     * Settle the given promise on the task queue: fulfill it with a Response built from "response"
     * if the request succeeded, or reject it with an Error if "failure" is non-null. The pin taken
     * when the fetch started is always released, even if settling the promise itself fails, so that
     * a task queue running "runAllTasks" can exit.
     */
    private static void settle(
            TaskQueue queue,
            VarScope scope,
            NativePromise promise,
            HttpResponse<String> response,
            Throwable failure) {
        queue.post(
                lcx -> {
                    try {
                        if (failure == null) {
                            promise.resolve(
                                    lcx,
                                    scope,
                                    newResponse(scope, response.statusCode(), response.body()));
                        } else {
                            promise.reject(
                                    lcx,
                                    scope,
                                    newError(
                                            lcx,
                                            scope,
                                            "fetch failed: " + failureMessage(failure)));
                        }
                    } finally {
                        queue.unpin();
                    }
                });
    }

    private static HttpRequest buildRequest(Context cx, VarScope scope, Object[] args) {
        if (args.length < 1) {
            throw new EvaluatorException("fetch requires a URL argument");
        }
        URI uri;
        HttpRequest.Builder builder;
        try {
            uri = URI.create(Context.toString(args[0]));
            // The HTTP client also rejects relative URLs and some other URI forms.
            builder = HttpRequest.newBuilder(uri);
        } catch (IllegalArgumentException e) {
            throw new EvaluatorException("fetch: " + e.getMessage());
        }
        String method = "GET";
        Object body = null;
        if (args.length > 1 && args[1] instanceof Scriptable init) {
            Object m = init.get("method", init);
            if (m instanceof String s) {
                method = s.toUpperCase(Locale.ROOT);
            }
            Object b = init.get("body", init);
            if (!Undefined.isUndefined(b)) {
                body = b;
            }
        }

        HttpRequest.BodyPublisher publisher = HttpRequest.BodyPublishers.noBody();
        if (body != null) {
            if (body instanceof String s) {
                publisher = HttpRequest.BodyPublishers.ofString(s, StandardCharsets.UTF_8);
            } else {
                publisher =
                        HttpRequest.BodyPublishers.ofString(
                                toJson(cx, scope, body), StandardCharsets.UTF_8);
                builder.header("Content-Type", "application/json");
            }
        }
        builder.method(method, publisher);
        try {
            return builder.build();
        } catch (IllegalStateException e) {
            throw new EvaluatorException("fetch: " + e.getMessage());
        }
    }

    /**
     * Return a message describing the given failure: the message of the first cause in the chain
     * that has one, or, failing that, the class name of the root cause.
     */
    private static String failureMessage(Throwable failure) {
        Throwable t = failure;
        Throwable root = t;
        while (t != null) {
            root = t;
            String message = t.getMessage();
            if (message != null) {
                return message;
            }
            Throwable cause = t.getCause();
            t = cause == t ? null : cause;
        }
        return root.getClass().getName();
    }

    private static Scriptable newError(Context cx, VarScope scope, String message) {
        // Build a real JavaScript Error object. (ScriptRuntime.constructError would return an
        // EcmaError, which is a Java exception for throwing, not a value to reject with.)
        // return ScriptRuntime.newBuiltinObject(
        //       cx, scope, TopLevel.Builtins.Error, new Object[] {message});
        return cx.newObject(scope, "Error", new Object[] {message});
    }

    private static Scriptable newResponse(Context cx, Object nt, VarScope scope, Object[] args) {
        String body = args.length > 0 ? Context.toString(args[0]) : "";
        int status = 200;
        if (args.length > 1 && !Undefined.isUndefined(args[1])) {
            status = (int) Context.toNumber(args[1]);
        }
        return new Response(status, body);
    }

    private static Response newResponse(VarScope scope, int status, String body) {
        Response result = new Response(status, body);
        result.setPrototype(ScriptableObject.getClassPrototype(scope, "Response"));
        result.setParentScope(scope);
        return result;
    }

    private static Object textMethod(Context cx, VarScope scope, Object thisObj, Object[] args) {
        return convert(thisObj).body;
    }

    private static Object jsonMethod(Context cx, VarScope scope, Object thisObj, Object[] args) {
        return ScriptableObject.callMethod(
                jsonObject(scope), "parse", new Object[] {convert(thisObj).body});
    }

    private static Object statusProperty(Context cx, VarScope s, Object self, Object[] args) {
        return convert(self).status;
    }

    private static Object okProperty(Context cx, VarScope s, Object self, Object[] args) {
        int status = convert(self).status;
        return status >= 200 && status < 300;
    }

    private static Response convert(Object thisObj) {
        return LambdaConstructor.convertThisObject(thisObj, Response.class);
    }

    private static String toJson(Context cx, VarScope scope, Object value) {
        Object result =
                ScriptableObject.callMethod(jsonObject(scope), "stringify", new Object[] {value});
        return Context.toString(result);
    }

    private static ScriptableObject jsonObject(VarScope scope) {
        Object json = scope.get("JSON", scope);
        if (!(json instanceof ScriptableObject)) {
            throw new EvaluatorException("fetch requires the JSON object to be available");
        }
        return (ScriptableObject) json;
    }

    /** Private constructor to prevent instantiation of this utility class. */
    private Fetch() {
        // Utility class - prevent instantiation
    }

    /** A Response object, holding the raw body and the status of an HTTP response. */
    private static final class Response extends ScriptableObject {
        @Serial private static final long serialVersionUID = 1L;

        private final int status;
        private final String body;

        Response(int status, String body) {
            this.status = status;
            this.body = body;
        }

        @Override
        public String getClassName() {
            return "Response";
        }
    }
}
