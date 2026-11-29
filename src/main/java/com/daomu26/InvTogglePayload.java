package com.daomu26;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;

/**
 * 客户端 -> 服务端：请求把无敌设为指定状态（显式 true/false，不再让服务端自己 toggle）。
 * 用显式状态而非"切换"，避免客户端与服务端各算一次导致状态错位
 * （这是之前无敌"按了没反应"的根因之一）。
 * 服务端未安装本模组时 canSend 为 false，客户端会如实提示不可用，不再假装开启。
 */
public record InvTogglePayload(boolean enable) implements CustomPacketPayload {
    public static final Type<InvTogglePayload> TYPE =
            new Type<>(Identifier.fromNamespaceAndPath("daomubiji", "toggle_inv"));
    public static final StreamCodec<RegistryFriendlyByteBuf, InvTogglePayload> CODEC =
            new StreamCodec<>() {
                @Override
                public InvTogglePayload decode(RegistryFriendlyByteBuf buf) {
                    return new InvTogglePayload(buf.readBoolean());
                }

                @Override
                public void encode(RegistryFriendlyByteBuf buf, InvTogglePayload value) {
                    buf.writeBoolean(value.enable());
                }
            };

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
