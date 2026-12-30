package traben.entity_model_features.models.jem_objects;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import net.minecraft.util.ResourceLocation;

import traben.entity_model_features.utils.EMFJson;
import traben.entity_model_features.utils.EMFUtils;

public class EMFPartData {
    public final String id;
    public final String part;
    public final boolean attach;
    public final float scale;
    public final float[] textureSize;
    public final float[] translate;
    public final float[] rotate;
    public final boolean mirrorU;
    public final boolean mirrorV;
    public final ResourceLocation texture;
    public final List<EMFBoxData> boxes = new ArrayList<>();
    public final List<EMFPartData> submodels = new ArrayList<>();
    public final Map<String, float[]> attachments = new HashMap<>();
    public final List<Map<String, String>> animations = new ArrayList<>();

    public EMFPartData(Map<String, Object> from, float[] size, EMFJemData jem) {
        String file = EMFJson.text(from, "model", "");
        if (!file.isEmpty()) {
            ResourceLocation place = jem.locate(file, "jpm");
            String text = place == null ? null : EMFUtils.read(place);
            if (text == null) {
                EMFUtils.warn("Missing part " + file + " in " + jem.name);
            } else {
                from = inherit(from, EMFJson.read(text));
            }
        }
        id = EMFJson.text(from, "id", "");
        part = EMFJson.text(from, "part", null);
        attach = EMFJson.text(from, "attach", "false").equals("true");
        scale = EMFJson.number(from, "scale", 1);
        float[] own = EMFJson.numbers(from, "textureSize");
        textureSize = own != null && own.length == 2 ? own : size;
        String path = EMFJson.text(from, "texture", "").trim();
        texture = path.isEmpty() ? null : jem.texture(path);

        String invert = EMFJson.text(from, "invertAxis", "").toLowerCase();
        boolean invX = invert.contains("x");
        boolean invY = invert.contains("y");
        boolean invZ = invert.contains("z");
        translate = three(from, "translate", invX, invY, invZ);
        rotate = three(from, "rotate", invX, invY, invZ);
        for (int i = 0; i < 3; i++) {
            rotate[i] = (float) Math.toRadians(rotate[i]);
        }
        String mirror = EMFJson.text(from, "mirrorTexture", "").toLowerCase();
        mirrorU = mirror.contains("u");
        mirrorV = mirror.contains("v");

        for (Map<String, Object> box : EMFJson.objects(from, "boxes")) {
            boxes.add(new EMFBoxData(box, invX, invY, invZ));
        }
        for (Map<String, Object> each : EMFJson.objects(from, "submodel")) {
            submodels.add(new EMFPartData(each, textureSize, jem));
        }
        for (Map<String, Object> each : EMFJson.objects(from, "submodels")) {
            submodels.add(new EMFPartData(each, textureSize, jem));
        }
        for (Map<String, Object> each : EMFJson.objects(from, "attachments")) {
            for (String key : each.keySet()) {
                float[] place = EMFJson.numbers(each, key);
                if (place != null && place.length == 3) {
                    attachments.put(key, new float[] { invX ? -place[0] : place[0], invY ? -place[1] : place[1], invZ ? -place[2] : place[2] });
                }
            }
        }
        for (Map<String, Object> each : EMFJson.objects(from, "animations")) {
            Map<String, String> lines = new LinkedHashMap<>();
            for (Map.Entry<String, Object> line : each.entrySet()) {
                if (line.getValue() != null) {
                    lines.put(line.getKey().trim(), line.getValue().toString());
                }
            }
            animations.add(lines);
        }
    }

    private static float[] three(Map<String, Object> from, String key, boolean x, boolean y, boolean z) {
        float[] made = EMFJson.numbers(from, key);
        if (made == null || made.length != 3) {
            return new float[3];
        }
        made[0] = x ? -made[0] : made[0];
        made[1] = y ? -made[1] : made[1];
        made[2] = z ? -made[2] : made[2];
        return made;
    }

    static Map<String, Object> inherit(Map<String, Object> own, Map<String, Object> parent) {
        Map<String, Object> made = new LinkedHashMap<>(own);
        for (Map.Entry<String, Object> entry : parent.entrySet()) {
            if (!entry.getKey().equals("id")) {
                made.putIfAbsent(entry.getKey(), entry.getValue());
            }
        }
        return made;
    }
}
