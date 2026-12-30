/*
 * Copyright © 2026 Reflex Team. Licensed under the MIT License.
 * See the LICENSE file in the project root for details.
 */

package reflex.client.feature.module.impl.chat;

import net.minecraft.client.Minecraft;
import net.minecraft.client.network.NetworkPlayerInfo;
import net.minecraft.util.EnumChatFormatting;
import net.minecraft.util.IChatComponent;
import reflex.client.feature.module.Module;
import reflex.client.feature.module.setting.SliderSetting;
import reflex.client.feature.module.setting.SwitchSetting;
import reflex.client.feature.module.setting.TextSetting;
import velour.base.motion.Clock;

public class AutoGgModule extends Module {
    private static final String[] ENDINGS = { "1st killer - ", "1st place - ", "winner: ", "winners: ", "winner - ",
            "winning team - ", "winner #1 (", "top survivors", "won the game!", "has won the game", "won the duel",
            "game over!", " - damage dealt - ", "last team standing!" };

    private static AutoGgModule instance;

    private final TextSetting message = new TextSetting("Message", "gg");
    private final SliderSetting delay = new SliderSetting("Delay", 1, 0, 10, "s");
    private final SwitchSetting second = new SwitchSetting("Second message", false);
    private final TextSetting secondMessage = new TextSetting("Second text", "gf");
    private final SliderSetting secondDelay = new SliderSetting("Second delay", 2, 1, 10, "s");
    private final SwitchSetting usual = new SwitchSetting("Usual game endings", true);
    private final TextSetting extra = new TextSetting("Also when chat says", "");

    private double sendAt;
    private double sendSecondAt;
    private double last = -100000;
    private Object server;

    public AutoGgModule() {
        super("Auto GG");
        secondMessage.onlyWhen(second, 1);
        secondDelay.onlyWhen(second, 1);
        addSetting(message);
        addSetting(delay);
        addSetting(second);
        addSetting(secondMessage);
        addSetting(secondDelay);
        addSetting(usual);
        addSetting(extra);
        instance = this;
    }

    public static void chat(IChatComponent component) {
        if (instance != null && instance.enabled) {
            instance.read(EnumChatFormatting.getTextWithoutFormattingCodes(component.getUnformattedText()));
        }
    }

    private void read(String text) {
        Minecraft mc = Minecraft.getMinecraft();
        if (Clock.now() - last < 20000 || mc.thePlayer == null || mc.isSingleplayer() || !ends(text.toLowerCase())) {
            return;
        }
        for (NetworkPlayerInfo info : mc.thePlayer.sendQueue.getPlayerInfoMap()) {
            String name = info.getGameProfile().getName();
            if (text.contains(name + ":") || text.contains("<" + name + ">")) {
                return;
            }
        }
        last = Clock.now();
        server = mc.getNetHandler();
        sendAt = last + delay.value * 1000;
        sendSecondAt = second.isOn() ? sendAt + secondDelay.value * 1000 : 0;
    }

    private boolean ends(String text) {
        String own = extra.text.trim().toLowerCase();
        if (!own.isEmpty() && text.contains(own)) {
            return true;
        }
        for (String ending : ENDINGS) {
            if (usual.isOn() && text.contains(ending)) {
                return true;
            }
        }
        return false;
    }

    public static void tick() {
        if (instance == null || instance.sendAt == 0 && instance.sendSecondAt == 0) {
            return;
        }
        if (!instance.enabled || instance.server != Minecraft.getMinecraft().getNetHandler()) {
            instance.sendAt = 0;
            instance.sendSecondAt = 0;
            return;
        }
        if (instance.sendAt != 0 && Clock.now() >= instance.sendAt) {
            instance.sendAt = 0;
            say(instance.message.text);
        } else if (instance.sendSecondAt != 0 && Clock.now() >= instance.sendSecondAt) {
            instance.sendSecondAt = 0;
            say(instance.secondMessage.text);
        }
    }

    private static void say(String text) {
        Minecraft mc = Minecraft.getMinecraft();
        if (mc.thePlayer != null && !text.trim().isEmpty()) {
            mc.thePlayer.sendChatMessage(text.trim());
        }
    }
}
