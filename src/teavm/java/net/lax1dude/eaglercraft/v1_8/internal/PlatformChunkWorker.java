/*
 * Copyright © 2026 Reflex Team. Licensed under the MIT License.
 * See the LICENSE file in the project root for details.
 */

package net.lax1dude.eaglercraft.v1_8.internal;

import java.util.ArrayDeque;

import org.teavm.interop.Async;
import org.teavm.interop.AsyncCallback;
import org.teavm.jso.JSBody;
import org.teavm.jso.JSFunctor;
import org.teavm.jso.JSObject;
import org.teavm.jso.typedarrays.Int32Array;
import org.teavm.jso.workers.Worker;

import net.lax1dude.eaglercraft.v1_8.internal.teavm.TeaVMUtils;
import net.lax1dude.eaglercraft.v1_8.sp.internal.ClientPlatformSingleplayer;
import reflex.perf.chunks.ChunkMesher;

public class PlatformChunkWorker {
    private static final ArrayDeque<int[]> inbox = new ArrayDeque<>();
    private static Worker[] workers = new Worker[0];
    private static int era;
    private static boolean failed;
    private static AsyncCallback<Void> sleeping;

    @JSFunctor
    private interface Receiver extends JSObject {
        void take(Int32Array data);
    }

    @JSFunctor
    private interface Failure extends JSObject {
        void fail();
    }

    @JSBody(params = { "url", "take", "fail" }, script = "var worker = new Worker(url, { name: \"reflex-chunks\" });"
            + "worker.onmessage = function(e) { take(e.data); };"
            + "worker.onerror = function(e) { console.error(e); fail(); };"
            + "return worker;")
    private static native Worker open(String url, Receiver take, Failure fail);

    @JSBody(params = { "worker", "data" }, script = "worker.postMessage(data, [data.buffer]);")
    private static native void post(Worker worker, Int32Array data);

    @JSBody(script = "return typeof window === \"undefined\" && self.name === \"reflex-chunks\";")
    public static native boolean isWorker();

    @JSBody(params = { "take" }, script = "self.onmessage = function(e) { take(e.data); };")
    private static native void listen(Receiver take);

    @JSBody(params = { "data" }, script = "self.postMessage(data, [data.buffer]);")
    private static native void reply(Int32Array data);

    public static boolean start(int count) {
        String url = ClientPlatformSingleplayer.getWorkerURLTeaVM();
        if (url == null) {
            return false;
        }
        failed = false;
        int now = ++era;
        workers = new Worker[count];
        for (int i = 0; i < count; i++) {
            workers[i] = open(url, data -> {
                if (now == era) {
                    inbox.add(TeaVMUtils.wrapIntArray(data));
                }
            }, () -> {
                if (now == era) {
                    failed = true;
                }
            });
        }
        return true;
    }

    public static void stop() {
        era++;
        for (Worker worker : workers) {
            worker.terminate();
        }
        workers = new Worker[0];
        inbox.clear();
    }

    public static boolean failed() {
        return failed;
    }

    public static void send(int worker, int[] data) {
        post(workers[worker], TeaVMUtils.unwrapIntArray(data));
    }

    public static int[] receive() {
        return inbox.poll();
    }

    public static void run() {
        listen(data -> {
            inbox.add(TeaVMUtils.wrapIntArray(data));
            if (sleeping != null) {
                AsyncCallback<Void> wake = sleeping;
                sleeping = null;
                wake.complete(null);
            }
        });
        ChunkMesher mesher = new ChunkMesher();
        while (true) {
            int[] message = inbox.poll();
            if (message == null) {
                sleep();
                continue;
            }
            reply(TeaVMUtils.unwrapIntArray(mesher.handle(message)));
        }
    }

    @Async
    private static native void sleep();

    private static void sleep(AsyncCallback<Void> wake) {
        sleeping = wake;
    }
}
