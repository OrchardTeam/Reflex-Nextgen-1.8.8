package traben.entity_model_features.models.parts;

import java.util.ArrayList;
import java.util.List;

import net.lax1dude.eaglercraft.v1_8.opengl.GlStateManager;

import net.minecraft.client.model.ModelRenderer;

import traben.entity_model_features.models.jem_objects.EMFPartData;

public class EMFModelPartVanilla extends EMFModelPart {
    public final ModelRenderer on;
    public boolean replaced;
    public final List<EMFModelPartVanilla> inner = new ArrayList<>();
    private final List<EMFModelPartCustom> custom = new ArrayList<>();
    private final float[] first = new float[6];
    private final float[] before = new float[6];
    private final String hand;
    private boolean handled;

    public EMFModelPartVanilla(String name, ModelRenderer on, EMFModelPartRoot root) {
        super(name, root);
        this.on = on;
        hand = name.equals("right_arm") ? "right_handheld_item" : name.equals("left_arm") ? "left_handheld_item" : null;
        store(first);
    }

    public void add(EMFPartData from) {
        EMFModelPartCustom made = new EMFModelPartCustom(from, root);
        custom.add(made);
        replaced |= !from.attach;
        handled |= hand != null && made.holds(hand);
    }

    private void store(float[] to) {
        for (int i = 0; i < 6; i++) {
            to[i] = pose(i);
        }
    }

    private void load(float[] from) {
        for (int i = 0; i < 6; i++) {
            pose(i, from[i]);
        }
    }

    public void restart() {
        load(first);
    }

    public void again() {
        load(before);
    }

    public void begin() {
        store(before);
        xScale = 1;
        yScale = 1;
        zScale = 1;
        visible = true;
        boxes = true;
        for (int i = 0; i < custom.size(); i++) {
            custom.get(i).reset();
        }
    }

    @Override
    protected float pose(int index) {
        switch (index) {
        case X:
            return on.rotationPointX;
        case Y:
            return on.rotationPointY;
        case Z:
            return on.rotationPointZ;
        case RX:
            return on.rotateAngleX;
        case RY:
            return on.rotateAngleY;
        default:
            return on.rotateAngleZ;
        }
    }

    @Override
    protected void pose(int index, float value) {
        switch (index) {
        case X:
            on.rotationPointX = value;
            break;
        case Y:
            on.rotationPointY = value;
            break;
        case Z:
            on.rotationPointZ = value;
            break;
        case RX:
            on.rotateAngleX = value;
            break;
        case RY:
            on.rotateAngleY = value;
            break;
        default:
            on.rotateAngleZ = value;
        }
    }

    @Override
    public List<EMFModelPartCustom> custom() {
        return custom;
    }

    public void move(float scale) {
        GlStateManager.translate(on.offsetX + on.rotationPointX * scale, on.offsetY + on.rotationPointY * scale,
                on.offsetZ + on.rotationPointZ * scale);
        if (on.rotateAngleX != 0 || on.rotateAngleY != 0 || on.rotateAngleZ != 0) {
            GlStateManager.rotateZYXRad(on.rotateAngleX, on.rotateAngleY, on.rotateAngleZ);
        }
        if (xScale != 1 || yScale != 1 || zScale != 1) {
            GlStateManager.scale(xScale, yScale, zScale);
        }
    }

    public void render(float scale) {
        root.animate(scale);
        if (!visible || !root.shown()) {
            return;
        }
        GlStateManager.pushMatrix();
        if (root.depth == 0) {
            root.move(scale);
        }
        root.depth++;
        move(scale);
        if (boxes && !replaced && !on.cubeList.isEmpty()) {
            on.callBoxes(scale);
        }
        for (int i = 0; i < custom.size(); i++) {
            custom.get(i).render(scale);
        }
        if (on.childModels != null) {
            for (int i = 0; i < on.childModels.size(); i++) {
                ModelRenderer child = on.childModels.get(i);
                if (!replaced || child.emf != null) {
                    child.render(scale);
                }
            }
        }
        for (int i = 0; i < inner.size(); i++) {
            inner.get(i).render(scale);
        }
        root.depth--;
        GlStateManager.popMatrix();
    }

    public void postRender(float scale) {
        if (root.depth == 0) {
            root.move(scale);
        }
        move(scale);
        if (handled) {
            for (EMFModelPartCustom part : custom) {
                if (part.holds(hand)) {
                    part.attach(hand, scale);
                    return;
                }
            }
        }
    }

    public void delete() {
        for (EMFModelPartCustom part : custom) {
            part.delete();
        }
    }
}
