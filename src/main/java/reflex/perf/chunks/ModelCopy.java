/*
 * Copyright © 2026 Reflex Team. Licensed under the MIT License.
 * See the LICENSE file in the project root for details.
 */

package reflex.perf.chunks;

import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;

import net.lax1dude.eaglercraft.v1_8.minecraft.EaglerTextureAtlasSprite;
import net.minecraft.block.Block;
import net.minecraft.block.state.IBlockState;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.BlockModelShapes;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.renderer.texture.TextureMap;
import net.minecraft.client.resources.model.IBakedModel;
import net.minecraft.client.resources.model.SimpleBakedModel;
import net.minecraft.client.resources.model.WeightedBakedModel;
import net.minecraft.util.EnumFacing;
import net.minecraft.world.ColorizerFoliage;
import net.minecraft.world.ColorizerGrass;

class ModelCopy {
    static final int SETUP = 0;
    static final int SMOOTH = 1;
    static final int FANCY = 2;
    static final int MIXED = 4;

    private static final String[] FLUIDS = { "lava_still", "lava_flow", "water_still", "water_flow" };

    final int flags;
    final EaglerTextureAtlasSprite[] lava = new EaglerTextureAtlasSprite[2];
    final EaglerTextureAtlasSprite[] water = new EaglerTextureAtlasSprite[2];
    final Map<IBlockState, IBakedModel> models = new IdentityHashMap<>();
    final IBakedModel missing;

    static int[] write(int flags) {
        Minecraft mc = Minecraft.getMinecraft();
        IntWriter out = new IntWriter();
        out.put(SETUP);
        out.put(flags);
        TextureMap textures = mc.getTextureMapBlocks();
        for (String name : FLUIDS) {
            EaglerTextureAtlasSprite sprite = textures.getAtlasSprite("minecraft:blocks/" + name);
            out.put(sprite.getMinU());
            out.put(sprite.getMaxU());
            out.put(sprite.getMinV());
            out.put(sprite.getMaxV());
        }
        put(out, ColorizerGrass.getGrassBiomeColorizer());
        put(out, ColorizerFoliage.getFoliageBiomeColorizer());

        BlockModelShapes shapes = mc.getBlockRendererDispatcher().getBlockModelShapes();
        List<IBakedModel> all = new ArrayList<>();
        Map<IBakedModel, Integer> places = new IdentityHashMap<>();
        add(shapes.getModelManager().getMissingModel(), all, places);
        IntWriter states = new IntWriter();
        int blocks = 0;
        for (Block block : Block.blockRegistry) {
            List<IBlockState> valid = block.getBlockState().getValidStates();
            blocks++;
            states.put(Block.getIdFromBlock(block));
            states.put(valid.size());
            for (IBlockState state : valid) {
                states.put(add(shapes.getModelForState(state), all, places));
            }
        }

        out.put(all.size());
        for (IBakedModel model : all) {
            if (model instanceof WeightedBakedModel) {
                WeightedBakedModel mixed = (WeightedBakedModel) model;
                out.put(mixed.getModelCount());
                for (int i = 0; i < mixed.getModelCount(); i++) {
                    out.put(mixed.getWeight(i));
                    out.put(places.get(mixed.getModel(i)));
                }
                continue;
            }
            out.put(0);
            out.put(model.isAmbientOcclusion() ? 1 : 0);
            quads(out, model.getGeneralQuads());
            for (EnumFacing face : EnumFacing._VALUES) {
                quads(out, model.getFaceQuads(face));
            }
        }
        out.put(blocks);
        out.put(states.done());
        return out.done();
    }

    private static int add(IBakedModel model, List<IBakedModel> all, Map<IBakedModel, Integer> places) {
        Integer place = places.get(model);
        if (place != null) {
            return place;
        }
        if (model instanceof WeightedBakedModel) {
            WeightedBakedModel mixed = (WeightedBakedModel) model;
            for (int i = 0; i < mixed.getModelCount(); i++) {
                add(mixed.getModel(i), all, places);
            }
        }
        places.put(model, all.size());
        all.add(model);
        return all.size() - 1;
    }

    private static void put(IntWriter out, int[] values) {
        out.put(values.length);
        out.put(values);
    }

    private static void quads(IntWriter out, List<BakedQuad> quads) {
        out.put(quads.size());
        for (BakedQuad quad : quads) {
            out.put(quad.getTintIndex());
            out.put(quad.getFace().ordinal());
            put(out, quad.getVertexData());
        }
    }

    ModelCopy(int[] data) {
        IntReader in = new IntReader(data, 1);
        flags = in.next();
        for (int i = 0; i < 4; i++) {
            (i < 2 ? lava : water)[i & 1] = new Sprite(in.nextFloat(), in.nextFloat(), in.nextFloat(), in.nextFloat());
        }
        ColorizerGrass.setGrassBiomeColorizer(in.next(in.next()));
        ColorizerFoliage.setFoliageBiomeColorizer(in.next(in.next()));

        IBakedModel[] all = new IBakedModel[in.next()];
        for (int i = 0; i < all.length; i++) {
            int mixed = in.next();
            if (mixed > 0) {
                WeightedBakedModel.Builder builder = new WeightedBakedModel.Builder();
                for (int j = 0; j < mixed; j++) {
                    int weight = in.next();
                    builder.add(all[in.next()], weight);
                }
                all[i] = builder.build();
                continue;
            }
            boolean smooth = in.next() == 1;
            List<BakedQuad> general = quads(in);
            List<List<BakedQuad>> faces = new ArrayList<>();
            for (int j = 0; j < 6; j++) {
                faces.add(quads(in));
            }
            all[i] = new SimpleBakedModel(general, faces, smooth, false, null, null);
        }
        missing = all[0];
        int blocks = in.next();
        for (int i = 0; i < blocks; i++) {
            List<IBlockState> valid = Block.getBlockById(in.next()).getBlockState().getValidStates();
            int count = in.next();
            if (count != valid.size()) {
                throw new IllegalStateException("block states dont match");
            }
            for (IBlockState state : valid) {
                models.put(state, all[in.next()]);
            }
        }
    }

    private static List<BakedQuad> quads(IntReader in) {
        int count = in.next();
        List<BakedQuad> quads = new ArrayList<>(count);
        for (int i = 0; i < count; i++) {
            int tint = in.next();
            EnumFacing face = EnumFacing._VALUES[in.next()];
            quads.add(new BakedQuad(in.next(in.next()), null, tint, face, null));
        }
        return quads;
    }

    private static class Sprite extends EaglerTextureAtlasSprite {
        Sprite(float minU, float maxU, float minV, float maxV) {
            super("");
            this.minU = minU;
            this.maxU = maxU;
            this.minV = minV;
            this.maxV = maxV;
        }
    }
}
