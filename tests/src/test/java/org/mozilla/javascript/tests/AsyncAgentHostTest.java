package org.mozilla.javascript.tests;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.function.Consumer;
import org.junit.jupiter.api.Test;
import org.mozilla.javascript.Context;
import org.mozilla.javascript.TopLevel;

/** Unit tests for {@link AsyncAgentHost}, the test262 {@code $262.agent} host implementation. */
public class AsyncAgentHostTest {

    /** Installs a fresh host and evaluates {@code js} in the parent realm. */
    private static Object runWithHost(String js) {
        return runWithHost(js, host -> {});
    }

    private static Object runWithHost(String js, Consumer<AsyncAgentHost> configure) {
        try (Context cx = Context.enter()) {
            cx.setLanguageVersion(Context.VERSION_ECMASCRIPT);
            TopLevel scope = cx.initSafeStandardObjects(new TopLevel());
            AsyncAgentHost host = AsyncAgentHost.install(cx, scope);
            try {
                configure.accept(host);
                return cx.evaluateString(scope, js, "test", 1, null);
            } finally {
                host.shutdown();
            }
        }
    }

    @Test
    public void agentRunsInSeparateRealm() {
        assertEquals(
                "undefined/object",
                runWithHost(
                        """
                        parentMarker = 123;
                        $262.agent.start(`
                          $262.agent.report(String(typeof parentMarker) + "/" + typeof $262.agent);
                          $262.agent.leaving();
                        `);
                        let r = null;
                        let deadline = $262.agent.monotonicNow() + 10000;
                        while ((r = $262.agent.getReport()) === null && $262.agent.monotonicNow() < deadline) {
                            $262.agent.sleep(1);
                        }
                        r;
                        """));
    }

    @Test
    public void agentReportsToParent() {
        assertEquals(
                "hello",
                runWithHost(
                        """
                        $262.agent.start(`$262.agent.report("hello"); $262.agent.leaving();`);
                        // Poll like atomicsHelper.js' getReport wrapper does
                        let r = null;
                        for (let i = 0; i < 5000 && (r = $262.agent.getReport()) === null; i++) {
                            $262.agent.sleep(1);
                        }
                        r;
                        """));
    }

    @Test
    public void agentErrorIsReported() {
        String report =
                (String)
                        runWithHost(
                                """
                                $262.agent.start(`throw new Error("boom");`);
                                let r = null;
                                let deadline = $262.agent.monotonicNow() + 10000;
                                while ((r = $262.agent.getReport()) === null && $262.agent.monotonicNow() < deadline) {
                                    $262.agent.sleep(1);
                                }
                                r;
                                """);
        assertTrue(report.startsWith("Agent error: "), report);
        assertTrue(report.contains("boom"), report);
    }

    @Test
    public void getReportIsFifo() {
        assertEquals(
                "one,two,true",
                runWithHost(
                        """
                        $262.agent.start(`
                          $262.agent.report("one");
                          $262.agent.report("two");
                          $262.agent.leaving();
                        `);
                        let r1 = null, r2 = null;
                        let deadline = $262.agent.monotonicNow() + 10000;
                        while ((r1 = $262.agent.getReport()) === null && $262.agent.monotonicNow() < deadline) {
                            $262.agent.sleep(1);
                        }
                        while ((r2 = $262.agent.getReport()) === null && $262.agent.monotonicNow() < deadline) {
                            $262.agent.sleep(1);
                        }
                        [r1, r2, $262.agent.getReport() === null].join(",");
                        """));
    }

    @Test
    public void realmInitializerRunsInAgentRealm() {
        assertEquals(
                "number:42",
                runWithHost(
                        """
                        $262.agent.start(`
                          $262.agent.report(String(typeof extraGlobal) + ":" + extraGlobal);
                          $262.agent.leaving();
                        `);
                        let r = null;
                        let deadline = $262.agent.monotonicNow() + 10000;
                        while ((r = $262.agent.getReport()) === null && $262.agent.monotonicNow() < deadline) {
                            $262.agent.sleep(1);
                        }
                        r;
                        """,
                        host ->
                                host.addRealmInitializer(
                                        (cx, scope) -> scope.put("extraGlobal", scope, 42))));
    }

    @Test
    public void broadcastDeliversToLiveAgent() {
        assertEquals(
                "[object SharedArrayBuffer]:3",
                runWithHost(
                        """
                        const sab = new SharedArrayBuffer(4);
                        $262.agent.start(`
                          $262.agent.receiveBroadcast(function(sab, value) {
                            // toString works across realms; instanceof does not.
                            $262.agent.report(Object.prototype.toString.call(sab) + ":" + value);
                            $262.agent.leaving();
                          });
                        `);
                        $262.agent.broadcast(sab, 3);
                        let r = null;
                        let deadline = $262.agent.monotonicNow() + 10000;
                        while ((r = $262.agent.getReport()) === null && $262.agent.monotonicNow() < deadline) {
                            $262.agent.sleep(1);
                        }
                        r;
                        """));
    }

    @Test
    public void broadcastToFinishedAgentDoesNotHang() throws Exception {
        // A regression of the exactly-once ack would deadlock the broadcast; run it on a
        // watchdog thread so the failure is fast and explicit instead of a test timeout.
        String js =
                """
                const sab = new SharedArrayBuffer(4);
                $262.agent.start(`
                  $262.agent.report("done");
                  $262.agent.leaving();
                `);
                let r = null;
                let deadline = $262.agent.monotonicNow() + 10000;
                while ((r = $262.agent.getReport()) === null && $262.agent.monotonicNow() < deadline) {
                    $262.agent.sleep(1);
                }
                if (r !== "done") throw new Error("unexpected report: " + r);
                // The agent has finished; the broadcast must still complete.
                $262.agent.broadcast(sab);
                $262.agent.getReport() === null;
                """;
        ExecutorService watchdog =
                Executors.newSingleThreadExecutor(
                        runnable -> {
                            Thread thread = new Thread(runnable, "broadcast-watchdog");
                            thread.setDaemon(true);
                            return thread;
                        });
        try {
            Future<Object> future = watchdog.submit(() -> runWithHost(js));
            assertEquals(Boolean.TRUE, future.get(30, TimeUnit.SECONDS));
        } finally {
            watchdog.shutdownNow();
        }
    }

    @Test
    public void monotonicNowAndSleep() {
        assertEquals(
                "true",
                runWithHost(
                        """
                        const t1 = $262.agent.monotonicNow();
                        $262.agent.sleep(30);
                        const t2 = $262.agent.monotonicNow();
                        String(typeof t1 === "number" && t2 >= t1 && (t2 - t1) >= 0.03);
                        """));
    }

    @Test
    public void shutdownInterruptsRunningAgents() {
        try (Context cx = Context.enter()) {
            cx.setLanguageVersion(Context.VERSION_ECMASCRIPT);
            TopLevel scope = cx.initSafeStandardObjects(new TopLevel());
            AsyncAgentHost host = AsyncAgentHost.install(cx, scope);
            try {
                assertEquals(
                        "started",
                        cx.evaluateString(
                                scope,
                                """
                                $262.agent.start(`
                                  $262.agent.report("started");
                                  $262.agent.sleep(60000);
                                `);
                                let r = null;
                                let deadline = $262.agent.monotonicNow() + 10000;
                                while ((r = $262.agent.getReport()) === null && $262.agent.monotonicNow() < deadline) {
                                    $262.agent.sleep(1);
                                }
                                r;
                                """,
                                "test",
                                1,
                                null));
                // The agent thread is now blocked in $262.agent.sleep(60000).
                host.shutdown();
                assertFalse(
                        Thread.getAllStackTraces().keySet().stream()
                                .anyMatch(t -> "test262-agent".equals(t.getName())));
            } finally {
                host.shutdown();
            }
        }
    }
}
