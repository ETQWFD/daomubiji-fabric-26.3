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
    private static final Map<String, String> MOD_EN = new HashMap<>();
    private static final Map<String, String> CAT_EN = new HashMap<>();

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
        zh("row.newui", "返回新版界面");
        en("row.newui", "New UI");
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

    private static void mod(String zh, String en) {
        MOD_EN.put(zh, en);
    }

    private static void cat(String zh, String en) {
        CAT_EN.put(zh, en);
    }

    static {
        // 1.83 主界面：模块名与分类名的英文显示。只影响界面，不改变配置键。
        mod("杀灵光环", "Kill Aura");
        mod("自动瞄准", "Auto Aim");
        mod("自动点击", "Auto Click");
        mod("碰撞箱", "Hitboxes");
        mod("无限光环", "Infinite Aura");
        mod("反击退", "Counter Knockback");
        mod("重锤光环", "Mace Aura");
        mod("环绕", "Orbit");
        mod("锁背", "Lock Back");
        mod("刀刀暴击", "Criticals");
        mod("Blink", "Blink");
        mod("飞行", "Flight");
        mod("移动速度", "Move Speed");
        mod("空中跳跃", "Air Jump");
        mod("移动跳跃", "Move Jump");
        mod("水上行走", "Water Walk");
        mod("无减速", "No Slowdown");
        mod("自动疾跑", "Auto Sprint");
        mod("冲刺背包", "Inventory Sprint");
        mod("无摔伤", "No Fall");
        mod("自动搭路", "Auto Scaffold");
        mod("爬行者", "Wall Climb");
        mod("穿墙", "No Clip");
        mod("范围破坏", "Area Break");
        mod("自动挖矿", "Auto Mine");
        mod("金苹果", "Auto Gapple");
        mod("箱子光环", "Chest Aura");
        mod("一键取物", "Take All");
        mod("远程商店", "Remote Shop");
        mod("按键", "Key HUD");
        mod("挥手动画", "Swing");
        mod("大陀螺", "Spin");
        mod("绘制ESP", "ESP");
        mod("人物线条", "Player Lines");
        mod("性能优化", "Performance Boost");
        mod("夜视", "Night Vision");
        mod("延迟显示", "Latency");
        mod("放大镜变焦", "Zoom");
        mod("拖尾", "Trail");
        mod("X-ray", "X-Ray");
        mod("伤害粒子", "Damage Particles");
        mod("命中特效", "Hit Effects");
        mod("跳跃圈", "Jump Circle");
        mod("自杀光环", "Self Damage");
        mod("背包整理", "Sort Inventory");
        mod("游戏模式", "Game Mode");
        mod("无敌", "Invincibility");
        mod("自动重生", "Auto Respawn");
        mod("反假人", "Anti Fake");
        mod("防水效果", "Clear Water");
        mod("运动相机", "Smooth Camera");
        mod("人物面板", "Player Panel");
        mod("无受伤击退", "No Knockback");
        mod("暗镜保护", "Dark Protect");
        mod("心跳", "Heartbeat");
        mod("HUD 编辑", "HUD Editor");
        mod("界面设置", "Interface");
        mod("防截图", "Anti Screenshot");
        mod("移动检测", "Movement Check");
        mod("Cookie", "Cookie");
        mod("聊天增强", "Chat Plus");
        mod("语言", "Language");
        mod("水印", "Watermark");
        mod("ClickGUI 主题", "Theme");
        mod("模块列表", "Module List");
        mod("音乐播放器", "Music Player");
        mod("点击传送", "Click TP");
        mod("游戏时间", "Game Time");
        mod("显示坐标", "Coordinates");
        mod("导入 NBT", "Import NBT");
        mod("结构导入", "Structure Import");
        mod("默认结构", "Default Structures");
        mod("攻击伤害", "Attack Damage");
        mod("攻击间隔", "Attack Delay");
        mod("攻击距离", "Attack Reach");
        mod("快速回血", "Quick Heal");
        mod("自动回血", "Auto Heal");
        mod("宝箱寻迹", "Chest Tracker");
        mod("小地图", "Minimap");
        mod("玩家定位", "Player Locator");
        mod("世界结构定位", "Structure Locator");

        cat("战斗", "Combat");
        cat("移动", "Movement");
        cat("渲染", "Visual");
        cat("玩家", "Player");
        cat("杂项", "Misc");
        cat("世界", "World");
    }

    private static void zh(String k, String v) {
        ZH.put(k, v);
    }

    private static void en(String k, String v) {
        EN.put(k, v);
    }

    /** 模块名的当前语言；没有英文翻译时回退中文。 */
    public static String module(String zh) {
        if (GuiConfig.language == 0) {
            return zh;
        }
        return MOD_EN.getOrDefault(zh, zh);
    }

    /** 分类名的当前语言；没有英文翻译时回退中文。 */
    public static String category(String zh) {
        if (GuiConfig.language == 0) {
            return zh;
        }
        return CAT_EN.getOrDefault(zh, zh);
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
