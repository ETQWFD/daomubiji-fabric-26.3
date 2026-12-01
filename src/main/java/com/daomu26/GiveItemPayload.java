package com.daomu26;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;

/**
 * 客户端 -> 服务端：免命令发物品（服务端直接把 ItemStack 塞进背包）。
 * 不经过 /give，所以不需要玩家有 OP、也不受指令权限限制。
 */
public record GiveItemPayload(String itemId, int count) implements CustomPacketPayload {
    public static final Type<GiveItemPayload> TYPE =
            new Type<>(Identifier.fromNamespaceAndPath("daomubiji", "give_item"));
    public static final StreamCodec<RegistryFriendlyByteBuf, GiveItemPayload> CODEC =
            new StreamCodec<>() {
                @Override
                public GiveItemPayload decode(RegistryFriendlyByteBuf buf) {
                    return new GiveItemPayload(buf.readUtf(), buf.readVarInt());
                }

                @Override
                public void encode(RegistryFriendlyByteBuf buf, GiveItemPayload value) {
                    buf.writeUtf(value.itemId());
                    buf.writeVarInt(value.count());
                }
            };

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
