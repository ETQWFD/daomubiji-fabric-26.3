package com.daomu26.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;

import java.util.ArrayList;
import java.util.List;

/**
 * 按 I 打开的菜单（ClickGUI）：
 *  - 打开即解除鼠标锁定，鼠标可以自由移动、点击；
 *  - 左上角是分类列表：点分类标题展开/收起（列表本身不可拖动）；
 *  - 点条目直接开关对应功能；最后一栏「设置」点开后会弹出设置面板，
 *    里面可以选 9 种主题颜色（默认蓝色）和 2 种语言（中文简体 / English）；
 *  - 全部在游戏窗口内绘制，不改任何原版界面。
 */
public final class ClickGui extends Screen {
    private static final int X = 8;
    private static final int Y = 8;
    private static final int W = 160;
    private static final int HEAD_H = 14;
    private static final int ROW_H = 13;

    private static final int COL_BG = 0xE60B0F16;
    private static final int COL_ROW = 0xD9121A26;
    private static final int COL_ROW_HOVER = 0xE62A3A52;
    private static final int COL_TEXT = 0xFFFFFFFF;
    private static final int COL_MUTED = 0xFF9FB3C8;

    private final List<Cat> cats = new ArrayList<>();
    private final List<Hit> hits = new ArrayList<>();
    private boolean settingsOpen = false;
    private int scroll = 0;
    private int lastMods = 0;

    private static final int A_ATTACK = 0;
    private static final int A_AIM = 1;
    private static final int A_DAMAGE = 2;
    private static final int A_FLY = 3;
    private static final int A_ESP = 4;
    private static final int A_XRAY = 5;
    private static final int A_INV = 6;
    private static final int A_NOFALL = 7;
    private static final int A_SETTINGS = 8;
    private static final int A_INTERVAL = 9;
    private static final int A_REACH = 10;

    private record Hit(int x, int y, int w, int h, Runnable action) {
    }

    private record Row(String labelKey, int action) {
    }

    private static final class Cat {
        final String labelKey;
        final Row[] rows;
        boolean open = true;

        Cat(String labelKey, Row... rows) {
            this.labelKey = labelKey;
            this.rows = rows;
        }
    }

    public ClickGui() {
        super(Component.literal("daomubiji"));
        GuiConfig.load();
        cats.add(new Cat("cat.combat",
                new Row("row.attack", A_ATTACK),
                new Row("row.aim", A_AIM),
                new Row("row.damage", A_DAMAGE),
                new Row("row.interval", A_INTERVAL),
                new Row("row.reach", A_REACH)));
        cats.add(new Cat("cat.move",
                new Row("row.fly", A_FLY)));
        cats.add(new Cat("cat.visual",
                new Row("row.esp", A_ESP),
                new Row("row.xray", A_XRAY)));
        cats.add(new Cat("cat.protect",
                new Row("row.inv", A_INV),
                new Row("row.nofall", A_NOFALL)));
        cats.add(new Cat("cat.settings",
                new Row("row.theme", A_SETTINGS),
                new Row("row.language", A_SETTINGS)));
    }

    @Override
    public boolean isPauseScreen() {
        return false; // 多人游戏里打开菜单不暂停世界
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor g, int mouseX, int mouseY, float partialTick) {
        // 不画原版模糊/暗色背景，保持能看到游戏画面
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float partialTick) {
        hits.clear();
        int theme = GuiConfig.themeColor();
        int themeDark = darken(theme, 0.55f);

        // 先按当前展开状态算出内容总高，再把滚动量夹在合法范围
        int contentH = HEAD_H + 2 + 20;
        for (Cat cat : cats) {
            contentH += HEAD_H + (cat.open ? cat.rows.length * ROW_H : 0) + 3;
        }
        int contentTop = Y + HEAD_H + 2;
        int maxScroll = Math.max(0, contentH - (g.guiHeight() - contentTop - 4));
        if (scroll > maxScroll) scroll = maxScroll;
        if (scroll < 0) scroll = 0;

        int y = Y;
        // 标题条
        g.fill(X, y, X + W, y + HEAD_H, theme);
        g.fill(X, y + HEAD_H - 1, X + W, y + HEAD_H, themeDark);
        g.text(this.font, Lang.t("gui.title"), X + 6, y + 3, 0xFF08101A, false);
        String ver = "by ETC";
        g.text(this.font, ver, X + W - 6 - this.font.width(ver), y + 5, 0xFF08101A, false);
        y = contentTop - scroll;

        // 裁剪：内容只在标题条以下、屏幕底部以上可见，滚动不会糊到标题上
        g.enableScissor(X, contentTop, X + W + 2, g.guiHeight());

        for (Cat cat : cats) {
            // 分类标题
            boolean hoverHead = mouseX >= X && mouseX < X + W && mouseY >= y && mouseY < y + HEAD_H;
            g.fill(X, y, X + W, y + HEAD_H, hoverHead ? theme : themeDark);
            g.text(this.font, Lang.t(cat.labelKey), X + 5, y + 3, COL_TEXT, false);
            String arrow = cat.open ? "-" : "+";
            g.text(this.font, arrow, X + W - 9, y + 3, COL_TEXT, false);
            final int headY = y;
            final Cat c = cat;
            if (headY >= contentTop) {
                hits.add(new Hit(X, headY, W, HEAD_H, () -> c.open = !c.open));
            }
            y += HEAD_H;

            if (cat.open) {
                for (Row row : cat.rows) {
                    boolean hoverRow = mouseX >= X && mouseX < X + W && mouseY >= y && mouseY < y + ROW_H;
                    g.fill(X, y, X + W, y + ROW_H, hoverRow ? 0xE62A3A52 : COL_ROW);
                    g.fill(X, y, X + 2, y + ROW_H, theme);
                    g.text(this.font, Lang.t(row.labelKey), X + 6, y + 3, COL_TEXT, false);
                    drawState(g, row.action, X, y, theme);
                    final int rowY = y;
                    final int action = row.action;
                    if (rowY >= contentTop - 1) {
                        hits.add(new Hit(X, rowY, W, ROW_H, () -> onClick(action)));
                    }
                    if ((action == A_DAMAGE || action == A_INTERVAL || action == A_REACH)
                            && rowY >= contentTop - 1) {
                        // 后加的两个热区在反向遍历时先命中，避免被整行吃掉
                        int incX = X + W - 12;
                        int decX = X + W - 66;
                        final int act = action;
                        hits.add(new Hit(incX, rowY + 1, 12, ROW_H - 2, () -> changeNumber(act, 1)));
                        hits.add(new Hit(decX, rowY + 1, 12, ROW_H - 2, () -> changeNumber(act, -1)));
                    }
                    y += ROW_H;
                }
            }
            y += 3;
        }

        g.disableScissor();

        // 底部提示
        if (y + 12 < g.guiHeight()) {
            g.text(this.font, Lang.t("tip.scroll"), X, y + 2, COL_MUTED, false);
        }

        if (settingsOpen) {
            drawSettings(g, mouseX, mouseY, theme, themeDark);
        }
    }

    /** 数值行：< 值 >，箭头贴在行尾。 */
    private void drawNumber(GuiGraphicsExtractor g, int x, int y, String val, int color, boolean active) {
        int incX = x + W - 10;
        int decX = x + W - 64;
        g.text(this.font, ">", incX, y + 3, color, false);
        g.text(this.font, "<", decX, y + 3, color, false);
        int vx = decX + 8 + (44 - this.font.width(val)) / 2;
        g.text(this.font, val, vx, y + 3, active ? COL_TEXT : COL_MUTED, false);
    }

    private void drawState(GuiGraphicsExtractor g, int action, int x, int y, int theme) {
        String right;
        int color = theme;
        switch (action) {
            case A_ATTACK -> right = AutoAttack.enabled ? Lang.t("state.on") : Lang.t("state.off");
            case A_AIM -> right = AutoAttack.aimEnabled ? Lang.t("state.on") : Lang.t("state.off");
            case A_ESP -> right = EspHud.enabled ? Lang.t("state.on") : Lang.t("state.off");
            case A_XRAY -> right = XrayPack.active() ? Lang.t("state.on") : Lang.t("state.off");
            case A_INV -> right = EspFlyClient.isInvEnabled() ? Lang.t("state.on") : Lang.t("state.off");
            case A_NOFALL -> right = NoFall.enabled ? Lang.t("state.on") : Lang.t("state.off");
            case A_FLY -> right = isFlying() ? Lang.t("state.on") : Lang.t("state.off");
            case A_DAMAGE -> {
                String val = GuiConfig.damageOn ? String.format("%.1f", GuiConfig.damageValue) : Lang.t("state.off");
                drawNumber(g, x, y, val, color, GuiConfig.damageOn);
                return;
            }
            case A_INTERVAL -> {
                int iv = GuiConfig.attackInterval;
                String val = iv == 0 ? Lang.t("state.instant") : String.format("%.1f", iv / 20.0f) + "s";
                drawNumber(g, x, y, val, color, true);
                return;
            }
            case A_REACH -> {
                drawNumber(g, x, y, String.format("%.0f", GuiConfig.attackReach) + "m", color, true);
                return;
            }
            default -> right = "";
        }
        g.text(this.font, right, x + W - 5 - this.font.width(right), y + 3, color, false);
    }

    private void drawSettings(GuiGraphicsExtractor g, int mouseX, int mouseY, int theme, int themeDark) {
        int px = X + W + 8;
        int pw = 190;
        int py = Y;
        int swW = 58;
        int swH = 17;
        int gap = 4;
        int rowsOfTheme = 3;
        int ph = 8 + 14 + rowsOfTheme * (swH + gap) + 6 + 14 + 20 + 8;

        g.fill(px, py, px + pw, py + ph, COL_BG);
        g.fill(px, py, px + pw, py + 16, theme);
        g.text(this.font, Lang.t("row.theme"), px + 6, py + 4, 0xFF08101A, false);
        int y = py + 22;
        for (int i = 0; i < GuiConfig.THEMES.length; i++) {
            int col = i % 3;
            int row = i / 3;
            int bx = px + 8 + col * (swW + gap);
            int by = y + row * (swH + gap);
            boolean hover = mouseX >= bx && mouseX < bx + swW && mouseY >= by && mouseY < by + swH;
            int c = GuiConfig.THEMES[i];
            g.fill(bx, by, bx + swW, by + swH, c);
            boolean selected = GuiConfig.theme == i;
            int border = selected ? 0xFFFFFFFF : (hover ? 0xFFBFD4E8 : 0x66000000);
            g.fill(bx, by, bx + swW, by + 1, border);
            g.fill(bx, by + swH - 1, bx + swW, by + swH, border);
            g.fill(bx, by, bx + 1, by + swH, border);
            g.fill(bx + swW - 1, by, bx + swW, by + swH, border);
            String name = Lang.t(GuiConfig.THEME_KEYS[i]);
            g.text(this.font, name, bx + 4, by + 4, 0xFF08101A, false);
            final int idx = i;
            hits.add(new Hit(bx, by, swW, swH, () -> {
                GuiConfig.theme = idx;
                GuiConfig.save();
            }));
        }
        y += rowsOfTheme * (swH + gap) + 4;

        g.fill(px + 8, y, px + pw - 8, y + 1, themeDark);
        y += 4;
        g.text(this.font, Lang.t("row.language"), px + 8, y, COL_TEXT, false);
        y += 14;
        for (int i = 0; i < 2; i++) {
            int bw = 84;
            int bx = px + 8 + i * (bw + 6);
            boolean hover = mouseX >= bx && mouseX < bx + bw && mouseY >= y && mouseY < y + 18;
            boolean selected = GuiConfig.language == i;
            g.fill(bx, y, bx + bw, y + 18, selected ? theme : (hover ? 0xE62A3A52 : COL_ROW));
            String name = i == 0 ? "中文简体" : "English";
            g.text(this.font, name, bx + 6, y + 5, selected ? 0xFF08101A : COL_TEXT, false);
            final int idx = i;
            hits.add(new Hit(bx, y, bw, 18, () -> {
                GuiConfig.language = idx;
                GuiConfig.save();
            }));
        }
    }

    private boolean isFlying() {
        Minecraft mc = Minecraft.getInstance();
        try {
            return mc.player != null && mc.player.getAbilities().flying;
        } catch (Throwable t) {
            return false;
        }
    }

    private void onClick(int action) {
        Minecraft mc = Minecraft.getInstance();
        switch (action) {
            case A_ATTACK -> AutoAttack.enabled = !AutoAttack.enabled;
            case A_AIM -> AutoAttack.setAim(!AutoAttack.aimEnabled);
            case A_DAMAGE -> {
                // 点整行循环切换：关闭 -> 20 -> 100 -> 300 -> 600 -> 关闭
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
            }
            case A_FLY -> EspFlyClient.toggleFlyFromGui(mc);
            case A_ESP -> EspHud.enabled = !EspHud.enabled;
            case A_XRAY -> XrayPack.toggle(mc);
            case A_INV -> EspFlyClient.toggleInvFromGui(mc);
            case A_NOFALL -> NoFall.enabled = !NoFall.enabled;
            case A_INTERVAL -> {
                GuiConfig.attackInterval = GuiConfig.attackInterval == 0 ? 1 : 0;
                GuiConfig.save();
            }
            case A_REACH -> {
                float r = GuiConfig.attackReach;
                GuiConfig.attackReach = r < 16f ? 16f : (r < 32f ? 32f : (r < 64f ? 64f : 9f));
                GuiConfig.save();
                ReachSender.push();
            }
            case A_SETTINGS -> settingsOpen = !settingsOpen;
            default -> {
            }
        }
    }

    /** 数值行增减：Shift 细调，Ctrl 大步。 */
    private void changeNumber(int action, int dir) {
        boolean shift = (lastMods & 0x1) != 0;
        boolean ctrl = (lastMods & 0x2) != 0;
        if (action == A_INTERVAL) {
            int step = shift ? 1 : (ctrl ? 5 : 2);
            GuiConfig.attackInterval = Math.max(0, Math.min(20, GuiConfig.attackInterval + dir * step));
            GuiConfig.save();
        } else if (action == A_REACH) {
            float step = shift ? 1.0f : (ctrl ? 16.0f : 4.0f);
            GuiConfig.attackReach = Math.max(1.0f, Math.min(GuiConfig.MAX_REACH, GuiConfig.attackReach + dir * step));
            GuiConfig.save();
            ReachSender.push();
        } else {
            changeDamage(dir);
        }
    }

    private void changeDamage(float delta) {
        // 默认每步 10；按住 Shift 每步 1（微调），按住 Ctrl 每步 100（快速拉满）
        float step = ((lastMods & 0x2) != 0) ? 100.0f : (((lastMods & 0x1) != 0) ? 1.0f : 10.0f);
        GuiConfig.damageValue = Math.max(1.0f, Math.min(GuiConfig.MAX_DAMAGE, GuiConfig.damageValue + delta * step));
        GuiConfig.damageOn = true;
        GuiConfig.save();
        DamageSender.push();
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        double mx = event.x();
        double my = event.y();
        int btn = event.button();
        lastMods = event.modifiers();
        // 26.3 的 MouseButtonEvent.button() 可能是 0 基(HID/GLFW) 或 1 基，左键两种都放行
        if (btn != 0 && btn != 1) {
            return super.mouseClicked(event, doubleClick);
        }
        // 反向遍历：后登记的热区（伤害行的 < > 箭头）优先命中
        for (int i = hits.size() - 1; i >= 0; i--) {
            Hit h = hits.get(i);
            if (mx >= h.x() && mx < h.x() + h.w() && my >= h.y() && my < h.y() + h.h()) {
                h.action().run();
                return true;
            }
        }
        return true;
    }

    @Override
    public boolean mouseScrolled(double mx, double my, double dx, double dy) {
        scroll = Math.max(0, scroll - (int) Math.round(dy * 14));
        return true;
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        int k = event.key();
        // 26.3 里 KeyEvent 可能是 GLFW 键码(73=I) 或 HID 码(12=I)，两种都接受
        if (k == 73 || k == 12) {
            this.onClose();
            return true;
        }
        return super.keyPressed(event);
    }

    @Override
    public void onClose() {
        Minecraft.getInstance().setScreenAndShow(null);
    }

    private static int darken(int argb, float factor) {
        int a = (argb >>> 24) & 0xFF;
        int r = (int) (((argb >> 16) & 0xFF) * factor);
        int g = (int) (((argb >> 8) & 0xFF) * factor);
        int b = (int) ((argb & 0xFF) * factor);
        return (a << 24) | (r << 16) | (g << 8) | b;
    }
}
