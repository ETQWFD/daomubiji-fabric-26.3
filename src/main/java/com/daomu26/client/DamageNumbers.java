package com.daomu26.client;

import net.minecraft.client.Camera;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.joml.Vector4f;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * 飘字伤害：客户端每 tick 比对生物血量差，掉血就在其头顶生成一个红色伤害数字，
 * 数字向下坠落、落到底部后淡出消失。纯客户端实现，不改任何服务端数据。
 */
public final class DamageNumbers {
    /** 一条飘字的生命周期（tick），20 tick = 1 秒 */
    private static final int TTL = 26;
    private static final double MAX_DISTANCE = 64.0;
    private static final int COLOR = 0xFFFF3030;

    private static final List<Entry> ENTRIES = new ArrayList<>();
    private static final Map<Integer, Float> LAST_HEALTH = new HashMap<>();
    private static boolean loggedError;

    private DamageNumbers() {
    }

    private static final class Entry {
        double x;
        double startY;
        double groundY;
        double z;
        String text;
        int age;

        Entry(double x, double startY, double groundY, double z, String text) {
            this.x = x;
            this.startY = startY;
            this.groundY = groundY;
            this.z = z;
            this.text = text;
        }
    }

    /** 每 tick 比对血量，掉落即生成飘字 */
    public static void tick(Minecraft mc) {
        if (mc.level == null) {
            LAST_HEALTH.clear();
            ENTRIES.clear();
            return;
        }
        try {
            Set<Integer> seen = new HashSet<>();
            for (Entity e : mc.level.entitiesForRendering()) {
                if (!(e instanceof LivingEntity le)) {
                    continue;
                }
                int id = e.getId();
                seen.add(id);
                float hp = le.getHealth();
                Float old = LAST_HEALTH.put(id, hp);
                if (old != null && old - hp >= 0.5f) {
                    // 致死一击时血量会直接归零，按"这一击打掉的血量"显示，避免最后一击没有数字
                    spawn(le, hp <= 0.0f ? old : old - hp);
                }
            }
            LAST_HEALTH.keySet().retainAll(seen);
            // 长时间挂机/穿过大量区块后，避免历史表无限膨胀（越玩越卡的主因之一）
            if (LAST_HEALTH.size() > 256) {
                LAST_HEALTH.clear();
            }
            Iterator<Entry> it = ENTRIES.iterator();
            while (it.hasNext()) {
                Entry en = it.next();
                en.age++;
                if (en.age > TTL) {
                    it.remove();
                }
            }
        } catch (Throwable t) {
            LAST_HEALTH.clear();
            ENTRIES.clear();
        }
    }

    /** 服务端点名的伤害（玩家之间互打也能显示）。 */
    public static void spawnExternal(net.minecraft.world.entity.Entity e, float amount) {
        if (e instanceof LivingEntity le) {
            spawn(le, amount);
        }
    }

    private static void spawn(LivingEntity le, float amount) {
        if (ENTRIES.size() > 64) {
            ENTRIES.remove(0);
        }
        double top = le.getY() + le.getBoundingBox().getYsize() + 0.35;
        double ground = le.getY() + 0.08;
        String text = amount >= 10.0f ? String.valueOf(Math.round(amount)) : String.format("%.1f", amount);
        ENTRIES.add(new Entry(le.getX(), top, ground, le.getZ(), text));
    }

    /** 挂在 HUD 上绘制（屏幕空间投影，跟着相机走） */
    public static void render(GuiGraphicsExtractor g, DeltaTracker deltaTracker) {
        if (ENTRIES.isEmpty()) {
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
                com.daomu26.Daomu26Mod.LOGGER.warn("伤害飘字渲染异常已隔离: {}", t.toString());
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
        int guiW = g.guiWidth();
        int guiH = g.guiHeight();

        for (Entry en : ENTRIES) {
            double p = Math.min(1.0, en.age / (double) TTL);
            // 先快后慢地往下掉，落到地面位置为止
            double fall = (en.startY - en.groundY) * Math.min(1.0, p * 1.35);
            double wy = en.startY - fall;
            Vector4f clip = new Vector4f(
                    (float) (en.x - camPos.x),
                    (float) (wy - camPos.y),
                    (float) (en.z - camPos.z),
                    1f);
            mvp.transform(clip);
            if (clip.w <= 0.01f) {
                continue;
            }
            float ndcX = clip.x / clip.w;
            float ndcY = clip.y / clip.w;
            if (ndcX < -1.2f || ndcX > 1.2f || ndcY < -1.2f || ndcY > 1.2f) {
                continue;
            }
            int sx = (int) ((ndcX * 0.5f + 0.5f) * guiW);
            int sy = (int) ((0.5f - ndcY * 0.5f) * guiH);
            int alpha = p > 0.72 ? (int) ((1.0 - p) / 0.28 * 255) : 255;
            alpha = Math.max(0, Math.min(255, alpha));
            int color = (alpha << 24) | (COLOR & 0x00FFFFFF);
            String text = en.text;
            int w = mc.font.width(text);
            // 2 倍放大 + 深色描边，远距离也看得清
            g.pose().pushMatrix();
            g.pose().translate(sx - w, sy);
            g.pose().scale(2.0f, 2.0f);
            g.text(mc.font, text, 1, 1, 0xB0000000, false);
            g.text(mc.font, text, 0, 0, color, true);
            g.pose().popMatrix();
        }
    }
}
