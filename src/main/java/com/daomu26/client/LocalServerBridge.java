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
            // 客户端也把攻速拉满：本地蓄力条和「攻击间隔」的判定都读这个值，
            // 只改服务端的话客户端仍按原版 0.6 秒蓄力，间隔改小了也看不出变化。
            AttributeInstance cs = mc.player.getAttribute(Attributes.ATTACK_SPEED);
            if (cs != null) {
                cs.setBaseValue(20.0);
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

    /** 单机免命令发物品：在集成服务端线程直接塞背包，满了就掉在脚下。 */
    public static void give(String itemId, int count) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || !mc.hasSingleplayerServer()) {
            return;
        }
        MinecraftServer server = mc.getSingleplayerServer();
        if (server == null) {
            return;
        }
        final java.util.UUID uuid = mc.player.getUUID();
        server.execute(() -> {
            try {
                ServerPlayer sp = server.getPlayerList().getPlayer(uuid);
                if (sp == null) {
                    return;
                }
                var id = net.minecraft.resources.Identifier.tryParse(itemId);
                if (id == null) {
                    return;
                }
                var item = net.minecraft.core.registries.BuiltInRegistries.ITEM.getValue(id);
                if (item == null || item == net.minecraft.world.item.Items.AIR) {
                    return;
                }
                int left = Math.min(count, 64);
                while (left > 0) {
                    int size = Math.min(left, item.getDefaultMaxStackSize());
                    var stack = new net.minecraft.world.item.ItemStack(item, size);
                    if (!sp.getInventory().add(stack)) {
                        sp.level().addFreshEntity(new net.minecraft.world.entity.item.ItemEntity(
                                sp.level(), sp.getX(), sp.getY(), sp.getZ(), stack));
                    }
                    left -= size;
                }
            } catch (Throwable ignored) {
            }
        });
    }

    /** 单机免 OP 执行命令（白名单由 CommandRunner 统一校验）。 */
    public static void runCommand(String command) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || !mc.hasSingleplayerServer()) {
            return;
        }
        MinecraftServer server = mc.getSingleplayerServer();
        if (server == null) {
            return;
        }
        final java.util.UUID uuid = mc.player.getUUID();
        server.execute(() -> {
            try {
                ServerPlayer sp = server.getPlayerList().getPlayer(uuid);
                if (sp != null) {
                    com.daomu26.Daomu26Mod.runSafeCommand(sp, command);
                }
            } catch (Throwable ignored) {
            }
        });
    }

    /** 单机直接改无敌（不依赖指令/权限）。 */
    public static void setInvulnerable(boolean inv) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || !mc.hasSingleplayerServer()) {
            return;
        }
        MinecraftServer server = mc.getSingleplayerServer();
        if (server == null) {
            return;
        }
        final java.util.UUID uuid = mc.player.getUUID();
        server.execute(() -> {
            try {
                ServerPlayer sp = server.getPlayerList().getPlayer(uuid);
                if (sp != null) {
                    sp.setPermanentlyInvulnerable(inv);
                }
            } catch (Throwable ignored) {
            }
        });
    }

    /** 单机免命令发放 NBT 物品（自定义名字/附魔/属性）。 */
    public static void giveStack(net.minecraft.nbt.CompoundTag tag) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || !mc.hasSingleplayerServer()) {
            return;
        }
        MinecraftServer server = mc.getSingleplayerServer();
        if (server == null) {
            return;
        }
        final java.util.UUID uuid = mc.player.getUUID();
        server.execute(() -> {
            try {
                ServerPlayer sp = server.getPlayerList().getPlayer(uuid);
                if (sp == null) {
                    return;
                }
                var stack = net.minecraft.world.item.ItemStack.CODEC
                        .parse(net.minecraft.nbt.NbtOps.INSTANCE, tag).result()
                        .orElse(net.minecraft.world.item.ItemStack.EMPTY);
                if (stack.isEmpty()) {
                    return;
                }
                if (!sp.getInventory().add(stack)) {
                    sp.level().addFreshEntity(new net.minecraft.world.entity.item.ItemEntity(
                            sp.level(), sp.getX(), sp.getY(), sp.getZ(), stack));
                }
            } catch (Throwable ignored) {
            }
        });
    }

    /** 26.3 服务端判定是「属性值 + 3.0 格」，所以这里减 3。 */
    private static double reachValue() {
        return Math.max(3.0, GuiConfig.attackReach - 3.0);
    }
}
