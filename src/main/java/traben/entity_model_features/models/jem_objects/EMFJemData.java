package traben.entity_model_features.models.jem_objects;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import net.minecraft.util.ResourceLocation;

import traben.entity_model_features.utils.EMFJson;
import traben.entity_model_features.utils.EMFUtils;

public class EMFJemData {
    public final String name;
    public final ResourceLocation texture;
    public final float shadowSize;
    public final List<EMFPartData> models = new ArrayList<>();
    private final String folder;

    public EMFJemData(ResourceLocation place, String text) {
        name = place.toString();
        folder = name.substring(0, name.lastIndexOf('/') + 1);
        Map<String, Object> from = EMFJson.read(text);
        String path = EMFJson.text(from, "texture", "").trim();
        texture = path.isEmpty() ? null : texture(path);
        shadowSize = EMFJson.number(from, "shadowSize", EMFJson.number(from, "shadow_size", -1));
        float[] size = EMFJson.numbers(from, "textureSize");
        if (size == null || size.length != 2) {
            size = new float[] { 64, 32 };
        }
        Map<String, Map<String, Object>> ids = new HashMap<>();
        for (Map<String, Object> model : EMFJson.objects(from, "models")) {
            Map<String, Object> parent = ids.get(EMFJson.text(model, "baseId", ""));
            if (parent != null) {
                model = EMFPartData.inherit(model, parent);
            }
            String id = EMFJson.text(model, "id", "");
            if (!id.isEmpty()) {
                ids.putIfAbsent(id, model);
            }
            try {
                models.add(new EMFPartData(model, size, this));
            } catch (RuntimeException e) {
                EMFUtils.warn("Bad part " + id + " in " + name + ": " + e.getMessage());
            }
        }
    }

    public ResourceLocation texture(String path) {
        ResourceLocation place = locate(path, "png");
        if (EMFUtils.exists(place)) {
            return place;
        }
        EMFUtils.warn("Missing texture " + path + " in " + name);
        return null;
    }

    public ResourceLocation locate(String path, String type) {
        path = path.trim();
        if (!path.endsWith("." + type)) {
            path += "." + type;
        }
        if (path.contains(":")) {
            return EMFUtils.res(path);
        }
        if (path.startsWith("./")) {
            return EMFUtils.res(folder + path.substring(2));
        }
        if (path.startsWith("~/")) {
            return EMFUtils.res("optifine/" + path.substring(2));
        }
        return EMFUtils.res(path.contains("/") ? path : folder + path);
    }
}
