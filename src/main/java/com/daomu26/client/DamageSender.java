package com.daomu26.client;

import com.daomu26.DamagePayload;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;

/**
 * 把菜单里的「自定义攻击伤害」推给服务端。
 * 伤害在服务端结算：服务端装了本模组才会把它写在 ATTACK_DAMAGE 属性上；
 * 没装时只提示一次原因，不重复刷屏。
 */
public final class DamageSender {
    private static boolean warned = false;

    private DamageSender() {
    }

    public static void push() {
        Minecraft mc = Minecraft.getInstance();
        float v = GuiConfig.damageOn ? GuiConfig.damageValue : 0.0f;
        // 单机：直接改集成服务端的属性，不需要服务端装模组
        LocalServerBridge.apply();
        try {
            if (ClientPlayNetworking.canSend(DamagePayload.TYPE)) {
                ClientPlayNetworking.send(new DamagePayload(v));
                warned = false;
                return;
            }
        } catch (Throwable ignored) {
            // 通道不可用按"服务端没装"处理
        }
        if (mc.hasSingleplayerServer()) {
            warned = false;
            return; // 单机已由集成服务端直接生效
        }
        if (!warned && mc.player != null) {
            warned = true;
            mc.player.sendSystemMessage(Component.literal(
                    "§e攻击伤害由服务端结算：当前服务端未安装本模组，该数值暂不生效。"
                            + "把服务端包里的 jar 放进服务端 mods/ 并重启即可。"));
        }
    }
}
