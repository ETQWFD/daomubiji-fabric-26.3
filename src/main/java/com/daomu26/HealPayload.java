package com.daomu26;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;

/**
 * 客户端 -> 服务端：请求把玩家回满血并清除火焰。
 *
 * 血量和服务端火焰状态都由服务端保存，客户端单独 setHealth 只会改本地显示；
 * 所以真正回血要么走单人集成服务端，要么走这个包（服务端装了同版本 jar），
 * 要么使用背包里真实存在的金苹果/治疗药水让原版服务端结算。
 */
public record HealPayload() implements CustomPacketPayload {
    public static final Type<HealPayload> TYPE =
            new Type<>(Identifier.fromNamespaceAndPath("daomubiji", "heal"));
    public static final StreamCodec<RegistryFriendlyByteBuf, HealPayload> CODEC =
            new StreamCodec<>() {
                @Override
                public HealPayload decode(RegistryFriendlyByteBuf buf) {
                    return new HealPayload();
                }

                @Override
                public void encode(RegistryFriendlyByteBuf buf, HealPayload value) {
                    // 无字段
                }
            };

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
