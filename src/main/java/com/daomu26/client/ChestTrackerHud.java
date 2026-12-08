package com.daomu26.client;

import net.minecraft.client.Camera;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.joml.Vector4f;
import java.util.List;

/** 宝箱寻迹的屏幕图标：把已加载箱子投影到屏幕，画金色小方块和距离。 */
public final class ChestTrackerHud {
    private ChestTrackerHud() {
    }

    public static void render(GuiGraphicsExtractor g, DeltaTracker deltaTracker) {
        if (!ClientModules.chestTracker) {
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.level == null || mc.gameRenderer == null) {
            return;
        }
        Camera camera = mc.gameRenderer.mainCamera();
        if (camera == null || !camera.isInitialized()) {
            return;
        }
        List<ChestTracker.Chest> nearest = List.of();
        try {
            Vec3 cam = camera.position();
            int guiW = g.guiWidth();
            int guiH = g.guiHeight();
            // 屏幕图标只画最近 48 个；大量箱子存档不再每帧投影几千次。
            // 每帧只排序一次快照，列表和图标共用同一份，避免重复复制/排序。
            nearest = ChestTracker.nearest(24);
            for (ChestTracker.Chest chest : nearest) {
                BlockPos pos = chest.pos();
                // 用原版 GameRenderer 的投影（内部已处理相机位置/透视除法），
                // 比手写 MVP 更稳，第三视角也能正确显示。
                Vec3 ndc = mc.gameRenderer.projectPointToScreen(new Vec3(
                        pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5));
                if (ndc == null || ndc.z > 1.0 || ndc.z < -1.0) {
                    continue;
                }
                int sx = (int) Math.round((ndc.x * 0.5 + 0.5) * guiW);
                int sy = (int) Math.round((0.5 - ndc.y * 0.5) * guiH);
                if (sx < -10 || sy < -10 || sx > guiW + 10 || sy > guiH + 10) {
                    continue;
                }
                int dist = (int) Math.sqrt(pos.distSqr(mc.player.blockPosition()));
                // 金色方块 + 黑色描边，远处也能看见
                g.fill(sx - 3, sy - 3, sx + 4, sy + 4, 0xCC000000);
                g.fill(sx - 2, sy - 2, sx + 3, sy + 3, 0xFFFFD34D);
                g.fill(sx - 1, sy - 1, sx + 2, sy + 2, 0xFFFFFFFF);
                // 只给最近的 10 个画文字，其余只画点，避免大量箱子时每帧排 48 行字。
                if (nearest.indexOf(chest) < 10) {
                    String label = chest.label() + " " + dist + "m";
                    int tw = mc.font.width(label);
                    g.text(mc.font, label, sx + 6, sy - 4, 0xFFFFE08A, true);
                    if (sx + 6 + tw > guiW - 2) {
                        g.fill(sx - 6 - tw, sy - 5, sx - 3, sy + 6, 0xAA000000);
                    }
                }
            }
        } catch (Throwable ignored) {
            // 单帧投影失败不影响 HUD
        }
        drawList(g, mc, nearest);
    }

    /** 投影失败或箱子在屏幕外时的兜底：左侧列出最近的箱子，保证功能可见可用。 */
    private static void drawList(GuiGraphicsExtractor g, Minecraft mc, List<ChestTracker.Chest> nearest) {
        if (nearest.isEmpty()) {
            return;
        }
        int total = ChestTracker.count();
        int n = Math.min(5, nearest.size());
        List<ChestTracker.Chest> list = nearest;
        int w = 122;
        int x = 6;
        int y = 58;
        g.fill(x, y, x + w, y + 15 + n * 11, 0xCC071018);
        g.fill(x, y, x + 2, y + 15 + n * 11, 0xFFFFD34D);
        g.text(mc.font, "宝箱寻迹 " + total, x + 6, y + 4, 0xFFFFD34D, false);
        for (int i = 0; i < n; i++) {
            ChestTracker.Chest c = list.get(i);
            int d = (int) Math.sqrt(c.pos().distSqr(mc.player.blockPosition()));
            g.text(mc.font, c.label() + " " + d + "m", x + 6, y + 15 + i * 11, 0xFFFFE08A, false);
        }
    }
}
