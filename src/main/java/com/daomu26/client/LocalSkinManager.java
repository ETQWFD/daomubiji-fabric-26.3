package com.daomu26.client;

import com.mojang.blaze3d.platform.NativeImage;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.core.ClientAsset;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.player.PlayerModelType;
import net.minecraft.world.entity.player.PlayerSkin;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.HashMap;
import java.util.Map;
import java.util.Locale;

/** 本地更衣室：读取 config/daomubiji-skins/*.png，仅在本客户端替换自己的皮肤。 */
public final class LocalSkinManager {
    private static boolean active;
    private static PlayerSkin skin;
    private static final Map<Path, Identifier> PREVIEWS = new HashMap<>();
    private static Path previewPath;

    private LocalSkinManager() {
    }

    public static Path folder() {
        Path dir = FabricLoader.getInstance().getConfigDir().resolve("daomubiji-skins");
        try {
            Files.createDirectories(dir);
        } catch (Throwable ignored) {
        }
        return dir;
    }

    public static List<Path> list() {
        List<Path> out = new ArrayList<>();
        try (var stream = Files.list(folder())) {
            stream.filter(Files::isRegularFile)
                    .filter(p -> p.getFileName().toString().toLowerCase(Locale.ROOT).endsWith(".png"))
                    .sorted(Comparator.comparing(p -> p.getFileName().toString().toLowerCase(Locale.ROOT)))
                    .forEach(out::add);
        } catch (Throwable ignored) {
        }
        return out;
    }

    public static boolean active() {
        return active && skin != null;
    }

    private static Path savedFile() {
        return FabricLoader.getInstance().getConfigDir().resolve("daomubiji-skin.txt");
    }

    /** 启动/进世界时恢复上次应用的本地皮肤。 */
    public static void loadSaved() {
        if (active) return;
        try {
            Path cfg = savedFile();
            if (!Files.isRegularFile(cfg)) return;
            String raw = Files.readString(cfg).trim();
            if (raw.isEmpty()) return;
            Path png = Path.of(raw);
            if (Files.isRegularFile(png)) {
                applyInternal(png, false);
            }
        } catch (Throwable ignored) {
        }
    }

    public static PlayerSkin skin() {
        return skin;
    }

    public static PlayerSkin skinFor(AbstractClientPlayer player) {
        if (player != Minecraft.getInstance().player) return null;
        if (previewPath != null) {
            PlayerSkin p = skinFrom(previewPath);
            if (p != null) return p;
        }
        return active && skin != null ? skin : null;
    }

    /** 更衣室 3D 试穿：只在本机预览，不写配置文件。 */
    public static void setPreview(Path png) {
        previewPath = png;
    }

    public static void clearPreview() {
        previewPath = null;
    }

    private static PlayerSkin skinFrom(Path png) {
        Identifier id = previewTexture(png);
        if (id == null) return null;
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
        return new PlayerSkin(body, def.cape(), def.elytra(), PlayerModelType.WIDE, false);
    }

    /** 预览用：把本地 PNG 注册成动态贴图，返回可直接 blit 的 ID。 */
    public static Identifier previewTexture(Path png) {
        Identifier cached = PREVIEWS.get(png);
        if (cached != null) {
            return cached;
        }
        try {
            NativeImage image = NativeImage.read(Files.newInputStream(png));
            int w = image.getWidth();
            int h = image.getHeight();
            if (w != 64 || (h != 64 && h != 32)) {
                image.close();
                return null;
            }
            String name = png.getFileName().toString().toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9]+", "_");
            Identifier id = Identifier.fromNamespaceAndPath("daomubiji", "local_skin/" + name);
            DynamicTexture texture = new DynamicTexture(() -> "daomubiji local skin", image);
            texture.upload();
            Minecraft.getInstance().getTextureManager().register(id, texture);
            PREVIEWS.put(png, id);
            return id;
        } catch (Throwable t) {
            return null;
        }
    }

    /** 预览像素：按 2x2 采样成 32×32 的 ARGB 颜色，交给 GUI 直接画方块。 */
    public static int[] previewColors(Path png) {
        try {
            NativeImage image = NativeImage.read(Files.newInputStream(png));
            int w = image.getWidth();
            int h = image.getHeight();
            if (w != 64 || (h != 64 && h != 32)) {
                image.close();
                return null;
            }
            int[] colors = new int[32 * 32];
            for (int y = 0; y < 32; y++) {
                for (int x = 0; x < 32; x++) {
                    colors[y * 32 + x] = image.getPixel(x * 2, y * 2);
                }
            }
            image.close();
            return colors;
        } catch (Throwable t) {
            return null;
        }
    }

    public static boolean apply(Path png) {
        return applyInternal(png, true);
    }

    private static boolean applyInternal(Path png, boolean save) {
        try {
            PlayerSkin built = skinFrom(png);
            if (built == null) {
                return false;
            }
            skin = built;
            previewPath = null;
            active = true;
            if (save) {
                Files.writeString(savedFile(), png.toAbsolutePath().toString());
            }
            return true;
        } catch (Throwable t) {
            return false;
        }
    }

    public static void clear() {
        active = false;
        skin = null;
        previewPath = null;
        try {
            Files.deleteIfExists(savedFile());
        } catch (Throwable ignored) {
        }
    }
}
