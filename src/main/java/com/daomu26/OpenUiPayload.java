package com.daomu26;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;

/** 服务端 -> 客户端：打开指定界面（结构/音乐/更衣室），用于热键被整合包吞掉时的兜底。 */
public record OpenUiPayload(String ui) implements CustomPacketPayload {
    public static final Type<OpenUiPayload> TYPE =
            new Type<>(Identifier.fromNamespaceAndPath("daomubiji", "open_ui"));
    public static final StreamCodec<RegistryFriendlyByteBuf, OpenUiPayload> CODEC = new StreamCodec<>() {
        @Override
        public OpenUiPayload decode(RegistryFriendlyByteBuf buf) {
            return new OpenUiPayload(buf.readUtf(32));
        }

        @Override
        public void encode(RegistryFriendlyByteBuf buf, OpenUiPayload value) {
            buf.writeUtf(value.ui(), 32);
        }
    };

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
