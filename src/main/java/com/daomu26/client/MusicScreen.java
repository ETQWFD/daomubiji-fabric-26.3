package com.daomu26.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;

/** 本地音乐播放器界面（v1.83）：播放/暂停、上一首/下一首、音量、导入和曲目列表。 */
public final class MusicScreen extends Screen {
    private static final int PANEL = 0xF20B111B;
    private static final int CARD = 0xF2162130;
    private static final int HOVER = 0xF2253852;
    private static final int TEXT = 0xFFEAF2FF;
    private static final int MUTED = 0xFF8FA3B8;

    private final List<Path> tracks = new ArrayList<>();
    private final List<OnlineMusic.Track> online = new ArrayList<>();
    private int selected = 0;
    private int onlineSelected = 0;
    private boolean onlineMode = false;
    private boolean onlineLoading = false;
    private static long lastClickAt;
    private String onlineQuery = "";
    private boolean searchFocus = false;
    private String toast = "";
    private long toastUntil;

    public MusicScreen() {
        super(Component.literal("音乐"));
        refresh();
        // 用户主要抱怨“音乐听不了”：本地没歌时直接打开在线热门，不再默认停在空本地页。
        onlineMode = tracks.isEmpty();
        loadOnline("");
    }

    private void loadOnline(String q) {
        onlineLoading = true;
        online.clear();
        OnlineMusic.search(q, list -> {
            onlineLoading = false;
            online.clear();
            online.addAll(list);
            onlineSelected = 0;
            if (list.isEmpty()) {
                toast("在线曲库不可用：" + OnlineMusic.lastError());
            }
        });
    }

    private void refresh() {
        tracks.clear();
        tracks.addAll(MusicPlayer.tracks());
        if (selected >= tracks.size()) selected = Math.max(0, tracks.size() - 1);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float partialTick) {
        int w = g.guiWidth();
        int h = g.guiHeight();
        int theme = GuiConfig.themeColor();
        g.fill(0, 0, w, h, 0xAA000000);
        int pw = Math.min(400, w - 24);
        int ph = Math.min(232, h - 20);
        int px = (w - pw) / 2;
        int py = (h - ph) / 2;
        g.fill(px, py, px + pw, py + ph, PANEL);
        g.fill(px, py, px + pw, py + 2, theme);
        g.text(this.font, Component.literal(t("音乐播放器", "Music player")), px + 14, py + 10, TEXT, false);
        // 本地 / 在线切换
        int tabY = py + 22;
        g.fill(px + 14, tabY, px + 74, tabY + 16, onlineMode ? 0xFF101A26 : theme);
        g.text(this.font, Component.literal("本地"), px + 34, tabY + 4, onlineMode ? MUTED : 0xFF071018, false);
        g.fill(px + 78, tabY, px + 138, tabY + 16, onlineMode ? theme : 0xFF101A26);
        g.text(this.font, Component.literal("在线 API"), px + 88, tabY + 4, onlineMode ? 0xFF071018 : MUTED, false);

        String now = MusicPlayer.current().isEmpty() ? t("未播放", "Not playing") : MusicPlayer.current();
        String state = MusicPlayer.playing() ? t("播放中", "PLAYING")
                : (MusicPlayer.paused() ? t("已暂停", "PAUSED")
                : (!MusicPlayer.lastError().isBlank() ? MusicPlayer.lastError() : t("已停止", "STOPPED")));
        if (state.length() > 26) state = state.substring(0, 25) + "…";
        g.fill(px + 14, py + 40, px + pw - 14, py + 62, CARD);
        g.text(this.font, Component.literal(t("当前：", "Now: ") + now), px + 22, py + 45, theme, false);
        g.text(this.font, Component.literal(state), px + pw - 22 - this.font.width(state), py + 45, MUTED, false);

        int listY = py + 70;
        int rowH = 22;
        int maxRows = Math.max(1, (ph - 132) / rowH);
        if (onlineMode) {
            int sx = px + 14;
            int sy = py + 66;
            int sw = pw - 28;
            g.fill(sx, sy, sx + sw, sy + 18, 0xFF101A26);
            g.fill(sx, sy, sx + 2, sy + 18, theme);
            String shown = onlineQuery.isEmpty()
                    ? (onlineLoading ? "正在连接 Audius API…" : "搜索在线曲库（留空=热门）")
                    : onlineQuery + (searchFocus ? "_" : "");
            g.text(this.font, Component.literal(shown), sx + 7, sy + 5,
                    onlineQuery.isEmpty() ? 0xFF66788A : TEXT, false);
            listY = py + 86;
            maxRows = Math.max(1, (ph - 144) / rowH);
            if (online.isEmpty() && !onlineLoading) {
                String why = OnlineMusic.lastError().isBlank() ? "没有在线结果" : OnlineMusic.lastError();
                g.text(this.font, Component.literal("在线曲库：" + why), px + 18, listY + 8, MUTED, false);
            }
            int start = Math.max(0, Math.min(onlineSelected - 1, online.size() - maxRows));
            for (int i = 0; i < Math.min(online.size(), maxRows); i++) {
                int idx = start + i;
                if (idx >= online.size()) break;
                OnlineMusic.Track tr = online.get(idx);
                int y = listY + i * rowH;
                boolean hover = mouseX >= px + 14 && mouseX < px + pw - 14 && mouseY >= y && mouseY < y + rowH - 2;
                g.fill(px + 14, y, px + pw - 14, y + rowH - 2,
                        idx == onlineSelected ? 0xCC234A63 : (hover ? HOVER : CARD));
                String name = tr.title() + (tr.artist().isEmpty() ? "" : " · " + tr.artist());
                if (this.font.width(name) > pw - 74) name = this.font.plainSubstrByWidth(name, pw - 80) + "…";
                g.text(this.font, Component.literal((idx == onlineSelected ? "▶ " : "   ") + name), px + 22, y + 6, TEXT, false);
            }
        } else if (tracks.isEmpty()) {
            g.text(this.font, Component.literal(t("还没有曲目", "No tracks")), px + 18, listY + 8, MUTED, false);
            g.text(this.font, Component.literal(t("把 WAV/AIFF/AU 放进 config/daomubiji-music，或点导入", "Put WAV/AIFF/AU in config/daomubiji-music, or press Import")), px + 18, listY + 24, MUTED, false);
        }
        if (!onlineMode) for (int i = 0; i < Math.min(tracks.size(), maxRows); i++) {
            int y = listY + i * rowH;
            boolean hover = mouseX >= px + 14 && mouseX < px + pw - 14 && mouseY >= y && mouseY < y + rowH - 2;
            boolean current = tracks.get(i).getFileName().toString().equals(MusicPlayer.current());
            g.fill(px + 14, y, px + pw - 14, y + rowH - 2,
                    current ? 0xCC2A5D45 : (i == selected ? 0xCC234A63 : (hover ? HOVER : CARD)));
            String name = tracks.get(i).getFileName().toString();
            if (this.font.width(name) > pw - 80) {
                name = this.font.plainSubstrByWidth(name, pw - 86) + "…";
            }
            g.text(this.font, Component.literal((current ? "▶ " : "   ") + name), px + 22, y + 6, TEXT, false);
        }

        int by = py + ph - 32;
        int bw = Math.max(52, Math.min(72, (pw - 40) / 5));
        int bx = px + 14;
        button(g, bx, by, bw, 20, MusicPlayer.playing()
                ? (MusicPlayer.paused() ? t("继续", "RESUME") : t("停止", "STOP"))
                : t("播放", "PLAY"), mouseX, mouseY);
        button(g, bx + bw + 5, by, bw, 20, t("上一首", "PREV"), mouseX, mouseY);
        button(g, bx + (bw + 5) * 2, by, bw, 20, t("下一首", "NEXT"), mouseX, mouseY);
        button(g, bx + (bw + 5) * 3, by, bw, 20, t("导入", "IMPORT"), mouseX, mouseY);
        button(g, bx + (bw + 5) * 4, by, bw, 20, t("返回", "BACK"), mouseX, mouseY);

        if (toast.isEmpty() || System.currentTimeMillis() >= toastUntil) {
            String hint = t("空格播放/暂停 · O 在线 API · ↑↓选曲", "SPACE play/pause · O online API · ↑↓ select");
            g.text(this.font, Component.literal(hint), px + 16, py + ph - 48, 0xFF66788A, false);
        }
        if (!toast.isEmpty() && System.currentTimeMillis() < toastUntil) {
            int tw = this.font.width(toast);
            g.fill(px + (pw - tw) / 2 - 8, py + ph - 58, px + (pw + tw) / 2 + 8, py + ph - 40, 0xF2101010);
            g.text(this.font, Component.literal(toast), px + (pw - tw) / 2, py + ph - 54, theme, false);
        }
    }

    private String t(String zh, String en) {
        return GuiConfig.language == 0 ? zh : en;
    }

    private void button(GuiGraphicsExtractor g, int x, int y, int w, int h, String label, int mouseX, int mouseY) {
        boolean hover = mouseX >= x && mouseX < x + w && mouseY >= y && mouseY < y + h;
        g.fill(x, y, x + w, y + h, hover ? HOVER : 0xFF101A26);
        g.text(this.font, Component.literal(label), x + (w - this.font.width(label)) / 2, y + 6, TEXT, false);
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        if (event.button() != 1 && event.button() != 0) return super.mouseClicked(event, doubleClick);
        long now = System.currentTimeMillis();
        if (now - lastClickAt < 160) return true; // 26.3 同一次物理点击会派发两次，避免播放后立刻停止
        lastClickAt = now;
        for (double[] p : ClickHelper.standardCandidates(event.x(), event.y())) {
            if (clickAt(p[0], p[1])) return true;
        }
        return super.mouseClicked(event, doubleClick);
    }

    private boolean clickAt(double ex, double ey) {
        Minecraft mc = Minecraft.getInstance();
        int w = mc.getWindow().getGuiScaledWidth();
        int h = mc.getWindow().getGuiScaledHeight();
        int pw = Math.min(400, w - 24);
        int ph = Math.min(232, h - 20);
        int px = (w - pw) / 2;
        int py = (h - ph) / 2;
        int listY = py + 70;
        int rowH = 22;
        int maxRows = Math.max(1, (ph - 132) / rowH);
        if (onlineMode) {
            int onlineListY = py + 86;
            int onlineRows = Math.max(1, (ph - 144) / rowH);
            int start = Math.max(0, Math.min(onlineSelected - 1, online.size() - onlineRows));
            for (int i = 0; i < Math.min(online.size(), onlineRows); i++) {
                int idx = start + i;
                if (idx >= online.size()) break;
                int y = onlineListY + i * rowH;
                if (ex >= px + 14 && ex < px + pw - 14 && ey >= y && ey < y + rowH - 2) {
                    onlineSelected = idx;
                    return true;
                }
            }
        }
        if (!onlineMode) for (int i = 0; i < Math.min(tracks.size(), maxRows); i++) {
            int y = listY + i * rowH;
            if (ex >= px + 14 && ex < px + pw - 14 && ey >= y && ey < y + rowH - 2) {
                selected = i;
                if (MusicPlayer.play(tracks.get(i))) {
                    toast(t("正在播放：", "Playing: ") + tracks.get(i).getFileName());
                } else {
                    toast(t("无法播放：", "Cannot play: ") + tracks.get(i).getFileName());
                }
                return true;
            }
        }
        // 本地 / 在线 API 两个页签（之前只画了没有点击区，导致永远进不了在线曲库）
        int tabY = py + 22;
        if (ey >= tabY && ey < tabY + 16) {
            if (ex >= px + 14 && ex < px + 74) {
                onlineMode = false;
                searchFocus = false;
                return true;
            }
            if (ex >= px + 78 && ex < px + 138) {
                onlineMode = true;
                onlineQuery = "";
                onlineSelected = 0;
                loadOnline("");
                toast("正在连接 Audius 在线曲库…");
                return true;
            }
        }
        // 在线搜索框点击聚焦
        if (onlineMode && ey >= py + 66 && ey < py + 84
                && ex >= px + 14 && ex < px + pw - 14) {
            searchFocus = true;
            return true;
        }
        int by = py + ph - 32;
        int bw = Math.max(52, Math.min(72, (pw - 40) / 5));
        int bx = px + 14;
        if (ey >= by && ey < by + 20) {
            if (ex >= bx && ex < bx + bw) {
                if (MusicPlayer.currentUrl() != null && MusicPlayer.playing()) {
                    MusicPlayer.stop();
                    toast(t("已停止在线播放", "Stream stopped"));
                } else if (MusicPlayer.togglePause()) {
                    toast(MusicPlayer.playing() ? t("继续播放", "Resumed") : t("已暂停", "Paused"));
                } else if (onlineMode && !online.isEmpty()) {
                    OnlineMusic.Track tr = online.get(Math.min(onlineSelected, online.size() - 1));
                    toast(MusicPlayer.playUrl(tr.streamUrl(), tr.title(), tr.artist())
                            ? t("正在播放：", "Playing: ") + tr.title() : t("在线流不可用", "Stream unavailable"));
                } else if (MusicPlayer.toggleFolder()) {
                    toast(t("正在播放：", "Playing: ") + MusicPlayer.current());
                } else {
                    toast(t("没有可播放的曲目", "No playable track"));
                }
                return true;
            }
            if (ex >= bx + bw + 5 && ex < bx + (bw + 5) * 2) {
                if (onlineMode) {
                    if (online.isEmpty()) { toast("没有在线曲目"); return true; }
                    onlineSelected = (onlineSelected - 1 + online.size()) % online.size();
                    OnlineMusic.Track tr = online.get(onlineSelected);
                    toast(MusicPlayer.playUrl(tr.streamUrl(), tr.title(), tr.artist()) ? "上一首：" + tr.title() : "在线流不可用");
                } else {
                    toast(MusicPlayer.previous() ? t("上一首：", "Previous: ") + MusicPlayer.current() : t("没有曲目", "No tracks"));
                }
                return true;
            }
            if (ex >= bx + (bw + 5) * 2 && ex < bx + (bw + 5) * 3) {
                if (onlineMode) {
                    if (online.isEmpty()) { toast("没有在线曲目"); return true; }
                    onlineSelected = (onlineSelected + 1) % online.size();
                    OnlineMusic.Track tr = online.get(onlineSelected);
                    toast(MusicPlayer.playUrl(tr.streamUrl(), tr.title(), tr.artist()) ? "下一首：" + tr.title() : "在线流不可用");
                } else {
                    toast(MusicPlayer.next() ? t("下一首：", "Next: ") + MusicPlayer.current() : t("没有曲目", "No tracks"));
                }
                return true;
            }
            if (ex >= bx + (bw + 5) * 3 && ex < bx + (bw + 5) * 4) {
                if (onlineMode) {
                    loadOnline(onlineQuery);
                    toast("正在刷新在线曲库…");
                    return true;
                }
                mc.setScreenAndShow(new FileBrowserScreen("选择音频 WAV / AIFF / AU", MusicPlayer.folder(),
                        Set.of(".wav", ".aiff", ".aif", ".au"), picked -> {
                            if (MusicPlayer.importAndPlay(picked)) {
                                Minecraft.getInstance().setScreenAndShow(new MusicScreen());
                            } else {
                                toast(t("无法播放：仅支持 WAV/AIFF/AU", "Cannot play: WAV/AIFF/AU only"));
                            }
                        }));
                return true;
            }
            if (ex >= bx + (bw + 5) * 4 && ex < bx + (bw + 5) * 5) {
                mc.setScreenAndShow(new EtcFullGui());
                return true;
            }
        }
        return false;
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        int k = event.key();
        int code = event.keycode();
        if (k == 256 || code == 256 || k == 41 || code == 27) {
            Minecraft.getInstance().setScreenAndShow(new EtcFullGui());
            return true;
        }
        if (k == 32 || code == 32 || k == 57 || code == 57) { // 空格：播放/暂停
            if (MusicPlayer.currentUrl() != null && MusicPlayer.playing()) {
                MusicPlayer.stop();
                toast("已停止在线播放");
            } else if (MusicPlayer.togglePause()) {
                toast(MusicPlayer.playing() ? "继续播放" : "已暂停");
            } else if (onlineMode && !online.isEmpty()) {
                OnlineMusic.Track tr = online.get(Math.min(onlineSelected, online.size() - 1));
                toast(MusicPlayer.playUrl(tr.streamUrl(), tr.title(), tr.artist())
                        ? "正在播放：" + tr.title() : "在线流不可用");
            } else if (MusicPlayer.toggleFolder()) {
                toast("正在播放：" + MusicPlayer.current());
            } else {
                toast("没有可播放的曲目");
            }
            return true;
        }
        if (k == 79 || code == 79 || k == 24 || code == 24) { // O：在线 API
            onlineMode = true;
            onlineQuery = "";
            onlineSelected = 0;
            loadOnline("");
            toast("正在连接 Audius 在线曲库…");
            return true;
        }
        if (onlineMode && !online.isEmpty() && (k == 265 || code == 265 || k == 264 || code == 264)) {
            onlineSelected = (onlineSelected + (k == 264 || code == 264 ? 1 : -1) + online.size()) % online.size();
            return true;
        }
        if (onlineMode && searchFocus) {
            if (k == 259 || code == 259 || k == 42 || code == 8) {
                if (!onlineQuery.isEmpty()) onlineQuery = onlineQuery.substring(0, onlineQuery.length() - 1);
                return true;
            }
            if (k == 257 || code == 257 || k == 40 || code == 13 || code == 10) {
                searchFocus = false;
                loadOnline(onlineQuery);
                return true;
            }
        }
        return super.keyPressed(event);
    }

    @Override
    public boolean charTyped(net.minecraft.client.input.CharacterEvent event) {
        if (onlineMode && searchFocus) {
            char c = (char) event.codepoint();
            if (c >= 32 && c != 127) {
                onlineQuery += c;
                return true;
            }
        }
        return super.charTyped(event);
    }

    private void toast(String s) {
        toast = s;
        toastUntil = System.currentTimeMillis() + 2200L;
    }
}
