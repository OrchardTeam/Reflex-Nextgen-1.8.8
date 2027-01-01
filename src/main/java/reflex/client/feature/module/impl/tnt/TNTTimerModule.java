package reflex.client.feature.module.impl.tnt;

import java.util.Locale;

import net.lax1dude.eaglercraft.v1_8.opengl.GlStateManager;
import net.minecraft.client.gui.FontRenderer;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.renderer.entity.RenderManager;
import net.minecraft.entity.item.EntityTNTPrimed;
import reflex.client.feature.module.Module;
import reflex.client.feature.module.Setting;
import reflex.client.feature.module.setting.ColorSetting;

public class TNTTimerModule extends Module {
    private static TNTTimerModule instance;

    private final Setting precisionSetting;
    private final Setting rangeSetting;
    private final Setting colorModeSetting;
    private final ColorSetting customColorSetting;

    public TNTTimerModule() {
        super("TNT Timer");
        instance = this;

        precisionSetting = (Setting) addSetting(new Setting("Decimals", "1", "2", "0"));
        precisionSetting.index = 0; //1

        rangeSetting = (Setting) addSetting(new Setting("Range", "Near", "Medium", "Far"));
        rangeSetting.index = 1; // "mdeium"

        colorModeSetting = (Setting) addSetting(new Setting("Color Mode", "Fuse", "Custom"));
        colorModeSetting.index = 0; // "fuse"

        customColorSetting = (ColorSetting) addSetting(new ColorSetting("Text Color", 0xFFFFFFFF));
        customColorSetting.onlyWhen(colorModeSetting, 1);
    }

    public static TNTTimerModule getInstance() {
        return instance;
    }

    public int getDecimals() {
        switch (precisionSetting.get()) {
            case "2":
                return 2;
            case "0":
                return 0;
            case "1":
            default:
                return 1;
        }
    }

    public double getMaxDistance() {
        switch (rangeSetting.get()) {
            case "Near":
                return 32.0D;
            case "Far":
                return 96.0D;
            case "Medium":
            default:
                return 64.0D;
        }
    }

    public String formatFuse(EntityTNTPrimed tnt) {
        float seconds = Math.max(0.0F, tnt.fuse / 20.0F);
        return String.format(Locale.US, "%." + getDecimals() + "fs", seconds);
    }

    public int getTimerColor(EntityTNTPrimed tnt) {
        if ("Custom".equals(colorModeSetting.get())) {
            return customColorSetting.color();
        }
        if (tnt.fuse <= 20) {
            return 0xFFFF4444;
        }
        if (tnt.fuse <= 40) {
            return 0xFFFFAA00;
        }
        return 0xFFFFFFFF;
    }

    public void renderTimer(EntityTNTPrimed entity, RenderManager renderManager, FontRenderer fr,
                            double x, double y, double z) {
        if (!this.enabled || entity == null || entity.fuse <= 0 || renderManager == null || fr == null) {
            return;
        }

        double maxDist = getMaxDistance();
        if (renderManager.livingPlayer != null) {
            double distSq = entity.getDistanceSqToEntity(renderManager.livingPlayer);
            if (distSq > maxDist * maxDist) {
                return;
            }
        }

        String text = formatFuse(entity);
        int color = getTimerColor(entity);
        float scale = 0.02666667F;

        GlStateManager.pushMatrix();
        GlStateManager.translate((float) x, (float) (y +entity.height + 0.35D), (float) z);
        GlStateManager.rotate(-renderManager.playerViewY, 0.0F, 1.0F, 0.0F);
        GlStateManager.rotate(renderManager.playerViewX, 1.0F, 0.0F, 0.0F);
        GlStateManager.scale(-scale, -scale, scale);
        GlStateManager.disableLighting();
        GlStateManager.depthMask(false);
        GlStateManager.disableDepth();
        GlStateManager.enableBlend();
        GlStateManager.tryBlendFuncSeparate(770, 771, 1, 0);

        int halfWidth = fr.getStringWidth(text) / 2;
        Gui.drawRect(-halfWidth - 2, -1, halfWidth + 2, fr.FONT_HEIGHT + 1, 0x60000000);
        fr.drawString(text, -halfWidth, 0, color);

        GlStateManager.enableDepth();
        GlStateManager.depthMask(true);
        GlStateManager.enableLighting();
        GlStateManager.color(1.0F, 1.0F, 1.0F, 1.0F);
        GlStateManager.popMatrix();
    }//guess what



    //CHICKEN BUTT
}