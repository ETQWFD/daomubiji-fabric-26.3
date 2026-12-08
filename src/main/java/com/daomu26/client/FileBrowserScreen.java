package com.daomu26.client;

import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.function.Consumer;
import java.util.stream.Stream;

/**
 * 游戏内文件选择器：不调用 AWT FileDialog，避免在 Minecraft 里弹不出来/被 GLFW 挡住。
 * 单击文件夹进入，单击文件直接回调；Esc 取消。
 */
public final class FileBrowserScreen extends Screen {
    private static final int PANEL = 0xF21B1B1B;
    private static final int CARD = 0xF22B2B2B;
    private static final int CARD_HOVER = 0xF23A3A3A;
    private static final int TEXT = 0xFFF3F3F3;
    private static final int MUTED = 0xFFA0A0A0;
    private static final int ACCENT = 0xFF4CC2FF;

    private record Entry(Path path, boolean directory) {
    }

    private final String title;
    private final Set<String> extensions;
    private final Consumer<Path> onPick;
    private final List<Entry> entries = new ArrayList<>();
    private Path directory;
    private int scroll;
    private int selected;
    private String toast = "";
    private long toastUntil;
    private boolean pollMouseDown;
    private boolean mouseInit;

    public FileBrowserScreen(String title, Path start, Set<String> extensions, Consumer<Path> onPick) {
        super(Component.literal(title));
        this.title = title;
        this.extensions = extensions;
        this.onPick = onPick;
        Path base = start;
        if (base == null || !Files.isDirectory(base)) {
            base = FabricLoader.getInstance().getGameDir();
        }
        this.directory = base;
        refresh();
    }

    private void refresh() {
        entries.clear();
        selected = 0;
        scroll = 0;
        try {
            Path parent = directory.getParent();
            if (parent != null) {
                entries.add(new Entry(parent, true));
            }
            try (Stream<Path> stream = Files.list(directory)) {
                List<Path> dirs = new ArrayList<>();
                List<Path> files = new ArrayList<>();
                stream.forEach(p -> {
                    String name = p.getFileName().toString();
                    if (name.startsWith(".")) return;
                    if (Files.isDirectory(p)) {
                        dirs.add(p);
                    } else if (matches(p)) {
                        files.add(p);
                    }
                });
                dirs.sort(Comparator.comparing(p -> p.getFileName().toString().toLowerCase(Locale.ROOT)));
                files.sort(Comparator.comparing(p -> p.getFileName().toString().toLowerCase(Locale.ROOT)));
                for (Path p : dirs) entries.add(new Entry(p, true));
                for (Path p : files) entries.add(new Entry(p, false));
            }
        } catch (Throwable t) {
            toast("目录读取失败：" + t.getClass().getSimpleName());
        }
    }

    private boolean matches(Path p) {
        if (extensions == null || extensions.isEmpty()) return true;
        String name = p.getFileName().toString().toLowerCase(Locale.ROOT);
        return extensions.stream().anyMatch(name::endsWith);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    private int panelW() {
        return Math.min(620, Math.max(300, Minecraft.getInstance().getWindow().getGuiScaledWidth() - 40));
    }

    private int panelH() {
        return Math.min(420, Math.max(240, Minecraft.getInstance().getWindow().getGuiScaledHeight() - 40));
    }

    private int rowHeight() {
        return 20;
    }

    private int maxRows() {
        return Math.max(3, (panelH() - 116) / rowHeight());
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float partialTick) {
        int w = g.guiWidth();
        int h = g.guiHeight();
        g.fill(0, 0, w, h, 0x99000000);
        int pw = panelW();
        int ph = panelH();
        int px = (w - pw) / 2;
        int py = (h - ph) / 2;
        g.fill(px, py, px + pw, py + ph, PANEL);
        g.fill(px, py, px + pw, py + 3, ACCENT);
        g.text(this.font, Component.literal(title), px + 16, py + 12, TEXT, false);
        g.text(this.font, Component.literal(shortPath(directory, pw - 32)), px + 16, py + 26, MUTED, false);

        // 快捷目录：结构文件通常放在下载/桌面，不必从游戏目录一层层往上翻。
        int qy = py + 38;
        quickButton(g, px + 16, qy, 58, 14, "主目录", mouseX, mouseY);
        quickButton(g, px + 78, qy, 46, 14, "下载", mouseX, mouseY);
        quickButton(g, px + 128, qy, 46, 14, "桌面", mouseX, mouseY);
        quickButton(g, px + 178, qy, 54, 14, "结构库", mouseX, mouseY);

        int listX = px + 16;
        int listY = py + 56;
        int lw = pw - 32;
        int rh = rowHeight();
        int rows = maxRows();
        if (entries.isEmpty()) {
            g.text(this.font, Component.literal("这个文件夹里没有匹配的文件"), listX + 4, listY + 8, MUTED, false);
        }
        for (int i = 0; i < rows; i++) {
            int index = scroll + i;
            if (index >= entries.size()) break;
            Entry e = entries.get(index);
            int y = listY + i * rh;
            boolean hover = mouseX >= listX && mouseX < listX + lw && mouseY >= y && mouseY < y + rh - 2;
            int bg = index == selected ? 0xFF234A63 : hover ? CARD_HOVER : CARD;
            g.fill(listX, y, listX + lw, y + rh - 2, bg);
            String prefix = e.directory ? "[目录] " : "      ";
            g.text(this.font, Component.literal(prefix + e.path.getFileName()), listX + 8, y + 6,
                    e.directory ? ACCENT : TEXT, false);
            if (!e.directory) {
                try {
                    long size = Files.size(e.path);
                    String s = size < 1024 ? size + " B" : (size / 1024) + " KB";
                    g.text(this.font, Component.literal(s), listX + lw - this.font.width(s) - 8, y + 6, MUTED, false);
                } catch (Throwable ignored) {
                }
            }
        }
        if (entries.size() > rows) {
            g.text(this.font, Component.literal("滚轮翻页  " + (scroll + 1) + "-"
                    + Math.min(entries.size(), scroll + rows) + " / " + entries.size()),
                    listX, py + ph - 48, MUTED, false);
        }

        int by = py + ph - 30;
        button(g, px + 16, by, 86, 20, "上一级", mouseX, mouseY, directory.getParent() != null);
        button(g, px + 108, by, 70, 20, "刷新", mouseX, mouseY, true);
        button(g, px + pw - 86, by, 70, 20, "取消", mouseX, mouseY, true);
        if (!toast.isEmpty() && System.currentTimeMillis() < toastUntil) {
            g.text(this.font, Component.literal(toast), px + 190, by + 6, ACCENT, false);
        }
    }

    private String shortPath(Path p, int maxWidth) {
        String body = p.toString();
        // 只保留末尾的路径段；每轮一定截短，避免路径里出现 "/" 时死循环。
        while (this.font.width("..." + body) > maxWidth && body.length() > 4) {
            int cut = body.indexOf(java.io.File.separatorChar, 1);
            body = cut > 0 ? body.substring(cut) : body.substring(1);
        }
        String out = "..." + body;
        return this.font.width(out) <= maxWidth ? out : body;
    }

    private void quickButton(GuiGraphicsExtractor g, int x, int y, int w, int h, String label,
                             int mouseX, int mouseY) {
        boolean hover = mouseX >= x && mouseX < x + w && mouseY >= y && mouseY < y + h;
        g.fill(x, y, x + w, y + h, hover ? 0xFF2A526B : 0xFF172A38);
        g.text(this.font, Component.literal(label), x + (w - this.font.width(label)) / 2, y + 3,
                0xFF8FDCFF, false);
    }

    private void button(GuiGraphicsExtractor g, int x, int y, int w, int h, String label,
                        int mouseX, int mouseY, boolean enabled) {
        boolean hover = enabled && mouseX >= x && mouseX < x + w && mouseY >= y && mouseY < y + h;
        g.fill(x, y, x + w, y + h, enabled ? (hover ? CARD_HOVER : CARD) : 0xFF202020);
        g.text(this.font, Component.literal(label), x + (w - this.font.width(label)) / 2, y + 6,
                enabled ? TEXT : 0xFF666666, false);
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        if (event.button() != 1 && event.button() != 0) return super.mouseClicked(event, doubleClick);
        for (double[] p : ClickHelper.standardCandidates(event.x(), event.y())) {
            if (hit((int) p[0], (int) p[1])) return true;
        }
        return super.mouseClicked(event, doubleClick);
    }

    /**
     * 26.3 在部分环境不会把鼠标点击派发给自定义 Screen；轮询左键做兜底，
     * 让文件选择器和结构库在游戏里真的能点。
     */
    @Override
    public void tick() {
        super.tick();
        Minecraft mc = Minecraft.getInstance();
        boolean down = mc.mouseHandler.isLeftPressed();
        if (!mouseInit) {
            mouseInit = true;
            pollMouseDown = down;
            return;
        }
        if (down && !pollMouseDown) {
            double mx = mc.mouseHandler.getScaledXPos(mc.getWindow());
            double my = mc.mouseHandler.getScaledYPos(mc.getWindow());
            hit((int) mx, (int) my);
        }
        pollMouseDown = down;
    }

    private boolean hit(int mx, int my) {
        Minecraft mc = Minecraft.getInstance();
        int w = mc.getWindow().getGuiScaledWidth();
        int h = mc.getWindow().getGuiScaledHeight();
        int pw = panelW();
        int ph = panelH();
        int px = (w - pw) / 2;
        int py = (h - ph) / 2;

        int listX = px + 16;
        int listY = py + 56;
        int lw = pw - 32;
        int rh = rowHeight();
        int rows = maxRows();

        // 快捷目录（下载/桌面/主目录/结构库）
        int qy = py + 38;
        if (my >= qy - 3 && my < qy + 17) {
            Path home = Path.of(System.getProperty("user.home", "."));
            if (mx >= px + 16 - 3 && mx < px + 74 + 3) {
                setDirectory(home);
                return true;
            }
            if (mx >= px + 78 - 3 && mx < px + 124 + 3) {
                setDirectory(home.resolve("Downloads"));
                return true;
            }
            if (mx >= px + 128 - 3 && mx < px + 174 + 3) {
                setDirectory(home.resolve("Desktop"));
                return true;
            }
            if (mx >= px + 178 - 3 && mx < px + 232 + 3) {
                setDirectory(StructureImporter.libraryDir());
                return true;
            }
        }

        if (mx >= listX && mx < listX + lw && my >= listY && my < listY + rows * rh) {
            int index = scroll + (my - listY) / rh;
            if (index >= 0 && index < entries.size()) {
                Entry e = entries.get(index);
                selected = index;
                if (e.directory) {
                    directory = e.path;
                    refresh();
                } else {
                    onPick.accept(e.path);
                }
                return true;
            }
        }

        int by = py + ph - 30;
        if (my >= by && my < by + 20) {
            if (mx >= px + 16 && mx < px + 102 && directory.getParent() != null) {
                directory = directory.getParent();
                refresh();
                return true;
            }
            if (mx >= px + 108 && mx < px + 178) {
                refresh();
                return true;
            }
            if (mx >= px + pw - 86 && mx < px + pw - 16) {
                Minecraft.getInstance().setScreenAndShow(null);
                return true;
            }
        }
        return false;
    }

    private void setDirectory(Path p) {
        try {
            if (p != null && Files.isDirectory(p)) {
                directory = p;
                refresh();
                return;
            }
        } catch (Throwable ignored) {
        }
        toast("目录不存在：" + (p == null ? "?" : p.getFileName()));
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        int rows = maxRows();
        int max = Math.max(0, entries.size() - rows);
        if (scrollY > 0) scroll = Math.max(0, scroll - 1);
        else if (scrollY < 0) scroll = Math.min(max, scroll + 1);
        return true;
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        int k = event.key();
        int keyCode = event.keycode();
        if (k == 256 || keyCode == 256 || k == 41 || keyCode == 27) {
            Minecraft.getInstance().setScreenAndShow(null);
            return true;
        }
        if (k == 264 || keyCode == 264) {
            selected = Math.min(entries.size() - 1, selected + 1);
            if (selected >= scroll + maxRows()) scroll = selected - maxRows() + 1;
            return true;
        }
        if (k == 265 || keyCode == 265) {
            selected = Math.max(0, selected - 1);
            if (selected < scroll) scroll = selected;
            return true;
        }
        if (k == 257 || keyCode == 257 || k == 335 || keyCode == 335) {
            if (selected >= 0 && selected < entries.size()) {
                Entry e = entries.get(selected);
                if (e.directory) {
                    directory = e.path;
                    refresh();
                } else {
                    onPick.accept(e.path);
                }
            }
            return true;
        }
        if (k == 259 || keyCode == 259) {
            if (directory.getParent() != null) {
                directory = directory.getParent();
                refresh();
            }
            return true;
        }
        return super.keyPressed(event);
    }

    private void toast(String s) {
        toast = s;
        toastUntil = System.currentTimeMillis() + 2500;
    }
}
