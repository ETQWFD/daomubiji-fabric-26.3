package com.daomu26;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;

/** 客户端 -> 服务端：上传自己的 64x64/64x32 PNG 皮肤（最多 128KB）。 */
public record SkinUploadPayload(byte[] png) implements CustomPacketPayload {
    public static final Type<SkinUploadPayload> TYPE =
            new Type<>(Identifier.fromNamespaceAndPath("daomubiji", "skin_upload"));
    public static final StreamCodec<RegistryFriendlyByteBuf, SkinUploadPayload> CODEC =
            new StreamCodec<>() {
                @Override
                public SkinUploadPayload decode(RegistryFriendlyByteBuf buf) {
                    return new SkinUploadPayload(buf.readByteArray(128 * 1024));
                }

                @Override
                public void encode(RegistryFriendlyByteBuf buf, SkinUploadPayload value) {
                    buf.writeByteArray(value.png());
                }
            };

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
