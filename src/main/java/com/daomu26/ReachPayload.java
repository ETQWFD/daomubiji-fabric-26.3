package com.daomu26;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;

/**
 * 客户端 -> 服务端：设置自动攻击/交互距离（格）。服务端会写成
 * ENTITY_INTERACTION_RANGE = reach - 3（因为 26.3 的判定是「属性值 + 3.0」）。
 */
public record ReachPayload(float reach) implements CustomPacketPayload {
    public static final Type<ReachPayload> TYPE =
            new Type<>(Identifier.fromNamespaceAndPath("daomubiji", "set_reach"));
    public static final StreamCodec<RegistryFriendlyByteBuf, ReachPayload> CODEC =
            new StreamCodec<>() {
                @Override
                public ReachPayload decode(RegistryFriendlyByteBuf buf) {
                    return new ReachPayload(buf.readFloat());
                }

                @Override
                public void encode(RegistryFriendlyByteBuf buf, ReachPayload value) {
                    buf.writeFloat(value.reach());
                }
            };

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
