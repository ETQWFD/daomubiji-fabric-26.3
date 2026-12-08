package com.daomu26.client;

import com.daomu26.HealPayload;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/**
 * 快速回血（v1.83）。
 *
 * <p>真正的血量在服务端，客户端裸改 setHealth 只会“自己看着满血”，
 * 下一次服务端同步就会被打回原形。因此这里按能力从高到低选择：</p>
 * <ol>
 *   <li>单人/局域网房主：直接通过集成服务端回满血、灭火；</li>
 *   <li>好友服装了 1.83 服务端：发 HealPayload，由服务端回血；</li>
 *   <li>好友服没模组但有 OP：用原版 instant_health / saturation 指令；</li>
 *   <li>以上都没有：消耗背包里真实存在的金苹果/治疗药水，让原版服务端结算。</li>
 * </ol>
 * 没有任何可用手段时明确提示，不伪造“已回血”。
 */
public final class HealSender {
    private static long lastTry = 0L;

    private HealSender() {
    }

    public static boolean heal(Minecraft mc) {
        if (mc == null || mc.player == null) {
            return false;
        }
        long now = System.currentTimeMillis();
        if (now - lastTry < 250L) {
            return false;
        }
        lastTry = now;
        LocalPlayer p = mc.player;

        // 1) 单人 / 自己开的局域网：本进程里就有服务端
        if (mc.hasSingleplayerServer()) {
            LocalServerBridge.heal();
            p.sendOverlayMessage(Component.literal("§a快速回血：已回满（本机服务端）"));
            return true;
        }

        // 2) 好友服装了同版本服务端
        try {
            if (mc.getConnection() != null && ClientPlayNetworking.canSend(HealPayload.TYPE)) {
                ClientPlayNetworking.send(new HealPayload());
                p.sendOverlayMessage(Component.literal("§a快速回血：已请求服务端"));
                return true;
            }
        } catch (Throwable ignored) {
        }

        // 3) 有 OP：用原版效果让服务端结算
        if (p.permissions().hasPermission(net.minecraft.server.permissions.Permissions.COMMANDS_GAMEMASTER)) {
            p.connection.sendCommand("effect give @s minecraft:instant_health 1 10 true");
            p.connection.sendCommand("effect give @s minecraft:saturation 1 10 true");
            p.sendOverlayMessage(Component.literal("§a快速回血：已执行 OP 治疗"));
            return true;
        }

        // 4) 纯客户端：只能消耗真实物品，服务端才会真的加血
        if (useHealingItem(mc, p)) {
            return true;
        }

        p.sendOverlayMessage(Component.literal("§e快速回血：当前服务器未装模组，且背包没有金苹果/治疗药水"));
        p.sendSystemMessage(Component.literal(
                "§7真正改血量需要服务端授权：单人存档直接可用；好友服让房主装 1.83 服务端，"
                        + "或给你 OP；否则只能靠背包里的回血物品。"));
        return false;
    }

    /** 找金苹果/附魔金苹果/治疗药水，切到快捷栏并使用；由原版服务端真正结算。 */
    private static boolean useHealingItem(Minecraft mc, LocalPlayer p) {
        if (mc.gameMode == null) {
            return false;
        }
        var inv = p.getInventory();
        int selected = inv.getSelectedSlot();
        for (int i = 0; i < 36; i++) {
            ItemStack st = inv.getItem(i);
            if (st.isEmpty()) {
                continue;
            }
            boolean healing = st.is(Items.GOLDEN_APPLE)
                    || st.is(Items.ENCHANTED_GOLDEN_APPLE)
                    || st.is(Items.POTION);
            if (!healing) {
                continue;
            }
            // 普通药水可能是伤害/缓慢药水，只认名字里带 healing 的；金苹果直接可用。
            if (st.is(Items.POTION)) {
                String name = st.getHoverName().getString().toLowerCase(java.util.Locale.ROOT);
                if (!(name.contains("治疗") || name.contains("healing") || name.contains("instant health"))) {
                    continue;
                }
            }
            if (i < 9) {
                inv.setSelectedSlot(i);
            } else {
                ItemStack old = inv.getItem(selected);
                inv.setItem(i, old);
                inv.setItem(selected, st);
                inv.setSelectedSlot(selected);
            }
            mc.gameMode.useItem(p, InteractionHand.MAIN_HAND);
            p.sendOverlayMessage(Component.literal("§a快速回血：已使用 " + st.getHoverName().getString()));
            return true;
        }
        return false;
    }
}
