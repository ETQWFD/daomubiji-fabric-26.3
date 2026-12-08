package com.daomu26.client;

import net.fabricmc.loader.api.FabricLoader;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

/**
 * 菜单配置（主题色 / 语言 / 自定义攻击伤害）持久化。
 * 用极简 key=value 文本，避免引第三方序列化；文件放在 config/daomubiji-gui.properties。
 */
public final class GuiConfig {
    /** 自定义攻击伤害上限（服务端按此 clamp）。 */
    public static final float MAX_DAMAGE = 600.0f;
    /** 9 套主题色（ARGB），顺序与菜单里的色块一致。 */
    public static final int[] THEMES = {
            0xFF3D8BFF, // 0 蓝色
            0xFF39C24F, // 1 绿色
            0xFFFF6FB5, // 2 粉色
            0xFF00B4D8, // 3 碧蓝色
            0xFF87CEEB, // 4 浅蓝色
            0xFFA8E063, // 5 浅绿色
            0xFF00C9A7, // 6 碧绿色
            0xFFFFC0DE, // 7 浅粉色
            0xFFFF3E9D  // 8 碧粉色
    };

    public static final String[] THEME_KEYS = {
            "theme.blue", "theme.green", "theme.pink", "theme.azure",
            "theme.lightblue", "theme.lightgreen", "theme.jade",
            "theme.lightpink", "theme.rose"
    };

    /** 0=中文简体，1=English。 */
    public static volatile int language = 0;
    public static volatile int theme = 0;
    /** 自定义攻击伤害开关与数值（<=0 表示关闭）。 */
    public static volatile boolean damageOn = false;
    public static volatile float damageValue = 20.0f;
    /** 自动攻击间隔（tick，0 = 每 tick 都打，最快）。 */
    public static volatile int attackInterval = 1;
    /** 自动攻击距离（格，1~64）。 */
    public static volatile float attackReach = 9.0f;
    public static final float MAX_REACH = 64.0f;
    /** 玩家移动速度倍率（0.5~50.0，1.0 为原版）。 */
    public static volatile float speedMultiplier = 1.0f;
    /** 玩家跳跃高度倍率（1.0~50.0，按高度倍数换算成起跳初速度）。 */
    public static volatile float jumpMultiplier = 1.0f;
    /** 移速/跳跃上限：用户要求最高 50x。 */
    public static final float MAX_MOVE_MULT = 50.0f;
    /** 界面版本：0=新版主界面，1=旧版 ClickGui（可随时切回）。 */
    public static volatile int uiVersion = 0;
    /** 自动回血：低血量时自动使用背包里的回血物品。 */
    public static volatile boolean autoHeal = false;
    /** 矿透开关（只有用户主动开过才在下次启动自动恢复，默认关闭）。 */
    public static volatile boolean xrayOn = false;
    /** 自动挖矿开关（持久化，重进世界仍保持）。 */
    public static volatile boolean autoMineOn = false;
    /** 主界面整体大小（0.55~1.0，默认 0.62；1.83.5 起旧配置自动收紧一次）。 */
    public static volatile float uiScale = 0.62f;
    /** 玩家身体大小/碰撞箱缩放（0.5~3.0）。 */
    public static volatile float playerScale = 1.0f;
    /** HUD 默认开启，用户关掉后持久化。 */
    public static volatile boolean minimapOn = true;
    public static volatile boolean chestTrackerOn = true;
    public static volatile boolean playerLocatorOn = true;
    /** 岩浆清晰（仅客户端贴图，不改变岩浆逻辑）。 */
    public static volatile boolean lavaClearOn = false;
    /** 右下角血量小人。 */
    public static volatile boolean healthBodyOn = true;

    private static boolean loaded = false;
    private static final int UI_SCALE_VERSION = 2;

    private GuiConfig() {
    }

    public static int themeColor() {
        int i = theme;
        if (i < 0 || i >= THEMES.length) {
            i = 0;
        }
        return THEMES[i];
    }

    private static Path file() {
        return FabricLoader.getInstance().getConfigDir().resolve("daomubiji-gui.properties");
    }

    public static synchronized void load() {
        if (loaded) {
            return;
        }
        loaded = true;
        try {
            Path p = file();
            if (!Files.exists(p)) {
                return;
            }
            boolean migratedScale = false;
            for (String line : Files.readAllLines(p, StandardCharsets.UTF_8)) {
                int eq = line.indexOf('=');
                if (eq <= 0) {
                    continue;
                }
                String k = line.substring(0, eq).trim();
                String v = line.substring(eq + 1).trim();
                switch (k) {
                    case "language" -> language = clampInt(v, 0, 1, 0);
                    case "theme" -> theme = clampInt(v, 0, THEMES.length - 1, 0);
                    case "damageOn" -> damageOn = "true".equalsIgnoreCase(v);
                    case "damageValue" -> damageValue = clampFloat(v, 1.0f, MAX_DAMAGE, 20.0f);
                    case "attackInterval" -> attackInterval = clampInt(v, 0, 20, 1);
                    case "attackReach" -> attackReach = clampFloat(v, 1.0f, MAX_REACH, 9.0f);
                    case "speedMultiplier" -> speedMultiplier = clampFloat(v, 0.5f, MAX_MOVE_MULT, 1.0f);
                    case "jumpMultiplier" -> jumpMultiplier = clampFloat(v, 1.0f, MAX_MOVE_MULT, 1.0f);
                    case "uiVersion" -> uiVersion = clampInt(v, 0, 1, 0);
                    case "autoHeal" -> autoHeal = "true".equalsIgnoreCase(v);
                    case "xrayOn" -> xrayOn = "true".equalsIgnoreCase(v);
                    case "autoMineOn" -> autoMineOn = "true".equalsIgnoreCase(v);
                    case "uiScale" -> uiScale = clampFloat(v, 0.55f, 1.0f, 0.62f);
                    case "uiScaleVersion" -> migratedScale = clampInt(v, 0, 99, 0) >= UI_SCALE_VERSION;
                    case "playerScale" -> playerScale = clampFloat(v, 0.5f, 3.0f, 1.0f);
                    case "minimapOn" -> minimapOn = "true".equalsIgnoreCase(v);
                    case "chestTrackerOn" -> chestTrackerOn = "true".equalsIgnoreCase(v);
                    case "playerLocatorOn" -> playerLocatorOn = "true".equalsIgnoreCase(v);
                    case "lavaClearOn" -> lavaClearOn = "true".equalsIgnoreCase(v);
                    case "healthBodyOn" -> healthBodyOn = "true".equalsIgnoreCase(v);
                    default -> {
                    }
                }
            }
            // 1.83.5：旧配置里的 0.72/1.0 会显得很大，首次升级自动收紧到 0.62；用户之后仍可手动放大。
            if (!migratedScale) {
                uiScale = Math.min(uiScale, 0.62f);
                save();
            }
        } catch (Throwable ignored) {
            // 配置坏了就用默认值，不影响游戏
        }
    }

    public static synchronized void save() {
        try {
            String text = "language=" + language + "\n"
                    + "theme=" + theme + "\n"
                    + "damageOn=" + damageOn + "\n"
                    + "damageValue=" + damageValue + "\n"
                    + "attackInterval=" + attackInterval + "\n"
                    + "attackReach=" + attackReach + "\n"
                    + "speedMultiplier=" + speedMultiplier + "\n"
                    + "jumpMultiplier=" + jumpMultiplier + "\n"
                    + "uiVersion=" + uiVersion + "\n"
                    + "autoHeal=" + autoHeal + "\n"
                    + "xrayOn=" + xrayOn + "\n"
                    + "autoMineOn=" + autoMineOn + "\n"
                    + "uiScale=" + uiScale + "\n"
                    + "uiScaleVersion=" + UI_SCALE_VERSION + "\n"
                    + "playerScale=" + playerScale + "\n"
                    + "minimapOn=" + minimapOn + "\n"
                    + "chestTrackerOn=" + chestTrackerOn + "\n"
                    + "playerLocatorOn=" + playerLocatorOn + "\n"
                    + "lavaClearOn=" + lavaClearOn + "\n"
                    + "healthBodyOn=" + healthBodyOn + "\n";
            Files.writeString(file(), text, StandardCharsets.UTF_8);
        } catch (Throwable ignored) {
            // 写失败不影响游戏
        }
    }

    private static int clampInt(String s, int min, int max, int def) {
        try {
            return Math.max(min, Math.min(max, Integer.parseInt(s)));
        } catch (Throwable t) {
            return def;
        }
    }

    private static float clampFloat(String s, float min, float max, float def) {
        try {
            return Math.max(min, Math.min(max, Float.parseFloat(s)));
        } catch (Throwable t) {
            return def;
        }
    }
}
