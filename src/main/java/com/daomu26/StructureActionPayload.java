package com.daomu26;

import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;

/** 客户端 -> 服务端：请求传送到结构正上方（服务端会校验 OP）。 */
public record StructureActionPayload(BlockPos pos, boolean glassTower) implements CustomPacketPayload {
    public static final Type<StructureActionPayload> TYPE =
            new Type<>(Identifier.fromNamespaceAndPath("daomubiji", "structure_action"));
    public static final StreamCodec<RegistryFriendlyByteBuf, StructureActionPayload> CODEC =
            new StreamCodec<>() {
                @Override
                public StructureActionPayload decode(RegistryFriendlyByteBuf buf) {
                    return new StructureActionPayload(buf.readBlockPos(), buf.readBoolean());
                }

                @Override
                public void encode(RegistryFriendlyByteBuf buf, StructureActionPayload value) {
                    buf.writeBlockPos(value.pos());
                    buf.writeBoolean(value.glassTower());
                }
            };

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
