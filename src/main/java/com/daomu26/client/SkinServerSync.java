package com.daomu26.client;

import com.daomu26.SkinBroadcastPayload;
import com.daomu26.SkinUploadPayload;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 单人存档 / 局域网房主内的皮肤同步服务端。
 *
 * <p>客户端 jar 只注册了 client entrypoint，Daomu26Mod 不会在客户端启动；
 * 但单人/局域网会内置服务端，所以这里在客户端初始化时把服务端接收器也注册上，
 * 这样好友进房后能收到房主和其它同模组玩家的皮肤。</p>
 */
public final class SkinServerSync {
    private static final Map<UUID, byte[]> SKINS = new ConcurrentHashMap<>();
    private static boolean registered;

    private SkinServerSync() {
    }

    public static void register() {
        if (registered) return;
        registered = true;
        try {
            ServerPlayNetworking.registerGlobalReceiver(SkinUploadPayload.TYPE, (payload, ctx) -> {
                ServerPlayer player = ctx.player();
                if (player == null || payload.png() == null || payload.png().length == 0) return;
                byte[] png = payload.png().clone();
                SKINS.put(player.getUUID(), png);
                player.level().getServer().execute(() -> {
                    SkinBroadcastPayload out = new SkinBroadcastPayload(player.getUUID(), png);
                    for (ServerPlayer target : player.level().getServer().getPlayerList().getPlayers()) {
                        if (ServerPlayNetworking.canSend(target, SkinBroadcastPayload.TYPE)) {
                            ServerPlayNetworking.send(target, out);
                        }
                    }
                });
            });
            ServerPlayConnectionEvents.JOIN.register((handler, sender, server) -> {
                ServerPlayer player = handler.player;
                server.execute(() -> {
                    for (var e : SKINS.entrySet()) {
                        if (ServerPlayNetworking.canSend(player, SkinBroadcastPayload.TYPE)) {
                            ServerPlayNetworking.send(player, new SkinBroadcastPayload(e.getKey(), e.getValue()));
                        }
                    }
                });
            });
            ServerLifecycleEvents.SERVER_STOPPED.register(server -> SKINS.clear());
        } catch (Throwable ignored) {
            // 纯客户端未启动内置服务端时忽略
        }
    }
}
