package com.daomu26.client;

import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Player;

/** 26.3 客户端功能 HUD：坐标 / 模块列表 / 人物面板 / 按键 / 速度。 */
public final class ModuleHud {
    private static final int BG = 0x99000000;
    private static final int FG = 0xFF8FE3FF;
    private static final int MUTED = 0xFFB8C4D4;
    private static final int GREEN = 0xFF5BE37A;

    private ModuleHud() {
    }

    public static void render(GuiGraphicsExtractor g, DeltaTracker delta) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.level == null) return;
        var p = mc.player;
        int sw = g.guiWidth();
        int sh = g.guiHeight();
        int y = ClientModules.hudCompact ? 4 : 22;

        if (ClientModules.showCoords) {
            String t = String.format("XYZ %.1f / %.1f / %.1f", p.getX(), p.getY(), p.getZ());
            g.fill(4, y, 8 + mc.font.width(t), y + 12, BG);
            g.text(mc.font, Component.literal(t), 8, y + 2, FG, false);
            y += 14;
        }
        if (ClientModules.movementHud) {
            double speed = p.getDeltaMovement().horizontalDistance() * 20.0;
            String t = String.format("速度 %.2f m/s", speed);
            g.fill(4, y, 8 + mc.font.width(t), y + 12, BG);
            g.text(mc.font, Component.literal(t), 8, y + 2, FG, false);
            y += 14;
        }
        if (ClientModules.heartbeat) {
            float ratio = Math.max(0.0f, Math.min(1.0f, p.getHealth() / Math.max(1.0f, p.getMaxHealth())));
            long now = System.currentTimeMillis();
            float pulse = 0.5f + 0.5f * (float) Math.sin(now / 180.0);
            int color = ratio < 0.3f ? 0xFFFF4D5E : (ratio < 0.6f ? 0xFFFFC857 : 0xFF5BE37A);
            String t = String.format("♥ %.1f / %.1f", p.getHealth(), p.getMaxHealth());
            int w = mc.font.width(t) + 10;
            g.fill(4, y, 4 + w, y + 14, 0x99000000);
            g.text(mc.font, Component.literal(t), 9, y + 3, color, false);
            g.fill(4, y + 13, 4 + (int) (w * (0.55f + 0.45f * pulse)), y + 15, color);
            y += 16;
        }
        if (ClientModules.watermark) {
            g.text(mc.font, Component.literal("ETC"), 4, sh - 14, 0x88FFFFFF, false);
        }
        if (ClientModules.keyHud) {
            StringBuilder k = new StringBuilder();
            if (mc.options.keyUp.isDown()) k.append("W ");
            if (mc.options.keyLeft.isDown()) k.append("A ");
            if (mc.options.keyDown.isDown()) k.append("S ");
            if (mc.options.keyRight.isDown()) k.append("D ");
            if (mc.options.keyJump.isDown()) k.append("空格 ");
            if (mc.options.keyShift.isDown()) k.append("Shift ");
            String t = "按键 " + (k.length() == 0 ? "—" : k.toString().trim());
            g.fill(4, sh - 28, 8 + mc.font.width(t), sh - 16, BG);
            g.text(mc.font, Component.literal(t), 8, sh - 26, MUTED, false);
        }
        if (ClientModules.moduleList) {
            StringBuilder sb = new StringBuilder();
            append(sb, "自动攻击", AutoAttack.enabled);
            append(sb, "自动瞄准", AutoAttack.aimEnabled);
            append(sb, "自动点击", ClientModules.autoClick);
            append(sb, "无限光环", ClientModules.infiniteAura);
            append(sb, "飞行", EspFlyClient.isFlyEnabled());
            append(sb, "无摔伤", NoFall.enabled);
            append(sb, "ESP", EspHud.enabled);
            append(sb, "矿透", XrayPack.active());
            append(sb, "自动挖矿", ClientModules.autoMine);
            append(sb, "空中跳跃", ClientModules.airJump);
            append(sb, "水上行走", ClientModules.waterWalk);
            append(sb, "穿墙", ClientModules.noClip);
            append(sb, "自动疾跑", ClientModules.autoSprint);
            append(sb, "大陀螺", ClientModules.spin);
            String t = "模块 " + (sb.length() == 0 ? "—" : sb.toString().trim());
            int w = mc.font.width(t) + 8;
            int x = sw - w - 4;
            g.fill(x, y, x + w, y + 12, BG);
            g.text(mc.font, Component.literal(t), x + 4, y + 2, GREEN, false);
            y += 14;
        }
        if (ClientModules.chatEnhance && !ClientModules.lastChat.isEmpty()) {
            String t = "聊天 " + ClientModules.lastChat;
            int w = Math.min(sw - 8, mc.font.width(t) + 8);
            g.fill(4, sh - (ClientModules.keyHud ? 44 : 30), 4 + w,
                    sh - (ClientModules.keyHud ? 30 : 16), BG);
            g.text(mc.font, Component.literal(t), 7,
                    sh - (ClientModules.keyHud ? 42 : 28), MUTED, false);
        }
        if (ClientModules.playerPanel) {
            int count = 0;
            StringBuilder sb = new StringBuilder();
            for (Player pl : mc.level.players()) {
                if (pl == p) continue;
                if (pl.distanceTo(p) > 48) continue;
                if (count++ >= 6) break;
                sb.append(pl.getName().getString()).append(" ").append((int) pl.distanceTo(p)).append("m  ");
            }
            String t = "附近 " + count + (count == 0 ? "" : "  " + sb);
            int w = mc.font.width(t) + 8;
            int x = sw - w - 4;
            int yy = sh - 30;
            g.fill(x, yy, x + w, yy + 14, BG);
            g.text(mc.font, Component.literal(t), x + 4, yy + 3, MUTED, false);
        }
    }

    private static void append(StringBuilder sb, String name, boolean on) {
        if (on) sb.append(name).append("  ");
    }
}
