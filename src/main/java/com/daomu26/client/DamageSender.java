package com.daomu26.client;

import com.daomu26.DamagePayload;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.Minecraft;

/**
 * 把菜单里的「自定义攻击伤害」推给服务端。
 *
 * 伤害在服务端结算，客户端只改属性没有任何意义：
 * - 单人：直接改集成服务端属性；
 * - 好友服装了同版本服务端：发送 DamagePayload；
 * - 纯客户端服务端：不做假同步，界面会显示“需服务端”。
 */
public final class DamageSender {
    private DamageSender() {
    }

    public static void push() {
        Minecraft mc = Minecraft.getInstance();
        float v = GuiConfig.damageOn ? GuiConfig.damageValue : 0.0f;
        LocalServerBridge.apply();
        if (mc.player == null || mc.hasSingleplayerServer() || mc.getConnection() == null) {
            return;
        }
        try {
            if (ClientPlayNetworking.canSend(DamagePayload.TYPE)) {
                ClientPlayNetworking.send(new DamagePayload(v));
            }
        } catch (Throwable ignored) {
            // 服务端没注册这个频道时静默跳过，由界面状态提示
        }
    }
}
