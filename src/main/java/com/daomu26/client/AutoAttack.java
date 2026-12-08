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
 * - J（自动攻击）：打范围内最近的一个生物（单体，不做范围攻击，避免周围生物多时乱打）；
 *   攻击间隔 1 tick，蓄力到 5% 就出手。
 * - Z（自动瞄准）：开启后准星实时锁定范围内最近生物的头部，修复打怪时准星被
 *   受击晃动/击退带偏的问题；按 Z 关闭即恢复手动视角。
 *
 * 关于"9 格打不到人"：攻击距离由【服务端】校验，客户端延长不了。26.3 服务端的判定是
 * ServerGamePacketListenerImpl.handleInteract -> Player.isWithinEntityInteractionRange(AABB, 3.0)，
 * 即「眼睛位置到目标包围盒的距离 < ENTITY_INTERACTION_RANGE 属性值 + 3.0」。
 * 原版属性值是 3.0，所以没装服务端模组时最多打到约 6 格；本模组的服务端会把该属性提到 9.0，
 * 此时上限为 12 格，9 格自然打得中。
 * 因此这里改为**按服务端实际允许的距离选目标**（与服务端同一套度量：眼睛 -> 包围盒），
 * 服务端允许多少就打多少，绝不再对着打不到的目标空挥；不足 9 格时提示一次原因。
 *
 * - 走原版攻击链路（MultiPlayerGameMode.attack -> ServerboundInteractPacket），服务端正常结算；
 * - 打开任意界面（聊天/背包）时自动暂停，防止误伤。
 */
public final class AutoAttack {
    /** J：自动攻击开关。 */
    public static volatile boolean enabled = false;
    /** Z：自动瞄准开关。 */
    public static volatile boolean aimEnabled = false;

    /** 本模组期望的攻击 / 瞄准范围（格）。实际生效值不会超过服务端允许的上限。 */
    public static final double RANGE = 9.0;
    /** 26.3 服务端攻击距离校验的额外容差（handleInteract 里传入的常量，实测为 3.0）。 */
    private static final double SERVER_SLACK = 3.0;
    /** 攻击间隔（tick）：1 = 每 tick 都尝试出手，即最快。 */
    /** 间隔改为可配置：GuiConfig.attackInterval，0 = 每 tick 都打。 */
    /** 攻击蓄力阈值：越小出手越快（0.05 = 蓄到 5% 就出手）。 */
    private static final float MIN_STRENGTH = 0.05f;

    private static int attackTick = 0;
    private static boolean reachHinted = false;
    /** 距下一次允许出手还剩多少 tick；由「攻击间隔」直接控制，0 表示每 tick 都能打。 */
    private static int cooldown = 0;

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

    /** 服务端实际允许的攻击距离 = ENTITY_INTERACTION_RANGE 属性值 + 容差。 */
    private static double serverReach(Player player) {
        try {
            return player.entityInteractionRange() + SERVER_SLACK;
        } catch (Throwable t) {
            return 3.0 + SERVER_SLACK;
        }
    }

    /** 与服务端完全一致的判定：眼睛位置到目标包围盒的距离。 */
    private static boolean within(Player player, Entity target, double reach) {
        try {
            return target.getBoundingBox().distanceToSqr(player.getEyePosition()) < reach * reach;
        } catch (Throwable t) {
            return false;
        }
    }

    /** 本次实际使用的攻击/瞄准距离：不超过模组上限，也不超过服务端允许的上限。 */
    private static double effectiveReach(Player player) {
        double want = Math.max(1.0, Math.min(GuiConfig.MAX_REACH, GuiConfig.attackReach));
        double reach = serverReach(player);
        if (reach < want && !reachHinted) {
            reachHinted = true;
            player.sendSystemMessage(net.minecraft.network.chat.Component.literal(
                    "§e服务端当前只允许约 §f" + String.format("%.1f", reach)
                            + " §e格，已按这个距离工作；想要更远，"
                            + "需服务端也装本模组（会自动同步你设的距离）。"));
        }
        return Math.min(want, reach);
    }

    /** 范围内最近的可攻击生物（用与服务端一致的度量），没有则返回 null。 */
    private static LivingEntity findNearest(Minecraft mc, LocalPlayer player, double reach) {
        LivingEntity nearest = null;
        double bestSqr = Double.MAX_VALUE;
        for (Entity e : mc.level.entitiesForRendering()) {
            if (!(e instanceof LivingEntity living) || !e.isAlive() || e == player) {
                continue;
            }
            if (e instanceof Player p && (p.isCreative() || p.isSpectator())) {
                continue;
            }
            if (!within(player, e, reach)) {
                continue;
            }
            double dSqr = e.getBoundingBox().distanceToSqr(player.getEyePosition());
            if (dSqr < bestSqr) {
                bestSqr = dSqr;
                nearest = living;
            }
        }
        return nearest;
    }

    /** J 键自动攻击：每 1 tick 尝试一次，只打范围内最近的一个目标。 */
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
        int interval = Math.max(0, Math.min(20, GuiConfig.attackInterval));
        // 间隔改成真正的倒计时：interval=1 每 tick 出手一次，5 就是每 5 tick 一次。
        // 以前用「% (interval+1)」再叠一个蓄力阈值，两个条件互相盖住，改数值几乎看不出区别。
        if (cooldown > 0) {
            cooldown--;
            return;
        }
        // 不再用「蓄力 5%」当门槛：服务端的攻速已经拉到 20（每 tick 满蓄力），
        // 客户端这个阈值反而会把间隔锁死在 0.6 秒，改 0/1/5 tick 看起来都一样。
        MultiPlayerGameMode gameMode = mc.gameMode;
        if (gameMode == null) {
            return;
        }

        LivingEntity nearest = findNearest(mc, player, effectiveReach(player));
        if (nearest == null) {
            return;
        }

        gameMode.attack(player, nearest);
        player.swing(InteractionHand.MAIN_HAND, SwingAnimation.DEFAULT, true);
        ClientModules.onAttack(nearest);
        cooldown = Math.max(0, interval - 1);
        attackTick++;
    }

    /** Z 键自动瞄准：准星实时锁定范围内最近生物的头部。 */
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

        LivingEntity nearest = findNearest(mc, player, effectiveReach(player));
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
