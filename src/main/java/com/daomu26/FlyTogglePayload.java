package com.daomu26;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;

/**
 * 客户端 -> 服务端：请求切换生存飞行权限（空内容，服务端自行 toggle）。
 * 服务端未安装本模组时 canSend 为 false，客户端走本地降级路径。
 */
public final class FlyTogglePayload implements CustomPacketPayload {
    public static final FlyTogglePayload INSTANCE = new FlyTogglePayload();
    public static final Type<FlyTogglePayload> TYPE =
            new Type<>(Identifier.fromNamespaceAndPath("daomubiji", "toggle_fly"));
    public static final StreamCodec<RegistryFriendlyByteBuf, FlyTogglePayload> CODEC =
            StreamCodec.unit(INSTANCE);

    private FlyTogglePayload() {
    }

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
