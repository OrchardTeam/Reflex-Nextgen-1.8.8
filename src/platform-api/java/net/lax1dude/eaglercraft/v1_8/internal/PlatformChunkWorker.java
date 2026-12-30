/*
 * Copyright © 2026 Reflex Team. Licensed under the MIT License.
 * See the LICENSE file in the project root for details.
 */

package net.lax1dude.eaglercraft.v1_8.internal;


public class PlatformChunkWorker {
    public static native boolean start(int count);

    public static native void stop();

    public static native boolean failed();

    public static native void send(int worker, int[] data);

    public static native int[] receive();
}
