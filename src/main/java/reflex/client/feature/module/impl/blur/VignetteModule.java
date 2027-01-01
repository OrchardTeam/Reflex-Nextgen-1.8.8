package reflex.client.feature.module.impl.blur;

import net.lax1dude.eaglercraft.v1_8.opengl.GlStateManager;
import net.lax1dude.eaglercraft.v1_8.opengl.WorldRenderer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.ScaledResolution;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.client.renderer.vertex.DefaultVertexFormats;
import net.minecraft.util.ResourceLocation;
import reflex.client.feature.module.Module;
import reflex.client.feature.module.Setting;
import reflex.client.feature.module.setting.ColorSetting;

public class VignetteModule extends Module {
    private static final ResourceLocation VIGNETTE_TEX =
            new ResourceLocation("textures/misc/vignette.png"); //the vanilla mc one
    private static VignetteModule instance;

    private final Setting intensitySetting;
    private final Setting modeSetting;
    private final ColorSetting tintColorSetting;

    public VignetteModule() {
        super("Vignette");
        instance = this;

        intensitySetting = (Setting) addSetting(new Setting("Intensity", "Subtle", "Medium", "Strong"));
        intensitySetting.index = 1; // "mediums"

        modeSetting = (Setting) addSetting(new Setting("Mode", "Dark", "Colored"));
        modeSetting.index = 0; // "dark"

        tintColorSetting = (ColorSetting) addSetting(new ColorSetting("Tint Color", 0xFF182858));
        tintColorSetting.onlyWhen(modeSetting, 1);
    }

    public static VignetteModule getInstance() {
        return instance;
    }

    public float getIntensity() {
        switch (intensitySetting.get()) {
            case "Subtle":
                return 0.25F;
            case "Strong":
                return 0.75F;
            case "Medium":
            default:
                return 0.45F;
        }
    }

    public int getTintColor() {
        if ("Colored".equals(modeSetting.get())) {
            return tintColorSetting.tint.get();
        }
        return 0xFF000000;
    }

    public void renderOverlay(Minecraft mc, ScaledResolution scaledRes) {
        if (!this.enabled || mc == null || scaledRes == null) {
            return;
        }

        float alpha = getIntensity();
        if (alpha <= 0.0F) {
            return;
        }

        int w = scaledRes.getScaledWidth();
        int h = scaledRes.getScaledHeight();

        GlStateManager.pushMatrix();
        GlStateManager.disableDepth();
        GlStateManager.depthMask(false);
        GlStateManager.enableBlend();
        GlStateManager.tryBlendFuncSeparate(770, 771, 1, 0);

        int argb = getTintColor();
        float r = ((argb >> 16) & 0xFF) / 255.0F;
        float g = ((argb >> 8) & 0xFF) / 255.0F;
        float b = (argb & 0xFF) / 255.0F;
        GlStateManager.color(r, g, b, alpha);

        mc.getTextureManager().bindTexture(VIGNETTE_TEX);
        Tessellator tessellator = Tessellator.getInstance();
        WorldRenderer worldRenderer = tessellator.getWorldRenderer();
        worldRenderer.begin(7, DefaultVertexFormats.POSITION_TEX);
        worldRenderer.pos(0.0D, (double) h, -90.0D).tex(0.0D, 1.0D).endVertex();
        worldRenderer.pos((double) w, (double) h, -90.0D).tex(1.0D, 1.0D).endVertex();
        worldRenderer.pos((double) w, 0.0D, -90.0D).tex(1.0D, 0.0D).endVertex();
        worldRenderer.pos(0.0D, 0.0D, -90.0D).tex(0.0D, 0.0D).endVertex();
        tessellator.draw();

        GlStateManager.depthMask(true);
        GlStateManager.enableDepth();
        GlStateManager.color(1.0F, 1.0F, 1.0F, 1.0F);
        GlStateManager.popMatrix();
    }
}