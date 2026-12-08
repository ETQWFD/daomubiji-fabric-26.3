package com.daomu26.client;

import net.minecraft.SharedConstants;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.repository.PackRepository;
import net.minecraft.server.packs.resources.Resource;
import net.minecraft.server.packs.resources.ResourceManager;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;

/**
 * 岩浆清晰：把客户端岩浆贴图替换成水的贴图。
 *
 * <p>只改资源包里的 textures/block/lava_still.png 和 lava_flow.png，
 * 方块/流体逻辑、伤害、蔓延、亮度全部仍是原版岩浆；在服务器上也不会改变世界。</p>
 */
public final class LavaClearPack {
    public static final String PACK_FOLDER = "daomubiji-lavaclear";
    public static final String PACK_ID = "file/" + PACK_FOLDER;
    private static volatile boolean active;
    private static volatile boolean reloading;

    private LavaClearPack() {
    }

    public static boolean active() {
        return active;
    }

    public static boolean isSelected(Minecraft mc) {
        return mc != null && mc.options != null && mc.options.resourcePacks.contains(PACK_ID);
    }

    public static boolean isReloading() {
        return reloading;
    }

    /** 启动时恢复选择；不重写贴图，避免每次进世界卡顿。返回是否需要重载资源。 */
    public static boolean syncOnStartup(Minecraft mc) {
        try {
            Path root = mc.getResourcePackDirectory().resolve(PACK_FOLDER);
            Path lava = root.resolve("assets/minecraft/textures/block/lava_still.png");
            Path ver = root.resolve(".lavaclear_version");
            active = GuiConfig.lavaClearOn;
            boolean old = !Files.exists(ver) || !"2".equals(read(ver).trim());
            boolean dirty = false;
            if (active && (!Files.exists(lava) || old)) {
                installAssets(mc);
                dirty = true;
            }
            dirty |= syncSelection(mc);
            return dirty;
        } catch (Throwable ignored) {
            active = false;
            return false;
        }
    }

    public static void toggle(Minecraft mc) {
        if (reloading) return;
        if (mc.player == null) return;
        boolean on = !active;
        try {
            if (on) {
                installAssets(mc);
                ensureSelected(mc);
            } else {
                Path root = mc.getResourcePackDirectory().resolve(PACK_FOLDER);
                Files.deleteIfExists(root.resolve("assets/minecraft/textures/block/lava_still.png"));
                Files.deleteIfExists(root.resolve("assets/minecraft/textures/block/lava_flow.png"));
                Files.deleteIfExists(root.resolve("assets/minecraft/textures/block/lava_still.png.mcmeta"));
                Files.deleteIfExists(root.resolve("assets/minecraft/textures/block/lava_flow.png.mcmeta"));
            }
            active = on;
            GuiConfig.lavaClearOn = on;
            GuiConfig.save();
            syncSelection(mc);
            reloading = true;
            mc.player.sendOverlayMessage(Component.literal(
                    on ? "岩浆清晰开启中：岩浆仍是真岩浆，只换成水的清晰贴图…"
                            : "岩浆清晰关闭中：恢复原版岩浆贴图…"));
            mc.reloadResourcePacks().whenComplete((v, err) -> {
                reloading = false;
                Minecraft c = Minecraft.getInstance();
                if (c != null && c.player != null) {
                    c.player.sendOverlayMessage(Component.literal(err == null
                            ? (on ? "岩浆清晰已开启（真实岩浆，仅客户端贴图）" : "岩浆清晰已关闭")
                            : "§c岩浆清晰重载失败：" + err.getClass().getSimpleName()));
                }
            });
        } catch (Throwable t) {
            reloading = false;
            if (mc.player != null) {
                mc.player.sendSystemMessage(Component.literal("§c岩浆清晰切换失败：" + t.getClass().getSimpleName()));
            }
        }
    }

    private static void installAssets(Minecraft mc) throws Exception {
        Path root = mc.getResourcePackDirectory().resolve(PACK_FOLDER);
        Path block = root.resolve("assets/minecraft/textures/block");
        Files.createDirectories(block);
        int format = SharedConstants.RESOURCE_PACK_FORMAT_MAJOR;
        write(root.resolve(".lavaclear_version"), "2\n".getBytes(StandardCharsets.UTF_8));
        write(root.resolve("pack.mcmeta"), ("{\n  \"pack\": {\n    \"pack_format\": " + format
                + ",\n    \"min_format\": " + format + ",\n    \"max_format\": " + format
                + ",\n    \"description\": \"\\u5ca9\\u6d46\\u6e05\\u6670\"\n  }\n}\n")
                .getBytes(StandardCharsets.UTF_8));
        copyBundled("lava_still.png", block.resolve("lava_still.png"));
        copyBundled("lava_flow.png", block.resolve("lava_flow.png"));
        if (!Files.exists(block.resolve("lava_still.png"))) copyVanilla(mc, "textures/block/water_still.png", block.resolve("lava_still.png"));
        if (!Files.exists(block.resolve("lava_flow.png"))) copyVanilla(mc, "textures/block/water_flow.png", block.resolve("lava_flow.png"));
        copyVanillaMeta(mc, "textures/block/water_still.png", block.resolve("lava_still.png.mcmeta"));
        copyVanillaMeta(mc, "textures/block/water_flow.png", block.resolve("lava_flow.png.mcmeta"));
        if (!Files.exists(block.resolve("lava_still.png"))) {
            // 极端情况下资源管理器不可用：生成一张半透明蓝色 16x16，至少不是原版岩浆色。
            write(block.resolve("lava_still.png"), fallbackPng());
        }
    }

    private static String read(Path p) {
        try { return Files.readString(p, StandardCharsets.UTF_8); } catch (Throwable t) { return ""; }
    }

    private static void copyBundled(String name, Path target) {
        try (InputStream in = LavaClearPack.class.getResourceAsStream("/assets/daomubiji/lavaclear/" + name)) {
            if (in != null) Files.copy(in, target, java.nio.file.StandardCopyOption.REPLACE_EXISTING);
        } catch (Throwable ignored) {
        }
    }

    private static void copyVanilla(Minecraft mc, String path, Path target) {
        try {
            ResourceManager rm = mc.getResourceManager();
            Optional<Resource> r = rm.getResource(Identifier.withDefaultNamespace(path));
            if (r.isEmpty()) return;
            try (InputStream in = r.get().open()) {
                Files.copy(in, target, java.nio.file.StandardCopyOption.REPLACE_EXISTING);
            }
        } catch (Throwable ignored) {
        }
    }

    private static void copyVanillaMeta(Minecraft mc, String path, Path target) {
        try {
            ResourceManager rm = mc.getResourceManager();
            Optional<Resource> r = rm.getResource(Identifier.withDefaultNamespace(path + ".mcmeta"));
            if (r.isEmpty()) return;
            try (InputStream in = r.get().open()) {
                Files.copy(in, target, java.nio.file.StandardCopyOption.REPLACE_EXISTING);
            }
        } catch (Throwable ignored) {
        }
    }

    private static byte[] fallbackPng() {
        // 1x1 半透明蓝 PNG 的最小编码（避免依赖 AWT/ImageIO）。
        return new byte[]{
                (byte) 0x89, 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A,
                0, 0, 0, 13, 73, 72, 68, 82, 0, 0, 0, 1, 0, 0, 0, 1,
                8, 6, 0, 0, 0, 31, 21, (byte) 0xC4, (byte) 0x89, 0, 0, 0,
                13, 73, 68, 65, 84, 8, (byte) 0xD7, 99, 56, 112, (byte) 0xE0,
                (byte) 0xC0, 0, 0, 7, 0, 1, (byte) 0x8B, 0x4A, 0x67,
                0x1D, 0, 0, 0, 0, 73, 69, 78, 68, (byte) 0xAE, 66, 96, (byte) 0x82
        };
    }

    private static void ensureSelected(Minecraft mc) {
        try {
            if (mc.options.resourcePacks.contains(PACK_ID)) return;
            PackRepository repo = mc.getResourcePackRepository();
            repo.reload();
            if (!repo.getSelectedIds().contains(PACK_ID)) {
                repo.addPack(PACK_ID);
            }
        } catch (Throwable ignored) {
        }
    }

    public static boolean syncSelection(Minecraft mc) {
        try {
            List<String> before = new java.util.ArrayList<>(mc.options.resourcePacks);
            List<String> list = new java.util.ArrayList<>(before);
            if (active) {
                if (!list.contains(PACK_ID)) list.add(PACK_ID);
            } else {
                list.remove(PACK_ID);
            }
            if (!list.equals(before)) {
                mc.options.resourcePacks = list;
                mc.options.save();
                return true;
            }
        } catch (Throwable ignored) {
        }
        return false;
    }

    private static void write(Path file, byte[] data) throws Exception {
        Files.createDirectories(file.getParent());
        if (Files.exists(file) && Arrays.equals(Files.readAllBytes(file), data)) return;
        Files.write(file, data, StandardOpenOption.CREATE, StandardOpenOption.TRUNCATE_EXISTING);
    }
}
