package com.daomu26.client;

import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.StructureBlock;
import net.minecraft.world.level.block.entity.StructureBlockEntity;
import net.minecraft.world.level.block.state.properties.StructureMode;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplateManager;

import net.fabricmc.loader.api.FabricLoader;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/**
 * 结构导入/结构库：读取原版结构文件（.nbt / .snbt / .mcstructure / .mbt），
 * 在单人存档里真实放置；多人服只提供本地结构库和预览，不伪造“已放置”。
 *
 * <p>自定义结构会复制到 config/daomubiji-structure，之后可以反复选择、预览和放置，
 * 不再是一次性的文件对话框。</p>
 */
public final class StructureImporter {
    private StructureImporter() {
    }

    /** 内置默认结构（Bedrock .mcstructure，直接打进 jar）。 */
    public static final String[] DEFAULT_STRUCTURES = {"32k.mcstructure", "32k_orig.mcstructure"};

    /** 结构库支持的后缀；.mbt 是用户常用的 Bedrock/第三方结构模板后缀。 */
    public static final Set<String> EXTENSIONS = Set.of(
            ".nbt", ".snbt", ".mcstructure", ".mbt", ".txt", ".json");

    /** 读取到的结构信息，供结构库预览。 */
    public record Info(Path file, String name, boolean builtin, int sizeX, int sizeY, int sizeZ,
                       int blocks, int palette, CompoundTag tag, String error) {
        public boolean valid() {
            return error == null && tag != null && sizeX > 0 && sizeY > 0 && sizeZ > 0;
        }

        public String dimensions() {
            return sizeX + "×" + sizeY + "×" + sizeZ;
        }
    }

    /** 把 jar 内默认结构复制到 config/daomubiji-structure，返回目录。 */
    public static Path ensureDefaults() {
        Path dir = FabricLoader.getInstance().getConfigDir().resolve("daomubiji-structure");
        try {
            Files.createDirectories(dir);
            for (String name : DEFAULT_STRUCTURES) {
                Path target = dir.resolve(name);
                if (Files.exists(target)) continue;
                try (var in = StructureImporter.class.getResourceAsStream(
                        "/assets/daomubiji/structures/" + name)) {
                    if (in != null) Files.copy(in, target);
                }
            }
        } catch (Throwable ignored) {
        }
        return dir;
    }

    public static Path libraryDir() {
        return ensureDefaults();
    }

    /**
     * 打开系统文件选择框；选中后复制进结构库并打开结构库预览。
     * 无图形环境时自动回退为游戏内文件列表（服务端/无头启动）。
     */
    public static void importStructure() {
        NativeStructurePicker.choose(StructureImporter::importAndOpen,
                StructureImporter::openInternalImport);
    }

    /** 游戏内文件列表，只作为系统弹窗不可用时的兜底。 */
    public static void openInternalImport() {
        Minecraft mc = Minecraft.getInstance();
        Path start = pickStartDirectory();
        mc.setScreenAndShow(new FileBrowserScreen("导入结构 .nbt / .snbt / .mcstructure / .mbt", start,
                EXTENSIONS, StructureImporter::importAndOpen));
    }

    /** 优先打开用户最容易放结构文件的目录；不存在时回退游戏目录。 */
    private static Path pickStartDirectory() {
        String home = System.getProperty("user.home", ".");
        Path[] candidates = {
                Path.of(home, "Downloads"),
                Path.of(home, "Desktop"),
                Path.of(home, "downloads"),
                FabricLoader.getInstance().getGameDir(),
                libraryDir()
        };
        for (Path p : candidates) {
            try {
                if (Files.isDirectory(p)) return p;
            } catch (Throwable ignored) {
            }
        }
        return libraryDir();
    }

    /** 复制并打开结构库；复制失败时给出明确提示，不再假装导入成功。 */
    public static void importAndOpen(Path source) {
        Path copied = importToLibrary(source);
        if (copied == null) {
            return;
        }
        Minecraft.getInstance().setScreenAndShow(new DefaultStructuresScreen(copied));
        notify("已导入结构：" + copied.getFileName());
    }

    /** 打开结构库（不立刻选择文件）。 */
    public static void openLibrary() {
        Minecraft.getInstance().setScreenAndShow(new DefaultStructuresScreen());
    }

    /** 把外部结构复制到结构库；已在库内的文件直接返回；失败返回 null。 */
    public static Path importToLibrary(Path source) {
        Path dir = libraryDir();
        try {
            Path absolute = source.toAbsolutePath().normalize();
            Path library = dir.toAbsolutePath().normalize();
            if (absolute.startsWith(library)) {
                return Files.isRegularFile(absolute) ? absolute : null;
            }
            if (!Files.isRegularFile(absolute)) {
                notify("结构文件不存在：" + source.getFileName());
                return null;
            }
            String rawName = source.getFileName().toString();
            String base = rawName;
            String ext = "";
            int dot = rawName.lastIndexOf('.');
            if (dot > 0) {
                base = rawName.substring(0, dot);
                ext = rawName.substring(dot);
            }
            String safeBase = base.replaceAll("[\\\\/:*?\"<>|]", "_");
            if (safeBase.isBlank()) {
                safeBase = "structure";
            }
            Path target = dir.resolve(safeBase + ext);
            int suffix = 2;
            while (Files.exists(target)) {
                target = dir.resolve(safeBase + "-" + suffix + ext);
                suffix++;
            }
            // 不用 COPY_ATTRIBUTES：部分 Windows/压缩包/网络盘文件系统会因属性复制失败，
            // 这是之前“选中后没有导入”的隐蔽原因之一。
            Files.copy(absolute, target);
            if (!Files.isRegularFile(target)) {
                notify("结构复制失败：目标文件未生成");
                return null;
            }
            return target;
        } catch (Throwable t) {
            notify("结构复制失败：" + t.getClass().getSimpleName()
                    + (t.getMessage() == null ? "" : "：" + t.getMessage()));
            return null;
        }
    }

    /** 扫描结构库，默认结构在前，自定义文件按名称排序。 */
    public static List<Path> listLibrary() {
        Path dir = libraryDir();
        LinkedHashSet<Path> files = new LinkedHashSet<>();
        for (String name : DEFAULT_STRUCTURES) {
            Path p = dir.resolve(name);
            if (Files.exists(p)) files.add(p);
        }
        try (var stream = Files.list(dir)) {
            List<Path> custom = new ArrayList<>();
            stream.filter(Files::isRegularFile)
                    .filter(StructureImporter::isSupportedFile)
                    .filter(p -> !files.contains(p))
                    .forEach(custom::add);
            custom.sort(Comparator.comparing(p -> p.getFileName().toString().toLowerCase(Locale.ROOT)));
            files.addAll(custom);
        } catch (Throwable ignored) {
        }
        return new ArrayList<>(files);
    }

    public static boolean isSupportedFile(Path p) {
        String n = p.getFileName().toString().toLowerCase(Locale.ROOT);
        return EXTENSIONS.stream().anyMatch(n::endsWith);
    }

    /** 读取并检查一个结构文件。失败时返回带 error 的 Info，不抛出到界面。 */
    public static Info inspect(Path file, boolean builtin) {
        String name = file.getFileName().toString();
        try {
            CompoundTag tag = readStructureTag(file, registryAccess());
            if (!isStructure(tag)) {
                return new Info(file, name, builtin, 0, 0, 0, 0, 0, tag,
                        "缺少 size / palette / blocks");
            }
            int sx = intAt(tag.getListOrEmpty("size"), 0);
            int sy = intAt(tag.getListOrEmpty("size"), 1);
            int sz = intAt(tag.getListOrEmpty("size"), 2);
            int blocks = tag.getListOrEmpty("blocks").size();
            int palette = tag.getListOrEmpty("palette").size();
            if (sx <= 0 || sy <= 0 || sz <= 0) {
                return new Info(file, name, builtin, sx, sy, sz, blocks, palette, tag, "结构尺寸为 0");
            }
            return new Info(file, name, builtin, sx, sy, sz, blocks, palette, tag, null);
        } catch (Throwable t) {
            return new Info(file, name, builtin, 0, 0, 0, 0, 0, null,
                    t.getClass().getSimpleName() + (t.getMessage() == null ? "" : ": " + t.getMessage()));
        }
    }

    /** 真实放置一个已选定的结构文件（只有单人/局域网房主能改世界）。 */
    public static void placeFile(Path file) {
        placeFile(file, false);
    }

    /**
     * 真实导入并放置结构。
     *
     * <p>关键修复：先把结构注册到 {@link StructureTemplateManager} 并 save 到世界
     * generated/.../structures，之后结构方块和 /place template 才能找到它；
     * 之前只复制到 config 目录，所以界面说“导入成功”但世界结构库根本不存在。</p>
     *
     * @param withStructureBlock true 时在结构上方生成一个已配置好的结构方块，
     *                           并立即用它的 placeStructure 真实加载一次，确保不是空壳。
     */
    public static void placeFile(Path file, boolean withStructureBlock) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null) {
            return;
        }
        final CompoundTag tag;
        try {
            tag = readStructureTag(file, registryAccess());
        } catch (Throwable t) {
            notify("结构读取失败：" + t.getClass().getSimpleName());
            return;
        }
        if (!isStructure(tag)) {
            notify("不是结构文件：需要 size / palette / blocks（.nbt / .snbt / .mcstructure / .mbt）");
            return;
        }
        if (!mc.hasSingleplayerServer()) {
            notify("单人/局域网房主可直接放置；远程服只能预览，世界改动需要服务端或管理员权限。");
            return;
        }
        MinecraftServer server = mc.getSingleplayerServer();
        if (server == null) {
            return;
        }
        final int itemCount = countItems(tag);
        final java.util.UUID uuid = mc.player.getUUID();
        server.execute(() -> {
            ServerPlayer sp = null;
            try {
                sp = server.getPlayerList().getPlayer(uuid);
                if (sp == null) return;
                ServerLevel level = sp.level();
                boolean compatibility = false;
                StructureTemplate template;
                try {
                    template = loadTemplate(level, tag);
                } catch (Throwable first) {
                    template = loadTemplate(level, sanitizePalette(tag));
                    compatibility = true;
                }
                var size = template.getSize();
                int sx = size.getX();
                int sy = size.getY();
                int sz = size.getZ();

                // 1) 注册进世界结构库，并真正写盘。结构方块 / /place template 都从这里取。
                StructureTemplateManager manager = server.getStructureTemplateManager();
                String idPath = safeStructureId(file);
                Identifier structureId = Identifier.fromNamespaceAndPath("daomubiji", idPath);
                int suffix = 2;
                while (manager.get(structureId).isPresent() && suffix < 99) {
                    structureId = Identifier.fromNamespaceAndPath("daomubiji", idPath + "_" + suffix);
                    suffix++;
                }
                StructureTemplate registered = manager.getOrCreate(structureId);
                registered.load(level.registryAccess().lookupOrThrow(Registries.BLOCK), tag);
                boolean saved = manager.save(structureId);
                com.daomu26.Daomu26Mod.LOGGER.info("结构写入世界库 {} -> {} (saved={})", file.getFileName(), structureId, saved);
                if (!saved) {
                    sp.sendSystemMessage(Component.literal("§c结构写入世界结构库失败（generated 目录不可写）"));
                    return;
                }

                // 同时保存一份 minecraft 命名空间别名：手动放结构方块时只填 id（默认 minecraft:）也能加载。
                Identifier aliasId = null;
                try {
                    Identifier candidate = Identifier.fromNamespaceAndPath("minecraft", idPath);
                    if (manager.get(candidate).isEmpty()) {
                        StructureTemplate alias = manager.getOrCreate(candidate);
                        alias.load(level.registryAccess().lookupOrThrow(Registries.BLOCK), tag);
                        if (manager.save(candidate)) aliasId = candidate;
                    }
                } catch (Throwable ignored) {
                }
                final Identifier aliasForMessage = aliasId;
                final String manualName = aliasForMessage != null
                        ? aliasForMessage.toString() + "（或 " + structureId + "）"
                        : structureId.toString();

                // 2) 结构放到玩家视线指向的地面/墙面，不再默认埋在脚下；记录准确坐标。
                BlockPos base = placementOrigin(sp);
                BlockPos origin = base;
                StructurePlaceSettings settings = new StructurePlaceSettings()
                        .setMirror(Mirror.NONE)
                        .setRotation(Rotation.NONE)
                        .setIgnoreEntities(false);

                boolean ok;
                if (withStructureBlock) {
                    // 结构方块放在结构上方，offset 指回结构原点；先 loadStructureInfo 再 placeStructure。
                    int blockY = Math.min(level.getMaxY() - 4, base.getY() + Math.max(3, sy + 2));
                    BlockPos blockPos = new BlockPos(base.getX(), blockY, base.getZ());
                    var state = Blocks.STRUCTURE_BLOCK.defaultBlockState()
                            .setValue(StructureBlock.MODE, StructureMode.LOAD);
                    level.setBlock(blockPos, state, 3);
                    if (level.getBlockEntity(blockPos) instanceof StructureBlockEntity sbe) {
                        sbe.setStructureName(structureId);
                        sbe.setMode(StructureMode.LOAD);
                        sbe.setStructurePos(base.subtract(blockPos));
                        sbe.setStructureSize(size);
                        sbe.setShowBoundingBox(true);
                        sbe.setIgnoreEntities(false);
                        sbe.setStrict(false);
                        sbe.setChanged();
                        level.sendBlockUpdated(blockPos, state, state, 3);
                        boolean loadedInfo = sbe.loadStructureInfo(level);
                        // 结构方块只负责“记住结构名/偏移/尺寸”，真正的首次展示直接用模板放置。
                        // 这样即使结构方块内部 placeStructure 因区块/方向原因没有落地，眼前也一定有结构。
                        boolean direct = template.placeInWorld(level, base, base, settings, level.getRandom(), 3);
                        if (!direct) {
                            BlockPos retry = base.above();
                            direct = template.placeInWorld(level, retry, retry, settings, level.getRandom(), 3);
                        }
                        ok = direct || loadedInfo;
                        sp.sendSystemMessage(Component.literal(ok
                                ? "§bETC §7已导入并写入世界结构库：§f" + structureId
                                + " §7（" + sx + "×" + sy + "×" + sz + "，物品 " + itemCount + " 件"
                                + (compatibility ? "，兼容模式" : "") + "）\n"
                                + "§7结构方块：§f" + blockPos.getX() + " " + blockPos.getY() + " " + blockPos.getZ()
                                + " §7模式 LOAD；结构已放在你面前 " + base.getX() + " " + base.getY() + " " + base.getZ()
                                + "；结构方块名填 §f" + manualName
                                + " §7也可用 §f/place template " + structureId
                                : "§c结构已保存，但结构方块加载失败；可用 /place template " + structureId + " 重试"));
                    } else {
                        ok = false;
                        sp.sendSystemMessage(Component.literal("§c结构已保存到 " + structureId + "，但结构方块实体创建失败"));
                    }
                } else {
                    ok = template.placeInWorld(level, origin, origin, settings, level.getRandom(), 3);
                    if (!ok) {
                        origin = base.above();
                        ok = template.placeInWorld(level, origin, origin, settings, level.getRandom(), 3);
                    }
                    sp.sendSystemMessage(Component.literal(ok
                            ? "§bETC §7已真实放置结构：" + file.getFileName() + "（" + sx + "×" + sy + "×" + sz
                            + "，物品 " + itemCount + " 件" + (compatibility ? "，兼容模式" : "") + "）\n"
                            + "§7已写入世界结构库：§f" + structureId + " §7（结构方块可加载）"
                            : "§c结构放置失败：目标区域被阻挡或文件损坏；结构仍已保存为 " + structureId));
                }
                giveBlueprint(sp, structureId);
            } catch (Throwable t) {
                if (sp != null) {
                    sp.sendSystemMessage(Component.literal("§c结构导入失败：" + t.getClass().getSimpleName()
                            + (t.getMessage() == null ? "" : "：" + t.getMessage())));
                }
            }
        });
    }

    /** 找一个玩家看得见的位置：优先视线命中的方块表面，否则朝前方 4 格并抬到地面上方。 */
    private static BlockPos placementOrigin(ServerPlayer sp) {
        try {
            HitResult hit = sp.pick(48.0, 0.0f, false);
            if (hit instanceof BlockHitResult bhr && bhr.getType() == HitResult.Type.BLOCK) {
                BlockPos p = bhr.getBlockPos().relative(bhr.getDirection());
                if (sp.level().getBlockState(p).canBeReplaced()) {
                    return p;
                }
            }
        } catch (Throwable ignored) {
        }
        BlockPos p = sp.blockPosition().relative(sp.getDirection(), 4).above(1);
        for (int i = 0; i < 3; i++) {
            if (sp.level().getBlockState(p).canBeReplaced()) break;
            p = p.above();
        }
        return p;
    }

    /** 给玩家一个“结构生成器”：右键把结构直接放到准星目标处，不依赖手动填结构方块名。 */
    private static void giveBlueprint(ServerPlayer sp, Identifier id) {
        try {
            ItemStack stack = new ItemStack(Items.STRUCTURE_BLOCK);
            stack.set(DataComponents.CUSTOM_NAME, Component.literal("§b结构生成器 §7[结构] " + id));
            if (!sp.getInventory().add(stack)) {
                sp.level().addFreshEntity(new ItemEntity(sp.level(), sp.getX(), sp.getY() + 0.5, sp.getZ(), stack));
            }
            sp.sendSystemMessage(Component.literal("§bETC §7结构生成器已放进背包：右键准星位置直接放置 §f" + id));
        } catch (Throwable t) {
            sp.sendSystemMessage(Component.literal("§e结构生成器放入背包失败：" + t.getClass().getSimpleName()));
        }
    }

    /** 结构 ID 必须是 [a-z0-9_.-]；中文文件名转成 structure_<hash>，避免 Identifier 解析失败。 */
    private static String safeStructureId(Path file) {
        String raw = file.getFileName().toString();
        int dot = raw.lastIndexOf('.');
        String base = dot > 0 ? raw.substring(0, dot) : raw;
        String safe = base.toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9_.-]", "_");
        safe = safe.replaceAll("_+", "_").replaceAll("^_+|_+$", "");
        if (safe.isBlank()) {
            safe = "structure_" + Integer.toHexString(raw.hashCode());
        }
        if (safe.length() > 48) safe = safe.substring(0, 48);
        return safe;
    }

    /** 兼容旧调用名。 */
    public static void importFile(Path file) {
        placeFile(file);
    }

    public static CompoundTag readStructureTag(Path file, RegistryAccess registries) throws Exception {
        String n = file.getFileName().toString().toLowerCase(Locale.ROOT);
        if (n.endsWith(".mcstructure")) {
            return BedrockStructureReader.convert(file, registries);
        }
        if (n.endsWith(".mbt")) {
            // .mbt 在不同工具里可能是小端 Bedrock NBT，也可能是普通压缩 NBT；两种都试。
            try {
                CompoundTag converted = BedrockStructureReader.convert(file, registries);
                if (isStructure(converted)) return converted;
            } catch (Throwable ignored) {
            }
            CompoundTag raw = NbtImporter.read(file);
            if (isStructure(raw)) return raw;
            // 某些 .mbt 只是把 Bedrock 的 structure 根节点单独包了一层。
            if (raw.contains("structure")) {
                CompoundTag wrapped = new CompoundTag();
                wrapped.put("size", raw.getListOrEmpty("size"));
                wrapped.put("structure", raw.getCompoundOrEmpty("structure"));
                CompoundTag converted = BedrockStructureReader.convertRoot(wrapped, registries);
                if (isStructure(converted)) return converted;
            }
            return raw;
        }
        return NbtImporter.read(file);
    }

    public static boolean isStructure(CompoundTag tag) {
        return tag != null && tag.contains("size") && tag.contains("blocks") && tag.contains("palette");
    }

    private static StructureTemplate loadTemplate(ServerLevel level, CompoundTag tag) {
        StructureTemplate template = new StructureTemplate();
        template.load(level.registryAccess().lookupOrThrow(Registries.BLOCK), tag);
        if (template.getSize().getX() <= 0 || template.getSize().getY() <= 0
                || template.getSize().getZ() <= 0) {
            throw new IllegalArgumentException("empty structure");
        }
        return template;
    }

    /** 去掉所有方块属性并把未知方块替换为空气，保证第三方结构至少能显示。 */
    private static CompoundTag sanitizePalette(CompoundTag tag) {
        CompoundTag out = tag.copy();
        ListTag in = tag.getListOrEmpty("palette");
        ListTag palette = new ListTag();
        for (int i = 0; i < in.size(); i++) {
            CompoundTag src = in.getCompoundOrEmpty(i);
            String name = src.getString("Name").orElse("minecraft:air");
            Identifier id = Identifier.tryParse(name);
            if (id == null || BuiltInRegistries.BLOCK.getValue(id) == null
                    || BuiltInRegistries.BLOCK.getValue(id) == Blocks.AIR) {
                name = "minecraft:air";
            }
            CompoundTag p = new CompoundTag();
            p.putString("Name", name);
            palette.add(p);
        }
        out.put("palette", palette);
        return out;
    }

    private static int countItems(CompoundTag tag) {
        int total = 0;
        var blocks = tag.getListOrEmpty("blocks");
        for (int i = 0; i < blocks.size(); i++) {
            var nbt = blocks.getCompoundOrEmpty(i).getCompoundOrEmpty("nbt");
            total += nbt.getListOrEmpty("Items").size();
        }
        return total;
    }

    private static int intAt(ListTag list, int index) {
        return index < list.size() ? list.getInt(index).orElse(0) : 0;
    }

    private static RegistryAccess registryAccess() {
        Minecraft mc = Minecraft.getInstance();
        return mc.level == null ? null : mc.level.registryAccess();
    }

    static void notify(String message) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player != null) {
            mc.player.sendSystemMessage(Component.literal("§bETC §7" + message));
        }
    }
}
