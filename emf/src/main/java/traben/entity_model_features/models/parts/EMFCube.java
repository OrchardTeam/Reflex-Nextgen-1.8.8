package traben.entity_model_features.models.parts;

import java.util.ArrayList;
import java.util.List;

import net.lax1dude.eaglercraft.v1_8.opengl.WorldRenderer;

import net.minecraft.client.model.PositionTextureVertex;
import net.minecraft.client.model.TexturedQuad;

import traben.entity_model_features.models.jem_objects.EMFBoxData;
import traben.entity_model_features.models.jem_objects.EMFPartData;

public class EMFCube {
    private final List<TexturedQuad> sides = new ArrayList<>();
    private final float width;
    private final float height;

    public EMFCube(EMFPartData part, EMFBoxData box) {
        width = part.textureSize[0];
        height = part.textureSize[1];
        boolean mirrorU = box.textureOffset != null && part.mirrorU;
        boolean mirrorV = box.textureOffset != null && part.mirrorV;
        float sizeX = box.coordinates[3];
        float sizeY = box.coordinates[4];
        float sizeZ = box.coordinates[5];
        float cubeX = box.coordinates[0] - box.sizeAddX;
        float cubeY = box.coordinates[1] - box.sizeAddY;
        float cubeZ = box.coordinates[2] - box.sizeAddZ;
        float cubeX2 = box.coordinates[0] + sizeX + box.sizeAddX;
        float cubeY2 = box.coordinates[1] + sizeY + box.sizeAddY;
        float cubeZ2 = box.coordinates[2] + sizeZ + box.sizeAddZ;

        PositionTextureVertex vertex = new PositionTextureVertex(cubeX, cubeY, cubeZ, 0, 0);
        PositionTextureVertex vertex2 = new PositionTextureVertex(cubeX2, cubeY, cubeZ, 0, 8);
        PositionTextureVertex vertex3 = new PositionTextureVertex(cubeX2, cubeY2, cubeZ, 8, 8);
        PositionTextureVertex vertex4 = new PositionTextureVertex(cubeX, cubeY2, cubeZ, 8, 0);
        PositionTextureVertex vertex5 = new PositionTextureVertex(cubeX, cubeY, cubeZ2, 0, 0);
        PositionTextureVertex vertex6 = new PositionTextureVertex(cubeX2, cubeY, cubeZ2, 0, 8);
        PositionTextureVertex vertex7 = new PositionTextureVertex(cubeX2, cubeY2, cubeZ2, 8, 8);
        PositionTextureVertex vertex8 = new PositionTextureVertex(cubeX, cubeY2, cubeZ2, 8, 0);

        if (box.textureOffset == null) {
            side(box.uvUp, vertex, vertex2, vertex6, vertex5);
            side(box.uvDown, vertex8, vertex7, vertex3, vertex4);
            side(box.uvWest, vertex6, vertex2, vertex3, vertex7);
            side(box.uvNorth, vertex2, vertex, vertex4, vertex3);
            side(box.uvEast, vertex, vertex5, vertex8, vertex4);
            side(box.uvSouth, vertex5, vertex6, vertex7, vertex8);
            return;
        }

        float j = box.textureOffset[0];
        float k = j + sizeZ;
        float l = k + sizeX;
        float m = l + sizeX;
        float n = l + sizeZ;
        float o = n + sizeX;
        float p = box.textureOffset[1];
        float q = p + sizeZ;
        float r = q + sizeY;
        PositionTextureVertex[] down = { vertex6, vertex5, vertex, vertex2 };
        PositionTextureVertex[] up = { vertex3, vertex4, vertex8, vertex7 };
        PositionTextureVertex[] west = { vertex, vertex5, vertex8, vertex4 };
        PositionTextureVertex[] east = { vertex6, vertex2, vertex3, vertex7 };
        side(turn(k, p, l, q, mirrorU, mirrorV), mirrorV ? up : down);
        side(turn(l, q, m, p, mirrorU, mirrorV), mirrorV ? down : up);
        side(turn(j, q, k, r, mirrorU, mirrorV), mirrorU ? east : west);
        side(turn(k, q, l, r, mirrorU, mirrorV), vertex2, vertex, vertex4, vertex3);
        side(turn(l, q, n, r, mirrorU, mirrorV), mirrorU ? west : east);
        side(turn(n, q, o, r, mirrorU, mirrorV), vertex5, vertex6, vertex7, vertex8);
    }

    private static float[] turn(float u1, float v1, float u2, float v2, boolean mirrorU, boolean mirrorV) {
        return new float[] { mirrorU ? u2 : u1, mirrorV ? v2 : v1, mirrorU ? u1 : u2, mirrorV ? v1 : v2 };
    }

    private void side(float[] uv, PositionTextureVertex... at) {
        if (uv == null) {
            return;
        }
        float u1 = uv[0] / width;
        float v1 = uv[1] / height;
        float u2 = uv[2] / width;
        float v2 = uv[3] / height;
        sides.add(new TexturedQuad(new PositionTextureVertex[] { at[0].setTexturePosition(u2, v1), at[1].setTexturePosition(u1, v1),
                at[2].setTexturePosition(u1, v2), at[3].setTexturePosition(u2, v2) }));
    }

    public void draw(WorldRenderer to, float scale) {
        for (TexturedQuad side : sides) {
            side.draw(to, scale);
        }
    }
}
