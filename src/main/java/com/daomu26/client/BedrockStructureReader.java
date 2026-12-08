package com.daomu26.client;

import com.mojang.serialization.DynamicOps;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.ByteArrayTag;
import net.minecraft.nbt.ByteTag;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.DoubleTag;
import net.minecraft.nbt.FloatTag;
import net.minecraft.nbt.IntArrayTag;
import net.minecraft.nbt.IntTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.LongArrayTag;
import net.minecraft.nbt.LongTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.ShortTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.RegistryOps;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.ItemEnchantments;
import net.minecraft.world.level.block.Block;

import java.io.BufferedInputStream;
import java.io.DataInputStream;
import java.io.EOFException;
import java.io.IOException;
import java.io.InputStream;
import java.util.zip.GZIPInputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Bedrock .mcstructure 读取器：小端 NBT -> Java 结构 NBT。
 * 只转换原版方块/物品；不认识的方块跳过，避免整份结构失败。
 */
public final class BedrockStructureReader {
    private static final String[] ENCHANT_IDS = {
            "protection", "fire_protection", "feather_falling", "blast_protection",
            "projectile_protection", "respiration", "aqua_affinity", "thorns",
            "depth_strider", "frost_walker", "binding_curse", "soul_speed",
            "sharpness", "smite", "bane_of_arthropods", "knockback",
            "fire_aspect", "looting", "efficiency", "silk_touch",
            "unbreaking", "fortune", "power", "punch",
            "flame", "infinity", "luck_of_the_sea", "lure",
            "loyalty", "impaling", "riptide", "channeling",
            "mending", "vanishing_curse"
    };

    private BedrockStructureReader() {
    }

    public static CompoundTag convert(Path file, RegistryAccess registries) throws IOException {
        return convertRoot(readLittle(file), registries);
    }

    /** 把一个小端 NBT 根节点（Bedrock structure）转换成 Java 结构 NBT。 */
    public static CompoundTag convertRoot(CompoundTag root, RegistryAccess registries) throws IOException {
        int sx = intAt(root.getListOrEmpty("size"), 0);
        int sy = intAt(root.getListOrEmpty("size"), 1);
        int sz = intAt(root.getListOrEmpty("size"), 2);
        CompoundTag structure = root.getCompoundOrEmpty("structure");
        ListTag layers = structure.getListOrEmpty("block_indices");
        ListTag indices = layers.isEmpty() ? new ListTag() : layers.getListOrEmpty(0);
        CompoundTag defaultPalette = structure.getCompoundOrEmpty("palette").getCompoundOrEmpty("default");
        ListTag bedrockPalette = defaultPalette.getListOrEmpty("block_palette");
        CompoundTag positionData = defaultPalette.getCompoundOrEmpty("block_position_data");

        ListTag javaPalette = new ListTag();
        Map<String, Integer> paletteIndex = new LinkedHashMap<>();
        List<String> paletteNames = new ArrayList<>();
        List<Integer> bedrockToJava = new ArrayList<>();
        for (int i = 0; i < bedrockPalette.size(); i++) {
            CompoundTag entry = bedrockPalette.getCompoundOrEmpty(i);
            String rawName = entry.getString("name").orElse("minecraft:air");
            String javaName = mapBlockName(rawName);
            CompoundTag states = entry.getCompoundOrEmpty("states");
            CompoundTag props = new CompoundTag();
            for (String key : states.keySet()) {
                String propName = mapProperty(key);
                if (propName == null) continue;
                String value = states.getString(key).orElse("");
                if (!value.isEmpty()) props.putString(propName, value);
            }
            StringBuilder keyBuilder = new StringBuilder(javaName);
            for (String prop : props.keySet().stream().sorted().toList()) {
                keyBuilder.append('|').append(prop).append('=').append(props.getString(prop).orElse(""));
            }
            String key = keyBuilder.toString();
            Integer existing = paletteIndex.get(key);
            int state = existing == null ? paletteIndex.size() : existing;
            if (existing == null) {
                paletteIndex.put(key, state);
                paletteNames.add(javaName);
                CompoundTag p = new CompoundTag();
                p.putString("Name", javaName);
                if (!props.isEmpty()) p.put("Properties", props);
                javaPalette.add(p);
            }
            bedrockToJava.add(state);
        }

        ListTag blocks = new ListTag();
        for (int x = 0; x < sx; x++) {
            for (int y = 0; y < sy; y++) {
                for (int z = 0; z < sz; z++) {
                    int index = (x * sy + y) * sz + z;
                    if (index >= indices.size()) continue;
                    int paletteId = indices.getInt(index).orElse(-1);
                    if (paletteId < 0 || paletteId >= bedrockToJava.size()) continue;
                    int javaState = bedrockToJava.get(paletteId);
                    String name = paletteNames.get(javaState);
                    if (name.endsWith(":air") || name.endsWith(":cave_air") || name.endsWith(":void_air")) continue;
                    CompoundTag block = new CompoundTag();
                    block.put("pos", intList(x, y, z));
                    block.putInt("state", javaState);
                    CompoundTag bed = positionData.getCompoundOrEmpty(String.valueOf(index))
                            .getCompoundOrEmpty("block_entity_data");
                    if (!bed.isEmpty()) {
                        CompoundTag converted = convertBlockEntity(bed, registries);
                        if (converted != null && !converted.isEmpty()) block.put("nbt", converted);
                    }
                    blocks.add(block);
                }
            }
        }

        CompoundTag out = new CompoundTag();
        out.put("size", intList(sx, sy, sz));
        out.put("palette", javaPalette);
        out.put("blocks", blocks);
        out.put("entities", new ListTag());
        return out;
    }

    private static int findPalette(ListTag palette, String name) {
        for (int i = 0; i < palette.size(); i++) {
            if (palette.getCompoundOrEmpty(i).getString("Name").orElse("").equals(name)) return i;
        }
        return 0;
    }

    private static String mapBlockName(String name) {
        String n = name.toLowerCase(Locale.ROOT);
        if (n.equals("minecraft:undyed_shulker_box")) return "minecraft:shulker_box";
        return n;
    }

    private static String mapProperty(String key) {
        return switch (key) {
            case "structure_block_type" -> "mode";
            case "facing_direction" -> "facing";
            case "block_light_level" -> "level";
            case "torch_facing_direction" -> "facing";
            default -> key;
        };
    }

    private static CompoundTag convertBlockEntity(CompoundTag bed, RegistryAccess registries) {
        if (registries == null) return null;
        String id = bed.getString("id").orElse("");
        if (!id.equalsIgnoreCase("ShulkerBox") && !id.equalsIgnoreCase("minecraft:shulker_box")) {
            return null;
        }
        CompoundTag out = new CompoundTag();
        out.putString("id", "minecraft:shulker_box");
        ListTag items = new ListTag();
        ListTag src = bed.getListOrEmpty("Items");
        for (int i = 0; i < src.size(); i++) {
            CompoundTag converted = convertItem(src.getCompoundOrEmpty(i), registries);
            if (converted != null) items.add(converted);
        }
        out.put("Items", items);
        return out;
    }

    private static CompoundTag convertItem(CompoundTag item, RegistryAccess registries) {
        String name = item.getString("Name").orElse("");
        Identifier id = Identifier.tryParse(name);
        if (id == null) return null;
        Item javaItem = BuiltInRegistries.ITEM.getValue(id);
        if (javaItem == null || javaItem == net.minecraft.world.item.Items.AIR) return null;
        int count = Math.max(1, item.getByte("Count").orElse((byte) 1) & 0xff);
        count = Math.min(count, Math.max(1, javaItem.getDefaultMaxStackSize()));
        ItemStack stack = new ItemStack(javaItem, count);
        CompoundTag tag = item.getCompoundOrEmpty("tag");
        int damage = tag.getInt("Damage").orElse(0);
        if (damage > 0) {
            try { stack.set(net.minecraft.core.component.DataComponents.DAMAGE, damage); } catch (Throwable ignored) {}
        }
        ListTag ench = tag.getListOrEmpty("ench");
        if (!ench.isEmpty()) {
            try {
                var lookup = registries.lookupOrThrow(Registries.ENCHANTMENT);
                ItemEnchantments.Mutable mutable = new ItemEnchantments.Mutable(ItemEnchantments.EMPTY);
                for (int i = 0; i < ench.size(); i++) {
                    CompoundTag e = ench.getCompoundOrEmpty(i);
                    int eid = e.getShort("id").orElse((short) 0) & 0xffff;
                    int level = e.getShort("lvl").orElse((short) 1) & 0xffff;
                    if (eid < 0 || eid >= ENCHANT_IDS.length || level <= 0) continue;
                    Identifier enchantId = Identifier.withDefaultNamespace(ENCHANT_IDS[eid]);
                    ResourceKey<Enchantment> key = ResourceKey.create(Registries.ENCHANTMENT, enchantId);
                    var holder = lookup.get(key);
                    if (holder.isPresent()) mutable.set(holder.get(), Math.min(32767, level));
                }
                if (!mutable.toImmutable().isEmpty()) {
                    stack.set(net.minecraft.core.component.DataComponents.ENCHANTMENTS, mutable.toImmutable());
                }
            } catch (Throwable ignored) {
                // 附魔映射失败时保留物品本身
            }
        }
        try {
            DynamicOps<Tag> ops = RegistryOps.create(NbtOps.INSTANCE, registries);
            Tag encoded = ItemStack.CODEC.encodeStart(ops, stack).getOrThrow();
            return encoded instanceof CompoundTag ct ? ct : null;
        } catch (Throwable t) {
            return null;
        }
    }

    private static ListTag intList(int... values) {
        ListTag list = new ListTag();
        for (int v : values) list.add(IntTag.valueOf(v));
        return list;
    }

    private static int intAt(ListTag list, int index) {
        return index < list.size() ? list.getInt(index).orElse(0) : 0;
    }

    // ---------------- little-endian NBT ----------------

    public static CompoundTag readLittle(Path file) throws IOException {
        try (InputStream fileIn = Files.newInputStream(file);
             BufferedInputStream raw = new BufferedInputStream(fileIn)) {
            raw.mark(2);
            int b1 = raw.read();
            int b2 = raw.read();
            raw.reset();
            InputStream decoded = (b1 == 0x1f && b2 == 0x8b) ? new GZIPInputStream(raw) : raw;
            try (DataInputStream in = new DataInputStream(decoded)) {
                int type = in.readUnsignedByte();
                if (type != 10) throw new IOException("not a compound root");
                readString(in);
                return (CompoundTag) readPayload(in, type);
            }
        }
    }

    private static Tag readPayload(DataInputStream in, int type) throws IOException {
        return switch (type) {
            case 1 -> ByteTag.valueOf(in.readByte());
            case 2 -> ShortTag.valueOf(readShort(in));
            case 3 -> IntTag.valueOf(readInt(in));
            case 4 -> LongTag.valueOf(readLong(in));
            case 5 -> FloatTag.valueOf(Float.intBitsToFloat(readInt(in)));
            case 6 -> DoubleTag.valueOf(Double.longBitsToDouble(readLong(in)));
            case 7 -> {
                int len = readInt(in);
                byte[] data = new byte[len];
                in.readFully(data);
                yield new ByteArrayTag(data);
            }
            case 8 -> StringTag.valueOf(readString(in));
            case 9 -> {
                int elem = in.readUnsignedByte();
                int len = readInt(in);
                ListTag list = new ListTag();
                for (int i = 0; i < len; i++) list.add(readPayload(in, elem));
                yield list;
            }
            case 10 -> {
                CompoundTag compound = new CompoundTag();
                while (true) {
                    int childType = in.readUnsignedByte();
                    if (childType == 0) break;
                    String name = readString(in);
                    compound.put(name, readPayload(in, childType));
                }
                yield compound;
            }
            case 11 -> {
                int len = readInt(in);
                int[] data = new int[len];
                for (int i = 0; i < len; i++) data[i] = readInt(in);
                yield new IntArrayTag(data);
            }
            case 12 -> {
                int len = readInt(in);
                long[] data = new long[len];
                for (int i = 0; i < len; i++) data[i] = readLong(in);
                yield new LongArrayTag(data);
            }
            default -> throw new IOException("unknown NBT type " + type);
        };
    }

    private static String readString(DataInputStream in) throws IOException {
        int len = in.readUnsignedByte() | in.readUnsignedByte() << 8;
        byte[] bytes = new byte[len];
        in.readFully(bytes);
        return new String(bytes, StandardCharsets.UTF_8);
    }

    private static int readInt(DataInputStream in) throws IOException {
        return (in.readUnsignedByte() | in.readUnsignedByte() << 8
                | in.readUnsignedByte() << 16 | in.readUnsignedByte() << 24);
    }

    private static short readShort(DataInputStream in) throws IOException {
        return (short) (in.readUnsignedByte() | in.readUnsignedByte() << 8);
    }

    private static long readLong(DataInputStream in) throws IOException {
        long v = 0;
        for (int i = 0; i < 8; i++) v |= (long) in.readUnsignedByte() << (8 * i);
        return v;
    }
}
