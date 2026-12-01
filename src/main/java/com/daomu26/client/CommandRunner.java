package com.daomu26.client;

import com.daomu26.RunCommandPayload;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;

/** 命令窗口的执行端：单机直连 / 装了模组的服务端走通道；都没有就明确提示。 */
public final class CommandRunner {
    private CommandRunner() {
    }

    public static void ensureChannel() {
        // 占位：确保类加载时网络类型已注册
    }

    public static boolean run(String raw) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || raw == null || raw.isBlank()) {
            return false;
        }
        if (mc.hasSingleplayerServer()) {
            LocalServerBridge.runCommand(raw);
            return true;
        }
        try {
            if (ServerProbe.modded() && ClientPlayNetworking.canSend(RunCommandPayload.TYPE)) {
                ClientPlayNetworking.send(new RunCommandPayload(raw));
                return true;
            }
        } catch (Throwable ignored) {
        }
        mc.player.sendSystemMessage(Component.literal(
                "§e这台服务端没装本模组：命令只能由服务器执行，免 OP 通道不可用。"
                        + "单人/自建服（服务端装本模组）即可无 OP 执行 give 等命令。"));
        return false;
    }
}
