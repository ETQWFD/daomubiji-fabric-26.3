package com.daomu26.client;

import com.daomu26.GiveItemPayload;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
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
        try {
            if (ServerProbe.modded() && ClientPlayNetworking.canSend(com.daomu26.GiveStackPayload.TYPE)) {
                ClientPlayNetworking.send(new com.daomu26.GiveStackPayload(tag));
                return true;
            }
        } catch (Throwable ignored) {
        }
        mc.player.sendSystemMessage(Component.literal(
                "§e这台服务端没装本模组，NBT 物品无法被服务端认可；单人/自建服可直接导入。"));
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
        try {
            if (ServerProbe.modded() && ClientPlayNetworking.canSend(GiveItemPayload.TYPE)) {
                ClientPlayNetworking.send(new GiveItemPayload(itemId, count));
                return true;
            }
        } catch (Throwable ignored) {
            // 落到下面的提示
        }
        mc.player.sendSystemMessage(Component.literal(
                "§e这台服务端没有装本模组，客户端没法凭空造出服务器认可的物品；"
                        + "单人/自己开服（把服务端包 jar 放进服务端 mods）即可免指令发放。"));
        return false;
    }
}
