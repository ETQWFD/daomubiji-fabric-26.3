package com.daomu26.client;

import net.minecraft.client.Minecraft;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderSet;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.structure.Structure;

import java.util.function.Consumer;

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
            AttributeInstance scale = mc.player.getAttribute(Attributes.SCALE);
            if (scale != null) {
                scale.setBaseValue(clampScale(GuiConfig.playerScale));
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
                AttributeInstance scale = sp.getAttribute(Attributes.SCALE);
                if (scale != null) {
                    scale.setBaseValue(clampScale(GuiConfig.playerScale));
                }
                AttributeInstance move = sp.getAttribute(Attributes.MOVEMENT_SPEED);
                if (move != null) {
                    move.setBaseValue(0.1 * Math.max(0.5f, Math.min(50.0f, GuiConfig.speedMultiplier)));
                }
            } catch (Throwable ignored) {
                // 集成服务端未就绪时静默跳过，下一 tick 还会再来
            }
        });
    }

    private static float clampScale(float value) {
        return Math.max(0.5f, Math.min(3.0f, value));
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


    /**
     * 单机/局域网房主：查询最近的结构。纯远程服没有世界种子，客户端无法真实定位，
     * 调用方需要显示“需服务端/单人”的提示。
     */
    public static void findNearestStructure(String structureId, Consumer<BlockPos> callback) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || !mc.hasSingleplayerServer()) {
            mc.execute(() -> callback.accept(null));
            return;
        }
        MinecraftServer server = mc.getSingleplayerServer();
        if (server == null) {
            mc.execute(() -> callback.accept(null));
            return;
        }
        final java.util.UUID uuid = mc.player.getUUID();
        server.execute(() -> {
            BlockPos found = null;
            try {
                var lookup = server.registryAccess().lookupOrThrow(Registries.STRUCTURE);
                Identifier id = Identifier.tryParse(structureId);
                if (id != null) {
                    var key = ResourceKey.create(Registries.STRUCTURE, id);
                    var holder = lookup.get(key).orElse(null);
                    var sp = server.getPlayerList().getPlayer(uuid);
                    if (holder != null && sp != null) {
                        ServerLevel level = (ServerLevel) sp.level();
                        found = level.findNearestMapStructure(
                                HolderSet.direct(holder), sp.blockPosition(), 512, false);
                    }
                }
            } catch (Throwable t) {
                com.daomu26.Daomu26Mod.LOGGER.debug("结构定位失败: {}", t.toString());
            }
            final BlockPos result = found;
            mc.execute(() -> callback.accept(result));
        });
    }

    /** 单机/局域网房主：传送到结构，或从地表搭一座玻璃塔再站到塔顶。 */
    public static void applyStructureAction(BlockPos pos, boolean glassTower) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || pos == null || !mc.hasSingleplayerServer()) {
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
                ServerLevel level = (ServerLevel) sp.level();
                if (glassTower) {
                    int surface = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, pos.getX(), pos.getZ());
                    int top = Math.min(level.getMaxY() - 2, Math.max(surface + 32, pos.getY() + 32));
                    for (int y = surface; y <= top; y++) {
                        level.setBlock(new BlockPos(pos.getX(), y, pos.getZ()),
                                Blocks.GLASS.defaultBlockState(), 3);
                    }
                    for (int dx = -1; dx <= 1; dx++) {
                        for (int dz = -1; dz <= 1; dz++) {
                            level.setBlock(new BlockPos(pos.getX() + dx, top, pos.getZ() + dz),
                                    Blocks.GLASS.defaultBlockState(), 3);
                        }
                    }
                    sp.teleportTo(pos.getX() + 0.5, top + 1.0, pos.getZ() + 0.5);
                    sp.sendSystemMessage(net.minecraft.network.chat.Component.literal(
                            "§a已用玻璃搭塔：塔顶 Y=" + (top + 1)));
                } else {
                    // 找到结构的真实包围盒，传送到“正上方”而不是结构内部/地下。
                    int centerX = pos.getX();
                    int centerZ = pos.getZ();
                    int targetY = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,
                            centerX, centerZ) + 2;
                    try {
                        var starts = level.structureManager().getAllStructuresAt(pos);
                        for (var entry : starts.entrySet()) {
                            var start = level.structureManager().getStructureAt(pos, entry.getKey());
                            if (start != null && start.isValid()) {
                                var box = start.getBoundingBox();
                                centerX = (box.minX() + box.maxX()) / 2;
                                centerZ = (box.minZ() + box.maxZ()) / 2;
                                targetY = Math.max(targetY, box.maxY() + 3);
                                break;
                            }
                        }
                    } catch (Throwable ignored) {
                    }
                    // 3x3 玻璃落脚台，避免“正上方”变成空中坠落；只在单人/房主本地执行。
                    for (int dx = -1; dx <= 1; dx++) {
                        for (int dz = -1; dz <= 1; dz++) {
                            level.setBlock(new BlockPos(centerX + dx, targetY - 1, centerZ + dz),
                                    Blocks.GLASS.defaultBlockState(), 3);
                        }
                    }
                    sp.teleportTo(centerX + 0.5, targetY + 0.2, centerZ + 0.5);
                    sp.sendSystemMessage(net.minecraft.network.chat.Component.literal(
                            "§a已传送到结构正上方：" + centerX + " " + targetY + " " + centerZ));
                }
            } catch (Throwable t) {
                com.daomu26.Daomu26Mod.LOGGER.warn("结构操作失败: {}", t.toString());
            }
        });
    }

    /** 单机直接回满血、灭火并补满饱食度（不依赖指令/权限）。 */
    public static void heal() {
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
                sp.setHealth(sp.getMaxHealth());
                sp.clearFire();
                sp.setRemainingFireTicks(0);
                sp.getFoodData().setFoodLevel(20);
                sp.getFoodData().setSaturation(20.0f);
                sp.sendSystemMessage(net.minecraft.network.chat.Component.literal(
                        "§a[本机服务端] 已回满血并灭火"));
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
