/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/. */

package org.mozilla.javascript.tests;

import java.util.List;
import java.util.Queue;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.LinkedBlockingQueue;
import org.mozilla.javascript.Callable;
import org.mozilla.javascript.Context;
import org.mozilla.javascript.ScriptRuntime;
import org.mozilla.javascript.ScriptableObject;
import org.mozilla.javascript.TopLevel;
import org.mozilla.javascript.Undefined;
import org.mozilla.javascript.VarScope;

/**
 * Implementation of the test262 {@code $262.agent} host API (see test262/INTERPRETING.md). Each
 * agent runs its script on a dedicated thread with its own realm; agents coordinate with the parent
 * through SharedArrayBuffers delivered by {@code broadcast} and a queue of string reports.
 *
 * <p>An agent realm contains only the {@code $262} object; consumers that need more (for example
 * the test262 harness file {@code sta.js}) register a {@link RealmInitializer}.
 */
public final class AsyncAgentHost extends ScriptableObject {
    private final List<Record> agents = new CopyOnWriteArrayList<>();
    private final Queue<String> reports = new ConcurrentLinkedQueue<>();
    private final List<RealmInitializer> realmInitializers = new CopyOnWriteArrayList<>();

    /** Runs in a fresh agent realm, before the agent script is evaluated. */
    @FunctionalInterface
    public interface RealmInitializer {
        void initialize(Context cx, TopLevel scope);
    }

    AsyncAgentHost(VarScope scope) {
        super(scope, null);
        setPrototype(getObjectPrototype(scope));
        defineProperty(scope, "start", 1, this::js_start);
        defineProperty(scope, "broadcast", 1, this::js_broadcast);
        defineProperty(scope, "getReport", 0, this::js_getReport);
        defineProperty(scope, "sleep", 1, this::js_sleep);
        defineProperty(scope, "monotonicNow", 0, this::js_monotonicNow);
    }

    /** Installs the {@code $262} object and this agent host on the scope and returns it. */
    public static AsyncAgentHost install(Context cx, TopLevel scope) {
        var d262 = Test262Support.install(scope, Test262Support.init(cx, scope));
        var host = new AsyncAgentHost(scope);
        d262.agent = host;
        return host;
    }

    /** Registers code to run in every fresh agent realm, before the agent script. */
    public void addRealmInitializer(RealmInitializer initializer) {
        realmInitializers.add(initializer);
    }

    @Override
    public String getClassName() {
        return "__262__.agent";
    }

    private Object js_start(Context cx, VarScope scope, Object thisObj, Object[] args) {
        Record record = new Record(this, Context.toString(args[0]));
        agents.add(record);
        record.start();
        await(record.started);
        return Undefined.instance;
    }

    private Object js_broadcast(Context cx, VarScope scope, Object thisObj, Object[] args) {
        Object sab = args.length > 0 ? args[0] : Undefined.instance;
        Object value = args.length > 1 ? args[1] : Undefined.instance;
        // Each agent in the snapshot acks exactly once, whether it is live or finishing
        // up; see Record.acceptBroadcast.
        List<Record> targets = List.copyOf(agents);
        Broadcast broadcast = new Broadcast(sab, value, new CountDownLatch(targets.size()));
        for (Record record : targets) {
            record.acceptBroadcast(broadcast);
        }
        await(broadcast.ack);
        return Undefined.instance;
    }

    void remove(Record record) {
        agents.remove(record);
    }

    private Object js_getReport(Context cx, VarScope scope, Object thisObj, Object[] args) {
        return reports.poll();
    }

    private Object js_sleep(Context cx, VarScope scope, Object thisObj, Object[] args) {
        sleepMs(args.length > 0 ? args[0] : Undefined.instance);
        return Undefined.instance;
    }

    private Object js_monotonicNow(Context cx, VarScope scope, Object thisObj, Object[] args) {
        return System.nanoTime() / 1_000_000.0;
    }

    static void sleepMs(Object ms) {
        try {
            Thread.sleep((long) Math.max(0, ScriptRuntime.toNumber(ms)));
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }

    private static void await(CountDownLatch latch) {
        try {
            latch.await();
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new RuntimeException(e);
        }
    }

    /** Interrupts and joins any agents still running. Called when the test case finishes. */
    void shutdown() {
        for (Record record : agents) {
            if (record.thread != null) {
                record.thread.interrupt();
                try {
                    record.thread.join(500);
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                }
            }
        }
        agents.clear();
    }

    record Broadcast(Object sab, Object value, CountDownLatch ack) {}

    /** A single concurrent agent: one thread, one realm, one broadcast inbox. */
    static final class Record {
        private final AsyncAgentHost host;
        private final String code;
        private final CountDownLatch started = new CountDownLatch(1);
        final BlockingQueue<Broadcast> inbox = new LinkedBlockingQueue<>();
        private final Object inboxLock = new Object();
        private boolean closed = false;
        private volatile Thread thread;

        Record(AsyncAgentHost host, String code) {
            this.host = host;
            this.code = code;
        }

        void start() {
            thread = new Thread(this::run, "test262-agent");
            thread.setDaemon(true);
            thread.start();
        }

        /**
         * Offers a broadcast to this agent's inbox, guaranteeing exactly one ack: from the agent
         * thread, from the exit-time drain if the agent is finishing up, or from here if the agent
         * is already gone.
         */
        void acceptBroadcast(Broadcast b) {
            boolean ackHere;
            synchronized (inboxLock) {
                inbox.offer(b);
                ackHere = closed;
            }
            if (ackHere) {
                b.ack().countDown();
            }
        }

        private void run() {
            try (Context cx = Context.enter()) {
                cx.setLanguageVersion(Context.VERSION_ECMASCRIPT);
                TopLevel scope = cx.initSafeStandardObjects(new TopLevel());
                for (RealmInitializer initializer : host.realmInitializers) {
                    initializer.initialize(cx, scope);
                }
                Test262Support d262 = Test262Support.install(scope, Test262Support.init(cx, scope));
                d262.agent = new Side(this, scope);
                started.countDown();
                cx.evaluateString(scope, code, "<test262-agent>", 1, null);
            } catch (Throwable t) {
                // Surface agent-side failures to the parent so tests fail instead of hanging.
                host.reports.offer("Agent error: " + t);
            } finally {
                // Unblocks js_start if realm setup failed before the countDown above.
                started.countDown();
                // Stop accepting broadcasts and ack any that arrived in the meantime, so
                // the host's broadcast does not wait on a finished (or never-started)
                // agent. The closed flag and the drain share the offer side's lock, so
                // every broadcast offered to this record is acked exactly once.
                synchronized (inboxLock) {
                    closed = true;
                    Broadcast pending;
                    while ((pending = inbox.poll()) != null) {
                        pending.ack().countDown();
                    }
                }
                host.remove(this);
            }
        }
    }

    /** The agent-side object installed as {@code $262.agent} inside an agent realm. */
    static final class Side extends ScriptableObject {
        private final Record record;
        private final TopLevel scope;

        Side(Record record, TopLevel scope) {
            super(scope, null);
            this.record = record;
            this.scope = scope;
            setPrototype(getObjectPrototype(scope));
            defineProperty(scope, "receiveBroadcast", 1, this::js_receiveBroadcast);
            defineProperty(scope, "report", 1, this::js_report);
            defineProperty(scope, "runTaskQueue", 0, this::js_runTaskQueue);
            defineProperty(scope, "sleep", 1, this::js_sleep);
            defineProperty(scope, "leaving", 0, this::js_leaving);
            defineProperty(scope, "monotonicNow", 0, this::js_monotonicNow);
        }

        @Override
        public String getClassName() {
            return "__262__.agent";
        }

        private Object js_receiveBroadcast(
                Context cx, VarScope scope, Object thisObj, Object[] args) {
            Broadcast b;
            try {
                b = record.inbox.take();
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                throw new RuntimeException(e);
            }
            b.ack().countDown();
            Object fn = args.length > 0 ? args[0] : Undefined.instance;
            if (!(fn instanceof Callable c)) {
                throw ScriptRuntime.notFunctionError(fn);
            }
            Object fnThis = (scope instanceof TopLevel tl) ? tl.getGlobalThis() : thisObj;
            return c.call(cx, scope, fnThis, new Object[] {b.sab(), b.value()});
        }

        private Object js_report(Context cx, VarScope scope, Object thisObj, Object[] args) {
            record.host.reports.offer(
                    Context.toString(args.length > 0 ? args[0] : Undefined.instance));
            return Undefined.instance;
        }

        private Object js_sleep(Context cx, VarScope scope, Object thisObj, Object[] args) {
            sleepMs(args.length > 0 ? args[0] : Undefined.instance);
            return Undefined.instance;
        }

        /**
         * Runs this agent's task queue until it is empty: timers, microtasks, and work posted from
         * other threads (e.g. an {@code Atomics.waitAsync} wake). Blocks, so the agent script must
         * not need to do anything else in the meantime.
         */
        private Object js_runTaskQueue(Context cx, VarScope scope, Object thisObj, Object[] args) {
            try {
                cx.getTaskQueue().runAllTasks();
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                throw new RuntimeException(e);
            }
            return Undefined.instance;
        }

        private Object js_leaving(Context cx, VarScope scope, Object thisObj, Object[] args) {
            // The agent thread exits on its own once its script completes.
            return Undefined.instance;
        }

        private Object js_monotonicNow(Context cx, VarScope scope, Object thisObj, Object[] args) {
            return System.nanoTime() / 1_000_000.0;
        }
    }
}
