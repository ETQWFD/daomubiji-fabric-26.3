package com.daomu26.client;

import com.mojang.blaze3d.platform.NativeImage;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.core.ClientAsset;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.player.PlayerModelType;
import net.minecraft.world.entity.player.PlayerSkin;

import java.io.ByteArrayInputStream;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/** 接收并缓存服务端广播的其他玩家皮肤；只有同模组客户端能看到。 */
public final class RemoteSkinManager {
    private static final Map<UUID, PlayerSkin> SKINS = new ConcurrentHashMap<>();

    private RemoteSkinManager() {
    }

    public static PlayerSkin skinFor(AbstractClientPlayer player) {
        return player == null ? null : SKINS.get(player.getUUID());
    }

    public static void accept(UUID owner, byte[] png) {
        if (owner == null || png == null || png.length == 0) return;
        try {
            NativeImage image = NativeImage.read(new ByteArrayInputStream(png));
            int w = image.getWidth();
            int h = image.getHeight();
            if (w != 64 || (h != 64 && h != 32)) {
                image.close();
                return;
            }
            Identifier id = Identifier.fromNamespaceAndPath("daomubiji",
                    "remote_skin/" + owner.toString().replace("-", ""));
            DynamicTexture texture = new DynamicTexture(() -> "daomubiji remote skin", image);
            texture.upload();
            Minecraft.getInstance().getTextureManager().register(id, texture);
            ClientAsset.Texture body = new ClientAsset.Texture() {
                @Override
                public Identifier id() {
                    return id;
                }

                @Override
                public Identifier texturePath() {
                    return id;
                }
            };
            PlayerSkin def = net.minecraft.client.resources.DefaultPlayerSkin.getDefaultSkin();
            SKINS.put(owner, new PlayerSkin(body, def.cape(), def.elytra(), PlayerModelType.WIDE, false));
        } catch (Throwable ignored) {
        }
    }

    public static void clear() {
        SKINS.clear();
    }
}
