package com.daomu26;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;

/** 客户端 -> 服务端：请求最近结构；需要服务端安装本模组。 */
public record StructureQueryPayload(int requestId, String structureId) implements CustomPacketPayload {
    public static final Type<StructureQueryPayload> TYPE =
            new Type<>(Identifier.fromNamespaceAndPath("daomubiji", "structure_query"));
    public static final StreamCodec<RegistryFriendlyByteBuf, StructureQueryPayload> CODEC =
            new StreamCodec<>() {
                @Override
                public StructureQueryPayload decode(RegistryFriendlyByteBuf buf) {
                    return new StructureQueryPayload(buf.readVarInt(), buf.readUtf(128));
                }

                @Override
                public void encode(RegistryFriendlyByteBuf buf, StructureQueryPayload value) {
                    buf.writeVarInt(value.requestId());
                    buf.writeUtf(value.structureId(), 128);
                }
            };

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
