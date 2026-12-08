package com.daomu26;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;

import java.util.UUID;

/** 服务端 -> 客户端：把某个玩家的自定义皮肤广播给同模组客户端。 */
public record SkinBroadcastPayload(UUID owner, byte[] png) implements CustomPacketPayload {
    public static final Type<SkinBroadcastPayload> TYPE =
            new Type<>(Identifier.fromNamespaceAndPath("daomubiji", "skin_broadcast"));
    public static final StreamCodec<RegistryFriendlyByteBuf, SkinBroadcastPayload> CODEC =
            new StreamCodec<>() {
                @Override
                public SkinBroadcastPayload decode(RegistryFriendlyByteBuf buf) {
                    return new SkinBroadcastPayload(buf.readUUID(), buf.readByteArray(128 * 1024));
                }

                @Override
                public void encode(RegistryFriendlyByteBuf buf, SkinBroadcastPayload value) {
                    buf.writeUUID(value.owner());
                    buf.writeByteArray(value.png());
                }
            };

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
