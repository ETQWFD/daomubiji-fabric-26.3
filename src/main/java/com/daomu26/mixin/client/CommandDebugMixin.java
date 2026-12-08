package com.daomu26.mixin.client;

import com.daomu26.client.ClientModules;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.network.protocol.game.ClientboundSystemChatPacket;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * 26.3 的 ClientPlayNetworkHandler = ClientPacketListener；
 * onGameMessage = handleSystemChat。
 * 只打印命令和消息原文，不取消、不隐藏、不修改任何内容。
 */
@Mixin(ClientPacketListener.class)
public class CommandDebugMixin {

    @Inject(method = "sendCommand", at = @At("HEAD"))
    private void onSendCommand(String command, CallbackInfo ci) {
        System.out.println("[Debug] Sending command: /" + command);
    }

    @Inject(method = "handleSystemChat", at = @At("HEAD"))
    private void onGameMessage(ClientboundSystemChatPacket packet, CallbackInfo ci) {
        try {
            String message = packet.content().getString();
            System.out.println("[Debug] S2C message: " + message);
            ClientModules.onChat(message);
        } catch (Throwable throwable) {
            System.out.println("[Debug] failed to read system chat: " + throwable);
        }
    }
}
