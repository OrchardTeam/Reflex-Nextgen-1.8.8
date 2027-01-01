package reflex.client.feature.module.impl.glint;

import net.lax1dude.eaglercraft.v1_8.opengl.GlStateManager;
import reflex.client.feature.module.Module;
import reflex.client.feature.module.setting.ColorSetting;

public class GlintColorizerMod extends Module {
    private static GlintColorizerMod instance;

    private final ColorSetting glintColorSetting;

    public GlintColorizerMod() {
        super("Glint Colorizer");
        instance = this;

        glintColorSetting = (ColorSetting) addSetting(new ColorSetting("Glint Color", 0xFF8000FF));
    }

    public static GlintColorizerMod getInstance() {
        return instance;
    }

    public int getGlintColor() {
        return glintColorSetting.tint.get();
    }

    public void applyGlintColor() {
        if (this.enabled) {
            int argb = getGlintColor();
            float a = ((argb >> 24) & 0xFF) / 255.0F;
            if (a <= 0.0F) {
                a = 1.0F;
            }
            float r = ((argb >> 16) & 0xFF) / 255.0F;
            float g = ((argb >> 8) & 0xFF) / 255.0F;
            float b = (argb & 0xFF) / 255.0F;
            GlStateManager.color(r, g, b, a);
        } else {
            GlStateManager.color(0.5F, 0.25F, 0.8F, 1.0F);
        }
    }
}