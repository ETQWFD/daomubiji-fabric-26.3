package com.daomu26.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.CharacterEvent;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import com.daomu26.StructureQueryPayload;
import com.daomu26.StructureResponsePayload;
import com.daomu26.StructureActionPayload;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * 世界结构定位（v1.83）。
 *
 * <p>单人/局域网房主通过集成服务端真实调用
 * {@code ServerLevel.findNearestMapStructure}，不是根据名字假装一个坐标。
 * 选中结构后点“确认”，弹窗里再选择“直接传送”或“玻璃搭塔”。</p>
 *
 * <p>纯远程服没有世界种子，客户端无法凭空算出结构；界面会明确说明，
 * 不伪造坐标。</p>
 */
public final class StructureLocatorScreen extends Screen {
    private static final int PANEL = 0xF20B111B;
    private static final int CARD = 0xF2162130;
    private static final int HOVER = 0xF2253852;
    private static final int TEXT = 0xFFEAF2FF;
    private static final int MUTED = 0xFF8FA3B8;

    private record Entry(String id, String zh, String en) {
    }

    private static final Entry[] ENTRIES = {
            new Entry("minecraft:monument", "海底神殿", "Ocean Monument"),
            new Entry("minecraft:desert_pyramid", "沙漠神殿", "Desert Pyramid"),
            new Entry("minecraft:jungle_pyramid", "丛林神庙", "Jungle Temple"),
            new Entry("minecraft:mansion", "林地府邸", "Woodland Mansion"),
            new Entry("minecraft:stronghold", "要塞", "Stronghold"),
            new Entry("minecraft:swamp_hut", "女巫小屋", "Swamp Hut"),
            new Entry("minecraft:igloo", "雪屋", "Igloo"),
            new Entry("minecraft:village_plains", "平原村庄", "Plains Village"),
            new Entry("minecraft:village_desert", "沙漠村庄", "Desert Village"),
            new Entry("minecraft:village_savanna", "热带草原村庄", "Savanna Village"),
            new Entry("minecraft:village_snowy", "雪原村庄", "Snowy Village"),
            new Entry("minecraft:village_taiga", "针叶林村庄", "Taiga Village"),
            new Entry("minecraft:pillager_outpost", "掠夺者前哨站", "Pillager Outpost"),
            new Entry("minecraft:ancient_city", "远古城市", "Ancient City"),
            new Entry("minecraft:ruined_portal", "废弃传送门", "Ruined Portal"),
            new Entry("minecraft:shipwreck", "沉船", "Shipwreck"),
            new Entry("minecraft:ocean_ruin_cold", "寒带海底废墟", "Cold Ocean Ruin"),
            new Entry("minecraft:ocean_ruin_warm", "热带海底废墟", "Warm Ocean Ruin"),
            new Entry("minecraft:buried_treasure", "埋藏的宝藏", "Buried Treasure"),
            new Entry("minecraft:fortress", "下界要塞", "Nether Fortress"),
            new Entry("minecraft:bastion_remnant", "堡垒遗迹", "Bastion Remnant"),
            new Entry("minecraft:end_city", "末地城", "End City"),
            new Entry("minecraft:trail_ruins", "古迹废墟", "Trail Ruins"),
            new Entry("minecraft:trial_chambers", "试炼密室", "Trial Chambers"),
            new Entry("minecraft:mineshaft", "废弃矿井", "Mineshaft"),
            new Entry("minecraft:nether_fossil", "下界化石", "Nether Fossil"),
            new Entry("minecraft:shipwreck_beached", "搁浅沉船", "Beached Shipwreck")
    };

    private final List<Entry> filtered = new ArrayList<>();
    private int selected = 0;
    private int listScroll = 0;
    private String search = "";
    private boolean searchFocus = false;
    private boolean loading = false;
    private BlockPos found = null;
    private String status = "";
    private boolean actionOpen = false;
    private static StructureLocatorScreen activeScreen;
    private static int nextRequest = 1;
    private int requestId = -1;
    private int lastDimension = Integer.MIN_VALUE;

    public StructureLocatorScreen() {
        super(Component.literal("世界结构定位"));
        activeScreen = this;
        refreshFilter();
    }

    /** 服务端（装同款模组）异步返回最近结构后更新界面。 */
    public static void acceptRemote(int requestId, String structureId, boolean found, int x, int y, int z) {
        StructureLocatorScreen screen = activeScreen;
        if (screen == null || screen.requestId != requestId) return;
        screen.loading = false;
        if (found) {
            screen.found = new BlockPos(x, y, z);
            String name = structureId;
            if (screen.selected >= 0 && screen.selected < screen.filtered.size()) {
                Entry e = screen.filtered.get(screen.selected);
                name = GuiConfig.language == 0 ? e.zh : e.en;
            }
            StructureMarkers.add(structureId, name, screen.found, 0xFF6BF0FF);
            screen.status = "";
        } else {
            screen.found = null;
            screen.status = "服务器也没有找到这个结构（搜索半径 512）";
        }
    }

    private String tr(String zh, String en) {
        return GuiConfig.language == 0 ? zh : en;
    }

    private static int dimensionOf(String id) {
        if (id == null) return StructureCatalog.OVERWORLD;
        return switch (id) {
            case "minecraft:fortress", "minecraft:bastion_remnant", "minecraft:nether_fossil" ->
                    StructureCatalog.NETHER;
            case "minecraft:end_city" -> StructureCatalog.END;
            default -> StructureCatalog.OVERWORLD;
        };
    }

    private static int currentDimension() {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) return StructureCatalog.OVERWORLD;
        return StructureCatalog.dimensionOf(mc.level.dimension().identifier().toString());
    }

    private void refreshFilter() {
        filtered.clear();
        found = null;
        status = "";
        requestId = -1;
        int dim = currentDimension();
        lastDimension = dim;
        String q = search.trim().toLowerCase(Locale.ROOT);
        for (Entry e : ENTRIES) {
            if (dimensionOf(e.id) != dim) continue;
            if (q.isEmpty() || e.zh.contains(q) || e.en.toLowerCase(Locale.ROOT).contains(q)
                    || e.id.contains(q)) {
                filtered.add(e);
            }
        }
        if (selected >= filtered.size()) selected = Math.max(0, filtered.size() - 1);
        if (selected < 0) selected = 0;
        listScroll = Math.min(listScroll, Math.max(0, filtered.size() - 1));
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    @Override
    public void tick() {
        super.tick();
        // 玩家从主世界进下界/末地后，界面不关也要立刻换成对应维度的结构列表。
        if (currentDimension() != lastDimension) {
            refreshFilter();
            loading = false;
        }
    }

    private int panelW(int w) {
        return Math.min(410, w - 20);
    }

    private int panelH(int h) {
        return Math.min(230, h - 16);
    }

    private int panelX(int w) {
        return (w - panelW(w)) / 2;
    }

    private int panelY(int h) {
        return (h - panelH(h)) / 2;
    }

    private int listRows() {
        return Math.max(2, (panelH(Minecraft.getInstance().getWindow().getGuiScaledHeight()) - 126) / 18);
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float partialTick) {
        int w = g.guiWidth();
        int h = g.guiHeight();
        int theme = GuiConfig.themeColor();
        g.fill(0, 0, w, h, 0xAA000000);
        int pw = panelW(w);
        int ph = panelH(h);
        int px = panelX(w);
        int py = panelY(h);
        g.fill(px, py, px + pw, py + ph, PANEL);
        g.fill(px, py, px + pw, py + 2, theme);
        g.text(this.font, Component.literal(tr("世界结构定位", "Structure Locator")), px + 14, py + 9, TEXT, false);
        g.text(this.font, Component.literal(tr("真实读取世界结构 · 最近一个", "Real nearest structure · singleplayer host")),
                px + 14, py + 22, MUTED, false);

        // 搜索框
        int sx = px + 14;
        int sy = py + 36;
        int sw = pw - 28;
        g.fill(sx, sy, sx + sw, sy + 16, 0xFF101A26);
        g.fill(sx, sy, sx + 2, sy + 16, theme);
        String shown = search.isEmpty()
                ? tr("搜索结构（海底神殿 / 村庄 / 要塞…）", "Search structures…")
                : search + (searchFocus ? "_" : "");
        g.text(this.font, Component.literal(shown), sx + 7, sy + 4,
                search.isEmpty() ? 0xFF66788A : TEXT, false);

        int listX = px + 14;
        int listY = sy + 22;
        int listW = Math.min(166, pw - 190);
        int rowH = 18;
        int maxRows = listRows();
        int end = Math.min(filtered.size(), listScroll + maxRows);
        for (int i = listScroll; i < end; i++) {
            int y = listY + (i - listScroll) * rowH;
            boolean hover = mouseX >= listX && mouseX < listX + listW && mouseY >= y && mouseY < y + rowH - 1;
            g.fill(listX, y, listX + listW, y + rowH - 1,
                    i == selected ? theme : (hover ? HOVER : CARD));
            Entry e = filtered.get(i);
            String name = GuiConfig.language == 0 ? e.zh : e.en;
            g.text(this.font, Component.literal(name), listX + 7, y + 5,
                    i == selected ? 0xFF071018 : TEXT, false);
        }
        if (filtered.isEmpty()) {
            g.text(this.font, Component.literal(tr("没有匹配结构", "No matches")), listX + 8, listY + 6, MUTED, false);
        }
        if (!filtered.isEmpty()) {
            g.text(this.font, Component.literal((listScroll + 1) + "-" + end + " / " + filtered.size()),
                    listX, listY + maxRows * rowH + 3, MUTED, false);
        }

        // 右侧详情
        int dx = listX + listW + 8;
        int dw = px + pw - 14 - dx;
        int dy = listY;
        g.fill(dx, dy, dx + dw, dy + 84, CARD);
        if (selected >= 0 && selected < filtered.size()) {
            Entry e = filtered.get(selected);
            g.text(this.font, Component.literal(GuiConfig.language == 0 ? e.zh : e.en),
                    dx + 9, dy + 8, theme, false);
            g.text(this.font, Component.literal(e.id), dx + 9, dy + 22, MUTED, false);
            if (loading) {
                g.text(this.font, Component.literal(tr("正在查询最近结构…", "Searching nearest…")),
                        dx + 9, dy + 44, MUTED, false);
            } else if (found != null) {
                g.text(this.font, Component.literal(tr("最近坐标：", "Nearest: ") + found.getX() + " " + found.getY() + " " + found.getZ()),
                        dx + 9, dy + 42, TEXT, false);
                int dist = 0;
                if (Minecraft.getInstance().player != null) {
                    dist = (int) Math.sqrt(found.distSqr(Minecraft.getInstance().player.blockPosition()));
                }
                g.text(this.font, Component.literal(tr("距离约 ", "Distance ") + dist + tr(" 格", " blocks")),
                        dx + 9, dy + 57, MUTED, false);
            } else {
                g.text(this.font, Component.literal(status.isEmpty() ? tr("点“查询最近”开始定位", "Press FIND to locate") : status),
                        dx + 9, dy + 44, MUTED, false);
            }
        }

        // 操作按钮
        int by = py + ph - 26;
        int bw = 72;
        int bx = px + 14;
        button(g, bx, by, bw, 18, tr("查询最近", "FIND"), mouseX, mouseY, !loading);
        button(g, bx + bw + 5, by, 58, 18, tr("确认", "CONFIRM"), mouseX, mouseY, found != null);
        button(g, px + pw - 62, by, 48, 18, tr("返回", "BACK"), mouseX, mouseY, true);
        g.text(this.font, Component.literal(tr("←/→ 选择 · Enter 查询 · / 搜索", "Arrow keys · Enter · / search")),
                px + 14, by - 13, MUTED, false);

        if (actionOpen) {
            drawActionPopup(g, w, h, mouseX, mouseY, theme);
        }
    }

    private void drawActionPopup(GuiGraphicsExtractor g, int w, int h, int mouseX, int mouseY, int theme) {
        g.fill(0, 0, w, h, 0x99000000);
        int pw = Math.min(330, w - 24);
        int ph = 150;
        int px = (w - pw) / 2;
        int py = (h - ph) / 2;
        g.fill(px, py, px + pw, py + ph, 0xFF0E1823);
        g.fill(px, py, px + pw, py + 2, theme);
        g.text(this.font, Component.literal(tr("选择到达方式", "Choose arrival")), px + 14, py + 10, TEXT, false);
        g.text(this.font, Component.literal(tr("定位只给路线指引；传送会落在结构正上方", "Guide only, or teleport above the structure")),
                px + 14, py + 24, MUTED, false);
        String coords = found == null ? "" : found.getX() + " " + found.getY() + " " + found.getZ();
        g.text(this.font, Component.literal(coords), px + 14, py + 42, theme, false);
        int by = py + 66;
        button(g, px + 14, by, 94, 20, tr("定位指引", "GUIDE"), mouseX, mouseY, found != null);
        button(g, px + 112, by, 94, 20, tr("直接传送", "TELEPORT"), mouseX, mouseY, found != null);
        button(g, px + 210, by, 94, 20, tr("玻璃搭塔", "TOWER"), mouseX, mouseY, found != null);
        button(g, px + 14, py + 104, 58, 16, tr("取消", "Cancel"), mouseX, mouseY, true);
    }

    private void button(GuiGraphicsExtractor g, int x, int y, int w, int h, String label,
                        int mouseX, int mouseY, boolean enabled) {
        boolean hover = enabled && mouseX >= x && mouseX < x + w && mouseY >= y && mouseY < y + h;
        g.fill(x, y, x + w, y + h, enabled ? (hover ? HOVER : 0xFF101A26) : 0xFF151A20);
        g.text(this.font, Component.literal(label), x + (w - this.font.width(label)) / 2, y + 5,
                enabled ? TEXT : 0xFF5E6A78, false);
    }

    private void query() {
        if (selected < 0 || selected >= filtered.size() || loading) {
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null) {
            return;
        }
        Entry e = filtered.get(selected);
        loading = true;
        found = null;
        status = "";
        if (!mc.hasSingleplayerServer()) {
            if (ClientPlayNetworking.canSend(StructureQueryPayload.TYPE)) {
                requestId = nextRequest++;
                try {
                    ClientPlayNetworking.send(new StructureQueryPayload(requestId, e.id));
                    status = tr("已向服务器查询最近结构…（需服务端装同款模组）",
                            "Querying server (companion mod required)…");
                } catch (Throwable t) {
                    loading = false;
                    status = tr("发送查询失败", "Query failed");
                }
            } else {
                loading = false;
                status = tr("当前服务器未装同款模组；纯客户端无法读取世界种子，请用单人/房主模式或安装服务端包。",
                        "Server mod not installed; use singleplayer/host or install server jar.");
            }
            return;
        }
        LocalServerBridge.findNearestStructure(e.id, pos -> {
            loading = false;
            found = pos;
            if (pos != null) {
                StructureMarkers.add(e.id, GuiConfig.language == 0 ? e.zh : e.en, pos, 0xFF6BF0FF);
            }
            status = pos == null ? tr("附近没有找到这个结构（已扩大搜索范围）", "Not found nearby") : "";
        });
    }

    private void locate() {
        if (found == null) return;
        String name = selected >= 0 && selected < filtered.size()
                ? (GuiConfig.language == 0 ? filtered.get(selected).zh : filtered.get(selected).en)
                : "遗迹";
        StructureMarkers.add(selected >= 0 && selected < filtered.size() ? filtered.get(selected).id : "", name, found, 0xFF35D6FF);
        WaypointGuide.set(found, name);
        Minecraft.getInstance().setScreenAndShow(null);
    }

    private void apply(boolean glassTower) {
        if (found == null) {
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        if (!mc.hasSingleplayerServer()) {
            try {
                if (ClientPlayNetworking.canSend(StructureActionPayload.TYPE)) {
                    ClientPlayNetworking.send(new StructureActionPayload(found, glassTower));
                    if (mc.player != null) {
                        mc.player.sendOverlayMessage(Component.literal(
                                glassTower ? "§e已请求服务器搭塔传送（需 OP）" : "§e已请求服务器传送到结构正上方（需 OP）"));
                    }
                } else if (mc.player != null) {
                    mc.player.sendSystemMessage(Component.literal(
                            "§c当前服务器未装同款模组，不能传送；请用“定位指引”走过去。"));
                }
            } catch (Throwable ignored) {
            }
            mc.setScreenAndShow(null);
            return;
        }
        LocalServerBridge.applyStructureAction(found, glassTower);
        Minecraft.getInstance().setScreenAndShow(null);
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        if (event.button() != 1 && event.button() != 0) return super.mouseClicked(event, doubleClick);
        for (double[] p : ClickHelper.standardCandidates(event.x(), event.y())) {
            if (clickAt(p[0], p[1])) return true;
        }
        return super.mouseClicked(event, doubleClick);
    }

    /** 用一组坐标测试全部可点击区域；标准屏幕通常是第一组，异常环境会自动换物理像素坐标。 */
    private boolean clickAt(double ex, double ey) {
        Minecraft mc = Minecraft.getInstance();
        int w = mc.getWindow().getGuiScaledWidth();
        int h = mc.getWindow().getGuiScaledHeight();
        int pw = panelW(w);
        int ph = panelH(h);
        int px = panelX(w);
        int py = panelY(h);

        if (actionOpen) {
            int apw = Math.min(330, w - 24);
            int aph = 150;
            int apx = (w - apw) / 2;
            int apy = (h - aph) / 2;
            int by = apy + 66;
            if (ex >= apx + 14 && ex < apx + 108 && ey >= by && ey < by + 20) {
                locate();
                return true;
            }
            if (ex >= apx + 112 && ex < apx + 206 && ey >= by && ey < by + 20) {
                apply(false);
                return true;
            }
            if (ex >= apx + 210 && ex < apx + 304 && ey >= by && ey < by + 20) {
                apply(true);
                return true;
            }
            if (ex >= apx + 14 && ex < apx + 72 && ey >= apy + 104 && ey < apy + 120) {
                actionOpen = false;
                return true;
            }
            return true;
        }

        int sx = px + 14, sy = py + 36, sw = pw - 28;
        if (ex >= sx && ex < sx + sw && ey >= sy && ey < sy + 16) {
            searchFocus = true;
            return true;
        }
        searchFocus = false;
        int listX = px + 14;
        int listY = sy + 22;
        int listW = Math.min(166, pw - 190);
        int rowH = 18;
        int maxRows = listRows();
        int end = Math.min(filtered.size(), listScroll + maxRows);
        for (int i = listScroll; i < end; i++) {
            int y = listY + (i - listScroll) * rowH;
            if (ex >= listX && ex < listX + listW && ey >= y && ey < y + rowH - 1) {
                selected = i;
                found = null;
                status = "";
                return true;
            }
        }
        int by = py + ph - 26;
        int bw = 72;
        int bx = px + 14;
        if (ey >= by && ey < by + 18) {
            if (ex >= bx && ex < bx + bw) { query(); return true; }
            if (ex >= bx + bw + 5 && ex < bx + bw + 63) {
                if (found != null) actionOpen = true;
                return true;
            }
            if (ex >= px + pw - 62 && ex < px + pw - 14) {
                mc.setScreenAndShow(new EtcFullGui());
                return true;
            }
        }
        return false;
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        if (scrollY > 0) listScroll = Math.max(0, listScroll - 1);
        else if (scrollY < 0) listScroll = Math.min(Math.max(0, filtered.size() - 1), listScroll + 1);
        int rows = listRows();
        if (selected < listScroll) selected = listScroll;
        if (selected >= listScroll + rows) selected = Math.min(Math.max(0, filtered.size() - 1), listScroll + rows - 1);
        return true;
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        int k = event.key();
        int code = event.keycode();
        if (actionOpen) {
            if (k == 256 || code == 256 || k == 41 || code == 27) {
                actionOpen = false;
                return true;
            }
            if (k == 257 || code == 257 || k == 40 || code == 13 || code == 10) {
                apply(true);
                return true;
            }
            return true;
        }
        if (k == 256 || code == 256 || k == 41 || code == 27) {
            Minecraft.getInstance().setScreenAndShow(new EtcFullGui());
            return true;
        }
        if (k == 47 || code == 47) { // /
            searchFocus = true;
            return true;
        }
        if (searchFocus) {
            if (k == 42 || code == 8) {
                if (!search.isEmpty()) search = search.substring(0, search.length() - 1);
                refreshFilter();
                return true;
            }
            if (k == 257 || code == 257 || k == 40 || code == 13 || code == 10) {
                searchFocus = false;
                query();
                return true;
            }
            if (code >= 32 && code < 127) {
                search += (char) code;
                refreshFilter();
                return true;
            }
        }
        if (k == 263 || code == 263 || k == 265 || code == 265) {
            selected = Math.max(0, selected - 1);
            found = null;
            status = "";
            ensureVisible();
            return true;
        }
        if (k == 262 || code == 262 || k == 264 || code == 264) {
            selected = Math.min(Math.max(0, filtered.size() - 1), selected + 1);
            found = null;
            status = "";
            ensureVisible();
            return true;
        }
        if (k == 257 || code == 257 || k == 40 || code == 13 || code == 10) {
            query();
            return true;
        }
        return super.keyPressed(event);
    }

    private void ensureVisible() {
        int rows = listRows();
        if (selected < listScroll) listScroll = selected;
        if (selected >= listScroll + rows) listScroll = selected - rows + 1;
        listScroll = Math.max(0, Math.min(listScroll, Math.max(0, filtered.size() - rows)));
    }

    @Override
    public boolean charTyped(CharacterEvent event) {
        if (searchFocus) {
            char c = (char) event.codepoint();
            if (c >= 32 && c != 127) {
                search += c;
                return true;
            }
        }
        return super.charTyped(event);
    }

}
