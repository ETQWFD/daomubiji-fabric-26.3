package com.daomu26;

import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;

/**
 * 客户端 -> 服务端：自动挖矿请求。
 * 服务端按方块实际掉落表结算并生成掉落物，避免客户端直接 destroyBlock 在创造模式/延迟下“方块消失但不掉落”。
 */
public record AutoMinePayload(BlockPos pos) implements CustomPacketPayload {
    public static final Type<AutoMinePayload> TYPE =
            new Type<>(Identifier.fromNamespaceAndPath("daomubiji", "auto_mine"));
    public static final StreamCodec<RegistryFriendlyByteBuf, AutoMinePayload> CODEC =
            new StreamCodec<>() {
                @Override
                public AutoMinePayload decode(RegistryFriendlyByteBuf buf) {
                    return new AutoMinePayload(buf.readBlockPos());
                }

                @Override
                public void encode(RegistryFriendlyByteBuf buf, AutoMinePayload value) {
                    buf.writeBlockPos(value.pos());
                }
            };

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
