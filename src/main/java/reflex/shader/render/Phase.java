/*
 * Copyright © 2026 Reflex Team. Licensed under the MIT License.
 * See the LICENSE file in the project root for details.
 */

package reflex.shader.render;

public enum Phase {
    NONE("gbuffers_textured", 0),
    SKY("gbuffers_skytextured", 1),
    CLOUDS("gbuffers_clouds", 7),
    SOLID("gbuffers_terrain_solid", 8),
    CUTOUT_MIPPED("gbuffers_terrain_cutout_mip", 9),
    CUTOUT("gbuffers_terrain_cutout", 10),
    ENTITIES("gbuffers_entities", 11),
    GLINT("gbuffers_armor_glint", 11),
    EYES("gbuffers_spidereyes", 11),
    BEAM("gbuffers_beaconbeam", 12),
    TILES("gbuffers_block", 12),
    DAMAGE("gbuffers_damagedblock", 13),
    OUTLINE("gbuffers_basic", 14),
    HAND("gbuffers_hand", 16),
    WATER("gbuffers_water", 18),
    PARTICLES("gbuffers_textured_lit", 20),
    WEATHER("gbuffers_weather", 21),
    BORDER("gbuffers_textured_lit", 22),
    SHADOW_SOLID("shadow_solid", 8),
    SHADOW_CUTOUT("shadow_cutout", 10),
    SHADOW("shadow", 11);

    public final String program;
    public final int stage;

    Phase(String program, int stage) {
        this.program = program;
        this.stage = stage;
    }

    public boolean terrain() {
        return this == SOLID || this == CUTOUT || this == CUTOUT_MIPPED || this == WATER || this == SHADOW_SOLID || this == SHADOW_CUTOUT;
    }

    public static String parent(String program) {
        switch (program) {
        case "gbuffers_textured":
        case "gbuffers_skybasic":
            return "gbuffers_basic";
        case "gbuffers_textured_lit":
        case "gbuffers_skytextured":
        case "gbuffers_clouds":
        case "gbuffers_beaconbeam":
        case "gbuffers_armor_glint":
        case "gbuffers_spidereyes":
            return "gbuffers_textured";
        case "gbuffers_terrain":
        case "gbuffers_entities":
        case "gbuffers_hand":
        case "gbuffers_weather":
            return "gbuffers_textured_lit";
        case "gbuffers_terrain_solid":
        case "gbuffers_terrain_cutout_mip":
        case "gbuffers_terrain_cutout":
        case "gbuffers_damagedblock":
        case "gbuffers_block":
        case "gbuffers_water":
            return "gbuffers_terrain";
        case "shadow_solid":
        case "shadow_cutout":
            return "shadow";
        default:
            return null;
        }
    }
}
