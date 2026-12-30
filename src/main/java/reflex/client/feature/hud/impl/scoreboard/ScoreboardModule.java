/*
 * Copyright © 2026 Reflex Team. Licensed under the MIT License.
 * See the LICENSE file in the project root for details.
 */

package reflex.client.feature.hud.impl.scoreboard;

import java.util.ArrayList;
import java.util.List;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.FontRenderer;
import net.minecraft.scoreboard.Score;
import net.minecraft.scoreboard.ScoreObjective;
import net.minecraft.scoreboard.ScorePlayerTeam;
import net.minecraft.scoreboard.Scoreboard;
import reflex.client.feature.gui.hudeditor.HudEditor;
import reflex.client.feature.hud.Background;
import reflex.client.feature.module.Module;
import reflex.client.feature.module.setting.ColorSetting;
import reflex.client.feature.module.setting.SliderSetting;
import reflex.client.feature.module.setting.SwitchSetting;
import velour.base.color.Colors;
import velour.base.draw.Rects;
import velour.base.motion.Clock;

public class ScoreboardModule extends Module {
    private static ScoreboardModule instance;

    private final SwitchSetting hide = new SwitchSetting("Hide scoreboard", false);
    private final SwitchSetting numbers = new SwitchSetting("Numbers", true);
    private final ColorSetting numberColor = new ColorSetting("Number color", 0xFFFF5555);
    private final SwitchSetting title = new SwitchSetting("Title", true);
    private final ColorSetting titleColor = new ColorSetting("Title background", 0xFF000000);
    private final SliderSetting titleStrength = new SliderSetting("Title strength", 10, 0, 100, "%");
    private final ColorSetting color = new ColorSetting("Text color", 0xFFFFFFFF);
    private final SwitchSetting shadow = new SwitchSetting("Shadow", false);
    private final SliderSetting most = new SliderSetting("Most lines", 15, 1, 15, "");
    private final SliderSetting tall = new SliderSetting("Line height", 9, 8, 14, "");
    private final SliderSetting least = new SliderSetting("Smallest width", 0, 0, 200, "");
    private final SwitchSetting background = new SwitchSetting("Background", true);
    private final Background back;

    private final List<String> texts = new ArrayList<String>();
    private final List<String> scores = new ArrayList<String>();
    private String name = "";
    private int wide;
    private double checked = -1000;
    private boolean wasMini;

    public ScoreboardModule() {
        super("Scoreboard");
        numberColor.onlyWhen(numbers, 1);
        titleColor.onlyWhen(title, 1);
        titleStrength.onlyWhen(title, 1);
        addSetting(hide);
        addSetting(numbers);
        addSetting(numberColor);
        addSetting(title);
        addSetting(titleColor);
        addSetting(titleStrength);
        addSetting(color);
        addSetting(shadow);
        addSetting(most);
        addSetting(tall);
        addSetting(least);
        addSetting(background);
        back = new Background(this, 0xFF000000, 31);
        back.onlyWhen(background, 1);
        back.addBox(this, 0, 0);
        anchor = 5;
        x = -1;
        instance = this;
    }

    public static boolean on() {
        return instance != null && instance.enabled;
    }

    private static ScoreObjective objective(Minecraft mc) {
        if (mc.theWorld == null || mc.thePlayer == null) {
            return null;
        }
        Scoreboard board = mc.theWorld.getScoreboard();
        ScorePlayerTeam team = board.getPlayersTeam(mc.thePlayer.getName());
        ScoreObjective found = null;
        if (team != null && team.getChatFormat().getColorIndex() >= 0) {
            found = board.getObjectiveInDisplaySlot(3 + team.getChatFormat().getColorIndex());
        }
        return found != null ? found : board.getObjectiveInDisplaySlot(1);
    }

    private void update() {
        double now = Clock.now();
        if (now - checked < 40 && wasMini == mini) {
            return;
        }
        checked = now;
        wasMini = mini;
        texts.clear();
        scores.clear();

        Minecraft mc = Minecraft.getMinecraft();
        ScoreObjective objective = mini ? null : objective(mc);
        boolean editing = mc.currentScreen instanceof HudEditor;
        if (objective != null && (editing || !hide.isOn())) {
            Scoreboard board = objective.getScoreboard();
            name = objective.getDisplayName();
            for (Score score : board.getSortedScores(objective)) {
                String player = score.getPlayerName();
                if (player != null && !player.startsWith("#")) {
                    texts.add(ScorePlayerTeam.formatPlayerName(board.getPlayersTeam(player), player));
                    scores.add(String.valueOf(score.getScorePoints()));
                }
            }
            while (texts.size() > most.value) {
                texts.remove(0);
                scores.remove(0);
            }
        } else if (mini || editing) {
            name = "\u00a7e\u00a7lREFLEX";
            String[] lines = { "\u00a7eScoreboard", "", "Kills: \u00a7a7", "Map: \u00a7aLotus" };
            for (int i = 0; i < lines.length; i++) {
                texts.add(lines[i]);
                scores.add(String.valueOf(i + 1));
            }
        }

        FontRenderer font = mc.fontRendererObj;
        wide = title.isOn() ? font.getStringWidth(name) : 0;
        for (int i = 0; i < texts.size(); i++) {
            int score = numbers.isOn() ? 6 + font.getStringWidth(scores.get(i)) : 0;
            wide = Math.max(wide, font.getStringWidth(texts.get(i)) + score);
        }
        wide = texts.isEmpty() ? 0 : Math.max(wide + 4, mini ? 0 : least.value);
    }

    public void draw() {
        update();
        if (texts.isEmpty()) {
            return;
        }
        int height = getHeight();
        if (!mini) {
            back.box(x, y, wide, height, background.isOn());
        }

        FontRenderer font = Minecraft.getMinecraft().fontRendererObj;
        int down = (tall.value - 8) / 2;
        int top = y;
        if (title.isOn()) {
            if (!mini && background.isOn()) {
                int pad = back.padding();
                Rects.rounded(x - pad, y - pad, wide + pad * 2, tall.value + 1 + pad, Math.min(back.round(), 4),
                        Colors.fade(titleColor.color(), titleStrength.value / 100.0));
            }
            font.drawString(name, (float) (x + (wide - font.getStringWidth(name)) / 2), (float) (top + down + 1),
                    color.color(), shadow.isOn());
            top += tall.value + 1;
        }
        for (int i = texts.size() - 1; i >= 0; i--) {
            font.drawString(texts.get(i), (float) (x + 2), (float) (top + down), color.color(), shadow.isOn());
            if (numbers.isOn()) {
                String score = scores.get(i);
                font.drawString(score, (float) (x + wide - 1 - font.getStringWidth(score)), (float) (top + down),
                        numberColor.color(), shadow.isOn());
            }
            top += tall.value;
        }
    }

    public int getWidth() {
        update();
        return wide;
    }

    public int getHeight() {
        update();
        return texts.isEmpty() ? 0 : texts.size() * tall.value + (title.isOn() ? tall.value + 1 : 0);
    }
}
