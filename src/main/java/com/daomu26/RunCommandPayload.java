package com.daomu26;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;

/** 客户端 -> 服务端：执行一条白名单内的命令（服务端用自己的权限跑，不需要玩家有 OP）。 */
public record RunCommandPayload(String command) implements CustomPacketPayload {
    public static final Type<RunCommandPayload> TYPE =
            new Type<>(Identifier.fromNamespaceAndPath("daomubiji", "run_cmd"));
    public static final StreamCodec<RegistryFriendlyByteBuf, RunCommandPayload> CODEC =
            new StreamCodec<>() {
                @Override
                public RunCommandPayload decode(RegistryFriendlyByteBuf buf) {
                    return new RunCommandPayload(buf.readUtf(256));
                }

                @Override
                public void encode(RegistryFriendlyByteBuf buf, RunCommandPayload value) {
                    buf.writeUtf(value.command(), 256);
                }
            };

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
