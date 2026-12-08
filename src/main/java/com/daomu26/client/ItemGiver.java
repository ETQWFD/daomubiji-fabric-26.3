package com.daomu26.client;

import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;

/**
 * 物品库的发放通道（全程不用 /give 指令）：
 * 1) 单机：直接调集成服务端把物品塞进背包（LocalServerBridge），不需要 OP、不需要指令；
 * 2) 服务端装了本模组：走 GiveItemPayload，服务端直接 add 到背包，同样不碰指令权限；
 * 3) 服务端没装：明确告知不可用，不再偷偷发 /give 然后静默失败。
 */
public final class ItemGiver {
    private ItemGiver() {
    }

    /** 导入 NBT 物品（CompoundTag 已解析好）。 */
    public static boolean giveStack(net.minecraft.nbt.CompoundTag tag) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || tag == null) {
            return false;
        }
        if (mc.hasSingleplayerServer()) {
            LocalServerBridge.giveStack(tag);
            return true;
        }
        // 好友服/远程服：有 OP 时用原版 summon 把物品掉在脚下，服务端生成、可正常拾取
        if (mc.player.permissions().hasPermission(
                net.minecraft.server.permissions.Permissions.COMMANDS_GAMEMASTER)) {
            try {
                String snbt = tag.toString();
                mc.player.connection.sendCommand("summon minecraft:item ~ ~1 ~ {Item:" + snbt
                        + ",PickupDelay:0s}");
                mc.player.sendSystemMessage(Component.literal(
                        "§bETC §7已通过 OP 命令把 NBT 物品掉在脚下，走过去拾取。"));
                return true;
            } catch (Throwable t) {
                mc.player.sendSystemMessage(Component.literal(
                        "§cNBT 物品命令发送失败：" + t.getClass().getSimpleName()));
                return false;
            }
        }
        mc.player.sendSystemMessage(Component.literal(
                "§e好友服需要房主给你 OP 才能生成 NBT 物品；单人/自建服可直接导入。"));
        return false;
    }

    /** @return true 表示已交给某个可用通道。 */
    public static boolean give(String itemId, int count) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null) {
            return false;
        }
        if (mc.hasSingleplayerServer()) {
            LocalServerBridge.give(itemId, count);
            return true;
        }
        if (mc.player.permissions().hasPermission(
                net.minecraft.server.permissions.Permissions.COMMANDS_GAMEMASTER)) {
            mc.player.connection.sendCommand("give @s " + itemId + " " + Math.max(1, count));
            mc.player.sendSystemMessage(Component.literal(
                    "§bETC §7已通过 OP 命令发放：" + itemId + " ×" + Math.max(1, count)));
            return true;
        }
        mc.player.sendSystemMessage(Component.literal(
                "§e好友服需要房主给你 OP 才能发放物品；单人/自建服可直接导入。"));
        return false;
    }
}
