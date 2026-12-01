package com.daomu26;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;

/**
 * 服务端 -> 客户端：某实体这次实际掉了多少血（含玩家目标）。
 * 客户端据此在目标头顶冒伤害数字——玩家之间互相打也能看到，不依赖血量差采样。
 */
public record DamagePopupPayload(int entityId, float amount) implements CustomPacketPayload {
    public static final Type<DamagePopupPayload> TYPE =
            new Type<>(Identifier.fromNamespaceAndPath("daomubiji", "dmg_popup"));
    public static final StreamCodec<RegistryFriendlyByteBuf, DamagePopupPayload> CODEC =
            new StreamCodec<>() {
                @Override
                public DamagePopupPayload decode(RegistryFriendlyByteBuf buf) {
                    return new DamagePopupPayload(buf.readVarInt(), buf.readFloat());
                }

                @Override
                public void encode(RegistryFriendlyByteBuf buf, DamagePopupPayload value) {
                    buf.writeVarInt(value.entityId());
                    buf.writeFloat(value.amount());
                }
            };

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
