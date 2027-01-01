package reflex.client.feature.profile.gui;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

import net.lax1dude.eaglercraft.v1_8.Keyboard;
import net.lax1dude.eaglercraft.v1_8.Mouse;
import net.lax1dude.eaglercraft.v1_8.PointerInputAbstraction;
import net.lax1dude.eaglercraft.v1_8.internal.EnumCursorType;
import net.lax1dude.eaglercraft.v1_8.internal.KeyboardConstants;
import net.minecraft.client.gui.GuiScreen;
import reflex.client.config.Config;
import reflex.client.feature.gui.clickgui.ClickGui;
import reflex.client.feature.gui.mainmenu.MainMenu;
import reflex.client.feature.module.ModuleManager;
import reflex.client.feature.profile.code.ProfileManager;
import velour.base.color.Colors;
import velour.base.draw.Rects;
import velour.base.effect.MenuBlur;
import velour.base.motion.Animation;
import velour.base.svg.Svg;
import velour.v2.theme.Fade;
import velour.v2.theme.Palette;
import velour.v2.theme.Style;
import velour.v2.theme.Words;
import velour.v2.ui.Panel;
import velour.v2.ui.Scroll;
import velour.v2.ui.SideButton;

public class ProfileScreen extends GuiScreen {
    private static final int SIDE = 82;
    private static final int ROW_H = 22;
    private static final int ROW_GAP = 4;
    private static final int ICON_SIZE = 14;
    private static final int ICON_GAP = 4;

    private static final Svg LOGO = new Svg("lotus", false);
    private static final Svg EDIT = new Svg("pen", false);
    private static final Svg TRASH = new Svg("trash", false);
    private static final Svg DOWNLOAD = new Svg("download", false);

    private final ModuleManager moduleManager;
    private final List<ProfileEntry> entries = new ArrayList<ProfileEntry>();

    private Panel panel;
    private int panelWidth;
    private int panelHeight;

    private final SideButton backBtn = new SideButton(new Svg("chevron-left", false), "Back");
    private final SideButton createBtn = new SideButton(new Svg("plus", false), "New");

    private final Scroll list = new Scroll();
    private final Animation slideIn = Style.slide();
    private final Animation dim = Style.slide();


    private ProfileEntry editing;
    private String editBuffer = "";

    private boolean pressed;
    private int pressX;
    private int pressY;

    private static final class ProfileEntry {
        String name;
        boolean active;
        int homeSlot;

        final Animation appear = Style.slide();
        final Animation hoverAnim = Style.slide();
        final Animation activeAnim = Style.slide();
        final Animation editHover = Style.slide();
        final Animation trashHover = Style.slide();
        final Animation downloadHover = Style.slide();

        double visualY;
        boolean hasVisualY;

        ProfileEntry(String name, boolean active, int homeSlot) {
            this.name = name;
            this.active = active;
            this.homeSlot = homeSlot;
            this.appear.set(1);
            this.activeAnim.set(active ? 1 : 0);
        }
    }

    public ProfileScreen(ModuleManager moduleManager) {
        this.moduleManager = moduleManager;
        this.slideIn.set(1);
        int activeIdx = 0;
        List<ProfileManager.ProfileData> saved = ProfileManager.getInstance().getProfiles();
        for (int i = 0; i < saved.size(); i++) {
            ProfileManager.ProfileData pd = saved.get(i);
            boolean isAct = pd.name.equalsIgnoreCase(ProfileManager.getInstance().getActiveProfileName());
            addEntry(pd.name, isAct, pd.homeSlot);
            if (isAct) {
                activeIdx = i;
            }
        }
        reorderForActive(activeIdx);
    }

    private void addEntry(String name, boolean active, int homeSlot) {
        ProfileEntry entry = new ProfileEntry(name, active, homeSlot);
        entry.appear.set(0);
        entries.add(entry);
    }

    private void reorderForActive(int selectedIndex) {
        if (selectedIndex < 0 || selectedIndex >= entries.size()) {
            return;
        }
        ProfileEntry chosen = entries.get(selectedIndex);
        for (ProfileEntry e : entries) {
            e.active = (e == chosen);
        }

        List<ProfileEntry> others = new ArrayList<ProfileEntry>();
        for (ProfileEntry e : entries) {
            if (e != chosen) {
                others.add(e);
            }
        }

        for (int i = 0; i < others.size(); i++) {
            for (int j = i + 1; j < others.size(); j++) {
                if (others.get(j).homeSlot < others.get(i).homeSlot) {
                    ProfileEntry tmp = others.get(i);
                    others.set(i, others.get(j));
                    others.set(j, tmp);
                }
            }
        }

        entries.clear();
        entries.add(chosen);
        entries.addAll(others);

        int slot = 0;
        for (int i = 0; i < entries.size(); i++) {
            if (!entries.get(i).active) {
                if (entries.get(i).homeSlot < 0) {
                    entries.get(i).homeSlot = slot;
                }
            }
            slot++;
        }
    }

    
    public void initGui() {
        Keyboard.enableRepeatEvents(true);
        panelWidth = Math.min(366, width - 10);
        panelHeight = Math.min(228, height - 10);
        if (panel == null || !panel.isOpen()) {
            panel = new Panel(panelWidth, panelHeight);
        } else {
            double before = panel.shown();
            panel = new Panel(panelWidth, panelHeight);
            panel.jump(before);
        }
        for (ProfileEntry entry : entries) {
            entry.hasVisualY = false;
        }
    }

    
    public void onGuiClosed() {
        Keyboard.enableRepeatEvents(false);
        commitEdit();
        Config.save(moduleManager);
    }

    private int left() {
        return (width - panelWidth) / 2;
    }

    private int top() {
        return (height - panelHeight) / 2;
    }

    private static boolean touching() {
        return PointerInputAbstraction.isTouchMode();
    }

    
    public void drawScreen(int mouseX, int mouseY, float partialTicks) {
        if (panel.gone()) {
            mc.displayGuiScreen(new ClickGui(moduleManager));
            return;
        }

        drawBehind();

        int x = left();
        int y = top();
        panel.begin(x, y);
        drawSide(x, y, mouseX, mouseY);
        drawRight(x + SIDE + 6, y, panelWidth - SIDE - 12, mouseX, mouseY);
        panel.end();

        if (hand(mouseX, mouseY)) {
            Mouse.showCursor(EnumCursorType.HAND);
        }
    }

    private void drawBehind() {
        boolean blurring = mc.theWorld != null;
        if (mc.theWorld == null) {
            MainMenu.drawWorld();
        } else if (blurring && panel.isOpen()) {
            MenuBlur.draw(1);
        } else {
            MenuBlur.fadeOut(1);
        }
        dim.to(panel.isOpen() && !blurring ? 1 : 0);
        Rects.fill(0, 0, width, height, Colors.fade(0x40000000, dim.get()));
    }

    private void drawSide(int x, int y, int mouseX, int mouseY) {
        LOGO.draw(x + 9, y + 5, 18, Fade.color(Palette.TEXT));
        Words.big("Reflex", x + 31, y + 9.6, Fade.color(Palette.TEXT));

        createBtn.draw(x + 6, y + panelHeight - 42, SIDE - 6, mouseX, mouseY, false);
        backBtn.draw(x + 6, y + panelHeight - 23, SIDE - 6, mouseX, mouseY, false);
    }

    private int trashX(int rowX, int rowWidth) {
        return rowX + rowWidth - 6 - ICON_SIZE;
    }

    private int editX(int rowX, int rowWidth) {
        return trashX(rowX, rowWidth) - ICON_GAP - ICON_SIZE;
    }

    private int downloadX(int rowX, int rowWidth) {
        return editX(rowX, rowWidth) - ICON_GAP - ICON_SIZE;
    }

    private boolean overDownload(int rowX, int rowWidth, int rowY, int mouseX, int listY) {
        int dx = downloadX(rowX, rowWidth);
        int dy = iconY(rowY);
        return mouseX >= dx - 2 && mouseX < dx + ICON_SIZE + 2 && listY >= dy - 2 && listY < dy + ICON_SIZE + 2;
    }

    private int iconY(int rowY) {
        return rowY + (ROW_H - ICON_SIZE) / 2;
    }

    private boolean overTrash(int rowX, int rowWidth, int rowY, int mouseX, int listY) {
        int tx = trashX(rowX, rowWidth);
        int ty = iconY(rowY);
        return mouseX >= tx - 2 && mouseX < tx + ICON_SIZE + 2 && listY >= ty - 2 && listY < ty + ICON_SIZE + 2;
    }

    private boolean overEdit(int rowX, int rowWidth, int rowY, int mouseX, int listY) {
        int ex = editX(rowX, rowWidth);
        int ey = iconY(rowY);
        return mouseX >= ex - 2 && mouseX < ex + ICON_SIZE + 2 && listY >= ey - 2 && listY < ey + ICON_SIZE + 2;
    }

    private void drawRight(int x, int y, int width, int mouseX, int mouseY) {
        slideIn.to(1);
        double s = slideIn.get();
        double before = Fade.get();

        Words.big("Profiles", x + 1, y + 9.6, Fade.color(Palette.TEXT));

        int listTop = y + 29;
        int listTall = y + panelHeight - 6 - listTop;
        int contentTall = entries.isEmpty() ? 0 : entries.size() * (ROW_H + ROW_GAP) - ROW_GAP;

        Fade.set(before * s);
        list.begin(x, listTop, width, listTall, contentTall);
        int listY = list.mouse(mouseX, mouseY);

        for (int i = 0; i < entries.size(); i++) {
            ProfileEntry entry = entries.get(i);
            entry.appear.to(1);
            entry.activeAnim.to(entry.active ? 1 : 0);

            double a = entry.appear.get();
            double targetY = listTop + i * (ROW_H + ROW_GAP) + 6 * (1 - a);
            if (!entry.hasVisualY) {
                entry.visualY = targetY;
                entry.hasVisualY = true;
            } else {
                entry.visualY += (targetY - entry.visualY) * 0.25;
                if (Math.abs(targetY - entry.visualY) < 0.05) {
                    entry.visualY = targetY;
                }
            }

            int rowY = (int) Math.round(entry.visualY);
            boolean rowHovered = (!pressed || !list.moves() || !touching())
                    && mouseX >= x && mouseX < x + width && listY >= rowY && listY < rowY + ROW_H;
            entry.hoverAnim.to(rowHovered ? 1 : 0);

            boolean downloadHovered = rowHovered && overDownload(x, width, rowY, mouseX, listY);
            boolean editHovered = rowHovered && overEdit(x, width, rowY, mouseX, listY);
            boolean trashHovered = rowHovered && overTrash(x, width, rowY, mouseX, listY);
            entry.downloadHover.to(downloadHovered ? 1 : 0);
            entry.editHover.to(editHovered ? 1 : 0);
            entry.trashHover.to(trashHovered ? 1 : 0);

            int baseBg = Colors.mix(0x16FFFFFF, 0x28FFFFFF, entry.hoverAnim.get());
            int bg = Colors.mix(baseBg, Palette.PANEL, entry.activeAnim.get());

            double rowFade = Fade.get();
            Fade.set(rowFade * a);

            Rects.rounded(x, rowY, width, ROW_H, Style.ROUND, Fade.color(bg));

            if (editing == entry) {
                String shownEdit = editBuffer + "_";
                Words.draw(shownEdit, x + 8, rowY + 7, Fade.color(Palette.TEXT));
            } else {
                Words.draw(entry.name, x + 8, rowY + 7, Fade.color(Palette.TEXT));
            }

            int tx = trashX(x, width);
            int ex = editX(x, width);
            int dx = downloadX(x, width);
            int iy = iconY(rowY);

            if (entry.activeAnim.get() > 0.01) {
                double prev = Fade.get();
                Fade.set(prev * entry.activeAnim.get());
                Words.draw("ACTIVE", dx - 44, rowY + 7, Fade.color(Palette.QUIET));
                Fade.set(prev);
            }

            double actionVisibility = Math.max(entry.hoverAnim.get(), editing == entry ? 1.0 : 0.0);
            if (actionVisibility > 0.01) {
                double prev = Fade.get();
                Fade.set(prev * actionVisibility);
                if (entry.downloadHover.get() > 0.01) {
                    int dlBg = Colors.mix(0x00000000, 0x30FFFFFF, entry.downloadHover.get());
                    Rects.rounded(dx - 2, iy - 2, ICON_SIZE + 4, ICON_SIZE + 4, Style.ROUND, Fade.color(dlBg));
                }
                int dlTint = Colors.mix(Palette.QUIET, Palette.TEXT, entry.downloadHover.get());
                DOWNLOAD.middle(dx + ICON_SIZE / 2.0, iy + ICON_SIZE / 2.0, 10, Fade.color(dlTint));
                if (entry.editHover.get() > 0.01) {
                    int editBg = Colors.mix(0x00000000, 0x30FFFFFF, entry.editHover.get());
                    Rects.rounded(ex - 2, iy - 2, ICON_SIZE + 4, ICON_SIZE + 4, Style.ROUND, Fade.color(editBg));
                }
                int editTint = Colors.mix(Palette.QUIET, Palette.TEXT, entry.editHover.get());
                EDIT.middle(ex + ICON_SIZE / 2.0, iy + ICON_SIZE / 2.0, 10, Fade.color(editTint));
                Fade.set(prev);
            }

            if (entry.hoverAnim.get() > 0.01) {
                double prev = Fade.get();
                Fade.set(prev * entry.hoverAnim.get());
                if (entry.trashHover.get() > 0.01) {
                    int trashBg = Colors.mix(0x00000000, 0x38FF5555, entry.trashHover.get());
                    Rects.rounded(tx - 2, iy - 2, ICON_SIZE + 4, ICON_SIZE + 4, Style.ROUND, Fade.color(trashBg));
                }
                int trashTint = Colors.mix(Palette.QUIET, 0xFFFF6B6B, entry.trashHover.get());
                TRASH.middle(tx + ICON_SIZE / 2.0, iy + ICON_SIZE / 2.0, 10, Fade.color(trashTint));
                Fade.set(prev);
            }

            Fade.set(rowFade);
        }

        list.end();
        Fade.set(before);
    }

    private boolean hand(int mouseX, int mouseY) {
        int listY = list.mouse(mouseX, mouseY);
        if (listY == -9999) {
            return false;
        }
        int x = left() + SIDE + 6;
        int width = panelWidth - SIDE - 12;
        for (int i = 0; i < entries.size(); i++) {
            ProfileEntry entry = entries.get(i);
            int rowY = (int) Math.round(entry.visualY);
            if (mouseX >= x && mouseX < x + width && listY >= rowY && listY < rowY + ROW_H) {
                return true;
            }
        }
        return false;
    }

    
    protected void mouseClicked(int mouseX, int mouseY, int button) {
        if (button != 0 && button != 12345 || !panel.isOpen()) {
            return;
        }
        pressed = true;
        pressX = mouseX;
        pressY = mouseY;
        list.grab(mouseX, mouseY);
    }

    
    protected void mouseClickMove(int mouseX, int mouseY, int button, long time) {
        list.drag(mouseY);
    }

    
    protected void mouseReleased(int mouseX, int mouseY, int button) {
        if (button != 0 && button != 12345 || !pressed) {
            return;
        }
        pressed = false;
        boolean moved = list.drop();
        if (!moved) {
            click(pressX, pressY);
        }
    }

    private void commitEdit() {
        if (editing != null) {
            String oldName = editing.name;
            String trimmed = editBuffer.trim();
            if (!trimmed.isEmpty()) {
                editing.name = trimmed;
                ProfileManager.getInstance().renameProfile(oldName, trimmed, moduleManager);
            }
            editing = null;
            editBuffer = "";
        }
    }

    private void click(int mouseX, int mouseY) {
        int x = left();
        int y = top();
        if (mouseX < x || mouseX >= x + panelWidth || mouseY < y || mouseY >= y + panelHeight) {
            commitEdit();
            panel.close();
            return;
        }

        if (backBtn.click(mouseX, mouseY)) {
            commitEdit();
            mc.displayGuiScreen(new ClickGui(moduleManager));
            return;
        }
        if (createBtn.click(mouseX, mouseY)) {
            commitEdit();
            int nextSlot = entries.size();
            String nextName = "Profile " + (nextSlot + 1);
            ProfileManager.ProfileData created = ProfileManager.getInstance().createProfile(nextName, true, moduleManager);
            addEntry(created.name, true, created.homeSlot);
            int createdIndex = entries.size() - 1;
            reorderForActive(createdIndex);
            return;
        }

        int listY = list.mouse(mouseX, mouseY);
        if (listY == -9999) {
            commitEdit();
            return;
        }
        int rx = x + SIDE + 6;
        int rw = panelWidth - SIDE - 12;
        for (int i = 0; i < entries.size(); i++) {
            ProfileEntry entry = entries.get(i);
            int rowY = (int) Math.round(entry.visualY);
            if (mouseX >= rx && mouseX < rx + rw && listY >= rowY && listY < rowY + ROW_H) {
                if (overDownload(rx, rw, rowY, mouseX, listY)) {
                    commitEdit();
                    ProfileManager.getInstance().downloadProfileAsJson(entry.name, moduleManager);
                    return;
                }
                if (overEdit(rx, rw, rowY, mouseX, listY)) {
                    if (editing == entry) {
                        commitEdit();
                    } else {
                        commitEdit();
                        editing = entry;
                        editBuffer = entry.name;
                    }
                    return;
                }
                if (overTrash(rx, rw, rowY, mouseX, listY)) {
                    if (editing == entry) {
                        editing = null;
                        editBuffer = "";
                    }
                    ProfileManager.getInstance().deleteProfile(entry.name, moduleManager);
                    boolean wasActive = entry.active;
                    entries.remove(i);
                    if (wasActive && !entries.isEmpty()) {
                        reorderForActive(0);
                    }
                    return;
                }

                commitEdit();
                if (!entry.active) {
                    ProfileManager.getInstance().setActiveProfile(entry.name, moduleManager);
                    reorderForActive(i);
                }
                return;
            }
        }

        commitEdit();
    }

    
    public void handleMouseInput() throws IOException {
        super.handleMouseInput();
        int wheel = Mouse.getEventDWheel();
        if (wheel != 0) {
            list.wheel(wheel > 0 ? 1 : -1);
        }
    }

    
    protected void keyTyped(char letter, int code) {
        if (editing != null) {
            if (code == KeyboardConstants.KEY_RETURN || code == KeyboardConstants.KEY_NUMPADENTER) {
                commitEdit();
                return;
            }
            if (code == KeyboardConstants.KEY_ESCAPE) {
                editing = null;
                editBuffer = "";
                return;
            }
            if (code == KeyboardConstants.KEY_BACK) {
                if (!editBuffer.isEmpty()) {
                    editBuffer = editBuffer.substring(0, editBuffer.length() - 1);
                }
                return;
            }
            if (letter >= 32 && letter != 127 && editBuffer.length() < 24) {
                editBuffer += letter;
            }
            return;
        }

        if (code == 1) {
            panel.close();
        }
    }

    
    public boolean doesGuiPauseGame() {
        return false;
    }
}