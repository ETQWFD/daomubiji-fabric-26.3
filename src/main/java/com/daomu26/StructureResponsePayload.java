package com.daomu26;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;

/** 服务端 -> 客户端：最近结构坐标（未找到时 found=false）。 */
public record StructureResponsePayload(int requestId, String structureId, boolean found,
                                       int x, int y, int z) implements CustomPacketPayload {
    public static final Type<StructureResponsePayload> TYPE =
            new Type<>(Identifier.fromNamespaceAndPath("daomubiji", "structure_response"));
    public static final StreamCodec<RegistryFriendlyByteBuf, StructureResponsePayload> CODEC =
            new StreamCodec<>() {
                @Override
                public StructureResponsePayload decode(RegistryFriendlyByteBuf buf) {
                    return new StructureResponsePayload(buf.readVarInt(), buf.readUtf(128), buf.readBoolean(),
                            buf.readInt(), buf.readInt(), buf.readInt());
                }

                @Override
                public void encode(RegistryFriendlyByteBuf buf, StructureResponsePayload value) {
                    buf.writeVarInt(value.requestId());
                    buf.writeUtf(value.structureId(), 128);
                    buf.writeBoolean(value.found());
                    buf.writeInt(value.x());
                    buf.writeInt(value.y());
                    buf.writeInt(value.z());
                }
            };

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
