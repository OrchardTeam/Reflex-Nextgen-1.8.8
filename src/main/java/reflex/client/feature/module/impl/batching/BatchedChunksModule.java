/*
 * Copyright © 2026 Reflex Team. Licensed under the MIT License.
 * See the LICENSE file in the project root for details.
 */

package reflex.client.feature.module.impl.batching;

import reflex.client.feature.module.Module;

public class BatchedChunksModule extends Module {
    private static BatchedChunksModule instance;

    public BatchedChunksModule() {
        super("Batched Chunks");
        instance = this;
    }

    public static boolean on() {
        return instance != null && instance.enabled;
    }
}
