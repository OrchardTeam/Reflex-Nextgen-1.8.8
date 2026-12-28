/*
 * Copyright © 2026 Reflex Team. Licensed under the MIT License.
 * See the LICENSE file in the project root for details.
 */

package reflex.client.feature.module.impl.litematica;

import com.replaymod.eagler.ReplayHooks;
import fi.dy.masa.eagler.LitematicaHooks;
import reflex.client.feature.module.Module;

public class LitematicaModule extends Module {
    private static LitematicaModule instance;

    public LitematicaModule() {
        super("Litematica");
        instance = this;
    }

    public static void tick() {
        LitematicaHooks.setOn(instance != null && instance.enabled && !ReplayHooks.isReplay());
    }
}
