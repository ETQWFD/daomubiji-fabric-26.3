package com.daomu26.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.network.chat.Component;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * 结构库：内置 32K 结构 + 用户导入的 .nbt/.snbt/.mcstructure/.mbt。
 * 选中后可在右侧看到尺寸、方块数、调色板和逐层俯视预览，再决定放置。
 */
public final class DefaultStructuresScreen extends Screen {
    private static final int PANEL = 0xF21B1B1B;
    private static final int CARD = 0xF22B2B2B;
    private static final int CARD_HOVER = 0xF23A3A3A;
    private static final int SELECT = 0xFF1E4C62;
    private static final int TEXT = 0xFFF3F3F3;
    private static final int MUTED = 0xFFA0A0A0;
    private static final int ACCENT = 0xFF4CC2FF;
    private static final int WARN = 0xFFFFB36B;
    private static final int ERROR = 0xFFFF6B6B;

    private record Row(Path file, boolean builtin, StructureImporter.Info info) {
    }

    private final List<Row> rows = new ArrayList<>();
    private int selected;
    private int scroll;
    private int previewLayer;
    private String toast = "";
    private long toastUntil;
    private boolean pollMouseDown;
    private boolean mouseInit;

    public DefaultStructuresScreen() {
        this(null);
    }

    public DefaultStructuresScreen(Path select) {
        super(Component.literal("结构库"));
        refresh(select);
    }

    private void refresh(Path select) {
        rows.clear();
        Path wanted = select == null ? null : select.toAbsolutePath().normalize();
        int index = 0;
        for (Path file : StructureImporter.listLibrary()) {
            boolean builtin = isBuiltin(file);
            StructureImporter.Info info = StructureImporter.inspect(file, builtin);
            rows.add(new Row(file, builtin, info));
            if (wanted != null && file.toAbsolutePath().normalize().equals(wanted)) {
                selected = index;
            }
            index++;
        }
        if (selected >= rows.size()) selected = Math.max(0, rows.size() - 1);
        previewLayer = 0;
    }

    private boolean isBuiltin(Path file) {
        String name = file.getFileName().toString();
        for (String d : StructureImporter.DEFAULT_STRUCTURES) {
            if (d.equalsIgnoreCase(name)) return true;
        }
        return false;
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    private int[] panel() {
        Minecraft mc = Minecraft.getInstance();
        int w = mc.getWindow().getGuiScaledWidth();
        int h = mc.getWindow().getGuiScaledHeight();
        int pw = Math.min(720, w - 24);
        int ph = Math.min(440, h - 24);
        return new int[]{(w - pw) / 2, (h - ph) / 2, pw, ph};
    }

    private int rowHeight() {
        return 22; // 紧凑行高：小窗口也能一次看到 5 个结构，减少“翻页找东西”
    }

    private int maxRows() {
        int[] r = panel();
        return Math.max(3, (r[3] - 108) / rowHeight());
    }

    private Row current() {
        return selected >= 0 && selected < rows.size() ? rows.get(selected) : null;
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float partialTick) {
        int w = g.guiWidth();
        int h = g.guiHeight();
        g.fill(0, 0, w, h, 0x99000000);
        int[] r = panel();
        int px = r[0], py = r[1], pw = r[2], ph = r[3];
        g.fill(px, py, px + pw, py + ph, PANEL);
        g.fill(px, py, px + pw, py + 3, ACCENT);
        g.text(this.font, Component.literal("结构库"), px + 16, py + 12, TEXT, false);
        g.text(this.font, Component.literal("内置 + 自定义 · 支持 .nbt / .snbt / .mcstructure / .mbt · 选中即可预览"),
                px + 16, py + 27, MUTED, false);
        g.text(this.font, Component.literal(rows.size() + " 个结构"), px + pw - 16 - this.font.width(rows.size() + " 个结构"),
                py + 12, MUTED, false);

        int listX = px + 14;
        int listY = py + 48;
        int listW = Math.min(300, Math.max(190, (int) (pw * 0.44)));
        int rh = rowHeight();
        int rowsVisible = maxRows();
        if (rows.isEmpty()) {
            g.text(this.font, Component.literal("结构库为空：点下面“导入文件”"), listX + 4, listY + 8, MUTED, false);
        }
        int end = Math.min(rows.size(), scroll + rowsVisible);
        for (int i = scroll; i < end; i++) {
            Row row = rows.get(i);
            int y = listY + (i - scroll) * rh;
            boolean hover = mouseX >= listX && mouseX < listX + listW && mouseY >= y && mouseY < y + rh - 3;
            g.fill(listX, y, listX + listW, y + rh - 3, i == selected ? SELECT : (hover ? CARD_HOVER : CARD));
            String tag = row.builtin ? "内置" : "自定义";
            g.text(this.font, Component.literal((i == selected ? "▸ " : "  ") + row.info.name()),
                    listX + 8, y + 5, i == selected ? ACCENT : TEXT, false);
            String meta = row.info.valid()
                    ? row.info.dimensions() + " · " + row.info.blocks() + " 方块 · " + tag
                    : "读取失败 · " + tag;
            g.text(this.font, Component.literal(meta), listX + 8, y + 13,
                    row.info.valid() ? MUTED : ERROR, false);
        }
        if (rows.size() > rowsVisible) {
            g.text(this.font, Component.literal("滚轮翻页  " + (scroll + 1) + "-" + end + " / " + rows.size()),
                    listX, py + ph - 58, MUTED, false);
        }

        int detailX = listX + listW + 12;
        int detailW = px + pw - 14 - detailX;
        int detailY = listY;
        int detailH = ph - 78;
        drawDetail(g, detailX, detailY, detailW, detailH, mouseX, mouseY);

        int by = py + ph - 32;
        button(g, px + 14, by, 76, 20, "导入结构", mouseX, mouseY, true);
        button(g, px + 94, by, 42, 20, "系统", mouseX, mouseY, true);
        button(g, px + 140, by, 64, 20, "放置选中", mouseX, mouseY, current() != null && current().info.valid());
        button(g, px + 208, by, 86, 20, "结构方块加载", mouseX, mouseY, current() != null && current().info.valid());
        button(g, px + 298, by, 38, 20, "刷新", mouseX, mouseY, true);
        button(g, px + 340, by, 40, 20, "返回", mouseX, mouseY, true);

        if (!toast.isEmpty() && System.currentTimeMillis() < toastUntil) {
            g.text(this.font, Component.literal(fit(toast, pw - 28)), px + 14, by - 16, ACCENT, false);
        }
    }

    private void drawDetail(GuiGraphicsExtractor g, int x, int y, int w, int h, int mouseX, int mouseY) {
        g.fill(x, y, x + w, y + h, 0xF2181818);
        Row row = current();
        if (row == null) {
            g.text(this.font, Component.literal("左侧选择一个结构"), x + 12, y + 12, MUTED, false);
            return;
        }
        g.text(this.font, Component.literal(row.info.name()), x + 12, y + 8, ACCENT, false);
        String file = shortPath(row.file, Math.max(80, w - 24));
        g.text(this.font, Component.literal(file), x + 12, y + 21, MUTED, false);
        if (!row.info.valid()) {
            g.text(this.font, Component.literal("无法读取："), x + 12, y + 40, ERROR, false);
            g.text(this.font, Component.literal(row.info.error() == null ? "未知错误" : row.info.error()),
                    x + 12, y + 54, ERROR, false);
            if (row.file.getFileName().toString().toLowerCase(Locale.ROOT).endsWith(".mbt")) {
                g.text(this.font, Component.literal("已尝试小端 Bedrock NBT / 普通 NBT / SNBT 三种解析。"),
                        x + 12, y + 72, WARN, false);
            }
            return;
        }

        g.text(this.font, Component.literal("尺寸 " + row.info.dimensions()
                + "    方块 " + row.info.blocks() + "    调色板 " + row.info.palette()),
                x + 12, y + 36, TEXT, false);
        g.text(this.font, Component.literal(row.builtin ? "内置结构，可反复放置/导出"
                        : "自定义结构，已复制到结构库，重启后仍保留"),
                x + 12, y + 49, MUTED, false);

        int previewX = x + 12;
        int previewY = y + 60;
        int previewW = w - 24;
        int previewH = h - 82;
        if (previewH < 24) {
            g.text(this.font, Component.literal("窗口高度不足，放大窗口或降低 GUI 缩放后可看预览"),
                    x + 12, y + 62, WARN, false);
            return;
        }
        drawPreview(g, row.info.tag(), previewX, previewY, previewW, previewH);

        if (!row.info.valid()) return;
        int layer = Math.max(0, Math.min(row.info.sizeY() - 1, previewLayer));
        int lx = x + 12;
        int ly = y + h - 17;
        g.text(this.font, Component.literal("俯视第 " + (layer + 1) + " / " + row.info.sizeY() + " 层"),
                lx, ly, MUTED, false);
        button(g, x + w - 104, ly - 5, 42, 15, "上层", mouseX, mouseY, layer < row.info.sizeY() - 1);
        button(g, x + w - 58, ly - 5, 42, 15, "下层", mouseX, mouseY, layer > 0);
    }

    /** 逐层俯视预览；颜色由方块 Name+Properties 稳定哈希得到。 */
    private void drawPreview(GuiGraphicsExtractor g, CompoundTag tag, int x, int y, int w, int h) {
        g.fill(x, y, x + w, y + h, 0xFF0E0E0E);
        if (tag == null) return;
        ListTag size = tag.getListOrEmpty("size");
        int sx = size.size() > 0 ? size.getInt(0).orElse(0) : 0;
        int sy = size.size() > 1 ? size.getInt(1).orElse(0) : 0;
        int sz = size.size() > 2 ? size.getInt(2).orElse(0) : 0;
        if (sx <= 0 || sy <= 0 || sz <= 0) return;
        int layer = Math.max(0, Math.min(sy - 1, previewLayer));

        ListTag palette = tag.getListOrEmpty("palette");
        int cell = Math.max(1, Math.min(14, Math.min((w - 16) / Math.max(1, sx), (h - 16) / Math.max(1, sz))));
        int gridW = cell * sx;
        int gridH = cell * sz;
        int gx = x + (w - gridW) / 2;
        int gy = y + (h - gridH) / 2;
        g.fill(gx - 1, gy - 1, gx + gridW + 1, gy + gridH + 1, 0xFF2A2A2A);

        ListTag blocks = tag.getListOrEmpty("blocks");
        int drawn = 0;
        for (int i = 0; i < blocks.size(); i++) {
            CompoundTag b = blocks.getCompoundOrEmpty(i);
            ListTag pos = b.getListOrEmpty("pos");
            if (pos.size() < 3) continue;
            int bx = pos.getInt(0).orElse(0);
            int by = pos.getInt(1).orElse(0);
            int bz = pos.getInt(2).orElse(0);
            if (by != layer) continue;
            if (bx < 0 || bx >= sx || bz < 0 || bz >= sz) continue;
            int state = b.getInt("state").orElse(0);
            String name = palette.size() > state ? palette.getCompoundOrEmpty(state).getString("Name").orElse("minecraft:air") : "minecraft:air";
            int color = colorFor(palette, state, name);
            int cx = gx + bx * cell;
            int cy = gy + bz * cell;
            g.fill(cx, cy, cx + Math.max(1, cell - 1), cy + Math.max(1, cell - 1), color);
            drawn++;
        }
        if (drawn == 0) {
            g.text(this.font, Component.literal("这一层没有方块；用“上层/下层”切换"),
                    x + 8, y + 8, MUTED, false);
        }
        if (cell <= 2) {
            g.text(this.font, Component.literal("预览已缩小"), x + 8, y + h - 14, MUTED, false);
        }
    }

    private int colorFor(ListTag palette, int state, String name) {
        if (name.endsWith(":air") || name.endsWith(":cave_air") || name.endsWith(":void_air")) {
            return 0x00000000;
        }
        int hash = name.hashCode();
        if (palette.size() > state) {
            CompoundTag p = palette.getCompoundOrEmpty(state);
            hash = hash * 31 + p.getCompoundOrEmpty("Properties").toString().hashCode();
        }
        int r = 60 + Math.abs(hash) % 170;
        int gg = 60 + Math.abs(hash / 13) % 160;
        int b = 70 + Math.abs(hash / 29) % 150;
        return 0xFF000000 | (r << 16) | (gg << 8) | b;
    }

    private void button(GuiGraphicsExtractor g, int x, int y, int w, int h, String label,
                        int mouseX, int mouseY, boolean enabled) {
        boolean hover = enabled && mouseX >= x && mouseX < x + w && mouseY >= y && mouseY < y + h;
        g.fill(x, y, x + w, y + h, enabled ? (hover ? CARD_HOVER : CARD) : 0xFF202020);
        g.text(this.font, Component.literal(label), x + (w - this.font.width(label)) / 2, y + 6,
                enabled ? TEXT : 0xFF666666, false);
    }

    private String shortPath(Path p, int maxWidth) {
        String body = p.toString();
        // 每轮必须变短：只追加一次 "..."，否则 path 开头有 "/" 时循环不收敛。
        while (this.font.width("..." + body) > maxWidth && body.length() > 4) {
            int cut = body.indexOf(java.io.File.separatorChar, 1);
            body = cut > 0 ? body.substring(cut) : body.substring(1);
        }
        String out = "..." + body;
        return this.font.width(out) <= maxWidth ? out : body;
    }

    private int[] mouse(MouseButtonEvent event) {
        Minecraft mc = Minecraft.getInstance();
        int w = mc.getWindow().getGuiScaledWidth();
        int h = mc.getWindow().getGuiScaledHeight();
        double ex = event.x();
        double ey = event.y();
        if (ex > w || ey > h) {
            ex = ex * w / Math.max(1, mc.getWindow().getWidth());
            ey = ey * h / Math.max(1, mc.getWindow().getHeight());
        }
        return new int[]{(int) ex, (int) ey};
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        if (event.button() != 0 && event.button() != 1) return super.mouseClicked(event, doubleClick);
        for (double[] p : ClickHelper.standardCandidates(event.x(), event.y())) {
            if (hit((int) p[0], (int) p[1])) return true;
        }
        return super.mouseClicked(event, doubleClick);
    }

    /** 26.3 某些环境不派发自定义 Screen 的鼠标事件，用轮询兜底。 */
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
        int[] r = panel();
        int px = r[0], py = r[1], pw = r[2], ph = r[3];
        int listX = px + 14;
        int listY = py + 48;
        int listW = Math.min(300, Math.max(190, (int) (pw * 0.44)));
        int rowsVisible = maxRows();
        if (mx >= listX && mx < listX + listW && my >= listY && my < listY + rowsVisible * rowHeight()) {
            int index = scroll + (my - listY) / rowHeight();
            if (index >= 0 && index < rows.size()) {
                selected = index;
                previewLayer = 0;
                return true;
            }
        }

        int detailX = listX + listW + 12;
        int detailW = px + pw - 14 - detailX;
        int detailH = ph - 78;
        int detailY = listY;
        int ly = detailY + detailH - 17;
        if (current() != null && current().info.valid()) {
            int layer = Math.max(0, Math.min(current().info.sizeY() - 1, previewLayer));
            if (my >= ly - 5 && my < ly + 12) {
                if (mx >= detailX + detailW - 104 && mx < detailX + detailW - 62) {
                    previewLayer = Math.min(current().info.sizeY() - 1, layer + 1);
                    return true;
                }
                if (mx >= detailX + detailW - 58 && mx < detailX + detailW - 16) {
                    previewLayer = Math.max(0, layer - 1);
                    return true;
                }
            }
        }

        int by = py + ph - 32;
        if (my >= by - 4 && my < by + 24) {
            if (mx >= px + 14 - 4 && mx < px + 90 + 4) {
                openImport();
                return true;
            }
            if (mx >= px + 94 - 4 && mx < px + 136 + 4) {
                openNativeImport();
                return true;
            }
            if (mx >= px + 140 - 4 && mx < px + 204 + 4) {
                placeSelected();
                return true;
            }
            if (mx >= px + 208 - 4 && mx < px + 294 + 4) {
                placeSelectedWithBlock();
                return true;
            }
            if (mx >= px + 298 - 4 && mx < px + 336 + 4) {
                Path keep = current() == null ? null : current().file;
                refresh(keep);
                toast("已刷新结构库");
                return true;
            }
            if (mx >= px + 340 - 4 && mx < px + 380 + 4) {
                Minecraft.getInstance().setScreenAndShow(null);
                return true;
            }
        }
        return false;
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        int max = Math.max(0, rows.size() - maxRows());
        if (scrollY > 0) scroll = Math.max(0, scroll - 1);
        else if (scrollY < 0) scroll = Math.min(max, scroll + 1);
        return true;
    }

    private void openImport() {
        // 默认走游戏内文件浏览器：不依赖 AWT、不会被全屏游戏挡在后面，导入必定有可见反馈。
        StructureImporter.openInternalImport();
        toast("已打开游戏内文件浏览器：进入下载/桌面文件夹选择结构");
    }

    private void openNativeImport() {
        // 仍保留系统文件选择框；部分 Windows 全屏环境可能把它挡在游戏后面。
        StructureImporter.importStructure();
        toast("正在请求系统文件选择框（没看到请按 Alt+Tab，或点“导入结构”用游戏内浏览器）");
    }

    private void placeSelected() {
        Row row = current();
        if (row == null || !row.info.valid()) {
            toast("先选择一个可读取的结构");
            return;
        }
        if (!Files.exists(row.file)) {
            toast("文件不存在：" + row.file.getFileName());
            return;
        }
        StructureImporter.placeFile(row.file);
        toast("已提交放置：" + row.file.getFileName());
    }

    private void placeSelectedWithBlock() {
        Row row = current();
        if (row == null || !row.info.valid()) {
            toast("先选择一个可读取的结构");
            return;
        }
        if (!Files.exists(row.file)) {
            toast("文件不存在：" + row.file.getFileName());
            return;
        }
        StructureImporter.placeFile(row.file, true);
        toast("已提交：写入世界结构库 + 生成结构方块");
    }

    private String fit(String value, int maxWidth) {
        if (this.font.width(value) <= maxWidth) return value;
        String s = value;
        while (s.length() > 3 && this.font.width(s + "...") > maxWidth) s = s.substring(0, s.length() - 1);
        return s + "...";
    }

    private void toast(String message) {
        toast = message;
        toastUntil = System.currentTimeMillis() + 3500;
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        int k = event.key();
        int code = event.keycode();
        if (k == 264 || code == 264) {
            selected = Math.min(rows.size() - 1, selected + 1);
            previewLayer = 0;
            ensureVisible();
            return true;
        }
        if (k == 265 || code == 265) {
            selected = Math.max(0, selected - 1);
            previewLayer = 0;
            ensureVisible();
            return true;
        }
        if (k == 257 || code == 257 || k == 40 || code == 13 || code == 10) {
            placeSelected();
            return true;
        }
        if (k == 73 || code == 73) {
            openImport();
            return true;
        }
        if (k == 66 || code == 66 || k == 98 || code == 98) { // B：写入世界结构库 + 生成结构方块
            placeSelectedWithBlock();
            return true;
        }
        if (k == 256 || code == 256 || k == 41 || code == 27) {
            Minecraft.getInstance().setScreenAndShow(null);
            return true;
        }
        return super.keyPressed(event);
    }

    private void ensureVisible() {
        int rowsVisible = maxRows();
        if (selected < scroll) scroll = selected;
        if (selected >= scroll + rowsVisible) scroll = selected - rowsVisible + 1;
        scroll = Math.max(0, Math.min(scroll, Math.max(0, rows.size() - rowsVisible)));
    }
}
