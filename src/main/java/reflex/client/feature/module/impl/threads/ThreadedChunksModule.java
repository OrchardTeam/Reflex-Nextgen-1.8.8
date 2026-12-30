/*
 * Copyright © 2026 Reflex Team. Licensed under the MIT License.
 * See the LICENSE file in the project root for details.
 */

package reflex.client.feature.module.impl.threads;

import reflex.client.feature.module.Module;
import reflex.client.feature.module.Setting;
import reflex.shader.render.Shaders;

public class ThreadedChunksModule extends Module {
    private static ThreadedChunksModule instance;

    private final Setting workers = addSetting(new Setting("Workers", "1", "2"));

    public ThreadedChunksModule() {
        super("Threaded Chunks");
        instance = this;
    }

    public static int workers() {
        return instance != null && instance.enabled && !Shaders.on() ? instance.workers.index + 1 : 0;
    }
}
