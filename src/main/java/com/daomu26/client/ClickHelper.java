package com.daomu26.client;

import net.minecraft.client.Minecraft;

/**
 * 26.3 的鼠标坐标在不同窗口/GUI 缩放下可能是：
 * - GUI 逻辑坐标（大多数情况）；
 * - 物理窗口坐标（高 DPI/部分 GLFW 后端）；
 * - 自定义 0.72 界面的“虚拟坐标”（已经过外层 transform）。
 *
 * <p>这里不做猜测式单点换算，而是同时测试若干候选坐标，只有命中 UI 矩形才算。
 * 这样不会出现“点按钮偏移一格/偏移几十像素完全没反应”的问题。</p>
 */
public final class ClickHelper {
    private ClickHelper() {
    }

    public static boolean in(double x, double y, int rx, int ry, int rw, int rh, int pad) {
        return x >= rx - pad && x < rx + rw + pad && y >= ry - pad && y < ry + rh + pad;
    }

    public static boolean in(double x, double y, int rx, int ry, int rw, int rh) {
        return in(x, y, rx, ry, rw, rh, 4);
    }

    /** 标准 Screen（未套自定义缩放）的候选坐标：原始 + 物理像素换算。 */
    public static double[][] standardCandidates(double x, double y) {
        Minecraft mc = Minecraft.getInstance();
        int gw = mc.getWindow().getGuiScaledWidth();
        int gh = mc.getWindow().getGuiScaledHeight();
        int ww = Math.max(1, mc.getWindow().getWidth());
        int wh = Math.max(1, mc.getWindow().getHeight());
        double sx = x * gw / (double) ww;
        double sy = y * gh / (double) wh;
        if (Math.abs(sx - x) < 0.5 && Math.abs(sy - y) < 0.5) {
            return new double[][]{{x, y}};
        }
        return new double[][]{{x, y}, {sx, sy}};
    }
}
