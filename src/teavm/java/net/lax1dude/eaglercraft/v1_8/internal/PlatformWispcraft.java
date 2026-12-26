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
}
