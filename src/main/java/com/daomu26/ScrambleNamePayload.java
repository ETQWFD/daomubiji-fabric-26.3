package com.daomu26;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;

/** 客户端 -> 服务端：把自己的名字（头顶 + TAB 列表）切换成 §k 乱码，或恢复。 */
public record ScrambleNamePayload(boolean enable) implements CustomPacketPayload {
    public static final Type<ScrambleNamePayload> TYPE =
            new Type<>(Identifier.fromNamespaceAndPath("daomubiji", "scramble_name"));
    public static final StreamCodec<RegistryFriendlyByteBuf, ScrambleNamePayload> CODEC =
            new StreamCodec<>() {
                @Override
                public ScrambleNamePayload decode(RegistryFriendlyByteBuf buf) {
                    return new ScrambleNamePayload(buf.readBoolean());
                }

                @Override
                public void encode(RegistryFriendlyByteBuf buf, ScrambleNamePayload value) {
                    buf.writeBoolean(value.enable());
                }
            };

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
