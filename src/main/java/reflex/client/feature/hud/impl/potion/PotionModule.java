/*
 * Copyright © 2026 Reflex Team. Licensed under the MIT License.
 * See the LICENSE file in the project root for details.
 */

package reflex.client.feature.hud.impl.potion;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import net.lax1dude.eaglercraft.v1_8.opengl.GlStateManager;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.FontRenderer;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.resources.I18n;
import net.minecraft.potion.Potion;
import net.minecraft.potion.PotionEffect;
import net.minecraft.util.ResourceLocation;
import reflex.client.feature.gui.hudeditor.HudEditor;
import reflex.client.feature.hud.Background;
import reflex.client.feature.module.Module;
import reflex.client.feature.module.Setting;
import reflex.client.feature.module.setting.ColorSetting;
import reflex.client.feature.module.setting.SliderSetting;
import reflex.client.feature.module.setting.SwitchSetting;
import velour.base.motion.Clock;

public class PotionModule extends Module {
    private static final ResourceLocation ICONS = new ResourceLocation("textures/gui/container/inventory.png");
    private static final String[] ROMAN = { "", "", "II", "III", "IV", "V", "VI", "VII", "VIII", "IX", "X" };

    private final Setting layout = new Setting("Layout", "Down", "Across");
    private final Setting side = new Setting("Icon side", "Left", "Right");
    private final SwitchSetting icons = new SwitchSetting("Icons", true);
    private final SwitchSetting names = new SwitchSetting("Names", true);
    private final Setting level = new Setting("Level", "II", "2", "Off");
    private final SwitchSetting time = new SwitchSetting("Time", true);
    private final Setting sort = new Setting("Order", "None", "Shortest first", "Longest first", "Name");
    private final SliderSetting gap = new SliderSetting("Gap", 2, 0, 12, "");
    private final Setting nameColor = new Setting("Name color", "Custom", "Potion");
    private final ColorSetting color = new ColorSetting("Color", 0xFFFFFFFF);
    private final ColorSetting timeColor = new ColorSetting("Time color", 0xFFAAAAAA);
    private final SwitchSetting low = new SwitchSetting("Change color when low", true);
    private final ColorSetting lowColor = new ColorSetting("Low color", 0xFFFF5555);
    private final SliderSetting lowTime = new SliderSetting("Low below", 10, 1, 60, "s");
    private final SwitchSetting blink = new SwitchSetting("Blink when low", true);
    private final SwitchSetting shadow = new SwitchSetting("Shadow", true);
    private final SwitchSetting background = new SwitchSetting("Background", false);
    private final Background back;
    private List<PotionEffect> sample;

    public PotionModule() {
        super("Potion Effects");
        color.onlyWhen(nameColor, 0);
        lowColor.onlyWhen(low, 1);
        addSetting(layout);
        addSetting(side);
        addSetting(icons);
        addSetting(names);
        addSetting(level);
        addSetting(time);
        addSetting(sort);
        addSetting(gap);
        addSetting(nameColor);
        addSetting(color);
        addSetting(timeColor);
        addSetting(low);
        addSetting(lowColor);
        addSetting(lowTime);
        addSetting(blink);
        addSetting(shadow);
        addSetting(background);
        back = new Background(this, 0xFF000000, 45);
        back.onlyWhen(background, 1);
        back.addBox(this);
        anchor = 3;
        x = 4;
    }

    private List<PotionEffect> effects() {
        Minecraft mc = Minecraft.getMinecraft();
        List<PotionEffect> effects = new ArrayList<PotionEffect>();
        if (!mini && mc.thePlayer != null) {
            effects.addAll(mc.thePlayer.getActivePotionEffectsList());
        }
        if (effects.isEmpty() && (mini || mc.currentScreen instanceof HudEditor)) {
            if (sample == null) {
                sample = new ArrayList<PotionEffect>();
                sample.add(new PotionEffect(Potion.moveSpeed.id, 1800, 1));
                sample.add(new PotionEffect(Potion.damageBoost.id, 460, 0));
                sample.add(new PotionEffect(Potion.fireResistance.id, 9600, 0));
            }
            effects.addAll(mini ? sample.subList(0, 2) : sample);
        }
        if (sort.index == 3) {
            Collections.sort(effects, (a, b) -> name(a).compareTo(name(b)));
        } else if (sort.index != 0) {
            int way = sort.index == 1 ? 1 : -1;
            Collections.sort(effects, (a, b) -> way * Integer.compare(a.getDuration(), b.getDuration()));
        }
        return effects;
    }

    private String name(PotionEffect effect) {
        String name = I18n.format(Potion.potionTypes[effect.getPotionID()].getName(), new Object[0]);
        int number = effect.getAmplifier() + 1;
        if (level.index == 2 || number <= 1) {
            return name;
        }
        return name + " " + (level.index == 0 && number < ROMAN.length ? ROMAN[number] : String.valueOf(number));
    }

    private boolean isLow(PotionEffect effect) {
        return !effect.getIsPotionDurationMax() && effect.getDuration() < lowTime.value * 20;
    }

    private int textWidth(PotionEffect effect) {
        FontRenderer font = Minecraft.getMinecraft().fontRendererObj;
        int wide = names.isOn() ? font.getStringWidth(name(effect)) : 0;
        return time.isOn() ? Math.max(wide, font.getStringWidth(Potion.getDurationString(effect))) : wide;
    }

    private int wide(PotionEffect effect) {
        int text = textWidth(effect);
        return (icons.isOn() ? 18 : 0) + (icons.isOn() && text > 0 ? 4 : 0) + text;
    }

    private int each() {
        int text = (names.isOn() ? 9 : 0) + (time.isOn() ? 9 : 0);
        return icons.isOn() ? 18 : Math.max(1, text);
    }

    public void draw() {
        List<PotionEffect> effects = effects();
        if (effects.isEmpty()) {
            return;
        }
        int width = getWidth();
        if (!mini) {
            back.box(x, y, width, getHeight(), background.isOn());
        }

        int left = x;
        int top = y;
        for (PotionEffect effect : effects) {
            int wide = wide(effect);
            boolean right = side.index == 1;
            int start = layout.index == 0 && right ? x + width - wide : left;
            if (icons.isOn()) {
                icon(effect, right ? start + wide - 18 : start, top);
            }
            text(effect, icons.isOn() && !right ? start + 22 : start, top, right);
            if (layout.index == 0) {
                top += each() + gap.value;
            } else {
                left += wide + gap.value + 4;
            }
        }
    }

    private void icon(PotionEffect effect, int left, int top) {
        Potion potion = Potion.potionTypes[effect.getPotionID()];
        if (!potion.hasStatusIcon()) {
            return;
        }
        double fade = 1;
        if (blink.isOn() && isLow(effect)) {
            fade = 0.6 + 0.4 * Math.cos(Clock.now() / 160);
        }
        int index = potion.getStatusIconIndex();
        GlStateManager.enableBlend();
        GlStateManager.color(1.0F, 1.0F, 1.0F, (float) fade);
        Minecraft.getMinecraft().getTextureManager().bindTexture(ICONS);
        Gui.drawModalRectWithCustomSizedTexture(left, top, index % 8 * 18, 198 + index / 8 * 18, 18, 18, 256, 256);
        GlStateManager.color(1.0F, 1.0F, 1.0F, 1.0F);
    }

    private void text(PotionEffect effect, int left, int top, boolean right) {
        FontRenderer font = Minecraft.getMinecraft().fontRendererObj;
        int wide = textWidth(effect);
        int line = top + (icons.isOn() && names.isOn() != time.isOn() ? 5 : 0);
        if (names.isOn()) {
            String name = name(effect);
            int shade = nameColor.index == 0 ? color.color()
                    : Potion.potionTypes[effect.getPotionID()].getLiquidColor() | 0xFF000000;
            font.drawString(name, (float) (right ? left + wide - font.getStringWidth(name) : left), (float) line, shade,
                    shadow.isOn());
            line += 10;
        }
        if (time.isOn()) {
            String clock = Potion.getDurationString(effect);
            int shade = low.isOn() && isLow(effect) ? lowColor.color() : timeColor.color();
            font.drawString(clock, (float) (right ? left + wide - font.getStringWidth(clock) : left), (float) line, shade,
                    shadow.isOn());
        }
    }

    public int getWidth() {
        int widest = 0;
        int total = 0;
        for (PotionEffect effect : effects()) {
            widest = Math.max(widest, wide(effect));
            total += wide(effect) + gap.value + 4;
        }
        return layout.index == 0 ? widest : Math.max(0, total - gap.value - 4);
    }

    public int getHeight() {
        int count = effects().size();
        return count == 0 ? 0 : layout.index == 0 ? count * (each() + gap.value) - gap.value : each();
    }
}
