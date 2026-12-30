package org.embeddedt.modernfix.render;

import net.lax1dude.eaglercraft.v1_8.minecraft.EaglerTextureAtlasSprite;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.renderer.block.model.ItemCameraTransforms;
import net.minecraft.client.renderer.block.model.ItemTransformVec3f;
import net.minecraft.client.resources.model.IBakedModel;
import net.minecraft.client.resources.model.SimpleBakedModel;
import net.minecraft.item.ItemBlock;
import net.minecraft.item.ItemStack;
import net.minecraft.util.EnumFacing;

import java.util.ArrayList;
import java.util.List;

public class SimpleItemModelView implements IBakedModel {
    private static final SimpleItemModelView modelView = new SimpleItemModelView();

    public static boolean enabled;

    private IBakedModel wrappedItem;
    private FastItemRenderType type;

    public static IBakedModel useSimpleWrappedItemModel(IBakedModel model, ItemStack stack) {
        if (!enabled || model.getClass() != SimpleBakedModel.class || model.isBuiltInRenderer()
                || model.getItemCameraTransforms().getTransform(ItemCameraTransforms.TransformType.GUI) != ItemTransformVec3f.DEFAULT) {
            return model;
        }

        if (!model.isGui3d()) {
            modelView.setType(FastItemRenderType.SIMPLE_ITEM);
        } else if (stack.getItem() instanceof ItemBlock) {
            modelView.setType(FastItemRenderType.SIMPLE_BLOCK);
        } else {
            return model;
        }

        modelView.setItem(model);
        return modelView;
    }

    public void setItem(IBakedModel model) {
        this.wrappedItem = model;
    }

    public void setType(FastItemRenderType type) {
        this.type = type;
    }

    private boolean isCorrectDirectionForType(EnumFacing direction) {
        if (type == FastItemRenderType.SIMPLE_ITEM) {
            return direction == EnumFacing.SOUTH;
        } else {
            return direction == EnumFacing.UP || direction == EnumFacing.EAST || direction == EnumFacing.NORTH;
        }
    }

    private final List<BakedQuad> nullQuadList = new ArrayList<>();

    private List<BakedQuad> filter(List<BakedQuad> realList) {
        nullQuadList.clear();

        for (int i = 0; i < realList.size(); i++) {
            BakedQuad quad = realList.get(i);
            if (isCorrectDirectionForType(quad.getFace())) {
                nullQuadList.add(quad);
            }
        }

        return nullQuadList;
    }

    @Override
    public List<BakedQuad> getFaceQuads(EnumFacing side) {
        List<BakedQuad> realList = wrappedItem.getFaceQuads(side);
        return isCorrectDirectionForType(side) ? realList : filter(realList);
    }

    @Override
    public List<BakedQuad> getGeneralQuads() {
        return filter(wrappedItem.getGeneralQuads());
    }

    @Override
    public boolean isAmbientOcclusion() {
        return wrappedItem.isAmbientOcclusion();
    }

    @Override
    public boolean isGui3d() {
        return wrappedItem.isGui3d();
    }

    @Override
    public boolean isBuiltInRenderer() {
        return wrappedItem.isBuiltInRenderer();
    }

    @Override
    public EaglerTextureAtlasSprite getParticleTexture() {
        return wrappedItem.getParticleTexture();
    }

    @Override
    public ItemCameraTransforms getItemCameraTransforms() {
        return wrappedItem.getItemCameraTransforms();
    }
}
