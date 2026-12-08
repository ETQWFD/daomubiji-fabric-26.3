package com.daomu26.client;

import com.daomu26.BodyPayload;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.Minecraft;

/** 把移速/身体缩放同步给装了同版本服务端的好友服。 */
public final class BodySender {
    private BodySender() {
    }

    public static void push() {
        Minecraft mc = Minecraft.getInstance();
        LocalServerBridge.apply();
        if (mc.player == null || mc.getConnection() == null) {
            return;
        }
        try {
            if (ClientPlayNetworking.canSend(BodyPayload.TYPE)) {
                ClientPlayNetworking.send(new BodyPayload(GuiConfig.speedMultiplier, GuiConfig.jumpMultiplier, GuiConfig.playerScale));
            }
        } catch (Throwable ignored) {
        }
    }
}
