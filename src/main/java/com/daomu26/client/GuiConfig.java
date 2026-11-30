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

    private static boolean loaded = false;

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
                    default -> {
                    }
                }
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
                    + "attackReach=" + attackReach + "\n";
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
