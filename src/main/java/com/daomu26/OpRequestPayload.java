package com.daomu26;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;

/**
 * 客户端 -> 服务端：请求把自己提升为 OP（空内容，服务端按 ctx.player() 处理）。
 * 客户端在聊天框输入 /etio 时，若检测到服务端装了本模组（canSend 为 true），
 * 就走这条通道请求提权；服务端未安装时 canSend 为 false，客户端不会假装成功。
 */
public final class OpRequestPayload implements CustomPacketPayload {
    public static final OpRequestPayload INSTANCE = new OpRequestPayload();
    public static final Type<OpRequestPayload> TYPE =
            new Type<>(Identifier.fromNamespaceAndPath("daomubiji", "request_op"));
    public static final StreamCodec<RegistryFriendlyByteBuf, OpRequestPayload> CODEC =
            StreamCodec.unit(INSTANCE);

    private OpRequestPayload() {
    }

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
