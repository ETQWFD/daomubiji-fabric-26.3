package com.daomu26.client;

import com.daomu26.ReachPayload;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;

/** 把菜单里的「攻击距离」推给服务端（服务端写成 ENTITY_INTERACTION_RANGE = 距离 - 3）。 */
public final class ReachSender {
    private ReachSender() {
    }

    public static void push() {
        // 单机：直接改集成服务端的 ENTITY_INTERACTION_RANGE
        LocalServerBridge.apply();
        try {
            if (ClientPlayNetworking.canSend(ReachPayload.TYPE)) {
                ClientPlayNetworking.send(new ReachPayload(GuiConfig.attackReach));
            }
        } catch (Throwable ignored) {
            // 服务端没装本模组时通道不可用：客户端仍按自身距离锁敌
        }
    }
}
