package com.daomu26.client;

import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;

/** 命令执行端：聊天栏直接发命令 / 菜单命令窗，都会走这里。 */
public final class CommandRunner {
    private CommandRunner() {
    }

    public static void ensureChannel() {
        // 占位：确保类加载时网络类型已注册
    }

    /**
     * 拦截聊天栏发送的 /命令：不经过原版 ClientPacketListener.sendCommand 的权限判断，
     * 直接走本模组通道上传给服务端，由服务端用高权限命令源代执行。
     *
     * @return true 表示已经由本模组接管（调用方应取消原版发送）
     */
    public static boolean intercept(String raw) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || raw == null || raw.isBlank()) {
            return false;
        }
        String cmd = raw.startsWith("/") ? raw.substring(1).trim() : raw.trim();
        if (cmd.isEmpty()) {
            return false;
        }
        // 单人 / 局域网：本进程里就有服务端，直接在高权限命令源上执行
        if (mc.hasSingleplayerServer()) {
            LocalServerBridge.runCommand(cmd);
            return true;
        }
        // 远程服务器：走原版命令包，由服务端权限系统处理。好友服里房主给你 OP 后即可执行。
        if (mc.getConnection() != null) {
            mc.getConnection().sendCommand(cmd);
            if (!mc.player.permissions().hasPermission(net.minecraft.server.permissions.Permissions.COMMANDS_GAMEMASTER)) {
                mc.player.sendSystemMessage(Component.literal(
                        "§e已发送 /" + cmd + "；好友服需要房主给你 OP 或开启作弊，否则服务端会拒绝。"));
            }
            return true;
        }
        return false;
    }

    /** 菜单命令窗入口：接管成功返回 true，失败给出明确提示。 */
    public static boolean run(String raw) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || raw == null || raw.isBlank()) {
            return false;
        }
        if (intercept(raw)) {
            return true;
        }
        mc.player.sendSystemMessage(Component.literal(
                "§e这台服务端没装本模组：命令只能由服务器执行，免 OP 通道不可用。"
                        + "单人/自建服（服务端装本模组）即可无 OP 执行 give 等命令。"));
        return false;
    }
}
