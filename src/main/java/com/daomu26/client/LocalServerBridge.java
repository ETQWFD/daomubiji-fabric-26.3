package com.daomu26.client;

import net.minecraft.client.Minecraft;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.Attributes;

/**
 * 单机直连通道：不依赖服务端安装本模组。
 *
 * <p>单机时客户端进程里就带着集成服务端（IntegratedServer），本类直接在该服务端线程上
 * 改玩家属性，所以「攻击伤害 / 攻击距离」即使不往服务端 mods 里放 jar 也会立刻生效，
 * 也不会出现「清单里改了、打怪还是原版伤害」的错位。</p>
 *
 * <p>多人服务器（hasSingleplayerServer()==false）没有这层通道，只能靠
 * DamagePayload / ReachPayload 走服务端；服务端没装模组时数值当然改不了。</p>
 */
public final class LocalServerBridge {
    private LocalServerBridge() {
    }

    /** 客户端属性顺带也写一份：让准星射线能锁到更远的目标。 */
    public static void apply() {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null) {
            return;
        }
        try {
            AttributeInstance ce = mc.player.getAttribute(Attributes.ENTITY_INTERACTION_RANGE);
            if (ce != null) {
                ce.setBaseValue(reachValue());
            }
            AttributeInstance cd = mc.player.getAttribute(Attributes.ATTACK_DAMAGE);
            if (cd != null && GuiConfig.damageOn) {
                cd.setBaseValue(GuiConfig.damageValue);
            }
        } catch (Throwable ignored) {
            // 客户端属性只是辅助，失败不影响服务端生效
        }

        if (!mc.hasSingleplayerServer()) {
            return;
        }
        MinecraftServer server = mc.getSingleplayerServer();
        if (server == null) {
            return;
        }
        final java.util.UUID uuid = mc.player.getUUID();
        server.execute(() -> {
            try {
                var list = server.getPlayerList();
                if (list == null) {
                    return;
                }
                ServerPlayer sp = list.getPlayer(uuid);
                if (sp == null) {
                    return;
                }
                AttributeInstance reach = sp.getAttribute(Attributes.ENTITY_INTERACTION_RANGE);
                if (reach != null) {
                    reach.setBaseValue(reachValue());
                }
                AttributeInstance dmg = sp.getAttribute(Attributes.ATTACK_DAMAGE);
                if (dmg != null) {
                    dmg.setBaseValue(GuiConfig.damageOn ? GuiConfig.damageValue : 1.0);
                }
                AttributeInstance speed = sp.getAttribute(Attributes.ATTACK_SPEED);
                if (speed != null) {
                    speed.setBaseValue(20.0);
                }
            } catch (Throwable ignored) {
                // 集成服务端未就绪时静默跳过，下一 tick 还会再来
            }
        });
    }

    /** 26.3 服务端判定是「属性值 + 3.0 格」，所以这里减 3。 */
    private static double reachValue() {
        return Math.max(3.0, GuiConfig.attackReach - 3.0);
    }
}
