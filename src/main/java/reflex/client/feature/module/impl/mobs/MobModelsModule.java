/*
 * Copyright © 2026 Reflex Team. Licensed under the MIT License.
 * See the LICENSE file in the project root for details.
 */

package reflex.client.feature.module.impl.mobs;

import reflex.client.feature.module.Module;

import traben.entity_model_features.EMFManager;

public class MobModelsModule extends Module {
    private static MobModelsModule instance;

    public MobModelsModule() {
        super("Custom Mob Models");
        enabled = true;
        instance = this;
    }

    public static void frame() {
        EMFManager.enabled = instance.enabled;
    }
}
