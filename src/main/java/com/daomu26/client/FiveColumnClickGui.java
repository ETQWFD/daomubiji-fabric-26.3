package com.daomu26.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;

import java.util.ArrayList;
import java.util.List;
import java.util.function.BooleanSupplier;
import java.util.function.Supplier;

/**
 * 五列 ClickGUI：按 I 打开的正式界面。
 *
 * 布局参考 ETCPYSDK 的五列 Flarial 风格，但这里只放真实可用的模块：
 * 战斗 / 移动 / 玩家 / 视觉 / 杂项，点击条目直接调用现有功能，不做假开关。
 * 高级功能（物品库、材质包、NBT、命令窗）通过「高级面板」回到旧 ClickGui。
 */
public final class FiveColumnClickGui extends Screen {

    private static final int BG = 0xE60B0F16;
    private static final int PANEL = 0xD91A1E26;
    private static final int HEAD = 0xD9343944;
    private static final int ROW = 0xB312161D;
    private static final int ROW_HOVER = 0xE62A3A52;
    private static final int TEXT = 0xFFE9EEF5;
    private static final int MUTED = 0xFF8F9BA8;
    private static final int DIM = 0x66000000;

    private static final int GAP = 7;
    private static final int HEAD_H = 24;
    private static final int ROW_H = 20;

    private final List<Column> columns = new ArrayList<>();
    private final List<Hit> hits = new ArrayList<>();
    private boolean nameSpoofed;
    private int selected = 0;
    private String toast = "";
    private long toastUntil;

    private record Hit(int x, int y, int w, int h, Runnable action) {
    }

    private static final class Item {
        final String zh;
        final String en;
        final BooleanSupplier state;
        final Supplier<String> value;
        final Runnable action;

        Item(String zh, String en, BooleanSupplier state, Supplier<String> value, Runnable action) {
            this.zh = zh;
            this.en = en;
            this.state = state;
            this.value = value;
            this.action = action;
        }
    }

    private static final class Column {
        final String icon;
        final String zh;
        final String en;
        final List<Item> items;

        Column(String icon, String zh, String en, List<Item> items) {
            this.icon = icon;
            this.zh = zh;
            this.en = en;
            this.items = items;
        }
    }

    public FiveColumnClickGui() {
        super(Component.literal("ETCPYSDK"));
        GuiConfig.load();
        buildColumns();
    }

    private void buildColumns() {
        columns.add(new Column("⚔", "战斗", "Combat", List.of(
                new Item("自动攻击", "Auto Attack", () -> AutoAttack.enabled, null,
                        () -> AutoAttack.enabled = !AutoAttack.enabled),
                new Item("自动瞄准", "Auto Aim", () -> AutoAttack.aimEnabled, null,
                        () -> AutoAttack.setAim(!AutoAttack.aimEnabled)),
                new Item("攻击伤害", "Attack Damage", null,
                        () -> GuiConfig.damageOn ? ((int) GuiConfig.damageValue) + "" : "关",
                        this::cycleDamage),
                new Item("攻击间隔", "Attack Delay", null,
                        () -> GuiConfig.attackInterval == 0 ? "瞬间" : GuiConfig.attackInterval + " tick",
                        this::cycleInterval),
                new Item("攻击距离", "Attack Reach", null,
                        () -> ((int) GuiConfig.attackReach) + " 格",
                        this::cycleReach)
        )));

        columns.add(new Column("➤", "移动", "Movement", List.of(
                new Item("飞行", "Flight", EspFlyClient::isFlyEnabled, null,
                        () -> EspFlyClient.toggleFlyFromGui(Minecraft.getInstance())),
                new Item("防摔", "No Fall", () -> NoFall.enabled, null,
                        () -> NoFall.enabled = !NoFall.enabled)
        )));

        columns.add(new Column("☺", "玩家", "Player", List.of(
                new Item("无敌", "Invincibility", EspFlyClient::isInvEnabled, null,
                        () -> EspFlyClient.toggleInvFromGui(Minecraft.getInstance())),
                new Item("乱码名称", "Obfuscated Name", () -> nameSpoofed, null,
                        this::toggleName),
                new Item("高级面板", "Advanced Panel", null, () -> "旧版",
                        () -> Minecraft.getInstance().setScreenAndShow(new ClickGui()))
        )));

        columns.add(new Column("◉", "视觉", "Visual", List.of(
                new Item("实体 ESP", "Entity ESP", () -> EspHud.enabled, null,
                        () -> EspHud.enabled = !EspHud.enabled),
                new Item("矿透", "X-Ray", XrayPack::active, null,
                        () -> XrayPack.toggle(Minecraft.getInstance())),
                new Item("FPS/CPU", "FPS/CPU", () -> PerfHud.enabled, null,
                        () -> PerfHud.enabled = !PerfHud.enabled),
                new Item("主题颜色", "Theme", null,
                        () -> Lang.t(GuiConfig.THEME_KEYS[GuiConfig.theme]),
                        this::cycleTheme)
        )));

        columns.add(new Column("✦", "杂项", "Misc", List.of(
                new Item("语言", "Language", null,
                        () -> GuiConfig.language == 0 ? "中文简体" : "English",
                        this::toggleLanguage),
                new Item("保存配置", "Save Config", null, () -> "写入",
                        () -> {
                            GuiConfig.save();
                            notify("配置已保存");
                        }),
                new Item("关闭界面", "Close", null, () -> "ESC",
                        this::onClose)
        )));
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor g, int mouseX, int mouseY, float partialTick) {
        // 保持游戏画面可见，不画原版模糊背景。
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float partialTick) {
        hits.clear();
        int guiW = g.guiWidth();
        int guiH = g.guiHeight();
        int theme = GuiConfig.themeColor();
        int themeDark = darken(theme, 0.52f);

        g.fill(0, 0, guiW, guiH, DIM);
        g.fill(0, 0, guiW, 36, 0xCC050A10);

        // 顶部品牌栏
        int top = 10;
        g.fill(14, top, 32, top + 18, theme);
        g.text(this.font, Component.literal("E"), 19, top + 5, 0xFF08101A, false);
        g.text(this.font, Component.literal("ETCPYSDK"), 38, top + 4, TEXT, false);
        g.text(this.font, Component.literal("26.3 · 五列点击界面"), 38, top + 13, MUTED, false);
        String close = "ESC 关闭";
        g.text(this.font, Component.literal(close), guiW - 14 - this.font.width(close), top + 7, MUTED, false);

        int contentTop = 40;
        // GUI 逻辑宽度在 854x480 / GUI Scale 2 下只有 427；五列必须按实际宽度压缩，
        // 不能写死 118，否则第 5 列会被裁到屏幕外。
        int margin = 8;
        int colW = Math.min(188, Math.max(70, (guiW - margin * 2 - GAP * 4) / 5));
        int totalW = colW * 5 + GAP * 4;
        int startX = Math.max(margin, (guiW - totalW) / 2);
        int colH = Math.min(guiH - contentTop - 30, HEAD_H + 6 * ROW_H + 8);

        int flat = 0;
        for (int i = 0; i < columns.size(); i++) {
            Column c = columns.get(i);
            int x = startX + i * (colW + GAP);
            int y = contentTop;
            g.fill(x, y, x + colW, y + colH, PANEL);
            g.fill(x, y, x + colW, y + HEAD_H, HEAD);
            g.fill(x, y + HEAD_H - 1, x + colW, y + HEAD_H, 0x33FFFFFF);
            g.text(this.font, Component.literal(c.icon), x + 6, y + 7, theme, false);
            String cat = GuiConfig.language == 0 ? c.zh : c.en;
            g.text(this.font, Component.literal(cat), x + 20, y + 7, TEXT, false);
            String count = String.valueOf(c.items.size());
            g.text(this.font, Component.literal(count), x + colW - 8 - this.font.width(count), y + 8, MUTED, false);

            int ry = y + HEAD_H + 4;
            for (Item item : c.items) {
                if (ry + ROW_H > y + colH) break;
                boolean on = item.state != null && item.state.getAsBoolean();
                boolean hover = mouseX >= x && mouseX < x + colW && mouseY >= ry && mouseY < ry + ROW_H;
                int fill = on ? theme : (hover ? ROW_HOVER : ROW);
                g.fill(x + 4, ry, x + colW - 4, ry + ROW_H - 1, fill);
                if (flat == selected) {
                    g.fill(x + 4, ry, x + colW - 4, ry + 1, 0xCCFFFFFF);
                    g.fill(x + 4, ry + ROW_H - 2, x + colW - 4, ry + ROW_H - 1, 0xCCFFFFFF);
                }
                String label = GuiConfig.language == 0 ? item.zh : item.en;
                int labelColor = on ? 0xFF071018 : (hover ? 0xFFFFFFFF : 0xFFB9C3CF);
                int labelX = x + 7;
                g.text(this.font, Component.literal(label), labelX, ry + 6, labelColor, false);

                String right = item.value != null ? item.value.get() : (on ? "开启" : "关闭");
                int rightX = x + colW - 7 - this.font.width(right);
                if (rightX > labelX + this.font.width(label) + 4) {
                    g.text(this.font, Component.literal(right), rightX, ry + 6,
                            on ? 0xFF04121E : MUTED, false);
                }
                final int hy = ry;
                hits.add(new Hit(x + 4, hy, colW - 8, ROW_H - 1, item.action));
                flat++;
                ry += ROW_H;
            }
        }

        // 底部启用列表
        StringBuilder enabled = new StringBuilder();
        int enabledCount = 0;
        for (Column c : columns) {
            for (Item item : c.items) {
                if (item.state != null && item.state.getAsBoolean()) {
                    if (enabledCount > 0) enabled.append(" · ");
                    enabled.append(GuiConfig.language == 0 ? item.zh : item.en);
                    enabledCount++;
                }
            }
        }
        String list = enabledCount == 0 ? "已启用：暂无" : "已启用：" + enabled;
        int listY = guiH - 22;
        g.fill(0, listY - 4, guiW, guiH, 0xAA05080C);
        g.text(this.font, Component.literal(list), 14, listY, enabledCount == 0 ? MUTED : theme, false);
        String tip = "点击模块切换 · I / ESC 关闭";
        g.text(this.font, Component.literal(tip), guiW - 14 - this.font.width(tip), listY, MUTED, false);

        if (!toast.isEmpty() && System.currentTimeMillis() < toastUntil) {
            int tw = this.font.width(toast);
            int tx = (guiW - tw) / 2;
            g.fill(tx - 8, guiH - 48, tx + tw + 8, guiH - 32, 0xE6080C12);
            g.text(this.font, Component.literal(toast), tx, guiH - 44, theme, false);
        }
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        if (event.button() != 0) {
            return super.mouseClicked(event, doubleClick);
        }
        double mx = event.x();
        double my = event.y();
        for (int i = hits.size() - 1; i >= 0; i--) {
            Hit hit = hits.get(i);
            if (mx >= hit.x() && mx < hit.x() + hit.w() && my >= hit.y() && my < hit.y() + hit.h()) {
                hit.action().run();
                return true;
            }
        }
        return true;
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        // 26.3 的 key() 是扫描码：I=12；同时兼容 keycode()=73。
        if (event.key() == 12 || event.keycode() == 73) {
            onClose();
            return true;
        }
        // 键盘也能操作：J/K 上下选择，Enter 执行。方便无鼠标/触控板场景。
        if (event.key() == 13) {
            selected = Math.max(0, selected - 1);
            return true;
        }
        if (event.key() == 14) {
            selected = Math.min(Math.max(0, hits.size() - 1), selected + 1);
            return true;
        }
        if (event.key() == 40 || event.keycode() == 13 || event.keycode() == 10) {
            if (!hits.isEmpty()) {
                int idx = Math.max(0, Math.min(selected, hits.size() - 1));
                hits.get(idx).action().run();
            }
            return true;
        }
        return super.keyPressed(event);
    }

    @Override
    public void onClose() {
        Minecraft.getInstance().setScreenAndShow(null);
    }

    private void cycleDamage() {
        float v = GuiConfig.damageValue;
        if (!GuiConfig.damageOn) {
            GuiConfig.damageValue = (v >= 600.0f) ? 20.0f : Math.max(20.0f, v);
            GuiConfig.damageOn = true;
        } else if (v < 100.0f) {
            GuiConfig.damageValue = 100.0f;
        } else if (v < 300.0f) {
            GuiConfig.damageValue = 300.0f;
        } else if (v < 600.0f) {
            GuiConfig.damageValue = 600.0f;
        } else {
            GuiConfig.damageOn = false;
        }
        GuiConfig.save();
        DamageSender.push();
        notify(GuiConfig.damageOn ? "攻击伤害：" + (int) GuiConfig.damageValue : "攻击伤害：关闭");
    }

    private void cycleInterval() {
        int v = GuiConfig.attackInterval;
        GuiConfig.attackInterval = (v <= 0) ? 1 : (v == 1 ? 2 : (v == 2 ? 3 : (v == 3 ? 5 : 0)));
        GuiConfig.save();
        notify("攻击间隔：" + (GuiConfig.attackInterval == 0 ? "瞬间" : GuiConfig.attackInterval + " tick"));
    }

    private void cycleReach() {
        float r = GuiConfig.attackReach;
        GuiConfig.attackReach = r < 16f ? 16f : (r < 32f ? 32f : (r < 64f ? 64f : 9f));
        GuiConfig.save();
        ReachSender.push();
        notify("攻击距离：" + (int) GuiConfig.attackReach + " 格");
    }

    private void cycleTheme() {
        GuiConfig.theme = (GuiConfig.theme + 1) % GuiConfig.THEMES.length;
        GuiConfig.save();
        notify("主题：" + Lang.t(GuiConfig.THEME_KEYS[GuiConfig.theme]));
    }

    private void toggleLanguage() {
        GuiConfig.language = GuiConfig.language == 0 ? 1 : 0;
        GuiConfig.save();
        notify(GuiConfig.language == 0 ? "语言：中文简体" : "Language: English");
    }

    private void toggleName() {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null) return;
        if (!nameSpoofed) {
            String pool = "jcmjxjqzvbnm";
            java.util.Random random = new java.util.Random();
            StringBuilder sb = new StringBuilder();
            for (int i = 0; i < 8; i++) {
                sb.append(pool.charAt(random.nextInt(pool.length())));
            }
            mc.player.setCustomName(Component.literal(sb.toString()));
            nameSpoofed = true;
            notify("乱码名称：开");
        } else {
            mc.player.setCustomName(null);
            nameSpoofed = false;
            notify("乱码名称：关");
        }
    }

    private void notify(String text) {
        toast = text;
        toastUntil = System.currentTimeMillis() + 1600L;
        Minecraft mc = Minecraft.getInstance();
        if (mc.player != null) {
            mc.player.sendOverlayMessage(Component.literal("§b[ETCPYSDK] §f" + text));
        }
    }

    private static int darken(int argb, float factor) {
        int a = (argb >>> 24) & 0xFF;
        int r = (int) (((argb >> 16) & 0xFF) * factor);
        int g = (int) (((argb >> 8) & 0xFF) * factor);
        int b = (int) ((argb & 0xFF) * factor);
        return (a << 24) | (r << 16) | (g << 8) | b;
    }
}
