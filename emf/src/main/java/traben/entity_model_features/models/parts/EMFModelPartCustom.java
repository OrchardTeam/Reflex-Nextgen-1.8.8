package traben.entity_model_features.models.parts;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import net.lax1dude.eaglercraft.v1_8.opengl.EaglercraftGPU;
import net.lax1dude.eaglercraft.v1_8.opengl.GlStateManager;
import net.lax1dude.eaglercraft.v1_8.opengl.WorldRenderer;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.GLAllocation;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.util.ResourceLocation;

import traben.entity_model_features.models.jem_objects.EMFBoxData;
import traben.entity_model_features.models.jem_objects.EMFPartData;

import static net.lax1dude.eaglercraft.v1_8.opengl.RealOpenGLEnums.GL_COMPILE;

public class EMFModelPartCustom extends EMFModelPart {
    private final float[] pose = new float[6];
    private final float[] first = new float[6];
    private final float firstScale;
    private final ResourceLocation texture;
    private final List<EMFCube> cubes = new ArrayList<>();
    private final List<EMFModelPartCustom> children = new ArrayList<>();
    private final Map<String, float[]> attachments;
    private int list = -1;

    public EMFModelPartCustom(EMFPartData from, EMFModelPartRoot root) {
        super(from.id, root);
        texture = from.texture;
        attachments = from.attachments;
        firstScale = from.scale;
        System.arraycopy(from.translate, 0, first, 0, 3);
        System.arraycopy(from.rotate, 0, first, 3, 3);
        for (EMFBoxData box : from.boxes) {
            cubes.add(new EMFCube(from, box));
        }
        for (EMFPartData child : from.submodels) {
            children.add(new EMFModelPartCustom(child, root));
        }
        reset();
    }

    public void reset() {
        System.arraycopy(first, 0, pose, 0, 6);
        xScale = firstScale;
        yScale = firstScale;
        zScale = firstScale;
        visible = true;
        boxes = true;
        for (int i = 0; i < children.size(); i++) {
            children.get(i).reset();
        }
    }

    @Override
    protected float pose(int index) {
        return pose[index];
    }

    @Override
    protected void pose(int index, float value) {
        pose[index] = value;
    }

    @Override
    public List<EMFModelPartCustom> custom() {
        return children;
    }

    private void move(float scale) {
        GlStateManager.translate(pose[X] * scale, pose[Y] * scale, pose[Z] * scale);
        if (pose[RX] != 0 || pose[RY] != 0 || pose[RZ] != 0) {
            GlStateManager.rotateZYXRad(pose[RX], pose[RY], pose[RZ]);
        }
        if (xScale != 1 || yScale != 1 || zScale != 1) {
            GlStateManager.scale(xScale, yScale, zScale);
        }
    }

    private void compile(float scale) {
        list = GLAllocation.generateDisplayLists();
        EaglercraftGPU.glNewList(list, GL_COMPILE);
        WorldRenderer to = Tessellator.getInstance().getWorldRenderer();
        for (EMFCube cube : cubes) {
            cube.draw(to, scale);
        }
        EaglercraftGPU.glEndList();
    }

    public void render(float scale) {
        if (!visible || cubes.isEmpty() && children.isEmpty()) {
            return;
        }
        GlStateManager.pushMatrix();
        move(scale);
        boolean swap = texture != null && !root.bare();
        int before = swap ? GlStateManager.getBoundTexture() : 0;
        if (swap) {
            Minecraft.getMinecraft().getTextureManager().bindTexture(texture);
        }
        if (boxes && !cubes.isEmpty() && (texture == null || swap)) {
            if (list == -1) {
                compile(scale);
            }
            GlStateManager.callList(list);
        }
        for (int i = 0; i < children.size(); i++) {
            children.get(i).render(scale);
        }
        if (swap) {
            GlStateManager.bindTexture(before);
        }
        GlStateManager.popMatrix();
    }

    public boolean attach(String name, float scale) {
        float[] place = attachments.get(name);
        if (place != null) {
            move(scale);
            GlStateManager.translate(place[0] * scale, place[1] * scale, place[2] * scale);
            return true;
        }
        for (EMFModelPartCustom child : children) {
            if (child.holds(name)) {
                move(scale);
                return child.attach(name, scale);
            }
        }
        return false;
    }

    public boolean holds(String name) {
        if (attachments.containsKey(name)) {
            return true;
        }
        for (EMFModelPartCustom child : children) {
            if (child.holds(name)) {
                return true;
            }
        }
        return false;
    }

    public void delete() {
        if (list != -1) {
            GLAllocation.deleteDisplayLists(list);
            list = -1;
        }
        for (EMFModelPartCustom child : children) {
            child.delete();
        }
    }
}
