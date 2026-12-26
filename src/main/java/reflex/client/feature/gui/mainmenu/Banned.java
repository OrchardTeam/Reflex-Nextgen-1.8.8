/*
 * Copyright © 2026 Reflex Team. Licensed under the MIT License.
 * See the LICENSE file in the project root for details.
 */

package reflex.client.feature.gui.mainmenu;

import net.lax1dude.eaglercraft.v1_8.internal.KeyboardConstants;
import net.minecraft.client.audio.PositionedSoundRecord;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.util.ResourceLocation;
import velour.base.font.Font;
import velour.v2.theme.Palette;
import velour.v2.theme.Words;
import velour.v2.ui.Button;

public class Banned extends GuiScreen {
    private static final Font TITLE = new Font("inter", 36, 28);
    private static final int RED = 0xFFFF4545;
    private static final int PURPLE = 0xFFB565FF;
    private static final String WHY = "This server is blocked from being playable on Reflex Client as it is completely Botted.";
    private static final String TRY = "I would suggest the server: ";
    private static final String NAME = "CrackedSMP";

    private final GuiScreen parent;
    private final Button back = new Button("Return to server list", false);

    public Banned(GuiScreen parent) {
        this.parent = parent;
    }

    public void drawScreen(int mouseX, int mouseY, float partialTicks) {
        MainMenu.drawWorld();
        drawRect(0, 0, width, height, 0x80000000);

        int middle = width / 2;
        int y = height / 2 - 56;
        TITLE.draw("BANNED", middle - TITLE.width("BANNED") / 2.0, y, RED);
        Words.fit(WHY, middle, y + 48, width - 20, Palette.TEXT);

        double x = middle - (Words.width(TRY + NAME) + 1) / 2.0;
        Words.draw(TRY, x, y + 62, Palette.TEXT);
        x += Words.width(TRY);
        Words.draw(NAME, x, y + 62, PURPLE);
        Words.draw(NAME, x + 0.4, y + 62, PURPLE);

        back.draw(middle - 75, y + 86, 150, mouseX, mouseY);
    }

    private void leave() {
        mc.displayGuiScreen(parent);
    }

    protected void mouseClicked(int mouseX, int mouseY, int button) {
        if (button == 0 && back.click(mouseX, mouseY)) {
            mc.getSoundHandler()
                    .playSound(PositionedSoundRecord.create(new ResourceLocation("gui.button.press"), 1.0F));
            leave();
        }
    }

    protected void keyTyped(char letter, int code) {
        if (code == KeyboardConstants.KEY_ESCAPE) {
            leave();
        }
    }
}
