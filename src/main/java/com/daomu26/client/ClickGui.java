package com.daomu26.client;

import net.minecraft.client.Minecraft;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.stream.Stream;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.nbt.TagParser;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.CharacterEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;

import java.util.ArrayList;
import java.util.List;

/**
 * 按 I 打开的菜单（ClickGUI）。
 *  - 两个独立窗口：功能窗口、物品窗口，都可以按住标题条拖动；
 *  - 功能窗口：分类列表，点分类折叠，点条目光标开关，数值行可循环/微调；
 *  - 物品窗口：点物品直接发放（不需要手打指令），发放走服务端 give。
 */
public final class ClickGui extends Screen {
    /** 面板宽度与行高。 */
    private static final int W = 160;
    private static final int HEAD_H = 14;
    private static final int ROW_H = 13;

    /** 功能窗口左上角（可拖动）。 */
    private int px = 8;
    private int py = 8;
    /** 物品窗口左上角（可拖动，独立）。 */
    private int ix = 178;
    private int iy = 8;
    private static final int IW = 176;
    private static final int IROW = 15;

    private static final int COL_BG = 0xE60B0F16;
    private static final int COL_ROW = 0xD9121A26;
    private static final int COL_ROW_HOVER = 0xE62A3A52;
    private static final int COL_TEXT = 0xFFFFFFFF;
    private static final int COL_MUTED = 0xFF9FB3C8;

    private final List<Cat> cats = new ArrayList<>();
    private final List<Hit> hits = new ArrayList<>();
    private boolean settingsOpen = false;
    private boolean itemsOpen = false;
    private int scroll = 0;
    private int itemScroll = 0;
    private int lastMods = 0;
    // 第三窗口：材质包 / 导入 NBT
    private static final int AWW = 210;
    private static final int AWROW = 13;
    private boolean auxOpen = false;
    private int auxMode = 0; // 1=材质包 2=NBT
    private int ax = 200;
    private int ay = 8;
    private int auxScroll = 0;
    private final StringBuilder cmdInput = new StringBuilder();
    private boolean dragAux = false;
    private boolean dragPerf = false;
    private final List<String[]> auxRows = new ArrayList<>();

    private boolean dragMain = false;
    private boolean dragItems = false;
    private double dragOffX = 0;
    private double dragOffY = 0;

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
    private static final int A_ITEMS = 11;
    private static final int A_PACKS = 12;
    private static final int A_NBT = 13;
    private static final int A_PERF = 14;
    private static final int A_CMD = 15;
    private static final int A_NAME = 16;
    private static final int A_NEWUI = 17;

    /** 物品库里可一键发放的物品：id + 中文名。 */
    private static final String[][] ITEMS = {
            {"minecraft:stone", "石头"},
            {"minecraft:oak_planks", "木板"},
            {"minecraft:glass", "玻璃"},
            {"minecraft:torch", "火把"},
            {"minecraft:iron_ingot", "铁锭"},
            {"minecraft:gold_ingot", "金锭"},
            {"minecraft:diamond", "钻石"},
            {"minecraft:netherite_ingot", "下界合金锭"},
            {"minecraft:golden_apple", "金苹果"},
            {"minecraft:ender_pearl", "末影珍珠"},
            {"minecraft:bow", "弓"},
            {"minecraft:arrow", "箭"},
            {"minecraft:iron_sword", "铁剑"},
            {"minecraft:diamond_pickaxe", "钻石镐"},
            {"minecraft:shield", "盾牌"},
            {"minecraft:tnt", "TNT"},
            {"minecraft:water_bucket", "水桶"},
            {"minecraft:cooked_beef", "熟牛排"}
    };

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
        cats.add(new Cat("cat.item",
                new Row("row.items", A_ITEMS)));
        cats.add(new Cat("cat.custom",
                new Row("row.packs", A_PACKS),
                new Row("row.nbt", A_NBT),
                new Row("row.cmd", A_CMD),
                new Row("row.name", A_NAME)));
        cats.add(new Cat("cat.settings",
                new Row("row.newui", A_NEWUI),
                new Row("row.perf", A_PERF),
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
        int guiH = g.guiHeight();
        int guiW = g.guiWidth();

        // 拖动中的窗口不能跑出屏幕
        px = clamp(px, 0, Math.max(0, guiW - W));
        py = clamp(py, 0, Math.max(0, guiH - HEAD_H - 4));
        ix = clamp(ix, 0, Math.max(0, guiW - IW));
        iy = clamp(iy, 0, Math.max(0, guiH - HEAD_H - 4));
        // 第三窗口（材质包/NBT/命令）也必须留在屏幕内：默认 ax=360 在 427 宽的 GUI 里
        // 会有一大半跑到屏幕外，右上角的关闭按钮根本点不到，看起来就是"关不掉"。
        ax = clamp(ax, 0, Math.max(0, guiW - AWW));
        ay = clamp(ay, 0, Math.max(0, guiH - 80));

        int contentH = HEAD_H + 2 + 20;
        for (Cat cat : cats) {
            contentH += HEAD_H + (cat.open ? cat.rows.length * ROW_H : 0) + 3;
        }
        int contentTop = py + HEAD_H + 2;
        int maxScroll = Math.max(0, contentH - (guiH - contentTop - 4));
        if (scroll > maxScroll) scroll = maxScroll;
        if (scroll < 0) scroll = 0;

        int y = py;
        g.fill(px, y, px + W, y + HEAD_H, theme);
        g.fill(px, y + HEAD_H - 1, px + W, y + HEAD_H, themeDark);
        g.text(this.font, Lang.t("gui.title"), px + 6, y + 3, 0xFF08101A, false);
        String ver = GuiConfig.language == 0 ? "新版界面" : "NEW UI";
        int verW = this.font.width(ver);
        g.text(this.font, ver, px + W - 6 - verW, y + 3, 0xFF08101A, false);
        hits.add(new Hit(px + W - 8 - verW, y + 1, verW + 4, HEAD_H - 2, () -> {
            GuiConfig.uiVersion = 0;
            GuiConfig.save();
            Minecraft.getInstance().setScreenAndShow(new EtcFullGui());
        }));
        // 标题条：拖动热区（放在最后注册也无效，反向遍历要先命中，所以单独判断）
        final int titleY = y;
        y = contentTop - scroll;

        g.enableScissor(px, contentTop, px + W + 2, guiH);

        for (Cat cat : cats) {
            boolean hoverHead = mouseX >= px && mouseX < px + W && mouseY >= y && mouseY < y + HEAD_H;
            g.fill(px, y, px + W, y + HEAD_H, hoverHead ? theme : themeDark);
            g.text(this.font, Lang.t(cat.labelKey), px + 5, y + 3, COL_TEXT, false);
            String arrow = cat.open ? "-" : "+";
            g.text(this.font, arrow, px + W - 9, y + 3, COL_TEXT, false);
            final int headY = y;
            final Cat c = cat;
            if (headY >= contentTop) {
                hits.add(new Hit(px, headY, W, HEAD_H, () -> c.open = !c.open));
            }
            y += HEAD_H;

            if (cat.open) {
                for (Row row : cat.rows) {
                    boolean hoverRow = mouseX >= px && mouseX < px + W && mouseY >= y && mouseY < y + ROW_H;
                    g.fill(px, y, px + W, y + ROW_H, hoverRow ? COL_ROW_HOVER : COL_ROW);
                    g.fill(px, y, px + 2, y + ROW_H, theme);
                    g.text(this.font, Lang.t(row.labelKey), px + 6, y + 3, COL_TEXT, false);
                    drawState(g, row.action, px, y, theme);
                    final int rowY = y;
                    final int action = row.action;
                    if (rowY >= contentTop - 1) {
                        hits.add(new Hit(px, rowY, W, ROW_H, () -> onClick(action)));
                    }
                    if ((action == A_DAMAGE || action == A_INTERVAL || action == A_REACH)
                            && rowY >= contentTop - 1) {
                        // 箭头热区放宽到 26 宽、整行高，避免差一两个像素点不中
                        int incX = px + W - 26;
                        int decX = px + W - 78;
                        final int act = action;
                        hits.add(new Hit(incX, rowY, 26, ROW_H, () -> changeNumber(act, 1)));
                        hits.add(new Hit(decX, rowY, 26, ROW_H, () -> changeNumber(act, -1)));
                    }
                    y += ROW_H;
                }
            }
            y += 3;
        }

        g.disableScissor();

        if (y + 12 < guiH) {
            g.text(this.font, Lang.t("tip.scroll"), px, y + 2, COL_MUTED, false);
        }

        if (settingsOpen) {
            drawSettings(g, mouseX, mouseY, theme, themeDark, titleY);
        }
        if (itemsOpen) {
            drawItems(g, mouseX, mouseY, theme, themeDark);
        }
        if (auxOpen) {
            drawAux(g, mouseX, mouseY, theme, themeDark);
        }
    }

    private void drawNumber(GuiGraphicsExtractor g, int x, int y, String val, int color, boolean active) {
        int incX = x + W - 18;
        int decX = x + W - 70;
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
            case A_FLY -> right = EspFlyClient.isFlyEnabled() ? Lang.t("state.on") : Lang.t("state.off");
            case A_ITEMS -> right = itemsOpen ? Lang.t("state.on") : Lang.t("state.off");
            case A_DAMAGE -> {
                String val = GuiConfig.damageOn ? String.format("%.1f", GuiConfig.damageValue) : Lang.t("state.off");
                drawNumber(g, x, y, val, color, GuiConfig.damageOn);
                return;
            }
            case A_INTERVAL -> {
                int iv = GuiConfig.attackInterval;
                String val = iv == 0 ? Lang.t("state.instant") : (iv * 50) + "ms";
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

    /** 物品窗口：两列，点一下给 64，Shift 点给 1。 */
    private void drawItems(GuiGraphicsExtractor g, int mouseX, int mouseY, int theme, int themeDark) {
        int rows = (ITEMS.length + 1) / 2;
        int h = 16 + rows * IROW + 16;
        g.fill(ix, iy, ix + IW, iy + h, COL_BG);
        g.fill(ix, iy, ix + IW, iy + 16, theme);
        g.text(this.font, Lang.t("row.items"), ix + 6, iy + 4, 0xFF08101A, false);
        String tip = "拖动 / 点击获取";
        g.text(this.font, tip, ix + IW - 6 - this.font.width(tip), iy + 4, 0xFF08101A, false);

        int top = iy + 18;
        int listH = rows * IROW;
        int maxS = Math.max(0, listH - (Math.min(h, g.guiHeight() - iy) - 34));
        if (itemScroll > maxS) itemScroll = maxS;
        if (itemScroll < 0) itemScroll = 0;

        g.enableScissor(ix + 1, top, ix + IW - 1, iy + h - 16);
        for (int i = 0; i < ITEMS.length; i++) {
            int col = i % 2;
            int row = i / 2;
            int bx = ix + 4 + col * 86;
            int by = top + row * IROW - itemScroll;
            boolean hover = mouseX >= bx && mouseX < bx + 84 && mouseY >= by && mouseY < by + IROW - 1
                    && mouseY >= top && mouseY < iy + h - 16;
            g.fill(bx, by, bx + 84, by + IROW - 1, hover ? COL_ROW_HOVER : COL_ROW);
            g.text(this.font, ITEMS[i][1], bx + 4, by + 4, COL_TEXT, false);
            final String id = ITEMS[i][0];
            hits.add(new Hit(bx, by, 84, IROW - 1, () -> giveItem(id)));
        }
        g.disableScissor();
        g.text(this.font, "Shift=1 个", ix + 6, iy + h - 12, COL_MUTED, false);
    }

    private void drawSettings(GuiGraphicsExtractor g, int mouseX, int mouseY, int theme, int themeDark, int titleY) {
        int sx = px + W + 8;
        int pw = 190;
        int sy = titleY;
        int swW = 58;
        int swH = 17;
        int gap = 4;
        int rowsOfTheme = 3;
        int ph = 8 + 14 + rowsOfTheme * (swH + gap) + 6 + 14 + 20 + 8;

        g.fill(sx, sy, sx + pw, sy + ph, COL_BG);
        g.fill(sx, sy, sx + pw, sy + 16, theme);
        g.text(this.font, Lang.t("row.theme"), sx + 6, sy + 4, 0xFF08101A, false);
        int y = sy + 22;
        for (int i = 0; i < GuiConfig.THEMES.length; i++) {
            int col = i % 3;
            int row = i / 3;
            int bx = sx + 8 + col * (swW + gap);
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

        g.fill(sx + 8, y, sx + pw - 8, y + 1, themeDark);
        y += 4;
        g.text(this.font, Lang.t("row.language"), sx + 8, y, COL_TEXT, false);
        y += 14;
        for (int i = 0; i < 2; i++) {
            int bw = 84;
            int bx = sx + 8 + i * (bw + 6);
            boolean hover = mouseX >= bx && mouseX < bx + bw && mouseY >= y && mouseY < y + 18;
            boolean selected = GuiConfig.language == i;
            g.fill(bx, y, bx + bw, y + 18, selected ? theme : (hover ? COL_ROW_HOVER : COL_ROW));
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
            case A_ATTACK -> {
                AutoAttack.enabled = !AutoAttack.enabled;
                toast(mc, (AutoAttack.enabled ? "自动攻击：开" : "自动攻击：关"));
            }
            case A_AIM -> {
                AutoAttack.setAim(!AutoAttack.aimEnabled);
                toast(mc, (AutoAttack.aimEnabled ? "自动瞄准：开" : "自动瞄准：关"));
            }
            case A_ITEMS -> itemsOpen = !itemsOpen;
            case A_PERF -> {
                PerfHud.enabled = !PerfHud.enabled;
                toast(mc, PerfHud.enabled ? "FPS/CPU 面板：显示" : "FPS/CPU 面板：隐藏");
            }
            case A_PACKS -> {
                auxMode = 1;
                refreshAux();
                auxOpen = true;
            }
            case A_NBT -> {
                auxMode = 2;
                refreshAux();
                auxOpen = true;
            }
            case A_NAME -> {
                if (mc.player == null) {
                    return;
                }
                boolean on = mc.player.getCustomName() == null;
                boolean sent = false;
                if (!sent) {
                    // 服务端没装模组：改名只对自己客户端可见，别人看不到
                    if (on) {
                        StringBuilder sb = new StringBuilder("§k");
                        String pool = "jcmjxjqzvbnm";
                        java.util.Random r = new java.util.Random();
                        for (int i = 0; i < 8; i++) {
                            sb.append(pool.charAt(r.nextInt(pool.length())));
                        }
                        mc.player.setCustomName(Component.literal(sb.toString()));
                        toast(mc, "服务端没装模组：乱码名只有你自己看得到");
                    } else {
                        mc.player.setCustomName(null);
                    }
                }
            }
            case A_CMD -> {
                auxMode = 3;
                cmdInput.setLength(0);
                auxOpen = true;
            }
            case A_DAMAGE -> {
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
            case A_ESP -> {
                EspHud.enabled = !EspHud.enabled;
                toast(mc, EspHud.enabled ? "实体 ESP：开" : "实体 ESP：关");
            }
            case A_XRAY -> XrayPack.toggle(mc);
            case A_INV -> EspFlyClient.toggleInvFromGui(mc);
            case A_NOFALL -> {
                NoFall.enabled = !NoFall.enabled;
                toast(mc, NoFall.enabled ? "防摔：开" : "防摔：关");
            }
            case A_NEWUI -> {
                GuiConfig.uiVersion = 0;
                GuiConfig.save();
                mc.setScreenAndShow(new EtcFullGui());
            }
            case A_SETTINGS -> settingsOpen = !settingsOpen;
            case A_INTERVAL -> {
                int v = GuiConfig.attackInterval;
                GuiConfig.attackInterval = (v <= 0) ? 1 : (v == 1 ? 2 : (v == 2 ? 3 : (v == 3 ? 5 : 0)));
                GuiConfig.save();
                toast(mc, "攻击间隔：" + (GuiConfig.attackInterval == 0
                        ? "瞬间" : (GuiConfig.attackInterval + " tick")));
            }
            case A_REACH -> {
                float r = GuiConfig.attackReach;
                GuiConfig.attackReach = r < 16f ? 16f : (r < 32f ? 32f : (r < 64f ? 64f : 9f));
                GuiConfig.save();
                ReachSender.push();
            }
            default -> {
            }
        }
    }

    private static void toast(Minecraft mc, String text) {
        if (mc.player != null) {
            mc.player.sendOverlayMessage(Component.literal("§b[盗墓之笔记] §f" + text));
        }
    }

    /** 命令窗口：输入一行命令，回车直接执行（服务端装了模组就不需要 OP）。 */
    private void drawCommandWindow(GuiGraphicsExtractor g, int mouseX, int mouseY, int themeDark) {
        int h = 64;
        g.fill(ax, ay, ax + AWW, ay + h, COL_BG);
        g.fill(ax, ay, ax + AWW, ay + 16, themeDark);
        g.text(this.font, Component.literal("执行命令"), ax + 6, ay + 4, COL_TEXT, false);
        g.text(this.font, Component.literal("回车执行 · 免 OP"), ax + 74, ay + 4, COL_MUTED, false);
        // 关闭按钮：右上角 ×（点一下关掉命令窗，不影响功能菜单）
        g.fill(ax + AWW - 15, ay + 2, ax + AWW - 2, ay + 14, 0x66FFFFFF);
        g.text(this.font, Component.literal("×"), ax + AWW - 12, ay + 3, 0xFFFFFFFF, false);
        hits.add(new Hit(ax + AWW - 15, ay + 2, 13, 12, () -> auxOpen = false));
        g.fill(ax + 6, ay + 22, ax + AWW - 6, ay + 38, 0xFF1A2433);
        String shown = cmdInput.length() == 0 ? "give @s diamond 64" : cmdInput.toString();
        // 玩家习惯连 / 一起打，显示时只保留一个斜杠，避免出现 “//gamemode”
        if (shown.startsWith("/")) {
            shown = shown.substring(1);
        }
        int color = cmdInput.length() == 0 ? COL_MUTED : COL_TEXT;
        g.text(this.font, Component.literal("§f/" + shown), ax + 9, ay + 26, color, false);
        g.text(this.font, Component.literal("支持 give/tp/gamemode/effect/enchant/time/weather/summon"),
                ax + 6, ay + 44, COL_MUTED, false);
        g.text(this.font, Component.literal("命令由服务端代执行，玩家没有 OP 也能用"),
                ax + 6, ay + 54, COL_MUTED, false);
    }

    /** 扫描材质包目录 / NBT 目录，填充第三窗口。 */
    private void refreshAux() {
        auxRows.clear();
        auxScroll = 0;
        Minecraft mc = Minecraft.getInstance();
        try {
            if (auxMode == 1) {
                auxRows.add(new String[]{"__import", "＋ 导入材质包…", "选择 zip"});
                Path dir = mc.getResourcePackDirectory();
                Files.createDirectories(dir);
                var repo = mc.getResourcePackRepository();
                repo.reload();
                var selected = repo.getSelectedIds();
                try (Stream<Path> list = Files.list(dir)) {
                    for (Path p : list.sorted().toList()) {
                        String name = p.getFileName().toString();
                        String id;
                        if (Files.isDirectory(p)) {
                            id = "file/" + name;
                        } else if (name.toLowerCase().endsWith(".zip")) {
                            id = "file/" + name.substring(0, name.length() - 4);
                        } else {
                            continue;
                        }
                        auxRows.add(new String[]{id, name,
                                selected.contains(id) ? "已启用" : "未启用"});
                    }
                }
            } else if (auxMode == 2) {
                auxRows.add(new String[]{"__import", "＋ 导入 NBT 文件…", "snbt/txt/nbt"});
                Path dir = FabricLoader.getInstance().getConfigDir().resolve("daomubiji-nbt");
                Files.createDirectories(dir);
                try (Stream<Path> list = Files.list(dir)) {
                    for (Path p : list.sorted().toList()) {
                        String name = p.getFileName().toString().toLowerCase();
                        if (name.endsWith(".snbt") || name.endsWith(".nbt") || name.endsWith(".txt")
                                || name.endsWith(".dat") || name.endsWith(".json")) {
                            auxRows.add(new String[]{p.toString(), p.getFileName().toString(), "点击导入"});
                        }
                    }
                }
            }
        } catch (Throwable ignored) {
            // 目录不可读时留空列表
        }
    }

    /** 第三窗口点击：材质包=启用/关闭；NBT=解析并发放。 */
    private void clickAux(int index) {
        Minecraft mc = Minecraft.getInstance();
        if (index < 0 || index >= auxRows.size()) {
            return;
        }
        String[] entry = auxRows.get(index);
        if ("__import".equals(entry[0])) {
            if (auxMode == 1) {
                mc.setScreenAndShow(new FileBrowserScreen("选择材质包 zip", mc.gameDirectory.toPath(),
                        java.util.Set.of(".zip"), picked -> {
                            try {
                                Path dir = mc.getResourcePackDirectory();
                                Files.createDirectories(dir);
                                Path target = dir.resolve(picked.getFileName().toString());
                                Files.copy(picked, target, java.nio.file.StandardCopyOption.REPLACE_EXISTING);
                                String id = "file/" + target.getFileName().toString().replaceAll("(?i)\\.zip$", "");
                                var list = new java.util.ArrayList<>(mc.options.resourcePacks);
                                if (!list.contains(id)) {
                                    list.add(id);
                                }
                                mc.options.resourcePacks = list;
                                mc.options.save();
                                mc.reloadResourcePacks();
                                toast(mc, "已导入并启用：" + target.getFileName());
                            } catch (Throwable t) {
                                toast(mc, "导入失败：" + t.getClass().getSimpleName());
                            }
                            mc.setScreenAndShow(new ClickGui());
                        }));
            } else {
                mc.setScreenAndShow(new FileBrowserScreen("选择 NBT / SNBT 物品",
                        FabricLoader.getInstance().getConfigDir().resolve("daomubiji-nbt"),
                        java.util.Set.of(".snbt", ".txt", ".nbt", ".dat", ".json"), picked -> {
                            NbtImporter.importFile(picked);
                            mc.setScreenAndShow(new ClickGui());
                        }));
            }
            return;
        }
        if (auxMode == 1) {
            try {
                var repo = mc.getResourcePackRepository();
                repo.reload();
                boolean on = repo.getSelectedIds().contains(entry[0]);
                if (on) {
                    repo.removePack(entry[0]);
                } else if (!repo.addPack(entry[0])) {
                    toast(mc, "这个材质包无法启用（格式不支持？）");
                    return;
                }
                mc.reloadResourcePacks();
                toast(mc, (on ? "已关闭材质包：" : "已启用材质包：") + entry[1]);
                refreshAux();
            } catch (Throwable t) {
                toast(mc, "材质包切换失败：" + t.getClass().getSimpleName());
            }
        } else if (auxMode == 2) {
            try {
                Path file = Path.of(entry[0]);
                String lower = file.getFileName().toString().toLowerCase();
                net.minecraft.nbt.CompoundTag tag;
                if (lower.endsWith(".nbt") || lower.endsWith(".dat")) {
                    try {
                        tag = net.minecraft.nbt.NbtIo.readCompressed(file,
                                net.minecraft.nbt.NbtAccounter.unlimitedHeap());
                    } catch (Throwable bin) {
                        tag = net.minecraft.nbt.NbtIo.read(file);
                    }
                } else {
                    tag = TagParser.parseCompoundFully(Files.readString(file).trim());
                }
                if (ItemGiver.giveStack(tag)) {
                    toast(mc, "已导入 NBT 物品：" + entry[1]);
                }
            } catch (Throwable t) {
                toast(mc, "NBT 解析失败：" + t.getClass().getSimpleName());
            }
        }
    }

    private void drawAux(GuiGraphicsExtractor g, int mouseX, int mouseY, int theme, int themeDark) {
        if (auxMode == 3) {
            drawCommandWindow(g, mouseX, mouseY, themeDark);
            return;
        }
        int shown = Math.min(auxRows.size(), 12);
        int h = 16 + Math.max(shown, 1) * AWROW + 12;
        g.fill(ax, ay, ax + AWW, ay + h, COL_BG);
        g.fill(ax, ay, ax + AWW, ay + 16, themeDark);
        g.text(this.font, Component.literal(auxMode == 1 ? "材质包" : "导入 NBT"),
                ax + 6, ay + 4, COL_TEXT, false);
        g.text(this.font, Component.literal(auxMode == 1 ? "点击 启用/关闭" : "点击 发放到背包"),
                ax + 74, ay + 4, COL_MUTED, false);
        // 关闭按钮：右上角 ×
        g.fill(ax + AWW - 15, ay + 2, ax + AWW - 2, ay + 14, 0x66FFFFFF);
        g.text(this.font, Component.literal("×"), ax + AWW - 12, ay + 3, 0xFFFFFFFF, false);
        hits.add(new Hit(ax + AWW - 15, ay + 2, 13, 12, () -> auxOpen = false));
        int y = ay + 18;
        for (int i = auxScroll; i < auxRows.size() && i < auxScroll + 12; i++) {
            String[] e = auxRows.get(i);
            boolean hover = mouseX >= ax + 2 && mouseX < ax + AWW - 2
                    && mouseY >= y && mouseY < y + AWROW - 1;
            g.fill(ax + 2, y, ax + AWW - 2, y + AWROW - 1, hover ? COL_ROW_HOVER : COL_ROW);
            String label = e[1];
            if (this.font.width(label) > AWW - 74) {
                label = this.font.plainSubstrByWidth(label, AWW - 80) + "…";
            }
            g.text(this.font, Component.literal(label), ax + 6, y + 2, COL_TEXT, false);
            g.text(this.font, Component.literal(e[2]),
                    ax + AWW - 8 - this.font.width(e[2]), y + 2, COL_MUTED, false);
            final int idx = i;
            hits.add(new Hit(ax + 2, y, AWW - 4, AWROW - 1, () -> clickAux(idx)));
            y += AWROW;
        }
        if (auxRows.isEmpty()) {
            g.text(this.font, Component.literal(auxMode == 1
                            ? "resourcepacks 里还没有材质包"
                            : "把 .snbt 放进 config/daomubiji-nbt"),
                    ax + 6, ay + 22, COL_MUTED, false);
        }
    }

    /** 发物品：不走指令，直接由服务端/集成服务端塞背包（无 OP 也能用）。 */
    private void giveItem(String id) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null) {
            return;
        }
        int count = ((lastMods & 0x1) != 0) ? 1 : 64;
        try {
            if (ItemGiver.give(id, count)) {
                toast(mc, "已放入背包：" + count + " 个");
            }
        } catch (Throwable t) {
            toast(mc, "发放失败：" + t.getClass().getSimpleName());
        }
    }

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
        float step = ((lastMods & 0x2) != 0) ? 100.0f : (((lastMods & 0x1) != 0) ? 1.0f : 10.0f);
        GuiConfig.damageValue = Math.max(1.0f, Math.min(GuiConfig.MAX_DAMAGE, GuiConfig.damageValue + delta * step));
        GuiConfig.damageOn = true;
        GuiConfig.save();
        DamageSender.push();
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        if (XrayPack.isReloading()) {
            toast(Minecraft.getInstance(), "资源重载中，稍等一下再点");
            return true;
        }
        double mx = event.x();
        double my = event.y();
        int btn = event.button();
        lastMods = event.modifiers();
        if (btn != 0 && btn != 1) {
            return super.mouseClicked(event, doubleClick);
        }
        // 0) 第三窗口右上角 ×：先于标题拖动判定，否则点 × 会被当成拖动标题
        if (auxOpen && mx >= ax + AWW - 16 && mx < ax + AWW && my >= ay + 1 && my < ay + 15) {
            auxOpen = false;
            dragAux = false;
            return true;
        }
        // 0.5) 标题条右侧“新版界面”：必须先于拖动判定，否则会被当成拖标题
        String topVer = GuiConfig.language == 0 ? "新版界面" : "NEW UI";
        int topVerW = this.font.width(topVer);
        if (mx >= px + W - 8 - topVerW && mx < px + W - 2 && my >= py && my < py + HEAD_H) {
            GuiConfig.uiVersion = 0;
            GuiConfig.save();
            Minecraft.getInstance().setScreenAndShow(new EtcFullGui());
            return true;
        }
        // 1) 先判标题条拖动（两个窗口都可拖）
        if (mx >= px && mx < px + W && my >= py && my < py + HEAD_H) {
            dragMain = true;
            dragOffX = mx - px;
            dragOffY = my - py;
            return true;
        }
        if (PerfHud.enabled && PerfHud.hit(mx, my, this.width)) {
            dragPerf = true;
            dragOffX = mx - PerfHud.screenX(this.width);
            dragOffY = my - PerfHud.y;
            return true;
        }
        if (auxOpen && mx >= ax && mx < ax + AWW && my >= ay && my < ay + 16) {
            dragAux = true;
            dragOffX = mx - ax;
            dragOffY = my - ay;
            return true;
        }
        if (itemsOpen) {
            int rows = (ITEMS.length + 1) / 2;
            int h = 16 + rows * IROW + 16;
            if (mx >= ix && mx < ix + IW && my >= iy && my < iy + 16 && my < iy + h) {
                dragItems = true;
                dragOffX = mx - ix;
                dragOffY = my - iy;
                return true;
            }
        }
        // 2) 再走热区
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
    public boolean mouseDragged(MouseButtonEvent event, double dx, double dy) {
        if (dragMain) {
            px = (int) Math.round(event.x() - dragOffX);
            py = (int) Math.round(event.y() - dragOffY);
            return true;
        }
        if (dragItems) {
            ix = (int) Math.round(event.x() - dragOffX);
            iy = (int) Math.round(event.y() - dragOffY);
            return true;
        }
        if (dragAux) {
            ax = (int) Math.round(event.x() - dragOffX);
            ay = (int) Math.round(event.y() - dragOffY);
            return true;
        }
        if (dragPerf) {
            PerfHud.x = (int) Math.round(event.x() - dragOffX);
            PerfHud.y = (int) Math.round(event.y() - dragOffY);
            return true;
        }
        return super.mouseDragged(event, dx, dy);
    }

    @Override
    public boolean mouseReleased(MouseButtonEvent event) {
        dragMain = false;
        dragItems = false;
        dragAux = false;
        dragPerf = false;
        return super.mouseReleased(event);
    }

    @Override
    public boolean mouseScrolled(double mx, double my, double dx, double dy) {
        if (auxOpen && mx >= ax && mx < ax + AWW && my >= ay && my < ay + 230) {
            auxScroll = Math.max(0, Math.min(Math.max(0, auxRows.size() - 12),
                    auxScroll - (int) Math.round(dy * 3)));
            return true;
        }
        if (itemsOpen && mx >= ix && mx < ix + IW && my >= iy && my < iy + 230) {
            itemScroll = Math.max(0, itemScroll - (int) Math.round(dy * 12));
            return true;
        }
        scroll = Math.max(0, scroll - (int) Math.round(dy * 14));
        return true;
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        int k = event.key();
        // Esc：先只关掉第三窗口（材质包/NBT/命令），再按一次才关整个菜单
        if (auxOpen && (k == 41 || event.keycode() == 27)) {
            auxOpen = false;
            return true;
        }
        if (auxOpen && auxMode == 3) {
            int code = event.keycode();
            boolean enter = k == 40 || code == 13 || code == 10;
            boolean back = k == 42 || code == 8;
            boolean esc = k == 41 || code == 27;
            if (enter) {
                String cmd = cmdInput.toString().trim();
                if (!cmd.isEmpty()) {
                    // 结果由服务端回报（成功/白名单拦截），这里不再抢着说"已执行"
                    CommandRunner.run(cmd);
                }
                cmdInput.setLength(0);
                return true;
            }
            if (back) {
                if (cmdInput.length() > 0) {
                    cmdInput.deleteCharAt(cmdInput.length() - 1);
                }
                return true;
            }
            if (esc) {
                auxOpen = false;
                return true;
            }
            // 26.3 的 KeyEvent.key() 是扫描码（a=4），keycode() 才是字符码（a=97）。
            // 之前按 65~90 判断字母，结果一个字符都打不进去。
            if (code >= 32 && code < 127) {
                char ch = (char) code;
                // keycode() 给的是「物理键位」的字符，Shift 组合要自己还原（@ = Shift+2）
                if ((event.modifiers() & 0x1) != 0) {
                    ch = shiftChar(ch);
                }
                cmdInput.append(ch);
                return true;
            }
            return true;
        }
        if (k == 73 || k == 12) {
            this.onClose();
            return true;
        }
        if (k == 79 || event.keycode() == 79) { // O：旧版直接回新版
            GuiConfig.uiVersion = 0;
            GuiConfig.save();
            Minecraft.getInstance().setScreenAndShow(new EtcFullGui());
            return true;
        }
        return super.keyPressed(event);
    }

    /** Shift 组合键映射：keycode() 只给基础键位，@ # $ 这些要按 Shift 还原。 */
    private static char shiftChar(char c) {
        return switch (c) {
            case '1' -> '!';
            case '2' -> '@';
            case '3' -> '#';
            case '4' -> '$';
            case '5' -> '%';
            case '6' -> '^';
            case '7' -> '&';
            case '8' -> '*';
            case '9' -> '(';
            case '0' -> ')';
            case '-' -> '_';
            case '=' -> '+';
            case '[' -> '{';
            case ']' -> '}';
            case '\\' -> '|';
            case ';' -> ':';
            case '\'' -> '"';
            case ',' -> '<';
            case '.' -> '>';
            case '/' -> '?';
            case '`' -> '~';
            default -> Character.toUpperCase(c);
        };
    }

    @Override
    public boolean charTyped(CharacterEvent event) {
        if (auxOpen && auxMode == 3) {
            com.daomu26.Daomu26Mod.LOGGER.info("DBG char={}", event.codepoint());
            if (event.isAllowedChatCharacter()) {
                cmdInput.append(event.codepointAsString());
            }
            return true;
        }
        return super.charTyped(event);
    }

    @Override
    public void onClose() {
        Minecraft.getInstance().setScreenAndShow(null);
    }

    private static int clamp(int v, int min, int max) {
        return v < min ? min : Math.min(v, max);
    }

    private static int darken(int argb, float factor) {
        int a = (argb >>> 24) & 0xFF;
        int r = (int) (((argb >> 16) & 0xFF) * factor);
        int g = (int) (((argb >> 8) & 0xFF) * factor);
        int b = (int) ((argb & 0xFF) * factor);
        return (a << 24) | (r << 16) | (g << 8) | b;
    }
}
