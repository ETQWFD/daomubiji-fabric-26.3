package com.daomu26.client;

import java.util.HashMap;
import java.util.Map;

/**
 * 菜单内置双语（中文简体 / English）。
 * 不走原版语言文件：菜单要能在游戏内即时切换语言，且不依赖资源包重载。
 */
public final class Lang {
    private static final Map<String, String> ZH = new HashMap<>();
    private static final Map<String, String> EN = new HashMap<>();

    static {
        zh("gui.title", "盗墓之笔记");
        en("gui.title", "Dao Mu Zhi Bi Ji");

        zh("cat.combat", "战斗");
        en("cat.combat", "Combat");
        zh("cat.move", "移动");
        en("cat.move", "Movement");
        zh("cat.visual", "视觉");
        en("cat.visual", "Visual");
        zh("cat.protect", "防护");
        en("cat.protect", "Protection");
        zh("cat.settings", "设置");
        en("cat.settings", "Settings");

        zh("row.attack", "自动攻击");
        en("row.attack", "Auto Attack");
        zh("row.aim", "自动瞄准");
        en("row.aim", "Auto Aim");
        zh("row.interval", "攻击间隔");
        en("row.interval", "Attack Delay");
        zh("row.reach", "攻击距离");
        en("row.reach", "Attack Reach");
        zh("cat.item", "物品");
        en("cat.item", "Items");
        zh("row.items", "物品库");
        en("row.items", "Item Panel");
        zh("cat.custom", "自定义");
        en("cat.custom", "Custom");
        zh("row.packs", "材质包");
        en("row.packs", "Resource Packs");
        zh("row.nbt", "导入 NBT");
        en("row.nbt", "Import NBT");
        zh("row.name", "乱码名称");
        en("row.name", "Obfuscated Name");
        zh("row.cmd", "执行命令");
        en("row.cmd", "Run Command");
        zh("row.perf", "FPS/CPU 面板");
        en("row.perf", "FPS/CPU Panel");
        zh("row.damage", "攻击伤害");
        en("row.damage", "Attack Damage");
        zh("row.fly", "飞行");
        en("row.fly", "Flight");
        zh("row.esp", "实体 ESP");
        en("row.esp", "Entity ESP");
        zh("row.xray", "矿透");
        en("row.xray", "X-Ray");
        zh("row.inv", "无敌");
        en("row.inv", "Invincibility");
        zh("row.theme", "主题颜色");
        en("row.theme", "Theme Color");
        zh("row.language", "语言");
        en("row.language", "Language");
        zh("row.nofall", "防摔");
        en("row.nofall", "No Fall");

        zh("state.instant", "瞬间");
        en("state.instant", "INSTANT");
        zh("state.on", "开启");
        en("state.on", "ON");
        zh("state.off", "关闭");
        en("state.off", "OFF");

        zh("theme.blue", "蓝色");
        en("theme.blue", "Blue");
        zh("theme.green", "绿色");
        en("theme.green", "Green");
        zh("theme.pink", "粉色");
        en("theme.pink", "Pink");
        zh("theme.azure", "碧蓝色");
        en("theme.azure", "Azure");
        zh("theme.lightblue", "浅蓝色");
        en("theme.lightblue", "Light Blue");
        zh("theme.lightgreen", "浅绿色");
        en("theme.lightgreen", "Light Green");
        zh("theme.jade", "碧绿色");
        en("theme.jade", "Jade");
        zh("theme.lightpink", "浅粉色");
        en("theme.lightpink", "Light Pink");
        zh("theme.rose", "碧粉色");
        en("theme.rose", "Rose");

        zh("lang.zh", "中文简体");
        en("lang.zh", "Chinese (Simplified)");
        zh("lang.en", "英文");
        en("lang.en", "English");

        zh("tip.damage", "攻击伤害由服务端结算：需服务端装本模组才生效。");
        en("tip.damage", "Damage is server-side: the server must have this mod.");
        zh("tip.scroll", "点击分类展开 / 收起；Esc 关闭菜单");
        en("tip.scroll", "Click a category to expand; Esc to close");
    }

    private Lang() {
    }

    private static void zh(String k, String v) {
        ZH.put(k, v);
    }

    private static void en(String k, String v) {
        EN.put(k, v);
    }

    /** 取当前语言的文案；缺失时回退到中文再回退到 key 本身。 */
    public static String t(String key) {
        Map<String, String> map = GuiConfig.language == 0 ? ZH : EN;
        String v = map.get(key);
        if (v == null) {
            v = ZH.get(key);
        }
        return v == null ? key : v;
    }
}
