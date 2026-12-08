package com.daomu26.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

/** 本地更衣室：只读取本机 config/daomubiji-skins 的 PNG，不上传、不登录微软账号。 */
public final class WardrobeScreen extends Screen {
    private static final int PANEL = 0xF21B1B1B;
    private static final int CARD = 0xF22B2B2B;
    private static final int CARD_HOVER = 0xF23A3A3A;
    private static final int TEXT = 0xFFF3F3F3;
    private static final int MUTED = 0xFFA0A0A0;
    private static final int ACCENT = 0xFF4CC2FF;

    private final List<Path> files = new ArrayList<>();
    private int selected = -1;
    private String toast = "";
    private long toastUntil;

    public WardrobeScreen() {
        super(Component.literal("更衣室"));
        refresh();
    }

    private void refresh() {
        files.clear();
        files.addAll(LocalSkinManager.list());
        if (selected >= files.size()) selected = files.size() - 1;
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float partialTick) {
        int w = g.guiWidth();
        int h = g.guiHeight();
        g.fill(0, 0, w, h, 0x99000000);
        int pw = Math.min(620, w - 40);
        int ph = Math.min(420, h - 40);
        int px = (w - pw) / 2;
        int py = (h - ph) / 2;
        g.fill(px, py, px + pw, py + ph, PANEL);
        g.fill(px, py, px + pw, py + 3, ACCENT);
        g.text(this.font, Component.literal("更衣室 · 3D 试衣"), px + 16, py + 12, TEXT, false);
        g.text(this.font, Component.literal("点皮肤 3D 试穿；应用后同模组好友可见"), px + 16, py + 25, MUTED, false);

        int listX = px + 16;
        int listY = py + 48;
        int lw = Math.min(250, pw - 220);
        int rowH = 24;
        int maxRows = Math.min(8, Math.max(1, (ph - 110) / rowH));
        if (files.isEmpty()) {
            g.text(this.font, Component.literal("没有皮肤：把 64x64 或 64x32 PNG 放进"), listX, listY + 8, MUTED, false);
            g.text(this.font, Component.literal("config/daomubiji-skins，或点“导入皮肤”"), listX, listY + 24, MUTED, false);
        }
        for (int i = 0; i < Math.min(files.size(), maxRows); i++) {
            int y = listY + i * rowH;
            boolean hover = mouseX >= listX && mouseX < listX + lw && mouseY >= y && mouseY < y + rowH - 2;
            g.fill(listX, y, listX + lw, y + rowH - 2, i == selected ? 0xFF234A63 : hover ? CARD_HOVER : CARD);
            g.text(this.font, Component.literal(files.get(i).getFileName().toString()),
                    listX + 8, y + 7, TEXT, false);
        }

        if (selected >= 0 && selected < files.size()) {
            Path p = files.get(selected);
            int vx = px + pw - 176;
            int vy = py + 46;
            g.fill(vx - 6, vy - 4, vx + 162, vy + 168, 0xFF111820);
            g.fill(vx - 6, vy - 4, vx + 162, vy - 2, ACCENT);
            g.text(this.font, Component.literal("3D 预览"), vx, vy + 2, MUTED, false);
            Minecraft mc = Minecraft.getInstance();
            if (mc.player != null) {
                try {
                    InventoryScreen.extractEntityInInventoryFollowsMouse(
                            g, vx + 4, vy + 16, vx + 152, vy + 156, 62, 0.0f,
                            mouseX, mouseY, mc.player);
                } catch (Throwable t) {
                    g.text(this.font, Component.literal("3D 渲染失败"), vx + 34, vy + 70, MUTED, false);
                }
            }
            String fn = p.getFileName().toString();
            if (this.font.width(fn) > 156) fn = this.font.plainSubstrByWidth(fn, 150) + "…";
            g.text(this.font, Component.literal(fn), vx, vy + 160, MUTED, false);
        } else {
            int vx = px + pw - 176;
            int vy = py + 46;
            g.fill(vx - 6, vy - 4, vx + 162, vy + 168, 0xFF111820);
            g.text(this.font, Component.literal("选择左侧皮肤"), vx + 36, vy + 72, MUTED, false);
            g.text(this.font, Component.literal("查看立体人物"), vx + 36, vy + 88, MUTED, false);
        }

        int by = py + ph - 34;
        int bw = Math.max(62, Math.min(92, (pw - 56) / 5));
        int bx = px + 16;
        button(g, bx, by, bw, 20, "应用", mouseX, mouseY, selected >= 0);
        button(g, bx + bw + 6, by, bw, 20, "清除", mouseX, mouseY, LocalSkinManager.active());
        button(g, bx + (bw + 6) * 2, by, bw, 20, "导入", mouseX, mouseY, true);
        button(g, bx + (bw + 6) * 3, by, bw, 20, "返回", mouseX, mouseY, true);
        button(g, bx + (bw + 6) * 4, by, bw, 20, "文件夹", mouseX, mouseY, true);

        if (!toast.isEmpty() && System.currentTimeMillis() < toastUntil) {
            int tw = this.font.width(toast);
            g.fill(px + (pw - tw) / 2 - 8, py + ph - 64, px + (pw + tw) / 2 + 8, py + ph - 44, 0xF2101010);
            g.text(this.font, Component.literal(toast), px + (pw - tw) / 2, py + ph - 59, ACCENT, false);
        }
    }

    private void button(GuiGraphicsExtractor g, int x, int y, int w, int h, String label,
                        int mouseX, int mouseY, boolean enabled) {
        boolean hover = enabled && mouseX >= x && mouseX < x + w && mouseY >= y && mouseY < y + h;
        g.fill(x, y, x + w, y + h, enabled ? (hover ? 0xFF3A3A3A : CARD) : 0xFF202020);
        g.text(this.font, Component.literal(label), x + (w - this.font.width(label)) / 2, y + 6,
                enabled ? TEXT : 0xFF666666, false);
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        if (event.button() != 1 && event.button() != 0) return super.mouseClicked(event, doubleClick);
        for (double[] p : ClickHelper.standardCandidates(event.x(), event.y())) {
            if (clickAt(p[0], p[1])) return true;
        }
        return super.mouseClicked(event, doubleClick);
    }

    private boolean clickAt(double ex, double ey) {
        Minecraft mc = Minecraft.getInstance();
        int w = mc.getWindow().getGuiScaledWidth();
        int h = mc.getWindow().getGuiScaledHeight();
        int pw = Math.min(620, w - 40);
        int ph = Math.min(420, h - 40);
        int px = (w - pw) / 2;
        int py = (h - ph) / 2;
        int mx = (int) ex;
        int my = (int) ey;

        int listX = px + 16;
        int listY = py + 48;
        int lw = Math.min(250, pw - 220);
        int rowH = 24;
        int maxRows = Math.min(8, Math.max(1, (ph - 110) / rowH));
        for (int i = 0; i < Math.min(files.size(), maxRows); i++) {
            int y = listY + i * rowH;
            if (mx >= listX && mx < listX + lw && my >= y && my < y + rowH - 2) {
                selected = i;
                LocalSkinManager.setPreview(files.get(i));
                return true;
            }
        }
        int by = py + ph - 34;
        int bw = Math.max(62, Math.min(92, (pw - 56) / 5));
        int bx = px + 16;
        if (my >= by && my < by + 20) {
            if (mx >= bx && mx < bx + bw) {
                applySelected();
                return true;
            }
            if (mx >= bx + bw + 6 && mx < bx + (bw + 6) * 2) {
                LocalSkinManager.clear();
                LocalSkinManager.clearPreview();
                toast("已清除本地皮肤");
                return true;
            }
            if (mx >= bx + (bw + 6) * 2 && mx < bx + (bw + 6) * 3) {
                mc.setScreenAndShow(new FileBrowserScreen("选择本地皮肤 PNG", LocalSkinManager.folder(),
                        java.util.Set.of(".png"), picked -> {
                            try {
                                Path target = LocalSkinManager.folder().resolve(picked.getFileName().toString());
                                if (!target.equals(picked)) {
                                    Files.copy(picked, target, java.nio.file.StandardCopyOption.REPLACE_EXISTING);
                                }
                                Minecraft.getInstance().setScreenAndShow(new WardrobeScreen());
                            } catch (Throwable t) {
                                Minecraft.getInstance().setScreenAndShow(new WardrobeScreen());
                            }
                        }));
                return true;
            }
            if (mx >= bx + (bw + 6) * 3 && mx < bx + (bw + 6) * 4) {
                LocalSkinManager.clearPreview();
                mc.setScreenAndShow(null);
                return true;
            }
            if (mx >= bx + (bw + 6) * 4 && mx < bx + (bw + 6) * 5) {
                try {
                    java.awt.Desktop.getDesktop().open(LocalSkinManager.folder().toFile());
                } catch (Throwable ignored) {
                }
                return true;
            }
        }
        return false;
    }

    private void applySelected() {
        if (selected < 0 || selected >= files.size()) {
            toast("先选择一个皮肤");
            return;
        }
        if (LocalSkinManager.apply(files.get(selected))) {
            SkinSync.upload(files.get(selected));
            toast("已应用并同步：" + files.get(selected).getFileName());
        } else {
            toast("应用失败：需要 64x64 或 64x32 PNG");
        }
    }

    private void toast(String s) {
        toast = s;
        toastUntil = System.currentTimeMillis() + 2500;
    }

    @Override
    public void onClose() {
        LocalSkinManager.clearPreview();
        super.onClose();
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        int k = event.key();
        int keyCode = event.keycode();
        if (k == 256 || keyCode == 256 || k == 41 || keyCode == 27) {
            LocalSkinManager.clearPreview();
            Minecraft.getInstance().setScreenAndShow(null);
            return true;
        }
        return super.keyPressed(event);
    }
}
