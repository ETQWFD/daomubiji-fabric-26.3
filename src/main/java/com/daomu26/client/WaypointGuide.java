package com.daomu26.client;

import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Player;

/** 结构/遗迹定位指引：屏幕顶部箭头、名称和实时剩余距离。 */
public final class WaypointGuide {
    private static BlockPos target;
    private static String name = "";
    private static long setAt;

    private WaypointGuide() {
    }

    public static void set(BlockPos pos, String label) {
        target = pos == null ? null : pos.immutable();
        name = label == null ? "目标" : label;
        setAt = System.currentTimeMillis();
        Minecraft mc = Minecraft.getInstance();
        if (mc.player != null) {
            mc.player.sendOverlayMessage(Component.literal("§b已开始指引：§f" + name));
        }
    }

    public static void clear() {
        target = null;
        name = "";
    }

    public static BlockPos target() {
        return target;
    }

    public static String name() {
        return name;
    }

    public static void render(GuiGraphicsExtractor g, DeltaTracker delta) {
        if (target == null) return;
        Minecraft mc = Minecraft.getInstance();
        Player p = mc.player;
        if (p == null) return;
        int dist = (int) Math.sqrt(p.blockPosition().distSqr(target));
        if (dist <= 4) {
            clear();
            p.sendOverlayMessage(Component.literal("§a已到达目标附近"));
            return;
        }
        int w = Math.min(210, g.guiWidth() - 100);
        int x = (g.guiWidth() - w) / 2;
        int y = 24;
        g.fill(x, y, x + w, y + 20, 0xCC071018);
        g.fill(x, y, x + 2, y + 20, 0xFF35D6FF);
        String arrow = arrow(p);
        g.text(mc.font, arrow, x + 7, y + 5, 0xFF6BF0FF, false);
        String line = name + "  " + dist + "m";
        if (mc.font.width(line) > w - 32) line = mc.font.plainSubstrByWidth(line, w - 36) + "…";
        g.text(mc.font, line, x + 22, y + 5, 0xFFEAF7FF, false);
        String hint = "右键取消指引";
        if (mc.font.width(hint) < w - 8) {
            // 第二行不抢空间：放在条下方的小字
            g.text(mc.font, hint, x + 22, y + 23, 0xFF7F95A8, false);
        }
    }

    public static boolean consumeRightClick() {
        if (target == null) return false;
        clear();
        Minecraft mc = Minecraft.getInstance();
        if (mc.player != null) mc.player.sendOverlayMessage(Component.literal("§7已取消指引"));
        return true;
    }

    private static String arrow(Player p) {
        double dx = target.getX() + 0.5 - p.getX();
        double dz = target.getZ() + 0.5 - p.getZ();
        double angle = Math.toDegrees(Math.atan2(dx, dz)) - p.getYRot();
        int idx = (int) Math.round(angle / 45.0) & 7;
        return switch (idx) {
            case 0 -> "↑";
            case 1 -> "↗";
            case 2 -> "→";
            case 3 -> "↘";
            case 4 -> "↓";
            case 5 -> "↙";
            case 6 -> "←";
            default -> "↖";
        };
    }
}
