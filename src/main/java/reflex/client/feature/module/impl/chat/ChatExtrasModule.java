/*
 * Copyright © 2026 Reflex Team. Licensed under the MIT License.
 * See the LICENSE file in the project root for details.
 */

package reflex.client.feature.module.impl.chat;

import java.util.ArrayList;
import java.util.Calendar;
import java.util.List;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.util.ChatComponentText;
import net.minecraft.util.EnumChatFormatting;
import net.minecraft.util.IChatComponent;
import reflex.client.feature.hud.Background;
import reflex.client.feature.module.Module;
import reflex.client.feature.module.Setting;
import reflex.client.feature.module.setting.SliderSetting;
import reflex.client.feature.module.setting.SwitchSetting;
import velour.base.color.Colors;

public class ChatExtrasModule extends Module {
    private static final EnumChatFormatting[] SHADES = { EnumChatFormatting.GRAY, EnumChatFormatting.DARK_GRAY,
            EnumChatFormatting.WHITE, EnumChatFormatting.GOLD, EnumChatFormatting.AQUA, EnumChatFormatting.GREEN,
            EnumChatFormatting.LIGHT_PURPLE };
    private static final int FIRST_ID = 0x52460000;

    private static ChatExtrasModule instance;

    private final SwitchSetting times = new SwitchSetting("Timestamps", true);
    private final Setting clock = new Setting("Clock", "12 hour", "24 hour");
    private final SwitchSetting seconds = new SwitchSetting("Seconds", false);
    private final Setting shade = new Setting("Timestamp color", "Gray", "Dark gray", "White", "Gold", "Aqua", "Green",
            "Pink");
    private final SwitchSetting stack = new SwitchSetting("Stack repeats", true);
    private final SliderSetting back = new SliderSetting("Stack looks back", 1, 1, 20, "");
    private final SwitchSetting copy = new SwitchSetting("Right click to copy", true);
    private final SwitchSetting ping = new SwitchSetting("Sound for your name", false);
    private final SliderSetting history = new SliderSetting("Messages kept", 500, 100, 2000, "");
    private final SwitchSetting shadow = new SwitchSetting("Shadow", true);
    private final SwitchSetting background = new SwitchSetting("Background", true);
    private final Background box;

    private final List<String> texts = new ArrayList<String>();
    private final List<int[]> counts = new ArrayList<int[]>();
    private int lastId;

    public ChatExtrasModule() {
        super("Chat Extras");
        clock.onlyWhen(times, 1);
        seconds.onlyWhen(times, 1);
        shade.onlyWhen(times, 1);
        back.onlyWhen(stack, 1);
        addSetting(times);
        addSetting(clock);
        addSetting(seconds);
        addSetting(shade);
        addSetting(stack);
        addSetting(back);
        addSetting(copy);
        addSetting(ping);
        addSetting(history);
        addSetting(shadow);
        addSetting(background);
        box = new Background(this, 0xFF000000, 50);
        box.onlyWhen(background, 1);
        instance = this;
    }

    public static boolean on() {
        return instance != null && instance.enabled;
    }

    public static int id(IChatComponent message, int id) {
        if (!on() || id != 0) {
            return id;
        }
        String text = message.getFormattedText();
        instance.listen(message.getUnformattedText());

        int from = Math.max(0, instance.texts.size() - instance.back.value);
        for (int i = instance.texts.size() - 1; i >= from && instance.stack.isOn(); i--) {
            if (!text.trim().isEmpty() && instance.texts.get(i).equals(text)) {
                int[] count = instance.counts.remove(i);
                instance.texts.remove(i);
                count[1]++;
                instance.remember(text, count);
                return count[0];
            }
        }

        instance.lastId = (instance.lastId + 1) % 60000;
        instance.remember(text, new int[] { FIRST_ID + instance.lastId, 1 });
        return FIRST_ID + instance.lastId;
    }

    private void remember(String text, int[] count) {
        texts.add(text);
        counts.add(count);
        if (texts.size() > 20) {
            texts.remove(0);
            counts.remove(0);
        }
    }

    private static boolean ours(int id) {
        return id >= FIRST_ID && id < FIRST_ID + 60000;
    }

    public static IChatComponent change(IChatComponent message, int id) {
        if (!on() || !ours(id)) {
            return message;
        }
        int count = instance.counts.get(instance.counts.size() - 1)[1];
        if (!instance.times.isOn() && count == 1) {
            return message;
        }
        IChatComponent out = new ChatComponentText(instance.times.isOn() ? instance.time() : "");
        out.appendSibling(message);
        if (count > 1) {
            out.appendSibling(new ChatComponentText(EnumChatFormatting.GRAY + " (" + count + ")"));
        }
        return out;
    }

    private String time() {
        Calendar now = Calendar.getInstance();
        int hour = now.get(Calendar.HOUR_OF_DAY);
        String end = "";
        if (clock.index == 0) {
            end = hour < 12 ? " AM" : " PM";
            hour = (hour + 11) % 12 + 1;
        }
        String text = (clock.index == 1 ? two(hour) : String.valueOf(hour)) + ":" + two(now.get(Calendar.MINUTE));
        if (seconds.isOn()) {
            text += ":" + two(now.get(Calendar.SECOND));
        }
        return SHADES[shade.index] + "[" + text + end + "] " + EnumChatFormatting.RESET;
    }

    private static String two(int number) {
        return number < 10 ? "0" + number : String.valueOf(number);
    }

    private void listen(String text) {
        Minecraft mc = Minecraft.getMinecraft();
        if (!ping.isOn() || mc.thePlayer == null) {
            return;
        }
        int start = Math.max(text.indexOf(": "), text.indexOf("> "));
        if (start >= 0 && text.toLowerCase().indexOf(mc.thePlayer.getName().toLowerCase(), start) >= 0) {
            mc.thePlayer.playSound("random.orb", 0.6F, 1.0F);
        }
    }

    public static int history() {
        return on() ? instance.history.value : 100;
    }

    public static int back(int alpha) {
        if (!on()) {
            return alpha / 2 << 24;
        }
        return instance.background.isOn() ? Colors.fade(instance.box.get(), alpha / 255.0) : 0;
    }

    public static boolean shadow() {
        return !on() || instance.shadow.isOn();
    }

    public static boolean copy(IChatComponent message) {
        if (!on() || !instance.copy.isOn() || message == null) {
            return false;
        }
        GuiScreen.setClipboardString(EnumChatFormatting.getTextWithoutFormattingCodes(message.getUnformattedText()));
        Minecraft.getMinecraft().ingameGUI.setRecordPlaying("Copied", false);
        return true;
    }
}
