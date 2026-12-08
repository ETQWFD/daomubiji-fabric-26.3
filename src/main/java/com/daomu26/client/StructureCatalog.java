package com.daomu26.client;

import java.util.List;
import java.util.Locale;

/** 结构名称/颜色/自动扫描清单，避免小地图、定位界面各写一份。 */
public final class StructureCatalog {
    public record Entry(String id, String zh, String en, int color, int dim) {
        public Entry(String id, String zh, String en, int color) {
            this(id, zh, en, color, 0);
        }
    }

    public static final int OVERWORLD = 0;
    public static final int NETHER = 1;
    public static final int END = 2;

    /** 当前维度对应的结构分组。 */
    public static int dimensionOf(String dimensionId) {
        if (dimensionId == null) return OVERWORLD;
        if (dimensionId.endsWith("the_nether")) return NETHER;
        if (dimensionId.endsWith("the_end")) return END;
        return OVERWORLD;
    }

    public static List<Entry> forDimension(int dim) {
        return AUTO.stream().filter(e -> e.dim() == dim).toList();
    }

    /** 小地图自动扫描的常见结构；按需增加，查询按批次异步执行。 */
    public static final List<Entry> AUTO = List.of(
            new Entry("minecraft:village_plains", "平原村庄", "Plains Village", 0xFFFFC85A),
            new Entry("minecraft:village_desert", "沙漠村庄", "Desert Village", 0xFFFFC85A),
            new Entry("minecraft:village_savanna", "热带草原村庄", "Savanna Village", 0xFFFFC85A),
            new Entry("minecraft:village_snowy", "雪原村庄", "Snowy Village", 0xFFFFC85A),
            new Entry("minecraft:village_taiga", "针叶林村庄", "Taiga Village", 0xFFFFC85A),
            new Entry("minecraft:ruined_portal", "废弃传送门", "Ruined Portal", 0xFFB56BFF),
            new Entry("minecraft:pillager_outpost", "掠夺者前哨站", "Pillager Outpost", 0xFFFF7A6B),
            new Entry("minecraft:desert_pyramid", "沙漠神殿", "Desert Pyramid", 0xFFFFA64D),
            new Entry("minecraft:jungle_pyramid", "丛林神庙", "Jungle Temple", 0xFFFFA64D),
            new Entry("minecraft:swamp_hut", "女巫小屋", "Swamp Hut", 0xFFB56BFF),
            new Entry("minecraft:igloo", "雪屋", "Igloo", 0xFFEAF4FF),
            new Entry("minecraft:mansion", "林地府邸", "Woodland Mansion", 0xFFD29B6B),
            new Entry("minecraft:monument", "海底神殿", "Ocean Monument", 0xFF5FE0FF),
            new Entry("minecraft:ancient_city", "远古城市", "Ancient City", 0xFF6E8BFF),
            new Entry("minecraft:trial_chambers", "试炼密室", "Trial Chambers", 0xFF4DE0C0),
            new Entry("minecraft:stronghold", "要塞", "Stronghold", 0xFFDDE6F0),
            new Entry("minecraft:mineshaft", "废弃矿井", "Mineshaft", 0xFFA8B4C0),
            new Entry("minecraft:shipwreck", "沉船", "Shipwreck", 0xFFC9A26B),
            new Entry("minecraft:buried_treasure", "埋藏的宝藏", "Buried Treasure", 0xFFFFD34D),
            new Entry("minecraft:trail_ruins", "古迹废墟", "Trail Ruins", 0xFFC9A26B),
            // 下界：只在下界显示/查询
            new Entry("minecraft:fortress", "下界要塞", "Nether Fortress", 0xFFFF7A6B, NETHER),
            new Entry("minecraft:bastion_remnant", "堡垒遗迹", "Bastion Remnant", 0xFFFFA64D, NETHER),
            new Entry("minecraft:nether_fossil", "下界化石", "Nether Fossil", 0xFFC9A26B, NETHER),
            // 末地：只在末地显示/查询
            new Entry("minecraft:end_city", "末地城", "End City", 0xFFD8A6FF, END)
    );

    private StructureCatalog() {
    }

    public static Entry find(String id) {
        if (id == null) {
            return null;
        }
        String key = id.toLowerCase(Locale.ROOT);
        for (Entry entry : AUTO) {
            if (entry.id().equals(key)) {
                return entry;
            }
        }
        return null;
    }

    public static String name(String id) {
        Entry entry = find(id);
        return entry == null ? shortName(id) : (GuiConfig.language == 0 ? entry.zh() : entry.en());
    }

    public static int color(String id) {
        Entry entry = find(id);
        return entry == null ? 0xFF55D6FF : entry.color();
    }

    private static String shortName(String id) {
        if (id == null) {
            return "遗迹";
        }
        String path = id;
        int colon = path.indexOf(':');
        if (colon >= 0) {
            path = path.substring(colon + 1);
        }
        return path.replace('_', ' ');
    }
}
