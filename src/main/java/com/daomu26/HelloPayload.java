package com.daomu26;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;

/**
 * 服务端 -> 客户端：进服时的版本握手。
 * 客户端据此确认「这台服务端装没装本模组、装的是哪个版本」，
 * 而不是靠猜：没收到握手就按纯客户端模式提示。
 */
public record HelloPayload(String version) implements CustomPacketPayload {
    public static final Type<HelloPayload> TYPE =
            new Type<>(Identifier.fromNamespaceAndPath("daomubiji", "hello"));
    public static final StreamCodec<RegistryFriendlyByteBuf, HelloPayload> CODEC =
            new StreamCodec<>() {
                @Override
                public HelloPayload decode(RegistryFriendlyByteBuf buf) {
                    return new HelloPayload(buf.readUtf());
                }

                @Override
                public void encode(RegistryFriendlyByteBuf buf, HelloPayload value) {
                    buf.writeUtf(value.version());
                }
            };

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
