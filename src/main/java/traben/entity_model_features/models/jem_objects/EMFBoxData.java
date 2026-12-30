package traben.entity_model_features.models.jem_objects;

import java.util.Map;

import traben.entity_model_features.utils.EMFJson;

public class EMFBoxData {
    public final float[] textureOffset;
    public final float[] uvDown;
    public final float[] uvUp;
    public final float[] uvNorth;
    public final float[] uvSouth;
    public final float[] uvWest;
    public final float[] uvEast;
    public final float[] coordinates;
    public float sizeAddX;
    public float sizeAddY;
    public float sizeAddZ;

    public EMFBoxData(Map<String, Object> from, boolean invertX, boolean invertY, boolean invertZ) {
        coordinates = EMFJson.numbers(from, "coordinates");
        if (coordinates == null || coordinates.length != 6) {
            throw new IllegalArgumentException("Box without coordinates");
        }
        float all = EMFJson.number(from, "sizeAdd", 0);
        sizeAddX = all;
        sizeAddY = all;
        sizeAddZ = all;
        float[] sizes = EMFJson.numbers(from, "sizesAdd");
        if (sizes != null && sizes.length == 3) {
            sizeAddX = sizes[0];
            sizeAddY = sizes[1];
            sizeAddZ = sizes[2];
        }
        if (invertX) {
            coordinates[0] = -coordinates[0] - coordinates[3];
        }
        if (invertY) {
            coordinates[1] = -coordinates[1] - coordinates[4];
        }
        if (invertZ) {
            coordinates[2] = -coordinates[2] - coordinates[5];
        }
        float[] offset = EMFJson.numbers(from, "textureOffset");
        textureOffset = offset != null && offset.length == 2 ? offset : null;
        uvDown = face(from, "uvDown", null);
        uvUp = face(from, "uvUp", null);
        uvNorth = face(from, "uvNorth", "uvFront");
        uvSouth = face(from, "uvSouth", "uvBack");
        uvWest = face(from, "uvWest", "uvLeft");
        uvEast = face(from, "uvEast", "uvRight");
    }

    private static float[] face(Map<String, Object> from, String name, String old) {
        float[] made = EMFJson.numbers(from, name);
        if (made == null && old != null) {
            made = EMFJson.numbers(from, old);
        }
        return made != null && made.length == 4 ? made : null;
    }
}
