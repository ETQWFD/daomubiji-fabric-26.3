package com.daomu26.client;

import com.daomu26.SkinBroadcastPayload;
import com.daomu26.SkinUploadPayload;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;

import java.nio.file.Files;
import java.nio.file.Path;

/** 更衣室联机同步：把 PNG 发给装了本模组的服务端，再由服务端广播给同模组客户端。 */
public final class SkinSync {
    private SkinSync() {
    }

    public static void upload(Path png) {
        try {
            if (png == null || !Files.isRegularFile(png)) return;
            byte[] bytes = Files.readAllBytes(png);
            if (bytes.length == 0 || bytes.length > 128 * 1024) return;
            if (ClientPlayNetworking.canSend(SkinUploadPayload.TYPE)) {
                ClientPlayNetworking.send(new SkinUploadPayload(bytes));
                Minecraft mc = Minecraft.getInstance();
                if (mc.player != null) {
                    mc.player.sendOverlayMessage(Component.literal(
                            "§a皮肤已同步给同模组好友（原版客户端看不到自定义皮肤）"));
                }
            }
        } catch (Throwable ignored) {
        }
    }

    public static void registerReceiver() {
        ClientPlayNetworking.registerGlobalReceiver(SkinBroadcastPayload.TYPE, (payload, ctx) ->
                ctx.client().execute(() -> RemoteSkinManager.accept(payload.owner(), payload.png())));
    }
}
