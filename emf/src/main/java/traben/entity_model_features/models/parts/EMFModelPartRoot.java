package traben.entity_model_features.models.parts;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import net.lax1dude.eaglercraft.v1_8.opengl.GlStateManager;

import net.minecraft.client.Minecraft;
import net.minecraft.client.model.ModelBase;
import net.minecraft.client.model.ModelRenderer;

import traben.entity_model_features.models.EMFModelMappings;
import traben.entity_model_features.models.animation.EMFState;
import traben.entity_model_features.models.animation.math.MathComponent;
import traben.entity_model_features.models.animation.math.MathExpressionParser;
import traben.entity_model_features.models.animation.math.VariableRegistry;
import traben.entity_model_features.models.jem_objects.EMFJemData;
import traben.entity_model_features.models.jem_objects.EMFPartData;
import traben.entity_model_features.utils.EMFUtils;

public class EMFModelPartRoot {
    private static final class Line {
        EMFModelPart part;
        int variable;
        int kind;
        MathComponent math;
    }

    private static final int PART = 0;
    private static final int ENTITY = 1;
    private static final int GLOBAL = 2;
    private static final int RENDER = 3;

    public final boolean main;
    public final EMFJemData jem;
    public boolean object;
    public boolean cracks;
    int depth;

    private final Map<String, EMFModelPartVanilla> parts = new LinkedHashMap<>();
    private final EMFModelPartVanilla root;
    private final List<EMFModelPartVanilla> all = new ArrayList<>();
    private final List<ModelRenderer> dropped = new ArrayList<>();
    private final Line[] lines;
    private final EMFModelPartVanilla head;
    private final EMFModelPartVanilla headwear;
    private boolean ready;

    public EMFModelPartRoot(ModelBase model, String name, EMFJemData jem, boolean main) {
        this.jem = jem;
        this.main = main;
        ModelBase spare = new ModelBase() {
        };
        root = new EMFModelPartVanilla("root", new ModelRenderer(spare), this);
        all.add(root);
        parts.put("root", root);

        EMFModelMappings map = EMFModelMappings.of(name, model);
        Map<ModelRenderer, EMFModelPartVanilla> made = new HashMap<>();
        for (Map.Entry<String, ModelRenderer> entry : map.parts.entrySet()) {
            EMFModelPartVanilla part = made.get(entry.getValue());
            if (part == null) {
                part = new EMFModelPartVanilla(entry.getKey(), entry.getValue(), this);
                made.put(entry.getValue(), part);
                all.add(part);
            }
            parts.put(entry.getKey(), part);
        }
        Set<String> wanted = new HashSet<>();
        for (EMFPartData part : jem.models) {
            wanted.add(part.part);
        }
        for (EMFModelMappings.Inner inner : map.inner) {
            EMFModelPartVanilla parent = parts.get(inner.parent);
            if (parent != null && wanted.contains(inner.name)) {
                ModelRenderer on = new ModelRenderer(spare);
                on.setRotationPoint(inner.pose[0], inner.pose[1], inner.pose[2]);
                on.rotateAngleX = inner.pose[3];
                on.rotateAngleY = inner.pose[4];
                on.rotateAngleZ = inner.pose[5];
                EMFModelPartVanilla part = new EMFModelPartVanilla(inner.name, on, this);
                parent.inner.add(part);
                parts.put(inner.name, part);
                all.add(part);
            }
        }

        for (EMFPartData part : jem.models) {
            EMFModelPartVanilla to = parts.get(part.part);
            if (to == null) {
                continue;
            }
            to.add(part);
            ModelRenderer[] drop = map.drops.get(part.part);
            if (!part.attach && drop != null) {
                for (ModelRenderer each : drop) {
                    dropped.add(each);
                }
            }
        }
        dropped.removeIf(each -> made.containsKey(each) && !made.get(each).custom().isEmpty());
        List<Line> found = new ArrayList<>();
        boolean moves = false;
        for (EMFPartData part : jem.models) {
            for (Map<String, String> animation : part.animations) {
                for (Map.Entry<String, String> entry : animation.entrySet()) {
                    Line line = line(part, entry.getKey().replaceAll("\\s", ""), entry.getValue());
                    if (line != null) {
                        found.add(line);
                        moves |= line.part != null && line.part.name.equals("headwear") && line.variable <= EMFModelPart.RZ;
                    }
                }
            }
        }
        lines = found.toArray(new Line[0]);
        head = parts.get("head");
        EMFModelPartVanilla hat = parts.get("headwear");
        headwear = moves || head == null || hat == null || head == hat || head.inner.contains(hat) || head.on.childModels != null && head.on.childModels.contains(hat.on)
                ? null : hat;
    }

    private Line line(EMFPartData part, String key, String text) {
        int split = key.lastIndexOf('.');
        if (split < 0) {
            return null;
        }
        Line line = new Line();
        String owner = key.substring(0, split);
        if (key.startsWith("var.") || key.startsWith("varb.")) {
            line.kind = ENTITY;
            line.variable = EMFState.slot(key);
        } else if (key.startsWith("global_var")) {
            line.kind = GLOBAL;
            line.variable = EMFState.slot(key);
        } else if (key.startsWith("render.")) {
            line.kind = RENDER;
            line.variable = EMFState.render(key.substring(7));
        } else {
            line.kind = PART;
            line.variable = EMFModelPart.variable(key.substring(split + 1));
            line.part = find(owner, part);
        }
        if (line.variable < 0 || line.kind == PART && line.part == null) {
            return null;
        }
        try {
            line.math = MathExpressionParser.parse(text, word -> name(word, part));
        } catch (RuntimeException e) {
            EMFUtils.warn(jem.name + ", " + key + ": " + e.getMessage());
            return null;
        }
        return line;
    }

    private MathComponent name(String word, EMFPartData part) {
        if (word.startsWith("var.") || word.startsWith("varb.")) {
            int slot = EMFState.slot(word);
            return () -> EMFState.get(slot);
        }
        if (word.startsWith("global_var")) {
            int slot = EMFState.slot(word);
            return () -> EMFState.global(slot);
        }
        if (word.startsWith("render.")) {
            int slot = EMFState.render(word.substring(7));
            return () -> slot < 0 ? 0 : EMFState.render[slot];
        }
        int split = word.lastIndexOf('.');
        if (split > 0) {
            int variable = EMFModelPart.variable(word.substring(split + 1));
            EMFModelPart found = find(word.substring(0, split), part);
            if (variable < 0 || found == null) {
                return () -> 0;
            }
            return () -> found.getValue(variable);
        }
        return VariableRegistry.find(word);
    }

    private EMFModelPart find(String path, EMFPartData from) {
        String[] names = path.split(":");
        EMFModelPart part = first(names[0], from);
        for (int i = 1; i < names.length && part != null; i++) {
            part = part.find(names[i]);
        }
        return part;
    }

    private EMFModelPart first(String name, EMFPartData from) {
        if (name.equals("part")) {
            return parts.get(from.part);
        }
        if (name.equals("this")) {
            EMFModelPartVanilla on = parts.get(from.part);
            if (on == null) {
                return null;
            }
            int index = 0;
            for (EMFPartData each : jem.models) {
                if (each == from) {
                    return on.custom().get(index);
                }
                if (from.part != null && from.part.equals(each.part)) {
                    index++;
                }
            }
            return null;
        }
        EMFModelPart part = parts.get(name);
        if (part != null) {
            return part;
        }
        for (EMFModelPartVanilla each : all) {
            for (EMFModelPartCustom custom : each.custom()) {
                if (custom.name.equals(name)) {
                    return custom;
                }
            }
        }
        for (EMFModelPartVanilla each : all) {
            part = each.find(name);
            if (part != null) {
                return part;
            }
        }
        return null;
    }

    public void attach() {
        for (EMFModelPartVanilla part : all) {
            part.on.emf = part;
        }
        for (ModelRenderer each : dropped) {
            each.emfHidden = true;
        }
    }

    public void detach() {
        for (EMFModelPartVanilla part : all) {
            part.restart();
            part.on.emf = null;
        }
        for (ModelRenderer each : dropped) {
            each.emfHidden = false;
        }
    }

    public void restart() {
        for (int i = 0; i < all.size(); i++) {
            all.get(i).restart();
        }
        ready = false;
        depth = 0;
    }

    public void again() {
        if (ready) {
            for (int i = 0; i < all.size(); i++) {
                all.get(i).again();
            }
        }
        ready = false;
        depth = 0;
    }

    boolean bare() {
        return object ? cracks : main && EMFState.layer;
    }

    boolean shown() {
        return root.visible;
    }

    void move(float scale) {
        root.move(scale);
    }

    public void animate(float scale) {
        if (ready) {
            return;
        }
        ready = true;
        for (int i = 0; i < all.size(); i++) {
            all.get(i).begin();
        }
        if (main && !object && !EMFState.layer && jem.shadowSize >= 0) {
            EMFState.render[EMFState.SHADOW_SIZE] = jem.shadowSize;
        }
        for (Line line : lines) {
            float value = line.math.getResult();
            switch (line.kind) {
            case PART:
                line.part.setValue(line.variable, value);
                break;
            case ENTITY:
                EMFState.set(line.variable, value);
                break;
            case GLOBAL:
                EMFState.global(line.variable, value);
                break;
            default:
                if (main && !object) {
                    EMFState.render[line.variable] = value;
                }
            }
        }
        if (headwear != null) {
            for (int i = 0; i < 6; i++) {
                headwear.pose(i, head.pose(i));
            }
        }
        if (jem.texture != null && !bare()) {
            Minecraft.getMinecraft().getTextureManager().bindTexture(jem.texture);
        }
        if (!root.custom().isEmpty() && root.visible) {
            GlStateManager.pushMatrix();
            root.move(scale);
            for (EMFModelPartCustom custom : root.custom()) {
                custom.render(scale);
            }
            GlStateManager.popMatrix();
        }
    }

    public void delete() {
        for (EMFModelPartVanilla part : all) {
            part.delete();
        }
    }
}
