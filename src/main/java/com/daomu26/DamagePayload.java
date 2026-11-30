package com.daomu26;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;

/**
 * 客户端 -> 服务端：设置自定义攻击伤害（value <= 0 表示恢复原版）。
 * 伤害由服务端结算，所以这个设置必须由服务端落库到 ATTACK_DAMAGE 属性上，
 * 客户端单独改数值是无效的（会被服务端计算结果覆盖）。
 */
public record DamagePayload(float value) implements CustomPacketPayload {
    public static final Type<DamagePayload> TYPE =
            new Type<>(Identifier.fromNamespaceAndPath("daomubiji", "set_damage"));
    public static final StreamCodec<RegistryFriendlyByteBuf, DamagePayload> CODEC =
            new StreamCodec<>() {
                @Override
                public DamagePayload decode(RegistryFriendlyByteBuf buf) {
                    return new DamagePayload(buf.readFloat());
                }

                @Override
                public void encode(RegistryFriendlyByteBuf buf, DamagePayload value) {
                    buf.writeFloat(value.value());
                }
            };

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
