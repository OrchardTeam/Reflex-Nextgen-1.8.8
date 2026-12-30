/*
 * Copyright © 2026 Reflex Team. Licensed under the MIT License.
 * See the LICENSE file in the project root for details.
 */

package reflex.client.feature.module.impl.nametags;

import net.lax1dude.eaglercraft.v1_8.opengl.GlStateManager;
import net.lax1dude.eaglercraft.v1_8.opengl.WorldRenderer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.FontRenderer;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.client.renderer.entity.RenderManager;
import net.minecraft.client.renderer.vertex.DefaultVertexFormats;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.util.EnumChatFormatting;
import reflex.client.feature.hud.Background;
import reflex.client.feature.module.Module;
import reflex.client.feature.module.Setting;
import reflex.client.feature.module.setting.ColorSetting;
import reflex.client.feature.module.setting.SliderSetting;
import reflex.client.feature.module.setting.SwitchSetting;

public class NametagsModule extends Module {
    private static NametagsModule instance;

    private final SwitchSetting own = new SwitchSetting("Show your own", true);
    private final Setting hide = new Setting("Hide", "None", "Players", "Mobs and holograms", "All");
    private final SwitchSetting everything = new SwitchSetting("Change mobs and holograms", false);
    private final SliderSetting big = new SliderSetting("Size", 100, 50, 200, "%");
    private final SliderSetting lift = new SliderSetting("Height", 0, -30, 60, "");
    private final SwitchSetting custom = new SwitchSetting("Custom text color", false);
    private final ColorSetting color = new ColorSetting("Text color", 0xFFFFFFFF);
    private final SwitchSetting shadow = new SwitchSetting("Shadow", true);
    private final SwitchSetting background = new SwitchSetting("Background", true);
    private final Background back;
    private final SliderSetting padding = new SliderSetting("Padding", 1, 0, 6, "");

    public NametagsModule() {
        super("Nametags");
        color.onlyWhen(custom, 1);
        padding.onlyWhen(background, 1);
        addSetting(own);
        addSetting(hide);
        addSetting(everything);
        addSetting(big);
        addSetting(lift);
        addSetting(custom);
        addSetting(color);
        addSetting(shadow);
        addSetting(background);
        back = new Background(this, 0xFF000000, 25);
        back.onlyWhen(background, 1);
        addSetting(padding);
        instance = this;
    }

    public static boolean own(Entity entity, RenderManager manager) {
        return instance != null && instance.enabled && instance.own.isOn() && manager.isRenderShadow()
                && entity == Minecraft.getMinecraft().thePlayer;
    }

    public static boolean hides(Entity entity) {
        if (instance == null || !instance.enabled) {
            return false;
        }
        int hide = instance.hide.index;
        return hide == 3 || hide == (entity instanceof EntityPlayer ? 1 : 2);
    }

    private static boolean changes(Entity entity) {
        return instance != null && instance.enabled && (entity instanceof EntityPlayer || instance.everything.isOn());
    }

    public static float size(Entity entity) {
        return changes(entity) ? instance.big.value / 100.0F : 1.0F;
    }

    public static float lift(Entity entity) {
        return changes(entity) ? instance.lift.value / 100.0F : 0.0F;
    }

    public static boolean draw(Entity entity, FontRenderer font, String text, int top) {
        if (!changes(entity)) {
            return false;
        }
        if (instance.custom.isOn()) {
            text = EnumChatFormatting.getTextWithoutFormattingCodes(text);
        }
        int half = font.getStringWidth(text) / 2;
        if (instance.background.isOn()) {
            instance.box(half, top);
        }
        GlStateManager.enableTexture2D();
        int color = instance.custom.isOn() ? instance.color.color() : -1;
        font.drawString(text, (float) -half, (float) top, color & 0xFFFFFF | 0x20000000, false);
        GlStateManager.enableDepth();
        GlStateManager.depthMask(true);
        font.drawString(text, (float) -half, (float) top, color, instance.shadow.isOn());
        return true;
    }

    private void box(int half, int top) {
        int pad = padding.value;
        int shade = back.get();
        int red = shade >> 16 & 255;
        int green = shade >> 8 & 255;
        int blue = shade & 255;
        int alpha = shade >>> 24;
        GlStateManager.disableTexture2D();
        Tessellator tessellator = Tessellator.getInstance();
        WorldRenderer out = tessellator.getWorldRenderer();
        out.begin(7, DefaultVertexFormats.POSITION_COLOR);
        out.pos(-half - pad, top - pad, 0.0D).color(red, green, blue, alpha).endVertex();
        out.pos(-half - pad, top + 7 + pad, 0.0D).color(red, green, blue, alpha).endVertex();
        out.pos(half + pad, top + 7 + pad, 0.0D).color(red, green, blue, alpha).endVertex();
        out.pos(half + pad, top - pad, 0.0D).color(red, green, blue, alpha).endVertex();
        tessellator.draw();
    }
}
