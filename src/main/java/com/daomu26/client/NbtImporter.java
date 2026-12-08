package com.daomu26.client;

import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtAccounter;
import net.minecraft.nbt.NbtIo;
import net.minecraft.nbt.TagParser;
import net.minecraft.network.chat.Component;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Locale;
import java.util.Set;

/** 菜单里的 NBT 物品导入 + 结构文件读取。所有文件只从本机选择，不上传。 */
public final class NbtImporter {
    private NbtImporter() {
    }

    /** 打开游戏内文件选择器；选中后直接塞进单人背包，多人服会明确提示不可用。 */
    public static void importItem() {
        Minecraft mc = Minecraft.getInstance();
        Path start = FabricLoader.getInstance().getConfigDir().resolve("daomubiji-nbt");
        if (!Files.isDirectory(start)) start = FabricLoader.getInstance().getGameDir();
        mc.setScreenAndShow(new FileBrowserScreen("选择 NBT / SNBT 物品", start,
                Set.of(".snbt", ".txt", ".nbt", ".dat", ".json"),
                p -> {
                    importFile(p);
                    Minecraft.getInstance().setScreenAndShow(null);
                }));
    }

    /** 真实导入一个已经选定的文件。 */
    public static void importFile(Path file) {
        Minecraft mc = Minecraft.getInstance();
        try {
            CompoundTag tag = read(file);
            if (tag == null) {
                notify(mc, "NBT 解析失败：文件不是合法的 CompoundTag");
                return;
            }
            if (ItemGiver.giveStack(tag)) {
                notify(mc, "已导入 NBT 物品：" + file.getFileName());
            }
        } catch (Throwable t) {
            notify(mc, "NBT 解析失败：" + t.getClass().getSimpleName());
        }
    }

    public static Path firstFile(String folder) {
        try {
            Path dir = FabricLoader.getInstance().getConfigDir().resolve(folder);
            if (!Files.isDirectory(dir)) return null;
            try (var stream = Files.list(dir)) {
                return stream.filter(Files::isRegularFile)
                        .filter(p -> {
                            String n = p.getFileName().toString().toLowerCase(Locale.ROOT);
                            return n.endsWith(".snbt") || n.endsWith(".nbt") || n.endsWith(".dat") || n.endsWith(".txt");
                        })
                        .sorted()
                        .findFirst().orElse(null);
            }
        } catch (Throwable t) {
            return null;
        }
    }

    public static CompoundTag read(Path file) throws Exception {
        String lower = file.getFileName().toString().toLowerCase(Locale.ROOT);
        boolean text = lower.endsWith(".snbt") || lower.endsWith(".txt") || lower.endsWith(".json");
        if (text) {
            return TagParser.parseCompoundFully(Files.readString(file).trim());
        }
        try {
            return NbtIo.readCompressed(file, NbtAccounter.unlimitedHeap());
        } catch (Throwable compressed) {
            try {
                return NbtIo.read(file);
            } catch (Throwable raw) {
                // 未知后缀（例如 .mbt / .schematic）也可能是文本 SNBT。
                return TagParser.parseCompoundFully(Files.readString(file).trim());
            }
        }
    }

    private static void notify(Minecraft mc, String message) {
        if (mc.player != null) {
            mc.player.sendSystemMessage(Component.literal("§bETC §7" + message));
        }
    }
}
