/*
 * Copyright © 2026 Reflex Team. Licensed under the MIT License.
 * See the LICENSE file in the project root for details.
 */

package net.lax1dude.eaglercraft.v1_8.internal;

import org.teavm.jso.JSBody;

public class PlatformWispcraft {
    @JSBody(params = { "version" }, script = "if (window.wispcraft && window.wispcraft.setProtocol) window.wispcraft.setProtocol(version);")
    public static native void protocol(int version);

    @JSBody(script = "if (window.wispcraft && window.wispcraft.showSettingsUI) window.wispcraft.showSettingsUI();")
    public static native void open();

    @JSBody(params = { "on" }, script = "if (window.wispcraft && window.wispcraft.setEnabled) window.wispcraft.setEnabled(on);")
    public static native void enable(boolean on);

    @JSBody(params = { "url" }, script = "if (window.wispcraft && window.wispcraft.setProxy) window.wispcraft.setProxy(url);")
    public static native void setProxy(String url);

    @JSBody(script = "return window.wispcraft && window.wispcraft.getProxy ? window.wispcraft.getProxy() : \"\";")
    public static native String getProxy();
}
