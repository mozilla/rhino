/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/. */

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.net.ServerSocket;
import java.nio.charset.StandardCharsets;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.mozilla.javascript.Context;
import org.mozilla.javascript.ScriptableObject;
import org.mozilla.javascript.TopLevel;
import org.mozilla.javascript.testutils.Utils;

/**
 * Tests for the {@link Fetch} example class, which registers a {@code fetch} function that
 * implements a subset of the JavaScript fetch API on top of the async API of the {@code
 * java.net.http} package.
 *
 * <p>This class is in the default package because the {@code Fetch} class it tests is also in the
 * default package, which makes it inaccessible from a named package.
 */
public class FetchTest {

    private static HttpServer server;
    private static String base;

    @BeforeAll
    static void startServer() throws IOException {
        server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext(
                "/text", exchange -> respond(exchange, 200, "text/plain", "Hello, world!"));
        server.createContext(
                "/json",
                exchange ->
                        respond(
                                exchange,
                                200,
                                "application/json",
                                "{\"name\": \"rhino\", \"count\": 42}"));
        server.createContext("/echo", FetchTest::handleEcho);
        server.start();
        base = "http://127.0.0.1:" + server.getAddress().getPort();
    }

    @AfterAll
    static void stopServer() {
        server.stop(0);
    }

    private static void handleEcho(HttpExchange exchange) throws IOException {
        String body = new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8);
        String contentType = exchange.getRequestHeaders().getFirst("Content-Type");
        String response =
                "{\"method\": \""
                        + exchange.getRequestMethod()
                        + "\", \"body\": "
                        + jsonString(body)
                        + ", \"contentType\": "
                        + jsonString(contentType == null ? "" : contentType)
                        + "}";
        respond(exchange, 200, "application/json", response);
    }

    private static void respond(HttpExchange exchange, int status, String contentType, String body)
            throws IOException {
        byte[] bytes = body.getBytes(StandardCharsets.UTF_8);
        exchange.getResponseHeaders().set("Content-Type", contentType);
        exchange.sendResponseHeaders(status, bytes.length);
        try (OutputStream os = exchange.getResponseBody()) {
            os.write(bytes);
        }
    }

    private static String jsonString(String s) {
        return "\"" + s.replace("\\", "\\\\").replace("\"", "\\\"") + "\"";
    }

    /**
     * Evaluate the given script, run the task queue until all in-flight fetches have settled, and
     * return the value of the global "result" variable.
     */
    private static String run(String script) {
        final String[] result = new String[1];
        Utils.runWithAllModes(
                cx -> {
                    cx.setLanguageVersion(Context.VERSION_ECMASCRIPT);
                    TopLevel scope = cx.initStandardObjects();
                    Fetch.install(scope);
                    cx.evaluateString(scope, script, "test.js", 1, null);
                    try {
                        cx.getTaskQueue().runAllTasks();
                    } catch (InterruptedException e) {
                        Thread.currentThread().interrupt();
                        throw new RuntimeException(e);
                    }
                    // A fetch must never leave the task queue pinned.
                    assertEquals(0, cx.getTaskQueue().getPinCount());
                    result[0] = Context.toString(ScriptableObject.getProperty(scope, "result"));
                    return null;
                });
        return result[0];
    }

    @Test
    public void fetchText() {
        assertEquals(
                "200, true, Hello, world!",
                run(
                        "result = 'pending';"
                                + "fetch('"
                                + base
                                + "/text').then("
                                + "  r => { result = r.status + ', ' + r.ok + ', ' + r.text(); },"
                                + "  e => { result = 'error: ' + e.message; });"));
    }

    @Test
    public void fetchJson() {
        assertEquals(
                "rhino, 42",
                run(
                        "result = 'pending';"
                                + "fetch('"
                                + base
                                + "/json').then("
                                + "  r => { var j = r.json(); result = j.name + ', ' + j.count; },"
                                + "  e => { result = 'error: ' + e.message; });"));
    }

    @Test
    public void returnsPendingPromise() {
        // The fetch must not block: right after starting it, "result" must still be pending, and
        // the returned value must be a promise that settles to the response status.
        assertEquals(
                "pending, 200",
                run(
                        "var p = fetch('"
                                + base
                                + "/text'); result = (p instanceof Promise) ? 'pending' : 'not a promise';"
                                + "p.then(r => { result += ', ' + r.status; },"
                                + "     e => { result += ', error'; });"));
    }

    @Test
    public void postJsonBody() {
        assertEquals(
                "POST, {\"a\":1,\"s\":\"x\"}, application/json",
                run(
                        "result = 'pending';"
                                + "fetch('"
                                + base
                                + "/echo', {method: 'POST', body: {a: 1, s: 'x'}}).then("
                                + "  r => { var j = r.json(); result = j.method + ', ' + j.body + ', ' + j.contentType; },"
                                + "  e => { result = 'error: ' + e.message; });"));
    }

    @Test
    public void postStringBody() {
        assertEquals(
                "POST, plain text, ",
                run(
                        "result = 'pending';"
                                + "fetch('"
                                + base
                                + "/echo', {method: 'POST', body: 'plain text'}).then("
                                + "  r => { var j = r.json(); result = j.method + ', ' + j.body + ', ' + j.contentType; },"
                                + "  e => { result = 'error: ' + e.message; });"));
    }

    @Test
    public void responseConstructor() {
        assertEquals(
                "404, false, Not Found",
                run(
                        "var r = new Response('Not Found', 404);"
                                + "result = r.status + ', ' + r.ok + ', ' + r.text();"));
    }

    @Test
    public void fetchConnectionRefused() throws IOException {
        int port;
        try (ServerSocket s = new ServerSocket(0)) {
            port = s.getLocalPort();
        }
        String result =
                run(
                        "result = 'pending';"
                                + "fetch('http://127.0.0.1:"
                                + port
                                + "/').then("
                                + "  () => { result = 'unexpected success'; },"
                                + "  e => { result = 'caught: ' + e.message; });");
        assertTrue(
                result.startsWith("caught: fetch failed"),
                "expected 'caught: fetch failed ...' but got '" + result + "'");
    }

    @Test
    public void fetchRelativeUrl() {
        // A relative URL cannot be sent by the HTTP client. The promise must be rejected (and the
        // queue left unpinned, so runAllTasks in run() returns) rather than a Java exception
        // escaping out of the script.
        String result =
                run(
                        "result = 'pending';"
                                + "fetch('/relative').then("
                                + "  () => { result = 'unexpected success'; },"
                                + "  e => { result = 'caught: ' + e.message; });");
        assertTrue(
                result.startsWith("caught: fetch: URI with undefined scheme"),
                "expected 'caught: fetch: URI with undefined scheme ...' but got '" + result + "'");
    }

    @Test
    public void fetchMissingUrl() {
        String result =
                run(
                        "result = 'pending';"
                                + "fetch().then("
                                + "  () => { result = 'unexpected success'; },"
                                + "  e => { result = 'caught: ' + e.message; });");
        assertTrue(
                result.startsWith("caught: fetch requires a URL"),
                "expected 'caught: fetch requires a URL ...' but got '" + result + "'");
    }
}
