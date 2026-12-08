package com.daomu26.client;

import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;

/**
 * 右下角血量小人：头/躯干/左右手/左右腿分别显示健康度。
 *
 * <p>受伤部位由最近一次伤害来源方向估算：上方打头、下方打腿、侧面打手，
 * 摔落/火焰/中毒按腿或躯干处理；回血时各部位逐渐恢复。它读取的是玩家真实
 * 生命值与伤害来源，不做服务器数值修改。</p>
 */
public final class HealthBodyHud {
    private static final int PARTS = 6;
    private static final float[] HEALTH = new float[PARTS];
    private static float lastHealth = -1.0f;
    private static int hurtFlash = 0;
    private static boolean initialized = false;

    private HealthBodyHud() {
    }

    public static void tick(Minecraft mc) {
        if (mc.player == null) {
            initialized = false;
            lastHealth = -1.0f;
            return;
        }
        if (!ClientModules.healthBody) {
            return;
        }
        LocalPlayer p = mc.player;
        float max = Math.max(1.0f, p.getMaxHealth());
        float ratio = Math.max(0.0f, Math.min(1.0f, p.getHealth() / max));
        if (!initialized) {
            for (int i = 0; i < PARTS; i++) HEALTH[i] = ratio;
            lastHealth = ratio;
            initialized = true;
            return;
        }
        if (ratio < lastHealth - 0.0001f) {
            int part = hurtPart(p);
            float lost = (lastHealth - ratio) * max;
            HEALTH[part] = Math.max(0.0f, HEALTH[part] - lost / Math.max(1.0f, max * 0.22f));
            hurtFlash = 12;
            // 总血量很低时整体变红；正常受伤只让对应部位变红，其他部位保持绿色。
            if (ratio <= 0.35f) {
                for (int i = 0; i < PARTS; i++) {
                    HEALTH[i] = Math.min(HEALTH[i], ratio);
                }
            }
        }
        // 关键：即使总血量没有变化（例如满血站着），各部位也要持续回绿。
        // 旧实现只在“本 tick 回血”时恢复，受伤后满血也会永远停在红色。
        for (int i = 0; i < PARTS; i++) {
            if (HEALTH[i] < ratio) {
                float step = Math.max(0.006f, (ratio - HEALTH[i]) * 0.12f);
                HEALTH[i] = Math.min(ratio, HEALTH[i] + step);
            } else if (HEALTH[i] > ratio) {
                // 总血量下降但伤害来源未知时，向下限收敛，避免局部显示超过真实血量。
                HEALTH[i] = Math.max(ratio, HEALTH[i] - 0.02f);
            }
            HEALTH[i] = Math.max(0.0f, Math.min(1.0f, HEALTH[i]));
        }
        if (hurtFlash > 0) hurtFlash--;
        lastHealth = ratio;
    }

    private static int hurtPart(LocalPlayer p) {
        try {
            DamageSource src = p.getLastDamageSource();
            if (src != null) {
                Entity attacker = src.getEntity();
                if (attacker != null) {
                    Vec3 a = attacker.position();
                    double dy = a.y - p.getY();
                    if (dy > 0.9) return 0; // 头
                    if (dy < 0.25) return 4 + (a.x < p.getX() ? 0 : 1); // 左/右腿
                    double dx = a.x - p.getX();
                    double dz = a.z - p.getZ();
                    double yaw = Math.toRadians(p.getYRot());
                    double rightX = Math.cos(yaw);
                    double rightZ = Math.sin(yaw);
                    return (dx * rightX + dz * rightZ) >= 0 ? 2 : 3; // 右手/左手
                }
                String id = src.getMsgId() == null ? "" : src.getMsgId().toLowerCase(java.util.Locale.ROOT);
                if (id.contains("fall") || id.contains("lava") || id.contains("fire")
                        || id.contains("hot") || id.contains("cactus")) return 4;
                if (id.contains("magic") || id.contains("wither") || id.contains("dragon")) return 1;
                if (id.contains("arrow") || id.contains("trident") || id.contains("mob")) return 1;
            }
        } catch (Throwable ignored) {
        }
        return 1; // 未知伤害默认躯干
    }

    public static void render(GuiGraphicsExtractor g, DeltaTracker delta) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || !ClientModules.healthBody) return;
        LocalPlayer p = mc.player;
        int x = g.guiWidth() - 50;
        int y = g.guiHeight() - 66;
        g.fill(x - 5, y - 5, x + 31, y + 49, 0x99071018);
        g.fill(x - 5, y - 5, x - 3, y + 49, 0xCC4CC2FF);

        // 头
        part(g, x + 8, y, 10, 10, 0);
        // 躯干
        part(g, x + 7, y + 11, 12, 16, 1);
        // 左右手
        part(g, x, y + 11, 6, 15, 2);
        part(g, x + 20, y + 11, 6, 15, 3);
        // 左右腿
        part(g, x + 8, y + 28, 5, 16, 4);
        part(g, x + 14, y + 28, 5, 16, 5);

        String hp = Math.round(p.getHealth()) + "/" + Math.round(p.getMaxHealth());
        g.text(mc.font, hp, x - 2, y + 47, 0xFFB9D7EA, false);
    }

    private static void part(GuiGraphicsExtractor g, int x, int y, int w, int h, int idx) {
        float v = HEALTH[idx];
        int color;
        if (v >= 0.66f) {
            color = 0xFF39E58C;
        } else if (v >= 0.33f) {
            color = 0xFFFFD34D;
        } else {
            color = 0xFFFF4D5E;
        }
        g.fill(x, y, x + w, y + h, 0xCC15212E);
        g.fill(x + 1, y + 1, x + w - 1, y + h - 1, color);
        if (hurtFlash > 0) {
            g.fill(x, y, x + w, y + 1, 0xFFFFFFFF);
        }
    }
}
