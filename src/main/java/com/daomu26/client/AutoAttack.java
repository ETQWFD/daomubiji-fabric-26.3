package com.daomu26.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.multiplayer.MultiPlayerGameMode;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.component.SwingAnimation;
import net.minecraft.world.phys.Vec3;

/**
 * J 键自动攻击 + Z 键自动瞄准（两个开关互相独立）：
 * - J（自动攻击）：9 格内最近的一个生物，蓄力到阈值就打一下（单体，不打范围，
 *   避免周围生物多时一顿乱打）；攻击间隔已缩短（蓄力到 50% 就出手）。
 * - Z（自动瞄准）：开启后准星实时锁定 9 格内最近生物的头部，修复打怪时
 *   准星被受击晃动/击退带偏的问题；按 Z 关闭即恢复手动视角。
 * - 走原版攻击链路（MultiPlayerGameMode.attack -> ServerboundAttackPacket），服务端正常结算；
 * - 打开任意界面（聊天/背包）时自动暂停，防止误伤。
 */
public final class AutoAttack {
    /** J：自动攻击开关。 */
    public static volatile boolean enabled = false;
    /** Z：自动瞄准开关。 */
    public static volatile boolean aimEnabled = false;

    /** 攻击 / 瞄准范围（格）。 */
    public static final double RANGE = 9.0;
    private static final double RANGE_SQR = RANGE * RANGE;
    /** 攻击蓄力阈值：越小出手越快（0.05=蓄到 5% 就出手，几乎每 tick 一击）。 */
    private static final float MIN_STRENGTH = 0.05f;

    private AutoAttack() {
    }

    /**
     * Z 键自动瞄准的唯一写入口：关闭时立刻清掉锁定目标，
     * 保证 aimTick 下一 tick 起绝不再改写视角（关掉就彻底交还鼠标）。
     */
    public static void setAim(boolean on) {
        aimEnabled = on;
        if (!on) {
            aimTarget = null;
        }
    }

    /** 当前被锁定的目标；仅 aimEnabled 为 true 时非空。 */
    private static volatile LivingEntity aimTarget = null;

    /** J 键自动攻击：只打 9 格内最近的一个目标。 */
    public static void tick(Minecraft mc) {
        if (!enabled) {
            return;
        }
        LocalPlayer player = mc.player;
        if (player == null || mc.level == null || !player.isAlive()) {
            return;
        }
        if (mc.gui.screen() != null) {
            return; // 打开界面时暂停
        }
        if (player.getAttackStrengthScale(0.0f) < MIN_STRENGTH) {
            return; // 缩短后的攻击间隔，蓄力到阈值就出手
        }
        MultiPlayerGameMode gameMode = mc.gameMode;
        if (gameMode == null) {
            return;
        }

        Entity nearest = null;
        double bestSqr = RANGE_SQR;
        for (Entity e : mc.level.entitiesForRendering()) {
            if (!(e instanceof LivingEntity) || !e.isAlive() || e == player) {
                continue;
            }
            if (e instanceof Player p && (p.isCreative() || p.isSpectator())) {
                continue;
            }
            double dSqr = e.distanceToSqr(player);
            if (dSqr <= bestSqr) {
                bestSqr = dSqr;
                nearest = e;
            }
        }
        if (nearest == null) {
            return;
        }

        gameMode.attack(player, nearest);
        player.swing(InteractionHand.MAIN_HAND, SwingAnimation.DEFAULT, true);
    }

    /** Z 键自动瞄准：准星实时锁定 9 格内最近生物的头部。 */
    public static void aimTick(Minecraft mc) {
        if (!aimEnabled) {
            aimTarget = null;
            return; // 关闭即彻底不再改写视角，鼠标立刻恢复手动
        }
        LocalPlayer player = mc.player;
        if (player == null || mc.level == null || !player.isAlive()) {
            aimTarget = null;
            return;
        }
        if (mc.gui.screen() != null) {
            return;
        }

        LivingEntity nearest = null;
        double bestSqr = RANGE_SQR;
        for (Entity e : mc.level.entitiesForRendering()) {
            if (!(e instanceof LivingEntity living) || !e.isAlive() || e == player) {
                continue;
            }
            if (e instanceof Player p && (p.isCreative() || p.isSpectator())) {
                continue;
            }
            double dSqr = e.distanceToSqr(player);
            if (dSqr <= bestSqr) {
                bestSqr = dSqr;
                nearest = living;
            }
        }
        aimTarget = nearest;
        if (nearest != null) {
            aimAt(player, nearest);
        }
    }

    /** 把玩家视角（yaw/pitch）对准目标头部，原版封包会自动把新朝向同步给服务端。 */
    private static void aimAt(LocalPlayer player, LivingEntity target) {
        Vec3 eye = player.getEyePosition();
        Vec3 targetEye = target.getEyePosition();
        double dx = targetEye.x - eye.x;
        double dy = targetEye.y - eye.y;
        double dz = targetEye.z - eye.z;
        double horizontal = Math.sqrt(dx * dx + dz * dz);
        if (horizontal < 1.0E-4 && Math.abs(dy) < 1.0E-4) {
            return;
        }
        float yaw = (float) (Math.toDegrees(Math.atan2(dz, dx)) - 90.0);
        float pitch = (float) (-Math.toDegrees(Math.atan2(dy, horizontal)));
        player.setYRot(yaw);
        player.setYHeadRot(yaw);
        player.setYBodyRot(yaw);
        player.setXRot(pitch);
    }
}
