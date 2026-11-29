package com.daomu26.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.protocol.game.ServerboundMovePlayerPacket;

/**
 * 客户端防摔（NoFall）：服务端没装本模组时的无敌降级方案。
 *
 * 原理（已对 26.3 官方字节码核实）：ServerGamePacketListenerImpl.handleMovePlayer
 * 会用【客户端上报的 onGround】调用 doCheckFallDamage / resetFallDistance，
 * 因此客户端在腾空期间上报 onGround=true，服务端就不会结算摔落伤害。
 * 这一路不依赖服务端安装任何模组，所以在原版服务端/好友服务器上也有效。
 *
 * 注意：它只防摔落。溺水、爆炸、箭、怪物等伤害由服务端结算，
 * 要完全无敌仍需服务端安装同款 jar（N 键会自动走服务端路径）。
 */
public final class NoFall {
    public static volatile boolean enabled = false;

    private static int tick = 0;

    private NoFall() {
    }

    public static void tick(Minecraft mc) {
        if (!enabled) {
            return;
        }
        LocalPlayer player = mc.player;
        if (player == null || mc.level == null || !player.isAlive()) {
            return;
        }
        // 客户端侧：清零已累积的坠落高度
        try {
            player.fallDistance = 0.0f;
            player.resetFallDistance();
        } catch (Throwable ignored) {
            // 字段/方法差异不影响主路径
        }
        // 服务端侧：腾空时定期上报 onGround=true，让服务端不结算摔伤
        if (!player.onGround() && ++tick % 2 == 0) {
            try {
                if (player.connection != null) {
                    player.connection.send(new ServerboundMovePlayerPacket.StatusOnly(
                            true, player.horizontalCollision));
                }
            } catch (Throwable ignored) {
                // 发包失败不影响游戏
            }
        }
    }
}
