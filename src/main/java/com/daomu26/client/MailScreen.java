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
 * 邮箱 / 消息中心（v1.83）。
 *
 * 不做联网收发，也不碰微软账号；只展示本客户端的版本公告、安装说明和反馈入口，
 * 解决旧版顶部“✉”点了只弹一个空 toast 的问题。
 */
public final class MailScreen extends Screen {
    private static final int PANEL = 0xF20B111B;
    private static final int CARD = 0xF2162130;
    private static final int HOVER = 0xF2253852;
    private static final int TEXT = 0xFFEAF2FF;
    private static final int MUTED = 0xFF8FA3B8;

    private static final class Message {
        final String title;
        final String body;
        Message(String title, String body) {
            this.title = title;
            this.body = body;
        }
    }

    private final List<Message> messages = new ArrayList<>();
    private int selected = 0;

    public MailScreen() {
        super(Component.literal("邮箱"));
        if (GuiConfig.language == 0) {
            messages.add(new Message("1.83.2 更新公告",
                    "矿透改为全地形玻璃 + 封闭矿石强制渲染，钻石/绿宝石无需空隙也能看见；"
                            + "修复点击偏移、结构库导入全链路、血量小人常红、大量箱子卡顿，并加入性能优化开关。"));
            messages.add(new Message("好友服无敌怎么开",
                    "单人存档直接按 N 就是真免疫。好友服要真免疫，房主需要装同版本服务端包；"
                            + "如果只装客户端，只能防摔，火/岩浆/爆炸仍由服务端结算。"));
            messages.add(new Message("音乐怎么用",
                    "把 WAV/AIFF/AU 放进 config/daomubiji-music，或在音乐界面点导入；"
                            + "支持播放/暂停、上一首/下一首。MP3/OGG 需要先转成 WAV。"));
            messages.add(new Message("反馈",
                    "遇到问题请带上：客户端版本、服务端有没有装同版本包、完整 latest.log。"
                            + "本消息中心不联网，不会上传你的账号或存档。"));
        } else {
            messages.add(new Message("1.83.2 release",
                    "X-ray now turns terrain into real glass and force-renders enclosed ores (diamond/emerald visible "
                            + "without gaps); fixed click offset, full structure import, red health body, chest lag, plus a performance toggle."));
            messages.add(new Message("Invincibility on a friend server",
                    "In singleplayer press N for real immunity. On a friend server the host must install the matching "
                            + "server jar. Client-only can prevent fall damage, but fire/lava/explosions are server-side."));
            messages.add(new Message("How to use music",
                    "Put WAV/AIFF/AU files in config/daomubiji-music, or press Import in the music screen. "
                            + "Play/pause and previous/next are supported. Convert MP3/OGG to WAV first."));
            messages.add(new Message("Feedback",
                    "Please include client version, whether the server has the matching jar, and full latest.log. "
                            + "This message center is offline and never uploads your account or world."));
        }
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
        int pw = Math.min(430, w - 32);
        int ph = Math.min(250, h - 28);
        int px = (w - pw) / 2;
        int py = (h - ph) / 2;
        g.fill(px, py, px + pw, py + ph, PANEL);
        g.fill(px, py, px + pw, py + 2, theme);
        g.text(this.font, Component.literal(t("邮箱 · 消息中心", "Mail · Messages")), px + 14, py + 10, TEXT, false);
        g.text(this.font, Component.literal(t("本地公告，不联网 / 不上传账号", "Local notices · offline / no upload")), px + 14, py + 23, MUTED, false);

        int listW = Math.min(150, pw - 190);
        int listY = py + 42;
        int rowH = 24;
        for (int i = 0; i < messages.size(); i++) {
            int y = listY + i * rowH;
            boolean hover = mouseX >= px + 10 && mouseX < px + 10 + listW && mouseY >= y && mouseY < y + rowH - 2;
            g.fill(px + 10, y, px + 10 + listW, y + rowH - 2,
                    i == selected ? theme : (hover ? HOVER : CARD));
            g.text(this.font, Component.literal(messages.get(i).title), px + 16, y + 7,
                    i == selected ? 0xFF071018 : TEXT, false);
        }

        int dx = px + 10 + listW + 10;
        int dw = pw - (dx - px) - 12;
        g.fill(dx, listY, dx + dw, py + ph - 36, CARD);
        Message m = messages.get(Math.max(0, Math.min(selected, messages.size() - 1)));
        g.text(this.font, Component.literal(m.title), dx + 10, listY + 10, theme, false);
        int ty = listY + 28;
        for (String line : wrap(m.body, dw - 20)) {
            if (ty > py + ph - 46) break;
            g.text(this.font, Component.literal(line), dx + 10, ty, TEXT, false);
            ty += 12;
        }

        int by = py + ph - 26;
        button(g, px + 12, by, 64, 18, t("返回", "BACK"), mouseX, mouseY);
        button(g, px + 82, by, 78, 18, t("关闭", "CLOSE"), mouseX, mouseY);
        g.text(this.font, Component.literal(t("←/→ 切换消息 · Esc 关闭", "←/→ messages · Esc close")), px + pw - 160, by + 5, MUTED, false);
    }

    private String t(String zh, String en) {
        return GuiConfig.language == 0 ? zh : en;
    }

    private List<String> wrap(String text, int maxWidth) {
        List<String> out = new ArrayList<>();
        StringBuilder line = new StringBuilder();
        for (int i = 0; i < text.length(); i++) {
            line.append(text.charAt(i));
            if (this.font.width(line.toString()) > maxWidth) {
                line.deleteCharAt(line.length() - 1);
                out.add(line.toString());
                line.setLength(0);
                line.append(text.charAt(i));
            }
        }
        if (line.length() > 0) out.add(line.toString());
        return out;
    }

    private void button(GuiGraphicsExtractor g, int x, int y, int w, int h, String label, int mouseX, int mouseY) {
        boolean hover = mouseX >= x && mouseX < x + w && mouseY >= y && mouseY < y + h;
        g.fill(x, y, x + w, y + h, hover ? HOVER : 0xFF101A26);
        g.text(this.font, Component.literal(label), x + (w - this.font.width(label)) / 2, y + 5, TEXT, false);
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        if (event.button() != 1 && event.button() != 0) return super.mouseClicked(event, doubleClick);
        Minecraft mc = Minecraft.getInstance();
        int w = mc.getWindow().getGuiScaledWidth();
        int h = mc.getWindow().getGuiScaledHeight();
        int pw = Math.min(430, w - 32);
        int ph = Math.min(250, h - 28);
        int px = (w - pw) / 2;
        int py = (h - ph) / 2;
        double ex = event.x();
        double ey = event.y();
        int listW = Math.min(150, pw - 190);
        int listY = py + 42;
        for (int i = 0; i < messages.size(); i++) {
            int y = listY + i * 24;
            if (ex >= px + 10 && ex < px + 10 + listW && ey >= y && ey < y + 22) {
                selected = i;
                return true;
            }
        }
        int by = py + ph - 26;
        if (ey >= by && ey < by + 18) {
            if (ex >= px + 12 && ex < px + 76) {
                Minecraft.getInstance().setScreenAndShow(new EtcFullGui());
                return true;
            }
            if (ex >= px + 82 && ex < px + 160) {
                Minecraft.getInstance().setScreenAndShow(null);
                return true;
            }
        }
        return super.mouseClicked(event, doubleClick);
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        int k = event.key();
        int code = event.keycode();
        if (k == 256 || code == 256 || k == 41 || code == 27) {
            Minecraft.getInstance().setScreenAndShow(new EtcFullGui());
            return true;
        }
        if (k == 263 || code == 263) {
            selected = Math.max(0, selected - 1);
            return true;
        }
        if (k == 262 || code == 262) {
            selected = Math.min(messages.size() - 1, selected + 1);
            return true;
        }
        return super.keyPressed(event);
    }
}
