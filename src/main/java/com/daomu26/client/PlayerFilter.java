package com.daomu26.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.world.entity.player.Player;

/**
 * 只把真实在线玩家当作“玩家定位”目标。
 *
 * <p>服务端 NPC/假人通常是 ServerPlayer 实体但不出现在 tab 玩家列表里；
 * 这里用客户端连接的真实 listedPlayers 白名单过滤，避免把小地图/定位条
 * 浪费在假人身上。没有连接对象（例如单人本地玩家）时只保留自己。</p>
 */
public final class PlayerFilter {
    private PlayerFilter() {
    }

    public static boolean isRealPlayer(Minecraft mc, Player player) {
        if (player == null) return false;
        if (player == mc.player) return true;
        if (!player.isAlive()) return false;
        try {
            ClientPacketListener conn = mc.getConnection();
            if (conn == null) return false;
            for (PlayerInfo info : conn.getListedOnlinePlayers()) {
                if (info == null || info.getProfile() == null) continue;
                if (info.getProfile().id() != null
                        && info.getProfile().id().equals(player.getUUID())) {
                    return true;
                }
            }
        } catch (Throwable ignored) {
        }
        return false;
    }
}
