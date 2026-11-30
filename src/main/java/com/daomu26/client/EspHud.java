package com.daomu26.client;

import net.minecraft.client.Camera;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.joml.Vector4f;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/**
 * 2D 屏幕空间 ESP（沿用 1.20.1 低开销方案）：
 * CLASSIC 单层 1px 边框、64 格距离上限、最多 48 个目标、超大框跳过、渲染异常隔离。
 * 通过 26.3 的 HudElementRegistry 挂载，不走 3D WorldRender，杜绝卡顿。
 */
public final class EspHud {
    public static volatile boolean enabled = false;
    /** 这一帧实际框到的目标数（HUD 状态条用来显示“开了但视野内 0 个”）。 */
    public static volatile int lastCount = 0;

    private static final double MAX_DISTANCE = 64.0;
    private static final int MAX_OBJECTS = 48;
    private static final int MAX_BOX_PX = 360;
    private static boolean loggedError;

    private EspHud() {
    }

    public static void render(GuiGraphicsExtractor g, DeltaTracker deltaTracker) {
        if (!enabled) {
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.level == null) {
            return;
        }
        try {
            renderUnsafe(g, mc, deltaTracker);
        } catch (Throwable t) {
            if (!loggedError) {
                loggedError = true;
                com.daomu26.Daomu26Mod.LOGGER.warn("ESP 渲染异常已隔离: {}", t.toString());
            }
        }
    }

    private static void renderUnsafe(GuiGraphicsExtractor g, Minecraft mc, DeltaTracker deltaTracker) {
        Camera camera = mc.gameRenderer.mainCamera();
        if (!camera.isInitialized()) {
            return;
        }
        Matrix4f mvp = camera.getViewRotationProjectionMatrix(new Matrix4f());
        Vec3 camPos = camera.position();
        float partialTick = deltaTracker.getGameTimeDeltaPartialTick(false);
        int guiW = g.guiWidth();
        int guiH = g.guiHeight();

        ClientLevel level = mc.level;
        List<Entity> targets = new ArrayList<>();
        for (Entity e : level.entitiesForRendering()) {
            if (!(e instanceof LivingEntity) || !e.isAlive()) {
                continue;
            }
            if (e == mc.player) {
                continue;
            }
            if (e.distanceTo(mc.player) > MAX_DISTANCE) {
                continue;
            }
            targets.add(e);
        }
        if (!targets.isEmpty()) {
            targets.sort(Comparator.comparingDouble(e -> e.distanceToSqr(mc.player)));
            lastCount = targets.size();
            if (targets.size() > MAX_OBJECTS) {
                targets = targets.subList(0, MAX_OBJECTS);
            }
            for (Entity e : targets) {
                try {
                    drawEntityBox(g, mc, mvp, camPos, partialTick, guiW, guiH, e);
                } catch (Throwable ignored) {
                    // 单实体绘制失败不影响整体
                }
            }
        }
        drawWatermark(g, mc);
    }

    private static void drawEntityBox(GuiGraphicsExtractor g, Minecraft mc, Matrix4f mvp, Vec3 camPos,
                                      float partialTick, int guiW, int guiH, Entity e) {
        Vec3 lerped = e.getPosition(partialTick);
        AABB bb = e.getBoundingBox();
        double ox = lerped.x - e.getX();
        double oy = lerped.y - e.getY();
        double oz = lerped.z - e.getZ();

        double minX = bb.minX + ox;
        double minY = bb.minY + oy;
        double minZ = bb.minZ + oz;
        double maxX = bb.maxX + ox;
        double maxY = bb.maxY + oy;
        double maxZ = bb.maxZ + oz;

        float sxMin = Float.MAX_VALUE;
        float syMin = Float.MAX_VALUE;
        float sxMax = -Float.MAX_VALUE;
        float syMax = -Float.MAX_VALUE;
        boolean anyBehind = false;

        for (int i = 0; i < 8; i++) {
            double wx = (i & 1) == 0 ? minX : maxX;
            double wy = (i & 2) == 0 ? minY : maxY;
            double wz = (i & 4) == 0 ? minZ : maxZ;
            Vector4f clip = new Vector4f(
                    (float) (wx - camPos.x),
                    (float) (wy - camPos.y),
                    (float) (wz - camPos.z),
                    1f);
            mvp.transform(clip);
            if (clip.w <= 0.001f) {
                anyBehind = true;
                break;
            }
            float ndcX = clip.x / clip.w;
            float ndcY = clip.y / clip.w;
            float sx = (ndcX * 0.5f + 0.5f) * guiW;
            float sy = (0.5f - ndcY * 0.5f) * guiH;
            sxMin = Math.min(sxMin, sx);
            syMin = Math.min(syMin, sy);
            sxMax = Math.max(sxMax, sx);
            syMax = Math.max(syMax, sy);
        }
        if (anyBehind) {
            return;
        }

        int x1 = Math.round(sxMin);
        int y1 = Math.round(syMin);
        int x2 = Math.round(sxMax);
        int y2 = Math.round(syMax);
        if (x2 - x1 > MAX_BOX_PX || y2 - y1 > MAX_BOX_PX) {
            return; // 距离过近产生的超大框，跳过防遮屏
        }
        if (x2 < 0 || y2 < 0 || x1 > guiW || y1 > guiH) {
            return; // 完全在屏幕外
        }

        int color = entityColor(e);
        // 经典 1px 单框：4 条 fill，无血条/牵引线
        g.fill(x1, y1, x2, y1 + 1, color);
        g.fill(x1, y2 - 1, x2, y2, color);
        g.fill(x1, y1, x1 + 1, y2, color);
        g.fill(x2 - 1, y1, x2, y2, color);

        // 生物血条（头顶）：从上到下 = 名称 → 血条 → 头顶；
        // 3px 血条 + 右侧百分比，绿(>60%)/黄(>30%)/红 三段配色，黑底半透明衬底。
        Font font = mc.font;
        int barW = Math.max(24, Math.min(x2 - x1, 160));
        int barX = x1 + Math.max(0, (x2 - x1 - barW) / 2);
        boolean barAbove = y1 - 6 >= 0;
        int barY = barAbove ? y1 - 6 : Math.min(guiH - 4, y2 + 14);
        boolean drawBar = e instanceof LivingEntity && barY + 3 <= guiH;

        // 名称（含距离）：画在血条上方；顶部放不下则落到框下方
        String label = e.getName().getString() + " " + Math.round(Math.sqrt(e.distanceToSqr(mc.player))) + "m";
        int tw = font.width(label);
        int tx = x1 + Math.max(0, (x2 - x1 - tw) / 2);
        int ty = drawBar && barAbove ? y1 - 17 : y2 + 2;
        if (ty < 0) {
            ty = y2 + 2;
        }
        g.text(font, label, tx, ty, color, true);

        if (drawBar && e instanceof LivingEntity living) {
            float ratio = living.getHealth() / Math.max(1.0f, living.getMaxHealth());
            if (ratio < 0f) {
                ratio = 0f;
            }
            if (ratio > 1f) {
                ratio = 1f;
            }
            int fillW = (int) (barW * ratio);
            g.fill(barX, barY, barX + barW, barY + 3, 0xCC000000);
            int hpColor = ratio > 0.6f ? 0xFF66EE66 : (ratio > 0.3f ? 0xFFFFCC33 : 0xFFFF4444);
            if (fillW > 0) {
                g.fill(barX, barY, barX + fillW, barY + 3, hpColor);
            }
            // 百分比画在血条右侧，右侧放不下则换到左侧
            String pct = Math.round(ratio * 100) + "%";
            int pw = font.width(pct);
            int px = barX + barW + 3;
            if (px + pw > guiW) {
                px = barX - 3 - pw;
            }
            int py = barY - 3;
            if (px >= 0 && px + pw <= guiW && py >= 0 && py + 9 <= guiH) {
                g.text(font, pct, px, py, 0xFFFFFFFF, true);
            }
        }
    }

    private static int entityColor(Entity e) {
        if (e instanceof Player) {
            return 0xFF3BFF6B; // 玩家：绿
        }
        if (e instanceof Enemy) {
            return 0xFFFF4D4D; // 敌对生物：红
        }
        return 0xFFFFD84D; // 其他生物：黄
    }

    private static void drawWatermark(GuiGraphicsExtractor g, Minecraft mc) {
        g.text(mc.font, "ESP", 6, 6, 0xFF60FF60, true);
    }
}
