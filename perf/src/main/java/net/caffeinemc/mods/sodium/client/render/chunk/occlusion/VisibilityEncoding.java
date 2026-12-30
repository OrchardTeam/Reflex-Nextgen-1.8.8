package net.caffeinemc.mods.sodium.client.render.chunk.occlusion;

import net.minecraft.client.renderer.chunk.SetVisibility;
import net.minecraft.util.EnumFacing;

public class VisibilityEncoding {
    public static void encode(SetVisibility occlusionData, int[] visibilityData) {
        for (int from = 0; from < GraphDirection.COUNT; from++) {
            int outgoing = 0;
            for (int to = 0; to < GraphDirection.COUNT; to++) {
                if (occlusionData.isVisible(EnumFacing._VALUES[from], EnumFacing._VALUES[to])) {
                    outgoing |= 1 << to;
                }
            }
            visibilityData[from] = outgoing;
        }
    }

    public static int getConnections(int[] visibilityData, int incoming) {
        int outgoing = 0;
        for (int from = 0; from < GraphDirection.COUNT; from++) {
            if (GraphDirectionSet.contains(incoming, from)) {
                outgoing |= visibilityData[from];
            }
        }
        return outgoing;
    }

    public static int getConnections(int[] visibilityData) {
        return getConnections(visibilityData, GraphDirectionSet.ALL);
    }
}
