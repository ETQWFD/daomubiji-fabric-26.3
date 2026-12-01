package com.daomu26;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;

/**
 * 客户端 -> 服务端：把一整份 NBT（物品 SNBT 解析后的 CompoundTag）直接发成 ItemStack。
 * 用于「导入 NBT」：自定义名字/附魔/属性的物品，不经过 /give，也不需要 OP。
 */
public record GiveStackPayload(CompoundTag tag) implements CustomPacketPayload {
    public static final Type<GiveStackPayload> TYPE =
            new Type<>(Identifier.fromNamespaceAndPath("daomubiji", "give_stack"));
    public static final StreamCodec<RegistryFriendlyByteBuf, GiveStackPayload> CODEC =
            StreamCodec.composite(
                    ByteBufCodecs.COMPOUND_TAG, GiveStackPayload::tag,
                    GiveStackPayload::new);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
