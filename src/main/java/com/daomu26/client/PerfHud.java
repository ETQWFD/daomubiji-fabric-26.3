package com.daomu26.client;

import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;

/**
 * 右上角常驻性能面板：FPS + 进程 CPU 占用，实时刷新。
 * 位置存在配置里；在菜单打开时可以直接拖动这块面板（见 ClickGui 的 perf 拖动逻辑）。
 */
public final class PerfHud {
    public static volatile boolean enabled = false;
    /** gui 坐标；x < 0 表示“贴右边缘”，拖动后变成绝对坐标。 */
    public static volatile int x = -1;
    public static volatile int y = 6;

    private static final int BG = 0x88000000;
    private static final int FG = 0xFF8FE3FF;
    private static long lastSample = 0L;
    private static double cpu = -1.0;

    private PerfHud() {
    }

    public static int width(Minecraft mc) {
        return mc.font.width(text(mc)) + 10;
    }

    private static String text(Minecraft mc) {
        String cpuText = cpu < 0 ? "--" : String.format("%.0f%%", cpu * 100.0);
        return "FPS " + mc.getFps() + "  CPU " + cpuText;
    }

    public static void render(GuiGraphicsExtractor g, DeltaTracker deltaTracker) {
        if (!enabled) {
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null) {
            return;
        }
        long now = System.currentTimeMillis();
        if (now - lastSample > 500L) {
            lastSample = now;
            cpu = sampleCpu();
        }
        String t = text(mc);
        int w = mc.font.width(t) + 10;
        int sx = x < 0 ? mc.getWindow().getGuiScaledWidth() - w - 6 : x;
        int sy = y;
        g.fill(sx, sy, sx + w, sy + 14, BG);
        g.text(mc.font, Component.literal(t), sx + 5, sy + 3, FG, false);
    }

    /** 进程 CPU 占用（0~1）；取不到返回 -1。 */
    private static double sampleCpu() {
        try {
            var os = java.lang.management.ManagementFactory.getOperatingSystemMXBean();
            if (os instanceof com.sun.management.OperatingSystemMXBean sun) {
                double v = sun.getProcessCpuLoad();
                return v < 0 ? -1 : v;
            }
        } catch (Throwable ignored) {
        }
        return -1;
    }

    /** 屏幕坐标命中（菜单拖动用）。 */
    public static boolean hit(double mx, double my, int screenW) {
        Minecraft mc = Minecraft.getInstance();
        int w = mc.font.width(text(mc)) + 10;
        int sx = x < 0 ? screenW - w - 6 : x;
        return mx >= sx && mx < sx + w && my >= y && my < y + 14;
    }

    public static int screenX(int screenW) {
        Minecraft mc = Minecraft.getInstance();
        int w = mc.font.width(text(mc)) + 10;
        return x < 0 ? screenW - w - 6 : x;
    }
}
