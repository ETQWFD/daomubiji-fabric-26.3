package com.daomu26.client;

import net.minecraft.SharedConstants;
import net.minecraft.client.Minecraft;
import net.minecraft.client.OptionInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.server.packs.repository.PackRepository;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.util.Arrays;

/**
 * M 键矿透（石头变玻璃）+ 配套全亮：
 * - 在 .minecraft/resourcepacks/daomubiji-xray 维护一个资源包，用【写入/删除
 *   覆盖文件】来开关效果（而不是切换资源包选中状态）——这样"取消矿透"一定会
 *   恢复原材质，不会出现关掉后仍是玻璃的问题；
 * - 覆盖的是模型（minecraft:block/glass + force_translucent），方块 ID/硬度/
 *   掉落/碰撞完全不变；矿石模型不覆盖，所以能直接透过石头看到矿；
 * - 石头本身仍然挡光（光照是服务端方块属性，改模型改不了），所以开矿透时
 *   自动把亮度（gamma）拉满做全亮，关闭时恢复你原来的亮度设置。
 */
public final class XrayPack {
    public static final String PACK_FOLDER = "daomubiji-xray";
    public static final String PACK_ID = "file/" + PACK_FOLDER;

    /** 26.3 玻璃官方写法：贴图带 force_translucent 即进入 translucent 渲染层。 */
    private static final String GLASS_MODEL =
            "{\n  \"parent\": \"minecraft:block/cube_all\",\n  \"textures\": {\n"
                    + "    \"all\": {\n      \"force_translucent\": true,\n"
                    + "      \"sprite\": \"minecraft:block/glass\"\n    }\n  }\n}\n";

    /** 全亮用的 gamma 值（原版上限 1.0，超过即全亮）。 */
    private static final double FULLBRIGHT_GAMMA = 16.0;

    /** 需要变成玻璃的地底石头类方块模型（矿石模型不覆盖，所以矿石照常可见）。 */
    private static final String[] STONE_MODELS = {
            "stone", "stone_mirrored", "deepslate", "deepslate_mirrored",
            "granite", "diorite", "andesite", "tuff", "calcite",
            "netherrack", "basalt", "smooth_basalt", "blackstone", "end_stone",
            "cobblestone", "mossy_cobblestone", "cobbled_deepslate",
            "dripstone_block", "reinforced_deepslate", "lodestone",
            "smooth_stone", "stone_bricks", "mossy_stone_bricks",
            "cracked_stone_bricks", "chiseled_stone_bricks",
            "deepslate_bricks", "cracked_deepslate_bricks", "deepslate_tiles",
            "cracked_deepslate_tiles", "polished_deepslate",
            "polished_granite", "polished_diorite", "polished_andesite",
            "polished_tuff", "tuff_bricks", "chiseled_tuff", "chiseled_deepslate",
            "polished_blackstone", "polished_blackstone_bricks",
            "cracked_polished_blackstone_bricks", "chiseled_polished_blackstone",
            "gilded_blackstone",
            // 沙漠/海滩/地表常见方块：以前只覆盖石头，站在沙子上开矿透会“看起来没反应”
            "sand", "red_sand", "suspicious_sand",
            "sandstone", "chiseled_sandstone", "cut_sandstone", "smooth_sandstone",
            "red_sandstone", "chiseled_red_sandstone", "cut_red_sandstone", "smooth_red_sandstone",
            "gravel", "suspicious_gravel",
            "dirt", "coarse_dirt", "rooted_dirt", "grass_block", "podzol", "mycelium",
            "mud", "packed_mud", "clay",
            "soul_sand", "soul_soil", "moss_block",
            "snow_block", "ice", "packed_ice", "blue_ice",
            "terracotta", "red_terracotta", "orange_terracotta", "yellow_terracotta",
            "brown_terracotta", "white_terracotta", "light_gray_terracotta"
    };

    /** 当前矿透是否开启：以磁盘上是否存在覆盖文件为准（重启后状态不丢）。 */
    private static Boolean active = null;
    private static Double savedGamma = null;
    private static boolean reloading = false;
    private static boolean loggedError = false;

    private XrayPack() {
    }

    /** 矿透当前是否生效（供菜单显示状态）：优先用内存标记，没有则以磁盘覆盖文件为准。 */
    public static boolean active() {
        if (active != null) {
            return active;
        }
        try {
            return Files.exists(Minecraft.getInstance().getResourcePackDirectory()
                    .resolve(PACK_FOLDER)
                    .resolve("assets/minecraft/models/block/stone.json"));
        } catch (Throwable t) {
            return false;
        }
    }

    /** 资源重载是否在进行中（重载会卡住渲染线程，期间点击会被吞掉，菜单据此给出提示）。 */
    public static boolean isReloading() {
        return reloading;
    }

    /** M 键：切换矿透（写入/删除玻璃模型覆盖 + 全亮 + 重载资源）。 */
    public static void toggle(Minecraft mc) {
        if (reloading) {
            return; // 上一次重载未结束，忽略连点
        }
        if (mc.player == null) {
            return;
        }
        try {
            Path models = ensurePack(mc);
            if (active == null) {
                active = Files.exists(models.resolve("stone.json"));
            }
            boolean turningOn = !active;

            if (turningOn) {
                for (String name : STONE_MODELS) {
                    write(models.resolve(name + ".json"), GLASS_MODEL);
                }
                ensureSelected(mc);
            } else {
                for (String name : STONE_MODELS) {
                    Files.deleteIfExists(models.resolve(name + ".json"));
                }
            }
            active = turningOn;
            try {
                mc.getResourcePackRepository().reload();
            } catch (Throwable ignored) {
            }
            syncSelection(mc);
            applyFullbright(mc, turningOn);

            mc.player.sendOverlayMessage(Component.literal(
                    turningOn ? "矿透开启中：石头变玻璃 + 全亮，资源重载请稍候…"
                            : "矿透关闭中：石头恢复原材质 + 亮度还原，资源重载请稍候…"));
            reloading = true;
            final boolean on = turningOn;
            mc.reloadResourcePacks().whenComplete((v, err) -> {
                reloading = false;
                Minecraft c = Minecraft.getInstance();
                if (c != null && c.player != null) {
                    if (err != null) {
                        c.player.sendSystemMessage(Component.literal(
                                "§c矿透重载失败: " + err.getClass().getSimpleName()));
                    } else {
                        c.player.sendOverlayMessage(Component.literal(
                                on ? "矿透已开启：地底石头已是玻璃，可直接看到矿石"
                                        : "矿透已关闭：石头恢复原材质"));
                    }
                }
            });
        } catch (Throwable t) {
            reloading = false;
            if (!loggedError) {
                loggedError = true;
                com.daomu26.Daomu26Mod.LOGGER.warn("矿透切换异常已隔离: {}", t.toString());
            }
            if (mc.player != null) {
                mc.player.sendSystemMessage(Component.literal(
                        "§c矿透切换失败: " + t.getClass().getSimpleName()));
            }
        }
    }

    /** 把当前 pack 选中状态写回 options.txt，重启后仍然生效（不再需要开关一次）。 */
    public static void syncSelection(Minecraft mc) {
        try {
            boolean want = active != null && active;
            // 直接改 options.resourcePacks 列表：PackRepository.addPack 在刚写完文件时
            // 常常返回 false（包还没被扫描到），这就是"重启后矿透失效、要手动开关一次"的根因。
            java.util.List<String> list = new java.util.ArrayList<>(mc.options.resourcePacks);
            if (want) {
                if (!list.contains(PACK_ID)) {
                    list.add(PACK_ID);
                }
            } else {
                list.remove(PACK_ID);
            }
            mc.options.resourcePacks = list;
            mc.options.save();
        } catch (Throwable t) {
            com.daomu26.Daomu26Mod.LOGGER.warn("同步矿透资源包选择失败: {}", t.toString());
        }
    }

    /** 游戏启动时调用：磁盘上还有覆盖文件就保证资源包被选中（避免重启后失效）。 */
    public static void syncOnStartup(Minecraft mc) {
        try {
            Path stone = mc.getResourcePackDirectory()
                    .resolve(PACK_FOLDER).resolve("assets/minecraft/models/block/stone.json");
            if (!Files.exists(stone)) {
                active = false;
                syncSelection(mc);
                return;
            }
            active = true;
            // 覆盖文件可能存在但列表是旧版本写的：补写一遍，保证沙/土/草方块也在
            Path models = ensurePack(mc);
            for (String name : STONE_MODELS) {
                write(models.resolve(name + ".json"), GLASS_MODEL);
            }
            syncSelection(mc);
        } catch (Throwable t) {
            com.daomu26.Daomu26Mod.LOGGER.warn("矿透启动同步失败: {}", t.toString());
        }
    }

    /** 确保资源包骨架存在（pack.mcmeta + 目录），返回模型目录。 */
    private static Path ensurePack(Minecraft mc) throws Exception {
        Path root = mc.getResourcePackDirectory().resolve(PACK_FOLDER);
        Path models = root.resolve("assets/minecraft/models/block");
        Files.createDirectories(models);
        // 26.3 起 pack_format > 64 必须同时给出 min_format/max_format，否则整包被判无效
        // （日志：Pack declares support for version newer than 64, but is missing mandatory
        //  fields min_format and max_format）。这里直接按当前支持的格式范围写全。
        int format = SharedConstants.RESOURCE_PACK_FORMAT_MAJOR;
        // 26.3：pack_format > 64 时必须给 min_format/max_format，否则整包被判无效、
        // 无法被 addPack 选中（表现为“重启后矿透失效，要手动开关一次”）。
        write(root.resolve("pack.mcmeta"),
                "{\n  \"pack\": {\n    \"pack_format\": " + format
                        + ",\n    \"min_format\": " + format
                        + ",\n    \"max_format\": " + format
                        + ",\n    \"description\": \"\\u76d7\\u5893\\u7b14\\u8bb0\\u77ff\\u900f\"\n  }\n}\n");
        return models;
    }

    /** 把资源包加入已选中列表（只做一次；已在列表里就不动）。 */
    private static void ensureSelected(Minecraft mc) {
        try {
            PackRepository repo = mc.getResourcePackRepository();
            repo.reload();
            if (!repo.getSelectedIds().contains(PACK_ID)) {
                if (!repo.addPack(PACK_ID)) {
                    Minecraft.getInstance().player.sendSystemMessage(Component.literal(
                            "§e矿透资源包未能自动启用：请到 选项 → 资源包 手动把"
                                    + "「盗墓笔记矿透」移到右侧后重试"));
                }
            }
        } catch (Throwable t) {
            com.daomu26.Daomu26Mod.LOGGER.warn("启用矿透资源包失败: {}", t.toString());
        }
    }

    /** 开矿透时拉满亮度（石头挡光改不了，用全亮补偿），关闭时恢复原设置。 */
    private static void applyFullbright(Minecraft mc, boolean on) {
        try {
            OptionInstance<Double> gamma = mc.options.gamma();
            if (on) {
                if (savedGamma == null) {
                    savedGamma = gamma.get();
                }
                gamma.set(FULLBRIGHT_GAMMA);
            } else if (savedGamma != null) {
                gamma.set(savedGamma);
                savedGamma = null;
            }
        } catch (Throwable t) {
            com.daomu26.Daomu26Mod.LOGGER.debug("亮度调整失败: {}", t.toString());
        }
    }

    private static void write(Path file, String content) throws Exception {
        byte[] data = content.getBytes(StandardCharsets.UTF_8);
        if (Files.exists(file) && Arrays.equals(Files.readAllBytes(file), data)) {
            return;
        }
        Files.write(file, data, StandardOpenOption.CREATE, StandardOpenOption.TRUNCATE_EXISTING);
    }
}
