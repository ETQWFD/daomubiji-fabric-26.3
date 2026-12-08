package com.daomu26.client;

import com.daomu26.ReachPayload;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.Minecraft;

/** 把菜单里的「攻击距离」推给服务端（服务端写成 ENTITY_INTERACTION_RANGE = 距离 - 3）。 */
public final class ReachSender {
    private ReachSender() {
    }

    public static void push() {
        Minecraft mc = Minecraft.getInstance();
        LocalServerBridge.apply();
        if (mc.player == null || mc.hasSingleplayerServer() || mc.getConnection() == null) {
            return;
        }
        try {
            if (ClientPlayNetworking.canSend(ReachPayload.TYPE)) {
                ClientPlayNetworking.send(new ReachPayload(GuiConfig.attackReach));
            }
        } catch (Throwable ignored) {
        }
    }
}
