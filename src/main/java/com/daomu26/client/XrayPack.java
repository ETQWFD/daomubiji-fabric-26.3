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
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;

/**
 * M 键矿透（矿脉穿透）+ 配套全亮：
 * - 在 .minecraft/resourcepacks/daomubiji-xray 维护一个资源包，用【写入/删除
 *   覆盖文件】来开关效果（而不是切换资源包选中状态）——这样"取消矿透"一定会
 *   恢复原材质，不会出现关掉后仍是玻璃的问题；
 * - 覆盖地形方块模型为空模型，隐藏石头/深板岩等遮挡；矿石模型完全不覆盖，
 *   所以矿石仍是原版贴图；
 * - 26.3 的方块面剔除会检查邻居方块是否遮挡。只隐藏模型不够：被石头包住的
 *   矿石面根本不会生成。配套 XrayRenderMixin 在矿透开启时强制矿脉所有面参与
 *   渲染，因此整个矿脉不需要空气/空隙也能显示；
 * - 石头本身仍然挡光（光照是服务端方块属性，改模型改不了），所以开矿透时
 *   自动把亮度（gamma）拉满做全亮，关闭时恢复你原来的亮度设置。
 */
public final class XrayPack {
    public static final String PACK_FOLDER = "daomubiji-xray";
    public static final String PACK_ID = "file/" + PACK_FOLDER;
    /** 资源包内模型版本；8 = 自动修复丢失文件 + 选中状态修复 + 玻璃化。 */
    private static final String PACK_VERSION = "11";
    /** 开启标记：即使 config 被重置/进程异常退出，也能知道上次是开着的。 */
    private static final String ENABLED_MARKER = ".xray_enabled";

    /**
     * 26.3 的玻璃模型：cube_all + force_translucent。
     * 不能写成空模型——空模型会让地形看起来变成空气，用户明确要求“其他方块变玻璃”。
     * force_translucent 是 26.3 模型贴图字段，能让石头方块使用真正的半透明玻璃层；
     * 玻璃面可以透视，矿石原模型不覆盖，因此矿石仍显示原版图标/贴图。
     */
    /** 16×16 全透明贴图：矿透开启时石头不画任何颜色，避免玻璃叠加把矿石染成乌黑。 */
    private static final String XRAY_TEXTURE_B64 =
            "iVBORw0KGgoAAAANSUhEUgAAABAAAAAQCAYAAAAf8/9hAAAASUlEQVR4nGPMe/h/GgMFgIWBgYFhjoXKEXI0p5y4Y8MC43x7fncZKZq5JJWjGBgYGJjIsRkZjBowasDgMACeF2Bpm1TASGl2BgCfYQ6N+DPaGwAAAABJRU5ErkJggg==";

    private static final String XRAY_MODEL =
            "{\n"
                    + "  \"parent\": \"minecraft:block/cube_all\",\n"
                    + "  \"textures\": {\n"
                    + "    \"all\": {\n"
                    + "      \"force_translucent\": true,\n"
                    + "      \"sprite\": \"minecraft:block/xray_clear\"\n"
                    + "    }\n"
                    + "  }\n"
                    + "}\n";

    /** 26.3 的亮度选项上限是 1.0；超过会被拒绝并报 Illegal option value。 */
    private static final double FULLBRIGHT_GAMMA = 1.0;

    /** 需要隐藏的地底石头类方块模型（矿石模型不覆盖，所以矿石原贴图照常可见）。 */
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
            "brown_terracotta", "white_terracotta", "light_gray_terracotta",
            // 地底/下界/末地最常见的遮挡块，避免“只有石头变玻璃、旁边黑曜石/基岩仍是实心”
            "bedrock", "obsidian", "crying_obsidian", "magma_block", "glowstone",
            "nether_bricks", "red_nether_bricks", "chiseled_nether_bricks",
            "cracked_nether_bricks", "quartz_block", "chiseled_quartz_block",
            "quartz_bricks", "quartz_pillar", "smooth_quartz",
            "purpur_block", "purpur_pillar", "end_stone_bricks",
            "prismarine", "prismarine_bricks", "dark_prismarine",
            "sea_lantern", "sponge", "wet_sponge",
            "mud_bricks", "packed_mud", "mossy_stone_brick_wall",
            "infested_stone", "infested_deepslate", "spawner",
            // 深暗之域/试炼厅/铜建筑：这些区域以前会留下实心墙，导致后面的矿脉看不见
            "sculk", "sculk_vein", "sculk_catalyst", "sculk_sensor",
            "calibrated_sculk_sensor", "sculk_shrieker",
            "copper_block", "exposed_copper", "weathered_copper", "oxidized_copper",
            "waxed_copper_block", "waxed_exposed_copper", "waxed_weathered_copper",
            "waxed_oxidized_copper", "chiseled_copper", "copper_grate", "copper_bulb",
            "copper_door", "copper_trapdoor", "waxed_chiseled_copper",
            "waxed_copper_grate", "waxed_copper_bulb", "waxed_copper_door",
            "waxed_copper_trapdoor", "tuff_brick_wall"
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
            // 以用户意图为准；真正的资源包是否完整由 syncOnStartup() 负责自动修复。
            // 不能因为一次文件丢失就把开关改成关闭，否则会出现“退出后矿透自己关了”。
            return GuiConfig.xrayOn;
        } catch (Throwable t) {
            return false;
        }
    }

    /** 资源包当前是否被选中（用于启动时清理旧版本留下的状态）。 */
    public static boolean isSelected(Minecraft mc) {
        try {
            return mc.options.resourcePacks.contains(PACK_ID);
        } catch (Throwable t) {
            return false;
        }
    }

    /** 资源重载是否在进行中（重载会卡住渲染线程，期间点击会被吞掉，菜单据此给出提示）。 */
    public static boolean isReloading() {
        return reloading;
    }

    /** 渲染 mixin 每帧/每面都会调用，不能读磁盘，只读 volatile 标记。 */
    public static boolean isActiveFast() {
        // 进世界的第一帧 active 还没被 syncOnStartup 赋值；这里直接按用户开关判断，
        // 否则区块网格会按“矿石面被遮挡”建好，之后即使 active=true 也要等重载才看得到矿。
        Boolean a = active;
        if (a != null) {
            return a;
        }
        try {
            return GuiConfig.xrayOn;
        } catch (Throwable t) {
            return false;
        }
    }

    /** 是否是矿物资源方块；除了所有 ore/debris，还覆盖粗矿块、紫水晶等资源。 */
    public static boolean isOre(BlockState state) {
        if (state == null) return false;
        try {
            String path = BuiltInRegistries.BLOCK.getKey(state.getBlock()).getPath().toLowerCase(Locale.ROOT);
            return path.contains("ore") || path.contains("debris")
                    || path.startsWith("raw_") || path.contains("amethyst")
                    || path.contains("gilded_blackstone");
        } catch (Throwable t) {
            return false;
        }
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
            Path root = mc.getResourcePackDirectory().resolve(PACK_FOLDER);
            Path models = ensurePack(mc);
            boolean complete = packComplete(root, models);
            if (active == null) {
                active = complete;
            }
            // 文件丢了但开关仍是开：按“开启”处理并重写，而不是把开关关掉。
            boolean turningOn = !complete || active == null || !active;

            if (turningOn) {
                writeAllModels(models);
                write(root.resolve(".xray_version"), PACK_VERSION + "\n");
                write(root.resolve(ENABLED_MARKER), "on\n");
            } else {
                deleteAllModels(models);
                Files.deleteIfExists(root.resolve(ENABLED_MARKER));
            }
            active = turningOn;
            GuiConfig.xrayOn = turningOn;
            GuiConfig.save();
            // repo.reload() 会再扫一遍目录；reloadResourcePacks() 内部已经会刷新，
            // 这里去掉双重重载，减少切换时几秒卡顿。
            // 资源包可能从未被 PackRepository 扫描到（尤其是刚写完/刚被移出列表），
            // 只改 options 不会生效；必须先让仓库把包加入可选中列表。
            ensureSelected(mc);
            syncSelection(mc);
            applyFullbright(mc, turningOn);

            mc.player.sendOverlayMessage(Component.literal(
                    turningOn ? "矿透开启中：石头/地形隐藏 + 全亮，资源重载请稍候…"
                            : "矿透关闭中：地形恢复原材质 + 亮度还原，资源重载请稍候…"));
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
                                on ? "矿透已开启：矿脉已强制穿透渲染，可直接看到矿石原贴图"
                                        : "矿透已关闭：地形恢复原材质"));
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

    /** 把当前 pack 选中状态写回 options.txt；返回是否真的改变了选择列表。 */
    public static boolean syncSelection(Minecraft mc) {
        try {
            boolean want = active != null && active;
            // 直接改 options.resourcePacks 列表：PackRepository.addPack 在刚写完文件时
            // 常常返回 false（包还没被扫描到），这就是"重启后矿透失效、要手动开关一次"的根因。
            java.util.List<String> before = new java.util.ArrayList<>(mc.options.resourcePacks);
            java.util.List<String> list = new java.util.ArrayList<>(before);
            if (want) {
                if (!list.contains(PACK_ID)) {
                    list.add(PACK_ID);
                }
            } else {
                list.remove(PACK_ID);
            }
            if (!list.equals(before)) {
                mc.options.resourcePacks = list;
                mc.options.save();
                return true;
            }
            // 关键：options 里已经没有了，但 PackRepository 仍可能保留着上次会话的选中包。
            // 这时必须返回 true 让调用方 reload，否则矿透关掉后资源管理器还在用旧包，
            // 而旧包的 stone.json 已被删除，新加载的区块就会变成紫黑缺失模型。
            if (!want && mc.getResourcePackRepository().getSelectedIds().contains(PACK_ID)) {
                return true;
            }
        } catch (Throwable t) {
            com.daomu26.Daomu26Mod.LOGGER.warn("同步矿透资源包选择失败: {}", t.toString());
        }
        return false;
    }

    /**
     * 游戏启动时调用：磁盘上还有覆盖文件就保证资源包被选中。
     * @return true 表示包内容/选择发生变化，需要重载资源；false 表示无需再重载，
     *         避免每次进世界都多一次全量资源重载（加载卡顿的主因之一）。
     */
    public static boolean syncOnStartup(Minecraft mc) {
        try {
            Path root = mc.getResourcePackDirectory().resolve(PACK_FOLDER);
            Path marker = root.resolve(ENABLED_MARKER);
            Path models = root.resolve("assets/minecraft/models/block");
            // 只要用户上次开着（config=true）或异常退出留下了 marker，就自动恢复；
            // 不能因为 stone.json 丢失就把 active 设为 false，那正是“退出后自动关闭”的根因。
            boolean want = GuiConfig.xrayOn || Files.exists(marker);
            if (!want) {
                active = false;
                return syncSelection(mc);
            }
            boolean complete = packComplete(root, models);
            boolean dirty = false;
            if (!complete) {
                ensurePack(mc);
                writeAllModels(models);
                write(root.resolve(".xray_version"), PACK_VERSION + "\n");
                write(marker, "on\n");
                dirty = true;
                com.daomu26.Daomu26Mod.LOGGER.info("矿透资源包缺失/版本旧，已自动重建");
            }
            active = true;
            if (!GuiConfig.xrayOn) {
                GuiConfig.xrayOn = true;
                GuiConfig.save();
            }
            ensureSelected(mc);
            dirty |= syncSelection(mc);
            return dirty;
        } catch (Throwable t) {
            com.daomu26.Daomu26Mod.LOGGER.warn("矿透启动同步失败: {}", t.toString());
            return false;
        }
    }

    /** 所有矿石方块 id（按注册表实时取，避免手写清单漏掉新矿石）。 */
    private static List<String> oreModelNames() {
        List<String> names = new ArrayList<>();
        for (Block block : BuiltInRegistries.BLOCK) {
            try {
                String path = BuiltInRegistries.BLOCK.getKey(block).getPath();
                if (!path.matches("[a-z0-9_]+")) continue;
                if (isOre(block.defaultBlockState())) {
                    names.add(path);
                }
            } catch (Throwable ignored) {
            }
        }
        return names;
    }

    /** 资源包是否完整：版本对、所有石头模型都在。 */
    private static boolean packComplete(Path root, Path models) {
        try {
            if (!Files.exists(root.resolve(".xray_version"))) return false;
            if (!PACK_VERSION.equals(Files.readString(root.resolve(".xray_version")).trim())) return false;
            for (String name : STONE_MODELS) {
                if (!Files.exists(models.resolve(name + ".json"))) return false;
            }
            for (String name : SHRINK_ORES) {
                if (!Files.exists(models.resolve(name + ".json"))) return false;
            }
            if (!Files.exists(root.resolve("assets/minecraft/textures/block/xray_clear.png"))) return false;
            return true;
        } catch (Throwable t) {
            return false;
        }
    }

    /**
     * 缩小到 15/16 的矿石模型：相邻两个矿石之间留出 1/16 的缝，
     * 这样即使两块矿石紧挨着，被前一块挡住的侧面也能从缝里看见。
     * 只覆盖贴图路径与方块 id 一致的常见矿石，避免远古残骸等分面贴图写错变紫黑。
     */
    private static final String[] SHRINK_ORES = {
            "coal_ore", "deepslate_coal_ore",
            "iron_ore", "deepslate_iron_ore",
            "copper_ore", "deepslate_copper_ore",
            "gold_ore", "deepslate_gold_ore",
            "redstone_ore", "deepslate_redstone_ore",
            "emerald_ore", "deepslate_emerald_ore",
            "lapis_ore", "deepslate_lapis_ore",
            "diamond_ore", "deepslate_diamond_ore",
            "nether_gold_ore", "nether_quartz_ore"
    };

    private static String shrinkOreModel(String name) {
        String tex = "minecraft:block/" + name;
        String face = "{\"texture\":\"#all\"}";
        return "{\n"
                + "  \"textures\": {\"all\": \"" + tex + "\", \"particle\": \"#all\"},\n"
                + "  \"elements\": [{\n"
                + "    \"from\": [0.5, 0.5, 0.5], \"to\": [15.5, 15.5, 15.5],\n"
                + "    \"faces\": {\"down\":" + face + ",\"up\":" + face
                + ",\"north\":" + face + ",\"south\":" + face
                + ",\"west\":" + face + ",\"east\":" + face + "}\n"
                + "  }]\n"
                + "}\n";
    }

    private static void writeAllModels(Path models) {
        try {
            Files.createDirectories(models);
            // 1.83.3：给常见矿石写 15/16 的小方块模型，相邻矿石的侧面不再完全被前一块挡住。
            // 只覆盖 SHRINK_ORES 里的常见矿石；其余矿石保持原版模型，避免分面贴图写错。
            for (String name : SHRINK_ORES) {
                write(models.resolve(name + ".json"), shrinkOreModel(name));
            }
            for (String name : STONE_MODELS) {
                write(models.resolve(name + ".json"), XRAY_MODEL);
            }
        } catch (Throwable t) {
            com.daomu26.Daomu26Mod.LOGGER.warn("写入矿透模型失败: {}", t.toString());
        }
    }

    private static void deleteAllModels(Path models) {
        for (String name : STONE_MODELS) {
            try {
                Files.deleteIfExists(models.resolve(name + ".json"));
            } catch (Throwable ignored) {
            }
        }
        for (String name : oreModelNames()) {
            try {
                Files.deleteIfExists(models.resolve(name + ".json"));
            } catch (Throwable ignored) {
            }
        }
        for (String name : SHRINK_ORES) {
            try {
                Files.deleteIfExists(models.resolve(name + ".json"));
            } catch (Throwable ignored) {
            }
        }
    }

    /** 确保资源包骨架存在（pack.mcmeta + 目录），返回模型目录。 */
    private static Path ensurePack(Minecraft mc) throws Exception {
        Path root = mc.getResourcePackDirectory().resolve(PACK_FOLDER);
        Path models = root.resolve("assets/minecraft/models/block");
        Files.createDirectories(models);
        Path textures = root.resolve("assets/minecraft/textures/block");
        Files.createDirectories(textures);
        // 每次确保贴图是最新版：旧版全透明贴图没有方块边框，升级后必须覆盖。
        Path clear = textures.resolve("xray_clear.png");
        byte[] wanted = java.util.Base64.getDecoder().decode(XRAY_TEXTURE_B64);
        if (!Files.exists(clear) || !java.util.Arrays.equals(Files.readAllBytes(clear), wanted)) {
            Files.write(clear, wanted);
        }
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
            // 已在仓库的选中列表里时不要再扫描；options 里有、仓库没选中不算。
            if (repo.getSelectedIds().contains(PACK_ID)) {
                return;
            }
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
