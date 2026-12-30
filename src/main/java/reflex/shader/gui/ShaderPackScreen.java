/*
 * Copyright © 2026 Reflex Team. Licensed under the MIT License.
 * See the LICENSE file in the project root for details.
 */

package reflex.shader.gui;

import java.io.IOException;
import java.util.List;

import net.lax1dude.eaglercraft.v1_8.EagRuntime;
import net.lax1dude.eaglercraft.v1_8.internal.FileChooserResult;
import net.lax1dude.eaglercraft.v1_8.opengl.EaglercraftGPU;
import net.minecraft.client.gui.GuiButton;
import net.minecraft.client.gui.GuiScreen;

import reflex.shader.pack.PackStore;
import reflex.shader.pack.ShaderPack;
import reflex.shader.render.Shaders;

public class ShaderPackScreen extends GuiScreen {
    private final GuiScreen parent;
    private List<String> names;
    private int page;
    private String note = "";

    public ShaderPackScreen(GuiScreen parent) {
        this.parent = parent;
    }

    private int rows() {
        return Math.max(1, (height - 110) / 24);
    }

    @Override
    public void initGui() {
        buttonList.clear();
        names = PackStore.list();
        ShaderPack now = Shaders.pack();
        int middle = width / 2;
        int rows = rows();
        for (int i = 0; i < rows; i++) {
            int index = page * rows + i;
            if (index > names.size()) {
                break;
            }
            String name = index == 0 ? "None" : names.get(index - 1);
            boolean chosen = index == 0 ? now == null : now != null && now.name.equals(name);
            GuiButton button = new GuiButton(100 + index, middle - 130, 36 + i * 24, index == 0 ? 260 : 236, 20, (chosen ? "> " : "") + name + (chosen ? " <" : ""));
            buttonList.add(button);
            if (index > 0) {
                buttonList.add(new GuiButton(1000 + index, middle + 110, 36 + i * 24, 20, 20, "X"));
            }
        }
        if (page > 0) {
            buttonList.add(new GuiButton(4, middle - 160, 36, 20, 20, "<"));
        }
        if ((page + 1) * rows <= names.size()) {
            buttonList.add(new GuiButton(5, middle + 140, 36, 20, 20, ">"));
        }
        buttonList.add(new GuiButton(1, middle - 155, height - 52, 150, 20, "Import from PC"));
        GuiButton options = new GuiButton(2, middle + 5, height - 52, 150, 20, "Shader Options...");
        options.enabled = now != null && !now.options.isEmpty();
        buttonList.add(options);
        buttonList.add(new GuiButton(3, middle - 100, height - 28, 200, 20, "Done"));
    }

    @Override
    protected void actionPerformed(GuiButton button) {
        if (button.id == 1) {
            EagRuntime.displayFileChooser("application/zip", "zip");
        } else if (button.id == 2) {
            mc.displayGuiScreen(new ShaderOptionsScreen(this, ""));
        } else if (button.id == 3) {
            mc.displayGuiScreen(parent);
        } else if (button.id == 4 || button.id == 5) {
            page += button.id == 4 ? -1 : 1;
            initGui();
        } else if (button.id >= 1000) {
            String name = names.get(button.id - 1001);
            if (Shaders.pack() != null && Shaders.pack().name.equals(name)) {
                PackStore.choose(null);
            }
            PackStore.remove(name);
            page = 0;
            initGui();
        } else if (button.id >= 100) {
            choose(button.id == 100 ? null : names.get(button.id - 101));
        }
    }

    private void choose(String name) {
        if (name != null && EaglercraftGPU.checkOpenGLESVersion() < 300) {
            note = "Shader packs need WebGL 2";
            return;
        }
        if (name != null) {
            mc.gameSettings.shaders = false;
            mc.gameSettings.saveOptions();
        }
        PackStore.choose(name);
        note = name != null && Shaders.pack() == null ? "That pack couldn't be opened" : "";
        initGui();
    }

    @Override
    public void updateScreen() {
        if (!EagRuntime.fileChooserHasResult()) {
            return;
        }
        FileChooserResult file = EagRuntime.getFileChooserResult();
        if (file == null) {
            return;
        }
        String name = PackStore.add(file.fileName, file.fileData);
        note = name == null ? "That zip has no shaders folder in it" : "Added " + name;
        initGui();
    }

    @Override
    public void drawScreen(int x, int y, float partialTicks) {
        drawDefaultBackground();
        drawCenteredString(fontRendererObj, "Shader Packs", width / 2, 12, 0xFFFFFF);
        drawCenteredString(fontRendererObj, note, width / 2, height - 66, 0xFFFF55);
        super.drawScreen(x, y, partialTicks);
    }

    @Override
    protected void keyTyped(char letter, int key) {
        if (key == 1) {
            mc.displayGuiScreen(parent);
        }
    }
}
