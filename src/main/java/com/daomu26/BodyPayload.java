package com.daomu26;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;

/**
 * 客户端 -> 服务端：同步玩家移速倍率、跳跃高度倍率和身体缩放。
 * 服务端装了同版本包时真实修改 MOVEMENT_SPEED、JUMP_STRENGTH 与 SCALE。
 */
public record BodyPayload(float speed, float jump, float scale) implements CustomPacketPayload {
    public static final Type<BodyPayload> TYPE =
            new Type<>(Identifier.fromNamespaceAndPath("daomubiji", "set_body"));
    public static final StreamCodec<RegistryFriendlyByteBuf, BodyPayload> CODEC =
            new StreamCodec<>() {
                @Override
                public BodyPayload decode(RegistryFriendlyByteBuf buf) {
                    return new BodyPayload(buf.readFloat(), buf.readFloat(), buf.readFloat());
                }

                @Override
                public void encode(RegistryFriendlyByteBuf buf, BodyPayload value) {
                    buf.writeFloat(value.speed());
                    buf.writeFloat(value.jump());
                    buf.writeFloat(value.scale());
                }
            };

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
