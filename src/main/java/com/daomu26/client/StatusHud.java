package com.daomu26.client;

import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;

/**
 * 左上角状态条：哪些功能开着、ESP 当前框到几个目标。
 * 目的：菜单里点了开关之后，关掉菜单也能一眼看到到底生效没有。
 */
public final class StatusHud {
    private static final int COL_ON = 0xFF5BE37A;
    private static final int COL_OFF = 0xFF9FB3C8;
    private static final int COL_BG = 0x88000000;

    private StatusHud() {
    }

    public static void render(GuiGraphicsExtractor g, DeltaTracker deltaTracker) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null) {
            return;
        }
        StringBuilder sb = new StringBuilder();
        boolean any = false;
        if (EspHud.enabled) {
            sb.append("ESP ").append(EspHud.lastCount).append("  ");
            any = true;
        }
        if (AutoAttack.enabled) {
            sb.append("自动攻击  ");
            any = true;
        }
        if (AutoAttack.aimEnabled) {
            sb.append("自动瞄准  ");
            any = true;
        }
        if (EspFlyClient.isFlyEnabled()) {
            sb.append("飞行  ");
            any = true;
        }
        if (EspFlyClient.isInvEnabled()) {
            sb.append("无敌  ");
            any = true;
        }
        if (NoFall.enabled) {
            sb.append("防摔  ");
            any = true;
        }
        if (XrayPack.active()) {
            sb.append("矿透  ");
            any = true;
        }
        // 即使一个功能都没开，也要能一眼看到服务端有没有装本模组
        if (!any && "仅客户端".equals(ServerProbe.label())) {
            String only = "盗墓之笔记 · " + ServerProbe.label();
            int w0 = mc.font.width(only) + 8;
            g.fill(4, 4, 4 + w0, 18, COL_BG);
            g.text(mc.font, Component.literal(only), 8, 7, COL_OFF, false);
            return;
        }
        String text = "盗墓之笔记 · " + sb.toString().trim() + " · " + ServerProbe.label();
        int w = mc.font.width(text) + 8;
        g.fill(4, 4, 4 + w, 18, COL_BG);
        g.text(mc.font, Component.literal(text), 8, 7, COL_ON, false);
    }
}
