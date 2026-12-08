package com.daomu26.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;

/** 玩家移速 / 跳跃高度滑条：移速 0.5x~50x，跳跃 1x~50x。 */
public final class SpeedScreen extends Screen {
    private static final int PANEL = 0xF21B1B1B;
    private static final int CARD = 0xF22B2B2B;
    private static final int CARD_HOVER = 0xF23A3A3A;
    private static final int TEXT = 0xFFF3F3F3;
    private static final int MUTED = 0xFFA0A0A0;
    private static final int ACCENT = 0xFF4CC2FF;
    private static final float SPEED_MIN = 0.5f;
    private static final float SPEED_MAX = GuiConfig.MAX_MOVE_MULT;
    private static final float JUMP_MIN = 1.0f;
    private static final float JUMP_MAX = GuiConfig.MAX_MOVE_MULT;
    private int dragging = -1; // 0=移速，1=跳跃

    public SpeedScreen() {
        super(Component.literal("移动与跳跃"));
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    private int[] panel() {
        int w = Minecraft.getInstance().getWindow().getGuiScaledWidth();
        int h = Minecraft.getInstance().getWindow().getGuiScaledHeight();
        int pw = Math.min(440, w - 24);
        int ph = 300;
        return new int[]{(w - pw) / 2, (h - ph) / 2, pw, ph};
    }

    private int barX() { return panel()[0] + 24; }
    private int barW() { return panel()[2] - 48; }
    private int speedBarY() { return panel()[1] + 76; }
    private int jumpBarY() { return panel()[1] + 154; }
    private int barH() { return 16; }

    @Override
    public void extractRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float partialTick) {
        int w = g.guiWidth();
        int h = g.guiHeight();
        g.fill(0, 0, w, h, 0x99000000);
        int[] r = panel();
        int px = r[0], py = r[1], pw = r[2];
        g.fill(px, py, px + pw, py + 300, PANEL);
        g.fill(px, py, px + pw, py + 3, ACCENT);
        g.text(this.font, Component.literal("移动速度 / 跳跃高度"), px + 18, py + 14, TEXT, false);
        g.text(this.font, Component.literal("拖动滑条直接设置；移速最高 50x，跳跃高度最高 50x"), px + 18, py + 32, MUTED, false);

        drawSlider(g, 0, "移动速度", SPEED_MIN, SPEED_MAX, GuiConfig.speedMultiplier, speedBarY(), "0.5x", "50x");
        drawSlider(g, 1, "跳跃高度", JUMP_MIN, JUMP_MAX, GuiConfig.jumpMultiplier, jumpBarY(), "1x", "50x");

        int by = py + 300 - 34;
        button(g, px + 18, by, 84, 20, "移速 1x", mouseX, mouseY);
        button(g, px + 110, by, 84, 20, "跳跃 1x", mouseX, mouseY);
        button(g, px + 202, by, 84, 20, "全部 1x", mouseX, mouseY);
        button(g, px + pw - 92, by, 74, 20, "返回", mouseX, mouseY);
    }

    private void drawSlider(GuiGraphicsExtractor g, int index, String label, float min, float max,
                            float rawValue, int by, String minLabel, String maxLabel) {
        int bx = barX(), bw = barW(), bh = barH();
        float value = Math.max(min, Math.min(max, rawValue));
        g.text(this.font, Component.literal(label), bx, by - 24, TEXT, false);
        g.text(this.font, Component.literal(String.format(java.util.Locale.ROOT,
                index == 0 ? "%.1fx" : "%.0fx", value)), bx + bw - 52, by - 24, ACCENT, false);
        g.fill(bx, by, bx + bw, by + bh, 0xFF101010);
        int fill = Math.round((value - min) / (max - min) * bw);
        g.fill(bx, by, bx + fill, by + bh, ACCENT);
        int knobX = bx + Math.max(0, Math.min(bw - 4, fill - 2));
        g.fill(knobX, by - 3, knobX + 4, by + bh + 3, 0xFFE8F6FF);
        g.text(this.font, Component.literal(minLabel), bx, by + 22, MUTED, false);
        g.text(this.font, Component.literal(maxLabel), bx + bw - this.font.width(maxLabel), by + 22, MUTED, false);
    }

    private void button(GuiGraphicsExtractor g, int x, int y, int w, int h, String label, int mouseX, int mouseY) {
        boolean hover = mouseX >= x && mouseX < x + w && mouseY >= y && mouseY < y + h;
        g.fill(x, y, x + w, y + h, hover ? CARD_HOVER : CARD);
        g.text(this.font, Component.literal(label), x + (w - this.font.width(label)) / 2, y + 6, TEXT, false);
    }

    private void setFromMouse(int target, double mx) {
        float v = target == 0
                ? SPEED_MIN + (float) ((mx - barX()) / Math.max(1.0, barW())) * (SPEED_MAX - SPEED_MIN)
                : JUMP_MIN + (float) ((mx - barX()) / Math.max(1.0, barW())) * (JUMP_MAX - JUMP_MIN);
        if (target == 0) {
            GuiConfig.speedMultiplier = Math.max(SPEED_MIN, Math.min(SPEED_MAX, Math.round(v * 2.0f) / 2.0f));
        } else {
            GuiConfig.jumpMultiplier = Math.max(JUMP_MIN, Math.min(JUMP_MAX, Math.round(v)));
        }
        GuiConfig.save();
        ClientModules.applySpeed(Minecraft.getInstance().player);
        BodySender.push();
    }

    private double mouseX(MouseButtonEvent event) {
        Minecraft mc = Minecraft.getInstance();
        int w = mc.getWindow().getGuiScaledWidth();
        double ex = event.x();
        if (ex > w) {
            ex = ex * w / Math.max(1, mc.getWindow().getWidth());
        }
        return ex;
    }

    private double mouseY(MouseButtonEvent event) {
        Minecraft mc = Minecraft.getInstance();
        int h = mc.getWindow().getGuiScaledHeight();
        double ey = event.y();
        if (ey > h) {
            ey = ey * h / Math.max(1, mc.getWindow().getHeight());
        }
        return ey;
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        if (event.button() != 1 && event.button() != 0) return super.mouseClicked(event, doubleClick);
        double mx = mouseX(event), my = mouseY(event);
        if (inBar(mx, my, speedBarY())) {
            dragging = 0;
            setFromMouse(0, mx);
            return true;
        }
        if (inBar(mx, my, jumpBarY())) {
            dragging = 1;
            setFromMouse(1, mx);
            return true;
        }
        int[] r = panel();
        int px = r[0], py = r[1], pw = r[2];
        int by = py + 300 - 34;
        if (my >= by && my < by + 20) {
            if (mx >= px + 18 && mx < px + 102) {
                GuiConfig.speedMultiplier = 1.0f;
                saveAndApply();
                return true;
            }
            if (mx >= px + 110 && mx < px + 194) {
                GuiConfig.jumpMultiplier = 1.0f;
                saveAndApply();
                return true;
            }
            if (mx >= px + 202 && mx < px + 286) {
                GuiConfig.speedMultiplier = 1.0f;
                GuiConfig.jumpMultiplier = 1.0f;
                saveAndApply();
                return true;
            }
            if (mx >= px + pw - 92 && mx < px + pw - 18) {
                Minecraft.getInstance().setScreenAndShow(null);
                return true;
            }
        }
        return super.mouseClicked(event, doubleClick);
    }

    private boolean inBar(double mx, double my, int by) {
        return mx >= barX() && mx <= barX() + barW() && my >= by - 8 && my <= by + barH() + 8;
    }

    private void saveAndApply() {
        GuiConfig.save();
        ClientModules.applySpeed(Minecraft.getInstance().player);
        BodySender.push();
    }

    @Override
    public boolean mouseDragged(MouseButtonEvent event, double dx, double dy) {
        if (dragging >= 0) {
            setFromMouse(dragging, mouseX(event));
            return true;
        }
        return super.mouseDragged(event, dx, dy);
    }

    @Override
    public boolean mouseReleased(MouseButtonEvent event) {
        dragging = -1;
        return super.mouseReleased(event);
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        int k = event.key();
        int keyCode = event.keycode();
        if (k == 256 || keyCode == 256 || k == 41 || keyCode == 27) {
            Minecraft.getInstance().setScreenAndShow(null);
            return true;
        }
        return super.keyPressed(event);
    }
}
