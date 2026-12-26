/*
 * Copyright © 2026 Reflex Team. Licensed under the MIT License.
 * See the LICENSE file in the project root for details.
 */

package reflex.client.feature.gui.settings;

import reflex.client.feature.module.setting.GridSetting;
import velour.base.draw.Rects;
import velour.v2.theme.Fade;
import velour.v2.theme.Palette;
import velour.v2.theme.Style;
import velour.v2.theme.Words;

public class GridRow extends SettingRow {
    private static final int COLUMNS = 4;
    private static final int TALL = 16;
    private static final int GAP = 2;

    private final GridSetting setting;

    public GridRow(GridSetting setting) {
        this.setting = setting;
    }

    private int rows() {
        return (setting.options.length + COLUMNS - 1) / COLUMNS;
    }

    public double height() {
        return 14 + rows() * (TALL + GAP) - GAP;
    }

    private int index(int mouseX, int mouseY) {
        if (!spot.has(mouseX, mouseY)) {
            return -1;
        }
        int column = Math.min(COLUMNS - 1, (int) (spot.across(mouseX, 0) * COLUMNS));
        int row = Math.min(rows() - 1, (int) (spot.down(mouseY, 0) * rows()));
        int index = row * COLUMNS + column;
        return index < setting.options.length ? index : -1;
    }

    public void draw(int x, int y, int width, int mouseX, int mouseY) {
        spot.set(x, y + 14, width, rows() * (TALL + GAP));
        Words.draw(setting.name, x, y + 1.7, Fade.color(Palette.QUIET));

        double each = (width - (COLUMNS - 1) * GAP) / (double) COLUMNS;
        int hovered = index(mouseX, mouseY);
        for (int i = 0; i < setting.options.length; i++) {
            double left = x + i % COLUMNS * (each + GAP);
            int top = y + 14 + i / COLUMNS * (TALL + GAP);
            boolean picked = i == setting.index;
            Rects.rounded(left, top, each, TALL, Style.ROUND,
                    Fade.color(picked ? Palette.PICKED : i == hovered ? Palette.BOX_HOVER : Palette.BOX));
            Words.fit(setting.options[i], left + each / 2, top + 4.7, each - 4,
                    Fade.color(picked || i == hovered ? Palette.TEXT : Palette.QUIET));
        }
    }

    public void click(int mouseX, int mouseY) {
        int index = index(mouseX, mouseY);
        if (index >= 0) {
            setting.index = index;
        }
    }
}
