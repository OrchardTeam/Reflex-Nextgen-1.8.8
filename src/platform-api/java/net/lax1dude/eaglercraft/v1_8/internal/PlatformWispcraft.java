/*
 * Copyright © 2026 Reflex Team. Licensed under the MIT License.
 * See the LICENSE file in the project root for details.
 */

package net.lax1dude.eaglercraft.v1_8.internal;

public class PlatformWispcraft {
    public static native void protocol(int version);

    public static native void open();

    public static native void enable(boolean on);

    public static native void setProxy(String url);

    public static native String getProxy();
}
