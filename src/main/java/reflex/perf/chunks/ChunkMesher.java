/*
 * Copyright © 2026 Reflex Team. Licensed under the MIT License.
 * See the LICENSE file in the project root for details.
 */

package reflex.perf.chunks;

import net.minecraft.block.Block;
import net.minecraft.block.state.IBlockState;
import net.minecraft.client.renderer.BlockFluidRenderer;
import net.minecraft.client.renderer.BlockModelRenderer;
import net.minecraft.client.renderer.RegionRenderCacheBuilder;
import net.minecraft.client.renderer.chunk.SetVisibility;
import net.minecraft.client.renderer.chunk.VisGraph;
import net.minecraft.client.renderer.vertex.DefaultVertexFormats;
import net.minecraft.client.resources.model.IBakedModel;
import net.minecraft.client.resources.model.WeightedBakedModel;
import net.minecraft.init.Blocks;
import net.minecraft.init.Bootstrap;
import net.minecraft.util.BlockPos;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.EnumWorldBlockLayer;
import net.minecraft.util.MathHelper;
import net.lax1dude.eaglercraft.v1_8.opengl.WorldRenderer;

public class ChunkMesher {
    static final int READY = 0;
    public static final int LAYERS = 4;
    public static final int VERTICES = 5 + LAYERS;

    public static boolean smooth;

    private final RegionRenderCacheBuilder buffers = new RegionRenderCacheBuilder();
    private final BlockModelRenderer blocks = new BlockModelRenderer();
    private final SectionView view = new SectionView();
    private BlockFluidRenderer fluids;
    private ModelCopy models;

    public ChunkMesher() {
        Bootstrap.register();
    }

    public int[] handle(int[] message) {
        if (message[0] == SectionCopy.BUILD) {
            try {
                return build(message);
            } catch (Throwable e) {
                e.printStackTrace();
                return new int[] { message[1] };
            }
        }
        models = new ModelCopy(message);
        fluids = new BlockFluidRenderer(models.lava, models.water);
        smooth = (models.flags & ModelCopy.SMOOTH) != 0;
        Blocks.leaves.setGraphicsLevel((models.flags & ModelCopy.FANCY) != 0);
        Blocks.leaves2.setGraphicsLevel((models.flags & ModelCopy.FANCY) != 0);
        return new int[] { READY, models.flags >> 8 };
    }

    private int[] build(int[] job) {
        view.open(job);
        BlockPos from = new BlockPos(job[2], job[3], job[4]);
        VisGraph sight = new VisGraph();
        int started = 0;
        int used = 0;

        for (BlockPos pos : BlockPos.getAllInBoxMutable(from, from.add(15, 15, 15))) {
            IBlockState state = view.getBlockState(pos);
            Block block = state.getBlock();
            if (block.isOpaqueCube()) {
                sight.func_178606_a(pos);
            }
            if (block.getRenderType() == -1) {
                continue;
            }
            int layer = block.getBlockLayer().ordinal();
            WorldRenderer buffer = buffers.getWorldRendererByLayerId(layer);
            if ((started & 1 << layer) == 0) {
                started |= 1 << layer;
                buffer.reopen(DefaultVertexFormats.BLOCK);
                buffer.setTranslation(-from.x, -from.y, -from.z);
            }
            if (draw(state, pos, buffer)) {
                used |= 1 << layer;
            }
        }

        int size = VERTICES;
        for (int i = 0; i < LAYERS; i++) {
            if ((started & 1 << i) != 0) {
                WorldRenderer buffer = buffers.getWorldRendererByLayerId(i);
                if (i == EnumWorldBlockLayer.TRANSLUCENT.ordinal() && (used & 1 << i) != 0) {
                    buffer.func_181674_a(Float.intBitsToFloat(job[5]), Float.intBitsToFloat(job[6]), Float.intBitsToFloat(job[7]));
                }
                buffer.finishDrawing();
                if ((used & 1 << i) != 0) {
                    size += buffer.getVertexCount() * 7;
                }
            }
        }

        int[] mesh = new int[size];
        mesh[0] = job[1];
        mesh[1] = started;
        mesh[2] = used;
        SetVisibility faces = sight.computeVisibility();
        for (int i = 0; i < 36; i++) {
            if (faces.isVisible(EnumFacing._VALUES[i % 6], EnumFacing._VALUES[i / 6])) {
                mesh[3 + i / 18] |= 1 << i % 18;
            }
        }
        int at = VERTICES;
        for (int i = 0; i < LAYERS; i++) {
            if ((used & 1 << i) != 0) {
                WorldRenderer buffer = buffers.getWorldRendererByLayerId(i);
                mesh[5 + i] = buffer.getVertexCount();
                buffer.save(mesh, at);
                at += buffer.getVertexCount() * 7;
            }
        }
        return mesh;
    }

    private boolean draw(IBlockState state, BlockPos pos, WorldRenderer buffer) {
        int type = state.getBlock().getRenderType();
        if (type == 1) {
            return fluids.renderFluid(view, state, pos, buffer);
        }
        if (type != 3) {
            return false;
        }
        IBakedModel model = models.models.get(state.getBlock().getActualState(state, view, pos));
        if (model == null) {
            model = models.missing;
        }
        if ((models.flags & ModelCopy.MIXED) != 0 && model instanceof WeightedBakedModel) {
            model = ((WeightedBakedModel) model).getAlternativeModel(MathHelper.getPositionRandom(pos));
        }
        return blocks.renderModel(view, model, state, pos, buffer);
    }
}
