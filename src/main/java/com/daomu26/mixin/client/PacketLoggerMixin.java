package com.daomu26.mixin.client;

import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.nio.charset.StandardCharsets;

/**
 * 26.3 的 ClientPlayNetworkHandler.onCustomPayload = ClientPacketListener.handleCustomPayload。
 *
 * 只观察：打印频道名和大小，不取消、不修改 payload、不回包。
 * 注意：26.3 这个钩子拿到的是已解码对象，没有原始 ByteBuf；这里的 size 是
 * payload.toString() 的 UTF-8 字节数，用来观察大小变化，不是网络层精确字节数。
 */
@Mixin(ClientPacketListener.class)
public class PacketLoggerMixin {

    @Inject(method = "handleCustomPayload", at = @At("HEAD"))
    private void onCustomPayload(CustomPacketPayload payload, CallbackInfo ci) {
        try {
            String channel = payload.type().id().toString();
            String text = payload.toString();
            int size = text == null ? 0 : text.getBytes(StandardCharsets.UTF_8).length;
            System.out.println("[Debug] S2C custom payload channel=" + channel
                    + " size=" + size + " bytes class=" + payload.getClass().getName());
        } catch (Throwable throwable) {
            System.out.println("[Debug] failed to read custom payload metadata: " + throwable);
        }
    }
}
