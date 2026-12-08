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
    public static volatile boolean lines = false;
    /** 这一帧实际框到的目标数（HUD 状态条用来显示“开了但视野内 0 个”）。 */
    public static volatile int lastCount = 0;

    private static final double MAX_DISTANCE = 64.0;
    private static final double MAX_LARGE_DISTANCE = 128.0;
    private static final int MAX_OBJECTS = 64;
    private static boolean loggedError;

    private EspHud() {
    }

    public static void render(GuiGraphicsExtractor g, DeltaTracker deltaTracker) {
        if (!enabled && !lines && !ClientModules.hitbox) {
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
            // 默认只画敌对、玩家、大型生物；村民/动物交给小地图点，避免村庄里 50+ 个框糊满屏幕。
            // 但外部模组的自定义生物不能按原版类别误过滤：只要类不在 net.minecraft 包下，就强制画。
            boolean modded = !e.getClass().getName().startsWith("net.minecraft.");
            if (!ClientModules.espPassive && !modded && !(e instanceof Enemy) && !(e instanceof Player)
                    && e.getBbWidth() < 4.0f && e.getBbHeight() < 4.0f) {
                continue;
            }
            // 反假人：不在玩家列表里的 Player 实体（NPC/假人）不绘制、不进入目标列表
            if (ClientModules.antiFake && e instanceof Player pl) {
                var connection = mc.getConnection();
                if (connection == null || connection.getPlayerInfo(pl.getUUID()) == null) {
                    continue;
                }
            }
            // 末影龙/凋灵/巨人等大模型在 64 格外仍然看得见，单独放宽到 128 格。
            double maxDistance = e.getBbWidth() >= 4.0f || e.getBbHeight() >= 4.0f
                    ? MAX_LARGE_DISTANCE : MAX_DISTANCE;
            if (e.distanceTo(mc.player) > maxDistance) {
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
    }

    private static void drawEntityBox(GuiGraphicsExtractor g, Minecraft mc, Matrix4f mvp, Vec3 camPos,
                                      float partialTick, int guiW, int guiH, Entity e) {
        Vec3 lerped = e.getPosition(partialTick);
        AABB bb = e.getBoundingBox();
        if (ClientModules.hitbox) {
            bb = bb.inflate(0.25);
        }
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
        boolean anyFront = false;

        // 只投影相机前方的角点。大型生物包围相机时总有角点在近平面后，
        // 旧逻辑直接 return，导致末影龙永远不画；现在用前方角点+屏幕裁剪。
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
            if (clip.w <= 0.05f) {
                continue;
            }
            anyFront = true;
            float ndcX = clip.x / clip.w;
            float ndcY = clip.y / clip.w;
            float sx = (ndcX * 0.5f + 0.5f) * guiW;
            float sy = (0.5f - ndcY * 0.5f) * guiH;
            sxMin = Math.min(sxMin, sx);
            syMin = Math.min(syMin, sy);
            sxMax = Math.max(sxMax, sx);
            syMax = Math.max(syMax, sy);
        }
        if (!anyFront) {
            // 实体把相机整个包住（末影龙贴脸）时所有角点都在近平面后，
            // 仍给一个屏幕中心提示，避免“完全看不见”。
            if (e.distanceToSqr(mc.player) < 12.0 * 12.0) {
                int cx = guiW / 2;
                int cy = guiH / 2;
                g.fill(cx - 3, cy - 3, cx + 4, cy + 4, 0xCC071018);
                g.fill(cx - 2, cy - 2, cx + 3, cy + 3, entityColor(e));
                g.text(mc.font, e.getName().getString() + " " + Math.round(Math.sqrt(e.distanceToSqr(mc.player))) + "m",
                        cx + 6, cy - 4, entityColor(e), true);
            }
            return;
        }
        if (sxMax < -8 || syMax < -8 || sxMin > guiW + 8 || syMin > guiH + 8) {
            return; // 完全在屏幕外
        }

        int x1 = Math.max(0, Math.min(guiW - 1, Math.round(sxMin)));
        int y1 = Math.max(0, Math.min(guiH - 1, Math.round(syMin)));
        int x2 = Math.max(x1 + 1, Math.min(guiW, Math.round(sxMax)));
        int y2 = Math.max(y1 + 1, Math.min(guiH, Math.round(syMax)));

        int color = entityColor(e);
        boolean huge = (x2 - x1) >= guiW - 8 || (y2 - y1) >= guiH - 8;
        if (huge) {
            // 近身超大模型不画满屏边框（会挡视线），只画四角括号 + 中间小标记。
            drawCornerBrackets(g, x1, y1, x2, y2, color);
            g.fill((x1 + x2) / 2 - 2, (y1 + y2) / 2 - 2, (x1 + x2) / 2 + 3, (y1 + y2) / 2 + 3, color);
            String hugeLabel = e.getName().getString() + " "
                    + Math.round(Math.sqrt(e.distanceToSqr(mc.player))) + "m";
            g.text(mc.font, hugeLabel, x1 + 8, y1 + 8, color, true);
        } else {
            // 经典 1px 单框：4 条 fill，无血条/牵引线
            g.fill(x1, y1, x2, y1 + 1, color);
            g.fill(x1, y2 - 1, x2, y2, color);
            g.fill(x1, y1, x1 + 1, y2, color);
            g.fill(x2 - 1, y1, x2, y2, color);
        }

        if (lines) {
            int cx = (x1 + x2) / 2;
            int cy = (y1 + y2) / 2;
            int px = guiW / 2;
            int py = guiH - 2;
            int dx = Math.abs(cx - px), sx = px < cx ? 1 : -1;
            int dy = -Math.abs(cy - py), sy = py < cy ? 1 : -1;
            int err = dx + dy;
            while (true) {
                g.fill(px, py, px + 1, py + 1, 0xAA60FF60);
                if (px == cx && py == cy) break;
                int e2 = 2 * err;
                if (e2 >= dy) { err += dy; px += sx; }
                if (e2 <= dx) { err += dx; py += sy; }
            }
        }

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

    private static void drawCornerBrackets(GuiGraphicsExtractor g, int x1, int y1, int x2, int y2, int color) {
        int len = Math.min(18, Math.max(6, Math.min(x2 - x1, y2 - y1) / 5));
        // 左上
        g.fill(x1, y1, x1 + len, y1 + 1, color);
        g.fill(x1, y1, x1 + 1, y1 + len, color);
        // 右上
        g.fill(x2 - len, y1, x2, y1 + 1, color);
        g.fill(x2 - 1, y1, x2, y1 + len, color);
        // 左下
        g.fill(x1, y2 - 1, x1 + len, y2, color);
        g.fill(x1, y2 - len, x1 + 1, y2, color);
        // 右下
        g.fill(x2 - len, y2 - 1, x2, y2, color);
        g.fill(x2 - 1, y2 - len, x2, y2, color);
    }

    private static int entityColor(Entity e) {
        if (e instanceof Player) {
            return 0xFF3BFF6B; // 玩家：绿
        }
        if (e instanceof Enemy) {
            return 0xFFFF4D4D; // 敌对生物：红
        }
        if (!e.getClass().getName().startsWith("net.minecraft.")) {
            return 0xFFB388FF; // 外部模组生物：紫
        }
        return 0xFFFFD84D; // 其他生物：黄
    }

}
