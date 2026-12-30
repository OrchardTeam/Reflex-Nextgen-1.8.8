/*
 * Copyright © 2026 Reflex Team. Licensed under the MIT License.
 * See the LICENSE file in the project root for details.
 */

package reflex.perf.chunks;

import net.minecraft.block.Block;
import net.minecraft.block.BlockLeaves;
import net.minecraft.block.state.IBlockState;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.BlockModelShapes;
import net.minecraft.client.resources.model.IBakedModel;
import net.optifine.Config;
import net.optifine.ConnectedTextures;

class Special {
    static boolean is(Block block) {
        if (block instanceof BlockLeaves && Config.isTreesSmart()) {
            return true;
        }
        if (!Config.isConnectedTextures() || block.getRenderType() != 3) {
            return false;
        }
        BlockModelShapes shapes = Minecraft.getMinecraft().getBlockRendererDispatcher().getBlockModelShapes();
        for (IBlockState state : block.getBlockState().getValidStates()) {
            IBakedModel model = shapes.getModelForState(state);
            if (ConnectedTextures.changes(block, model)) {
                return true;
            }
        }
        return false;
    }
}
