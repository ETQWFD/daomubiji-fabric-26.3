package com.daomu26.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.CharacterEvent;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.function.BooleanSupplier;

/**
 * ETCPYSDK 26.3 主界面（第一批）。
 *
 * 结构：顶部搜索/快捷按钮/图标/开始游戏/市场/更衣室 + 六类模块菜单。
 * 原则：能真实执行的模块才显示“开启/关闭”；没有客户端实现的模块会显示
 * “需服务端”或“未实现”，不做假开关。
 */
public final class EtcFullGui extends Screen {

    private static final int BG = 0xE60B0F16;
    private static final int PANEL = 0xD91A1E26;
    private static final int HEAD = 0xD9343944;
    private static final int ROW = 0xB312161D;
    private static final int ROW_HOVER = 0xE62A3A52;
    private static final int HOVER = 0xCC24364E;
    private static final int TEXT = 0xFFE9EEF5;
    private static final int MUTED = 0xFF8F9BA8;
    private static final int GREEN = 0xFF39E58C;
    private static final int RED = 0xFFFF6B7A;
    /** 主界面整体缩放：默认 0.72，留出黑边，不再铺满小窗口。 */
    private static float uiScale() {
        return Math.max(0.55f, Math.min(1.0f, GuiConfig.uiScale));
    }

    private static final int REAL = 0;
    private static final int SERVER = 1;
    private static final int TODO = 2;
    private static final int LOCAL = 3;
    private static final int ANY = 4;
    private static final int MIXED = 5;

    private enum Page { HOME, MODULES }

    private record Hit(int x, int y, int w, int h, Runnable action) {
    }

    private static final class Mod {
        final String zh;
        final String desc;
        final int cat;
        BooleanSupplier state;
        Runnable action;
        int status;

        Mod(String zh, String desc, int cat, BooleanSupplier state, Runnable action, int status) {
            this.zh = zh;
            this.desc = desc;
            this.cat = cat;
            this.state = state;
            this.action = action;
            this.status = status;
        }
    }

    private static final class Cat {
        final String icon;
        final String zh;
        final List<Mod> mods = new ArrayList<>();

        Cat(String icon, String zh) {
            this.icon = icon;
            this.zh = zh;
        }
    }

    private final List<Cat> cats = new ArrayList<>();
    private final List<Hit> hits = new ArrayList<>();
    private Page page = Page.HOME;
    private boolean pollMouseDown;
    private long lastMouseAction;
    private int activeCat = 0;
    private int moduleScroll = 0;
    private int selected = 0;
    private boolean searchFocus = false;
    private boolean settingsOpen = false;
    private int settingsTab = 0;
    private String search = "";
    private String toast = "";
    private long toastUntil;

    public EtcFullGui() {
        super(Component.literal("ETCPYSDK"));
        GuiConfig.load();
        build();
        bindClientModules();
    }

    private void build() {
        cats.add(new Cat("⚔", "战斗"));
        cats.add(new Cat("➤", "移动"));
        cats.add(new Cat("◉", "渲染"));
        cats.add(new Cat("☺", "玩家"));
        cats.add(new Cat("✦", "杂项"));
        cats.add(new Cat("◎", "世界"));

        // 战斗
        add(0, new Mod("杀灵光环", "锁定最近目标自动攻击", 0, null, null, REAL));
        add(0, new Mod("自动瞄准", "锁定最近目标头部", 0, null, null, REAL));
        add(0, new Mod("自动点击", "连续点击攻击键", 0, null, null, REAL));
        add(0, new Mod("碰撞箱", "扩大实体命中范围", 0, null, null, SERVER));
        add(0, new Mod("无限光环", "持续范围攻击", 0, null, null, REAL));
        add(0, new Mod("反击退", "受击时反推攻击者", 0, null, null, REAL));
        add(0, new Mod("重锤光环", "重锤范围攻击", 0, null, null, REAL));
        add(0, new Mod("环绕", "围绕目标旋转", 0, null, null, SERVER));
        add(0, new Mod("锁背", "锁定目标背后", 0, null, null, REAL));
        add(0, new Mod("刀刀暴击", "每次攻击强制暴击", 0, null, null, REAL));
        add(0, new Mod("Blink", "短距离瞬移", 0, null, null, REAL));

        // 移动
        add(1, new Mod("飞行", "开启后可直接飞行", 1, null, null, REAL));
        add(1, new Mod("移动速度", "进度条调玩家移速", 1, null, null, ANY));
        add(1, new Mod("空中跳跃", "空中可再次跳跃", 1, null, null, REAL));
        add(1, new Mod("移动跳跃", "跳跃保持水平速度", 1, null, null, REAL));
        add(1, new Mod("水上行走", "水面行走", 1, null, null, REAL));
        add(1, new Mod("无减速", "取消减速效果", 1, null, null, SERVER));
        add(1, new Mod("自动疾跑", "移动时自动疾跑", 1, null, null, REAL));
        add(1, new Mod("冲刺背包", "背包内保持冲刺", 1, null, null, REAL));
        add(1, new Mod("无摔伤", "取消坠落伤害", 1, null, null, REAL));
        add(1, new Mod("自动搭路", "脚下自动放方块", 1, null, null, REAL));
        add(1, new Mod("爬行者", "自动攀爬", 1, null, null, REAL));
        add(1, new Mod("穿墙", "穿过方块", 1, null, null, REAL));
        add(1, new Mod("范围破坏", "范围挖掘", 1, null, null, REAL));
        add(1, new Mod("自动挖矿", "自动寻找并挖掘", 1, null, null, REAL));
        add(1, new Mod("金苹果", "自动吃金苹果", 1, null, null, REAL));
        add(1, new Mod("箱子光环", "自动打开附近箱子", 1, null, null, SERVER));
        add(1, new Mod("一键取物", "取出容器全部物品", 1, null, null, SERVER));
        add(1, new Mod("远程商店", "远程打开商店", 1, null, null, SERVER));

        // 渲染
        add(2, new Mod("按键", "显示按键状态", 2, null, null, REAL));
        add(2, new Mod("挥手动画", "自定义挥手", 2, null, null, REAL));
        add(2, new Mod("大陀螺", "旋转视角动画", 2, null, null, REAL));
        add(2, new Mod("绘制ESP", "实体透视框", 2, null, null, REAL));
        add(2, new Mod("ESP显示动物", "村民/动物也画框（默认关）", 2, null, null, REAL));
        add(2, new Mod("人物线条", "绘制玩家连线", 2, null, null, REAL));
        add(2, new Mod("性能优化", "关云/粒子/阴影，优先帧率", 2, null, null, REAL));
        add(2, new Mod("夜视", "持续夜视，洞穴可见", 2, null, null, ANY));
        add(2, new Mod("延迟显示", "HUD 显示服务器延迟", 2, null, null, ANY));
        add(2, new Mod("小地图", "右上角俯视小地图", 2, null, null, REAL));
        add(2, new Mod("放大镜变焦", "按住缩放视角", 2, null, null, REAL));
        add(2, new Mod("拖尾", "实体移动轨迹", 2, null, null, REAL));
        add(2, new Mod("X-ray", "矿石透视", 2, null, null, REAL));
        add(2, new Mod("伤害粒子", "命中粒子效果", 2, null, null, REAL));
        add(2, new Mod("命中特效", "攻击命中特效", 2, null, null, REAL));
        add(2, new Mod("跳跃圈", "跳跃落点圈", 2, null, null, REAL));

        // 玩家
        add(3, new Mod("背包整理", "整理背包物品", 3, null, null, REAL));
        add(3, new Mod("游戏模式", "切换游戏模式", 3, null, null, SERVER));
        add(3, new Mod("无敌", "摔落/火/岩浆/攻击全免", 3, null, null, MIXED));
        add(3, new Mod("快速回血", "单人/服务端/OP/回血物品", 3, null, null, MIXED));
        add(3, new Mod("自动回血", "低血量自动使用回血物品", 3, null, null, ANY));
        add(3, new Mod("宝箱寻迹", "已加载箱子屏幕图标", 3, null, null, REAL));
        add(3, new Mod("玩家定位", "小地图与顶部玩家定位", 3, null, null, REAL));
        add(3, new Mod("玩家大小", "缩放身体与碰撞箱（单人真实）", 3, null, null, MIXED));
        add(3, new Mod("自动重生", "死亡界面自动重生", 3, null, null, ANY));
        add(3, new Mod("反假人", "忽略被遮挡的假玩家", 3, null, null, SERVER));
        add(3, new Mod("水面清晰", "水下清晰视野", 3, null, null, REAL));
        add(3, new Mod("岩浆清晰", "岩浆换成水的清晰贴图，仍是真岩浆", 3, null, null, REAL));
        add(3, new Mod("血量小人", "右下角身体受伤部位变色", 3, null, null, REAL));
        add(3, new Mod("运动相机", "平滑跟随视角", 3, null, null, REAL));
        add(3, new Mod("人物面板", "显示玩家信息", 3, null, null, REAL));
        add(3, new Mod("无受伤击退", "取消受击击退", 3, null, null, REAL));
        add(3, new Mod("暗镜保护", "低亮度保护", 3, null, null, REAL));
        add(3, new Mod("心跳", "低血量心跳 HUD", 3, null, null, REAL));

        // 杂项
        add(4, new Mod("HUD 编辑", "移动 HUD 元素", 4, null, null, REAL));
        add(4, new Mod("界面设置", "打开旧版设置", 4, null, null, REAL));
        add(4, new Mod("防截图", "阻止截图", 4, null, null, TODO));
        add(4, new Mod("移动检测", "检测异常移动", 4, null, null, REAL));
        add(4, new Mod("Cookie", "Cookie 管理", 4, null, null, TODO));
        add(4, new Mod("聊天增强", "聊天前缀与时间", 4, null, null, REAL));
        add(4, new Mod("语言", "中文 / English", 4, null, null, REAL));
        add(4, new Mod("水印", "左上角水印", 4, null, null, REAL));
        add(4, new Mod("ClickGUI 主题", "切换主题色", 4, null, null, REAL));
        add(4, new Mod("模块列表", "显示已启用模块", 4, null, null, REAL));
        add(4, new Mod("音乐播放器", "内置音乐播放", 4, null, null, REAL));

        // 世界
        add(5, new Mod("点击传送", "点击坐标传送", 5, null, null, REAL));
        add(5, new Mod("游戏时间", "修改世界时间", 5, null, null, SERVER));
        add(5, new Mod("显示坐标", "屏幕显示 XYZ", 5, null, null, REAL));
        add(5, new Mod("导入 NBT", "导入 NBT 物品到背包", 5, null, null, REAL));
        add(5, new Mod("结构导入", "导入 .nbt / .snbt / .mcstructure / .mbt 到结构库", 5, null, null, MIXED));
        add(5, new Mod("默认结构", "结构库：内置+自定义，可预览/放置", 5, null, null, ANY));
        add(5, new Mod("世界结构定位", "真实查询最近结构/玻璃塔", 5, null, null, LOCAL));
    }

    private void bindClientModules() {
        for (Cat c : cats) {
            for (Mod m : c.mods) {
                switch (m.zh) {
                    case "杀灵光环", "无限光环", "自动点击", "空中跳跃", "移动跳跃", "水上行走",
                         "自动疾跑", "冲刺背包", "爬行者", "穿墙", "自动挖矿", "金苹果",
                         "显示坐标", "人物面板", "水印", "模块列表", "按键", "移动检测",
                         "大陀螺", "挥手动画", "拖尾", "跳跃圈", "自动搭路", "防水效果",
                         "无受伤击退", "暗镜保护", "HUD 编辑", "聊天增强", "伤害粒子",
                         "命中特效", "放大镜变焦", "运动相机", "心跳", "锁背", "反击退",
                         "重锤光环", "点击传送", "性能优化", "防截图", "水面清晰", "岩浆清晰",
                         "血量小人" -> {
                        m.status = REAL;
                        m.state = () -> ClientModules.state(m.zh);
                        m.action = () -> ClientModules.toggle(m.zh);
                    }
                    case "自动瞄准" -> {
                        m.status = REAL;
                        m.state = () -> AutoAttack.aimEnabled;
                        m.action = () -> AutoAttack.setAim(!AutoAttack.aimEnabled);
                    }
                    case "刀刀暴击" -> {
                        m.status = REAL;
                        m.state = () -> GuiConfig.damageOn;
                        m.action = this::toggleCrit;
                    }
                    case "攻击伤害" -> {
                        m.status = MIXED;
                        m.state = () -> GuiConfig.damageOn;
                        m.action = this::cycleDamage;
                    }
                    case "攻击间隔" -> {
                        m.status = ANY;
                        m.state = null;
                        m.action = this::cycleInterval;
                    }
                    case "攻击距离" -> {
                        m.status = MIXED;
                        m.state = null;
                        m.action = this::cycleReach;
                    }
                    case "快速回血" -> {
                        m.status = MIXED;
                        m.state = null;
                        m.action = () -> HealSender.heal(Minecraft.getInstance());
                    }
                    case "自动回血" -> {
                        m.status = ANY;
                        m.state = () -> GuiConfig.autoHeal;
                        m.action = () -> ClientModules.toggle("自动回血");
                    }
                    case "宝箱寻迹" -> {
                        m.status = REAL;
                        m.state = () -> ClientModules.chestTracker;
                        m.action = () -> ClientModules.toggle("宝箱寻迹");
                    }
                    case "小地图" -> {
                        m.status = REAL;
                        m.state = () -> ClientModules.minimap;
                        m.action = () -> ClientModules.toggle("小地图");
                    }
                    case "玩家定位" -> {
                        m.status = REAL;
                        m.state = () -> ClientModules.playerLocator;
                        m.action = () -> ClientModules.toggle("玩家定位");
                    }
                    case "玩家大小" -> {
                        m.status = MIXED;
                        m.state = () -> Math.abs(GuiConfig.playerScale - 1.0f) > 0.01f;
                        m.action = this::cyclePlayerScale;
                    }
                    case "世界结构定位" -> {
                        m.status = ANY;
                        m.state = null;
                        m.action = () -> Minecraft.getInstance().setScreenAndShow(new StructureLocatorScreen());
                    }
                    case "飞行" -> {
                        m.status = REAL;
                        m.state = EspFlyClient::isFlyEnabled;
                        m.action = () -> EspFlyClient.toggleFlyFromGui(Minecraft.getInstance());
                    }
                    case "移动速度" -> {
                        m.status = ANY;
                        m.state = () -> GuiConfig.speedMultiplier > 1.01f;
                        m.action = () -> Minecraft.getInstance().setScreenAndShow(new SpeedScreen());
                    }
                    case "无敌" -> {
                        m.status = MIXED;
                        m.state = EspFlyClient::isInvEnabled;
                        m.action = () -> EspFlyClient.toggleInvFromGui(Minecraft.getInstance());
                    }
                    case "夜视" -> {
                        m.status = ANY;
                        m.state = () -> ClientModules.nightVision;
                        m.action = () -> ClientModules.toggle("夜视");
                    }
                    case "延迟显示" -> {
                        m.status = ANY;
                        m.state = () -> ClientModules.latencyHud;
                        m.action = () -> ClientModules.toggle("延迟显示");
                    }
                    case "自动重生" -> {
                        m.status = ANY;
                        m.state = () -> ClientModules.autoRespawn;
                        m.action = () -> ClientModules.toggle("自动重生");
                    }
                    case "默认结构" -> {
                        m.status = ANY;
                        m.state = null;
                        m.action = () -> {
                            Minecraft mc = Minecraft.getInstance();
                            mc.setScreenAndShow(new DefaultStructuresScreen());
                        };
                    }
                    case "无摔伤" -> {
                        m.status = REAL;
                        m.state = () -> NoFall.enabled;
                        m.action = () -> NoFall.enabled = !NoFall.enabled;
                    }
                    case "绘制ESP" -> {
                        m.status = REAL;
                        m.state = () -> EspHud.enabled;
                        m.action = () -> EspHud.enabled = !EspHud.enabled;
                    }
                    case "ESP显示动物" -> {
                        m.status = REAL;
                        m.state = () -> ClientModules.espPassive;
                        m.action = () -> ClientModules.toggle("ESP显示动物");
                    }
                    case "人物线条" -> {
                        m.status = REAL;
                        m.state = () -> EspHud.lines;
                        m.action = () -> {
                            EspHud.lines = !EspHud.lines;
                            if (EspHud.lines) EspHud.enabled = true;
                        };
                    }
                    case "X-ray" -> {
                        m.status = REAL;
                        m.state = XrayPack::active;
                        m.action = () -> XrayPack.toggle(Minecraft.getInstance());
                    }
                    case "背包整理", "Blink" -> {
                        m.status = REAL;
                        m.state = null;
                        m.action = () -> ClientModules.toggle(m.zh);
                    }
                    case "界面设置" -> {
                        m.status = REAL;
                        m.state = null;
                        m.action = () -> settingsOpen = true;
                    }
                    case "语言" -> {
                        m.status = REAL;
                        m.state = null;
                        m.action = this::toggleLanguage;
                    }
                    case "ClickGUI 主题" -> {
                        m.status = REAL;
                        m.state = null;
                        m.action = this::cycleTheme;
                    }
                    case "碰撞箱", "反假人", "无减速", "箱子光环" -> {
                        m.status = ANY;
                        m.state = () -> ClientModules.state(m.zh);
                        m.action = () -> ClientModules.toggle(m.zh);
                    }
                    case "环绕" -> {
                        m.status = MIXED;
                        m.state = () -> ClientModules.state(m.zh);
                        m.action = () -> ClientModules.toggle(m.zh);
                    }
                    case "游戏时间", "自杀光环", "游戏模式" -> {
                        m.status = MIXED;
                        m.state = m.zh.equals("游戏时间") ? () -> ClientModules.state(m.zh) : null;
                        m.action = () -> ClientModules.toggle(m.zh);
                    }
                    case "一键取物" -> {
                        m.status = ANY;
                        m.state = null;
                        m.action = () -> ClientModules.toggle(m.zh);
                    }
                    case "远程商店" -> {
                        m.status = SERVER;
                        m.state = null;
                        m.action = () -> notify("远程商店需要服务端插件；单人存档没有商店可开。");
                    }
                    case "导入 NBT" -> {
                        m.status = MIXED;
                        m.state = null;
                        m.action = NbtImporter::importItem;
                    }
                    case "结构导入" -> {
                        m.status = MIXED;
                        m.state = null;
                        // 不再直接弹系统文件框：先打开结构库，里面有“导入结构（游戏内）”
                        // 和“系统”两个入口，避免全屏时 AWT 弹窗被挡住、看起来像没反应。
                        m.action = () -> Minecraft.getInstance().setScreenAndShow(new DefaultStructuresScreen());
                    }
                    case "音乐播放器" -> {
                        m.status = REAL;
                        m.state = MusicPlayer::playing;
                        m.action = () -> Minecraft.getInstance().setScreenAndShow(new MusicScreen());
                    }
                    case "Cookie" -> {
                        m.status = TODO;
                        m.state = null;
                        m.action = null;
                    }
                    default -> {
                    }
                }
            }
        }
        // 去掉没有真实 action 的占位项，避免菜单里一堆“未实现”把可用功能埋掉。
        cats.forEach(c -> c.mods.removeIf(m -> m.action == null));
    }

    private void add(int cat, Mod mod) {
        cats.get(cat).mods.add(mod);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor g, int mouseX, int mouseY, float partialTick) {
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float partialTick) {
        hits.clear();
        int rw = g.guiWidth();
        int rh = g.guiHeight();
        // 关键修复：26.3 的 GuiGraphicsExtractor 不吃 pose().scale，旧版把整个界面
        // 仍画成满窗口，所以“界面大小 62%”看起来完全没变。这里改为真实缩小画布，
        // 字体不再被非整数缩放糊掉，面板才会真的变小。
        int w = Math.max(360, Math.round(rw * uiScale()));
        int h = Math.max(220, Math.round(rh * uiScale()));
        int ox = (rw - w) / 2;
        int oy = (rh - h) / 2;
        int theme = GuiConfig.themeColor();
        g.fill(0, 0, rw, rh, 0xEE000000);
        g.pose().pushMatrix();
        g.pose().translate(ox, oy);
        mouseX -= ox;
        mouseY -= oy;
        g.fill(0, 0, w, h, BG);
        if (settingsOpen) {
            g.fill(0, 0, w, h, 0xFF05090F);
            drawSettings(g, w, h, mouseX, mouseY, theme);
            drawToast(g, w, h, theme);
            g.pose().popMatrix();
            return;
        }
        drawTop(g, w, mouseX, mouseY, theme);
        if (page == Page.HOME) {
            drawHome(g, w, h, mouseX, mouseY, theme);
        } else {
            drawModules(g, w, h, mouseX, mouseY, theme);
        }
        if (!search.isEmpty()) {
            drawSearchResults(g, w, h, mouseX, mouseY, theme);
        }
        drawToast(g, w, h, theme);
        g.pose().popMatrix();
    }

    private String t(String zh, String en) {
        return GuiConfig.language == 0 ? zh : en;
    }

    private void drawTop(GuiGraphicsExtractor g, int w, int mouseX, int mouseY, int theme) {
        g.fill(0, 0, w, 36, 0xFF05090F);
        g.fill(0, 36, w, 37, theme);
        g.fill(10, 8, 28, 26, theme);
        g.text(this.font, Component.literal("E"), 15, 12, 0xFF071018, false);
        g.text(this.font, Component.literal(t("盗墓笔记", "DAOMU NOTES")), 34, 5, TEXT, false);
        g.text(this.font, Component.literal("26.3 · FABRIC"), 34, 19, MUTED, false);

        int closeX = w - 18;
        int settingsX = closeX - 18;
        int musicX = settingsX - 18;
        int mailX = musicX - 18;
        int flyX = mailX - 36;
        int healX = flyX - 36;
        int sx = 140;
        int searchW = Math.max(50, healX - sx - 8);

        g.fill(sx, 8, sx + searchW, 25, 0xCC101923);
        g.fill(sx, 8, sx + 2, 25, theme);
        String searchText = search.isEmpty() ? t("搜索功能…", "Search…") : search + (searchFocus ? "_" : "");
        g.text(this.font, Component.literal(searchText), sx + 6, 13,
                search.isEmpty() ? 0xFF66788A : TEXT, false);
        hits.add(new Hit(sx, 8, searchW, 18, () -> searchFocus = true));

        boolean healHover = mouseX >= healX && mouseX < healX + 32 && mouseY >= 8 && mouseY < 25;
        g.fill(healX, 8, healX + 32, 25, healHover ? 0xCC2A5D45 : 0xCC101923);
        g.text(this.font, Component.literal(t("回血", "HEAL")), healX + 4, 13, 0xFF7EF0C0, false);
        hits.add(new Hit(healX, 8, 32, 18, () -> HealSender.heal(Minecraft.getInstance())));

        boolean fly = EspFlyClient.isFlyEnabled();
        g.fill(flyX, 8, flyX + 32, 25, fly ? 0xCC1E4E5A : 0xCC101923);
        g.text(this.font, Component.literal(t("飞行", "FLY")), flyX + 4, 13,
                fly ? 0xFF7FE8FF : MUTED, false);
        hits.add(new Hit(flyX, 8, 32, 18, () -> EspFlyClient.toggleFlyFromGui(Minecraft.getInstance())));

        g.text(this.font, Component.literal("✉"), mailX, 11, 0xFFBFD4E8, false);
        hits.add(new Hit(mailX - 2, 7, 16, 20, () -> Minecraft.getInstance().setScreenAndShow(new MailScreen())));
        g.text(this.font, Component.literal("♪"), musicX, 11, 0xFFBFD4E8, false);
        hits.add(new Hit(musicX - 2, 7, 16, 20, () -> Minecraft.getInstance().setScreenAndShow(new MusicScreen())));
        g.text(this.font, Component.literal("⚙"), settingsX, 11, 0xFFBFD4E8, false);
        hits.add(new Hit(settingsX - 2, 7, 16, 20, () -> settingsOpen = true));
        g.text(this.font, Component.literal("✕"), closeX, 11, 0xFFFF9AA6, false);
        hits.add(new Hit(closeX - 2, 7, 16, 20, this::onClose));
    }

    private void drawHome(GuiGraphicsExtractor g, int w, int h, int mouseX, int mouseY, int theme) {
        int margin = 10;
        boolean compact = h < 310;
        int heroY = 40;
        int heroH = compact ? 30 : 40;
        g.fill(margin, heroY, w - margin, heroY + heroH, 0xEE0E1823);
        g.fill(margin, heroY, margin + 3, heroY + heroH, theme);
        g.text(this.font, Component.literal(t("盗墓笔记 26.3", "DAOMU NOTES 26.3")), margin + 11, heroY + 7, TEXT, false);
        String serverState = GuiConfig.language == 0 ? ServerProbe.label()
                : (ServerProbe.version == null ? "Client only" : "Server v" + ServerProbe.version);
        if (compact) {
            g.text(this.font, Component.literal(t("当前：", "Now: ") + serverState), margin + 11, heroY + 17, 0xFF7FE8FF, false);
        } else {
            g.text(this.font, Component.literal(t("结构 · 小地图 · 矿透 · 音乐", "Structures · Minimap · X-ray · Music")),
                    margin + 11, heroY + 20, MUTED, false);
            g.text(this.font, Component.literal(t("当前：", "Now: ") + serverState), margin + 11, heroY + 31, 0xFF7FE8FF, false);
        }

        int bw = compact ? 64 : 76;
        int bh = compact ? 20 : 22;
        int by = heroY + (compact ? 5 : 9);
        int bx = w - margin - bw;
        g.fill(bx, by, bx + bw, by + bh, 0xCC1B6B45);
        g.fill(bx, by, bx + bw, by + 2, 0xFF6BF0A5);
        String start = t("开始游戏", "PLAY");
        g.text(this.font, Component.literal(start), bx + (bw - this.font.width(start)) / 2, by + (bh - 8) / 2, 0xFFE9FFF2, false);
        hits.add(new Hit(bx, by, bw, bh, this::onClose));

        int sx = bx - bw - 6;
        g.fill(sx, by, sx + bw, by + bh, 0xCC163447);
        g.fill(sx, by, sx + bw, by + 2, 0xFF6BF0FF);
        String locate = t("遗迹寻迹", "STRUCTURE");
        g.text(this.font, Component.literal(locate), sx + (bw - this.font.width(locate)) / 2, by + (bh - 8) / 2, 0xFFBFEFFF, false);
        hits.add(new Hit(sx, by, bw, bh,
                () -> Minecraft.getInstance().setScreenAndShow(new StructureLocatorScreen())));

        int cols = w < 330 ? 2 : 3;
        int gap = 6;
        int gridY = heroY + heroH + 5;
        int cardH = compact ? 36 : 56;
        int rows = (cats.size() + cols - 1) / cols;
        int cardW = (w - margin * 2 - gap * (cols - 1)) / cols;
        for (int i = 0; i < cats.size(); i++) {
            int col = i % cols;
            int row = i / cols;
            int x = margin + col * (cardW + gap);
            int y = gridY + row * (cardH + gap);
            Cat c = cats.get(i);
            boolean hover = mouseX >= x && mouseX < x + cardW && mouseY >= y && mouseY < y + cardH;
            g.fill(x, y, x + cardW, y + cardH, hover ? 0xEE24364E : PANEL);
            g.fill(x, y, x + cardW, y + 2, theme);
            g.text(this.font, Component.literal(c.icon), x + 8, y + (compact ? 5 : 7), theme, false);
            g.text(this.font, Component.literal(Lang.category(c.zh)), x + 27, y + (compact ? 4 : 6), TEXT, false);
            g.text(this.font, Component.literal(c.mods.size() + t(" 项", " modules")), x + 27, y + (compact ? 16 : 18), MUTED, false);
            String hint = switch (c.zh) {
                case "战斗" -> t("光环 / 伤害 / 距离", "Aura / damage / reach");
                case "移动" -> t("飞行 / 速度 / 搭路", "Fly / speed / scaffold");
                case "渲染" -> t("ESP / 小地图 / 矿透", "ESP / minimap / X-ray");
                case "玩家" -> t("无敌 / 回血 / 定位", "Inv / heal / locator");
                case "杂项" -> t("音乐 / 主题 / HUD", "Music / theme / HUD");
                default -> t("结构 / 坐标 / 导入", "Structures / coords / import");
            };
            if (!compact) g.text(this.font, Component.literal(hint), x + 8, y + cardH - 13, 0xFF73879B, false);
            final int idx = i;
            hits.add(new Hit(x, y, cardW, cardH, () -> {
                activeCat = idx;
                moduleScroll = 0;
                selected = 0;
                page = Page.MODULES;
            }));
        }

        // 四个快捷入口：不再把音乐/结构库藏在底部小字里，也不用翻页找。
        int quickY = gridY + rows * (cardH + gap) + 3;
        int quickH = compact ? 30 : 42;
        int quickGap = 5;
        int quickW = (w - margin * 2 - quickGap * 3) / 4;
        String[] quickNames = {t("结构定位", "LOCATE"), t("结构库", "LIBRARY"),
                t("在线音乐", "MUSIC"), t("设置", "SETTINGS")};
        String[] quickIcons = {"⌖", "▤", "♫", "⚙"};
        Runnable[] quickActions = {
                () -> Minecraft.getInstance().setScreenAndShow(new StructureLocatorScreen()),
                () -> StructureImporter.openLibrary(),
                () -> Minecraft.getInstance().setScreenAndShow(new MusicScreen()),
                () -> settingsOpen = true
        };
        for (int i = 0; i < 4; i++) {
            int x = margin + i * (quickW + quickGap);
            boolean hover = mouseX >= x && mouseX < x + quickW && mouseY >= quickY && mouseY < quickY + quickH;
            g.fill(x, quickY, x + quickW, quickY + quickH, hover ? 0xEE24364E : 0xDD101923);
            g.fill(x, quickY, x + 2, quickY + quickH, i == 2 ? 0xFFB96BFF : theme);
            if (compact) {
                g.text(this.font, Component.literal(quickIcons[i] + " " + quickNames[i]), x + 6, quickY + 11, TEXT, false);
            } else {
                g.text(this.font, Component.literal(quickIcons[i]), x + 7, quickY + 7, MUTED, false);
                g.text(this.font, Component.literal(quickNames[i]), x + 7, quickY + 21, TEXT, false);
            }
            final Runnable action = quickActions[i];
            hits.add(new Hit(x, quickY, quickW, quickH, action));
        }

        // 最近结构：把已经扫到的村庄/遗迹直接列出来，点一下进定位界面。
        int recentY = quickY + quickH + 5;
        int footerY = h - 19;
        int recentH = footerY - 5 - recentY;
        if (recentH >= 38) {
            g.fill(margin, recentY, w - margin, recentY + recentH, 0xDD0B1119);
            g.fill(margin, recentY, w - margin, recentY + 1, 0x5535D6FF);
            g.text(this.font, Component.literal(t("最近结构", "NEARBY STRUCTURES")), margin + 8, recentY + 6, theme, false);
            String open = t("全部 ›", "ALL ›");
            g.text(this.font, Component.literal(open), w - margin - this.font.width(open) - 7, recentY + 6, MUTED, false);
            hits.add(new Hit(w - margin - 46, recentY + 2, 42, 14,
                    () -> Minecraft.getInstance().setScreenAndShow(new StructureLocatorScreen())));
            List<StructureMarkers.Mark> marks = StructureMarkers.list();
            marks.sort(java.util.Comparator.comparingDouble(m -> m.pos().distSqr(
                    Minecraft.getInstance().player == null ? BlockPos.ZERO : Minecraft.getInstance().player.blockPosition())));
            int rowCount = Math.min(4, Math.max(0, (recentH - 22) / 16));
            for (int i = 0; i < Math.min(rowCount, marks.size()); i++) {
                StructureMarkers.Mark m = marks.get(i);
                int y = recentY + 20 + i * 16;
                g.fill(margin + 8, y + 2, margin + 13, y + 7, m.color());
                g.text(this.font, Component.literal(m.name()), margin + 17, y, TEXT, false);
                String pos = m.pos().getX() + " " + m.pos().getZ();
                int dist = Minecraft.getInstance().player == null ? 0
                        : (int) Math.sqrt(m.pos().distSqr(Minecraft.getInstance().player.blockPosition()));
                String line = pos + "  " + dist + "m";
                g.text(this.font, Component.literal(line), w - margin - this.font.width(line) - 8, y, MUTED, false);
            }
            if (marks.isEmpty()) {
                g.text(this.font, Component.literal(t("还没有扫描到结构；打开小地图或点“结构定位”扫描当前维度。",
                                "No structures yet. Open the minimap or Locate to scan this dimension.")),
                        margin + 8, recentY + 29, MUTED, false);
            }
        }

        String[] labels = {t("音乐", "Music"), t("更衣室", "Wardrobe"), t("设置", "Settings"), t("邮箱", "Mail")};
        int fw = (w - margin * 2 - 3 * 5) / labels.length;
        for (int i = 0; i < labels.length; i++) {
            int x = margin + i * (fw + 5);
            boolean hover = mouseX >= x && mouseX < x + fw && mouseY >= footerY && mouseY < footerY + 15;
            g.fill(x, footerY, x + fw, footerY + 15, hover ? 0xCC24364E : 0xCC101923);
            g.text(this.font, Component.literal(labels[i]), x + (fw - this.font.width(labels[i])) / 2, footerY + 4, MUTED, false);
            final int idx = i;
            hits.add(new Hit(x, footerY, fw, 15, () -> {
                switch (idx) {
                    case 0 -> Minecraft.getInstance().setScreenAndShow(new MusicScreen());
                    case 1 -> Minecraft.getInstance().setScreenAndShow(new WardrobeScreen());
                    case 2 -> settingsOpen = true;
                    default -> Minecraft.getInstance().setScreenAndShow(new MailScreen());
                }
            }));
        }
    }

    private int moduleChipRows(int w) {
        return w >= 340 ? 1 : 2;
    }

    private int moduleGridTop(int w) {
        return 40 + 4 + moduleChipRows(w) * 21 + 5;
    }

    private int moduleCols(int w) {
        return w >= 360 ? 2 : 1;
    }

    private int moduleVisibleRows(int h, int w) {
        return Math.max(1, (h - moduleGridTop(w) - 48) / 24);
    }

    private void drawModules(GuiGraphicsExtractor g, int w, int h, int mouseX, int mouseY, int theme) {
        int margin = 10;
        int chipGap = 4;
        int chipRows = moduleChipRows(w);
        int chipCols = chipRows == 1 ? 6 : 3;
        int chipW = (w - margin * 2 - chipGap * (chipCols - 1)) / chipCols;
        int chipH = 18;
        activeCat = Math.max(0, Math.min(cats.size() - 1, activeCat));
        for (int i = 0; i < cats.size(); i++) {
            Cat c = cats.get(i);
            int col = i % chipCols;
            int row = i / chipCols;
            int x = margin + col * (chipW + chipGap);
            int y = 44 + row * (chipH + 3);
            boolean on = i == activeCat;
            boolean hover = mouseX >= x && mouseX < x + chipW && mouseY >= y && mouseY < y + chipH;
            g.fill(x, y, x + chipW, y + chipH, on ? theme : (hover ? 0xCC24364E : 0xCC101923));
            String label = c.icon + " " + Lang.category(c.zh);
            if (this.font.width(label) > chipW - 8) label = Lang.category(c.zh);
            g.text(this.font, Component.literal(label), x + (chipW - this.font.width(label)) / 2, y + 5,
                    on ? 0xFF071018 : TEXT, false);
            final int idx = i;
            hits.add(new Hit(x, y, chipW, chipH, () -> {
                activeCat = idx;
                moduleScroll = 0;
                selected = 0;
            }));
        }

        Cat c = cats.get(activeCat);
        int gridTop = moduleGridTop(w);
        int cols = moduleCols(w);
        int gap = 4;
        int rowH = 22;
        int rowGap = 2;
        int colW = (w - margin * 2 - gap * (cols - 1)) / cols;
        int visibleRows = moduleVisibleRows(h, w);
        int totalRows = (c.mods.size() + cols - 1) / cols;
        int maxScroll = Math.max(0, totalRows - visibleRows);
        moduleScroll = Math.max(0, Math.min(moduleScroll, maxScroll));
        selected = Math.max(0, Math.min(selected, c.mods.size() - 1));

        for (int row = moduleScroll; row < Math.min(totalRows, moduleScroll + visibleRows); row++) {
            for (int col = 0; col < cols; col++) {
                int idx = row * cols + col;
                if (idx >= c.mods.size()) continue;
                Mod m = c.mods.get(idx);
                int x = margin + col * (colW + gap);
                int y = gridTop + (row - moduleScroll) * (rowH + rowGap);
                boolean hover = mouseX >= x && mouseX < x + colW && mouseY >= y && mouseY < y + rowH;
                boolean on = m.state != null && m.state.getAsBoolean();
                g.fill(x, y, x + colW, y + rowH, on ? 0xEE163A2C : (hover ? ROW_HOVER : ROW));
                if (on) g.fill(x, y, x + 2, y + rowH, GREEN);
                if (idx == selected) {
                    g.fill(x, y, x + colW, y + 1, 0xCCFFFFFF);
                    g.fill(x, y + rowH - 1, x + colW, y + rowH, 0xCCFFFFFF);
                }
                String name = Lang.module(m.zh);
                g.text(this.font, Component.literal(name), x + 7, y + 7, on ? 0xFFE9FFF2 : TEXT, false);
                String status = statusText(m);
                int sw = this.font.width(status);
                g.text(this.font, Component.literal(status), x + colW - sw - 7, y + 7,
                        on ? 0xFF8FFFC8 : (m.status == TODO ? 0xFF7A6A6A : MUTED), false);
                final int target = idx;
                hits.add(new Hit(x, y, colW, rowH, () -> useModule(target)));
            }
        }

        // 滚动条：内容超出一屏才显示；没有“上一页/下一页”。
        if (maxScroll > 0) {
            int trackX = w - margin - 2;
            int trackTop = gridTop;
            int trackH = Math.max(20, h - 48 - trackTop);
            g.fill(trackX, trackTop, trackX + 2, trackTop + trackH, 0x5534475A);
            int thumbH = Math.max(12, trackH * visibleRows / Math.max(1, totalRows));
            int thumbY = trackTop + (trackH - thumbH) * moduleScroll / Math.max(1, maxScroll);
            g.fill(trackX, thumbY, trackX + 2, thumbY + thumbH, theme);
        }

        // 底部说明栏：只在选中项显示描述，列表本身保持一行一个功能，不再堆字。
        int infoY = h - 40;
        g.fill(margin, infoY, w - margin, infoY + 18, 0xDD0B1119);
        g.fill(margin, infoY, margin + 2, infoY + 18, theme);
        if (selected >= 0 && selected < c.mods.size()) {
            Mod m = c.mods.get(selected);
            String desc = GuiConfig.language == 0 ? m.desc : t("Client feature", "Client feature");
            String left = Lang.module(m.zh) + "  ";
            g.text(this.font, Component.literal(left), margin + 7, infoY + 5, theme, false);
            int lw = this.font.width(left);
            int maxDesc = w - margin * 2 - lw - 70;
            if (this.font.width(desc) > maxDesc) desc = this.font.plainSubstrByWidth(desc, Math.max(10, maxDesc)) + "…";
            g.text(this.font, Component.literal(desc), margin + 7 + lw, infoY + 5, MUTED, false);
            String st = statusText(m);
            g.text(this.font, Component.literal(st), w - margin - this.font.width(st) - 7, infoY + 5, MUTED, false);
        }

        int footerY = h - 19;
        footerButton(g, margin, footerY, 54, "首页", mouseX, mouseY, () -> page = Page.HOME);
        footerButton(g, margin + 58, footerY, 58, "旧版界面", mouseX, mouseY, this::switchToOldUi);
        footerButton(g, margin + 120, footerY, 46, "设置", mouseX, mouseY, () -> settingsOpen = true);
        String hint = t("共 " + c.mods.size() + " 项 · 滚轮浏览", c.mods.size() + " modules · SCROLL");
        g.text(this.font, Component.literal(hint), w - margin - this.font.width(hint), footerY + 4, MUTED, false);
    }

    private void footerButton(GuiGraphicsExtractor g, int x, int y, int bw, String label,
                              int mouseX, int mouseY, Runnable action) {
        boolean hover = mouseX >= x && mouseX < x + bw && mouseY >= y && mouseY < y + 15;
        g.fill(x, y, x + bw, y + 15, hover ? 0xCC24364E : 0xCC101923);
        g.text(this.font, Component.literal(label), x + (bw - this.font.width(label)) / 2, y + 4, MUTED, false);
        hits.add(new Hit(x, y, bw, 15, action));
    }

    private String statusText(Mod m) {
        boolean on = m.state != null && m.state.getAsBoolean();
        String yes = t("开启", "ON");
        String no = t("关闭", "OFF");
        return switch (m.zh) {
            case "攻击伤害" -> GuiConfig.damageOn ? (int) GuiConfig.damageValue + " HP" : no;
            case "攻击间隔" -> GuiConfig.attackInterval == 0 ? t("瞬间", "INSTANT") : GuiConfig.attackInterval + " tick";
            case "攻击距离" -> (int) GuiConfig.attackReach + t(" 格", " blocks");
            case "移动速度" -> String.format(java.util.Locale.ROOT, "%.1fx", GuiConfig.speedMultiplier);
            case "快速回血" -> t("点击使用", "PRESS");
            case "世界结构定位" -> t("单人/房主", "SP/HOST");
            case "音乐播放器" -> MusicPlayer.playing() ? t("播放中", "PLAYING") : (MusicPlayer.paused() ? t("暂停", "PAUSED") : no);
            case "界面设置" -> t("可配置", "CONFIG");
            case "语言" -> GuiConfig.language == 0 ? "中文" : "English";
            case "ClickGUI 主题" -> Lang.t(GuiConfig.THEME_KEYS[Math.max(0, Math.min(GuiConfig.THEME_KEYS.length - 1, GuiConfig.theme))]);
            default -> m.status == REAL ? (m.state == null ? t("可用", "READY") : (on ? yes : no))
                    : m.status == LOCAL ? (m.state == null ? t("单人可用", "SP") : (on ? t("单人开", "SP ON") : t("单人关", "SP OFF")))
                    : m.status == ANY ? (m.state == null ? t("全模式", "ALL") : (on ? t("全开", "ALL ON") : t("全关", "ALL OFF")))
                    : m.status == MIXED ? (m.state == null ? t("单人/OP", "SP/OP") : (on ? t("单人/OP 开", "SP/OP ON") : t("单人/OP 关", "SP/OP OFF")))
                    : (m.status == SERVER ? t("需服务端", "SERVER") : t("未实现", "TODO"));
        };
    }

    private void drawSearchResults(GuiGraphicsExtractor g, int w, int h, int mouseX, int mouseY, int theme) {
        int x = 10;
        int y = 43;
        int cw = w - 20;
        g.fill(x, y, x + cw, Math.min(h - 22, y + 128), 0xFA080D15);
        g.text(this.font, Component.literal(t("搜索结果：", "Results: ") + search), x + 9, y + 7, theme, false);
        int row = 0;
        for (int ci = 0; ci < cats.size(); ci++) {
            Cat c = cats.get(ci);
            for (Mod m : c.mods) {
                String name = Lang.module(m.zh);
                if (!name.toLowerCase(java.util.Locale.ROOT).contains(search.toLowerCase(java.util.Locale.ROOT))
                        && !m.zh.contains(search) && !m.desc.contains(search)) {
                    continue;
                }
                if (row >= 5) break;
                int ry = y + 22 + row * 19;
                g.text(this.font, Component.literal(Lang.category(c.zh) + " · " + name), x + 10, ry, TEXT, false);
                final int idx = ci;
                final int target = c.mods.indexOf(m);
                hits.add(new Hit(x, ry - 3, cw - 10, 18, () -> {
                    activeCat = idx;
                    selected = target;
                    moduleScroll = target / Math.max(1, moduleCols(Minecraft.getInstance().getWindow().getGuiScaledWidth()));
                    page = Page.MODULES;
                    search = "";
                    searchFocus = false;
                }));
                row++;
            }
            if (row >= 5) break;
        }
        if (row == 0) {
            g.text(this.font, Component.literal(t("没有匹配项", "No matches")), x + 10, y + 24, MUTED, false);
        }
    }

    private void drawSettings(GuiGraphicsExtractor g, int w, int h, int mouseX, int mouseY, int theme) {
        g.fill(0, 0, w, h, 0x88000000);
        int pw = Math.min(332, w - 22);
        int ph = Math.min(260, h - 16);
        int px = (w - pw) / 2;
        int py = (h - ph) / 2;
        g.fill(px, py, px + pw, py + ph, 0xFF0B111B);
        g.fill(px, py, px + pw, py + 2, theme);
        g.text(this.font, Component.literal(t("设置", "SETTINGS")), px + 14, py + 9, TEXT, false);
        g.text(this.font, Component.literal(t("主题 / 语言 / 战斗 / 玩家", "Theme / language / combat / player")),
                px + 14, py + 22, MUTED, false);

        String[] tabs = {t("外观", "LOOK"), t("战斗", "COMBAT"), t("玩家", "PLAYER")};
        for (int i = 0; i < tabs.length; i++) {
            int x = px + 14 + i * 62;
            int y = py + 34;
            boolean on = settingsTab == i;
            g.fill(x, y, x + 58, y + 16, on ? theme : 0xCC101923);
            g.text(this.font, Component.literal(tabs[i]), x + 10, y + 4, on ? 0xFF071018 : MUTED, false);
            final int idx = i;
            hits.add(new Hit(x, y, 58, 16, () -> settingsTab = idx));
        }

        int cx = px + 14;
        int cy = py + 58;
        if (settingsTab == 0) {
            g.text(this.font, Component.literal(t("主题色", "Accent")), cx, cy, MUTED, false);
            for (int i = 0; i < GuiConfig.THEMES.length; i++) {
                int col = i % 3;
                int row = i / 3;
                int x = cx + 4 + col * 40;
                int y = cy + 16 + row * 18;
                g.fill(x, y, x + 34, y + 13, GuiConfig.THEMES[i]);
                if (i == GuiConfig.theme) {
                    g.fill(x - 1, y - 1, x + 35, y, 0xFFFFFFFF);
                    g.fill(x - 1, y + 13, x + 35, y + 14, 0xFFFFFFFF);
                }
                final int idx = i;
                hits.add(new Hit(x, y, 34, 13, () -> {
                    GuiConfig.theme = idx;
                    GuiConfig.save();
                }));
            }
            g.text(this.font, Component.literal(t("语言", "Language")), cx + 144, cy, MUTED, false);
            smallButton(g, cx + 144, cy + 15, 62, 16, t("中文", "Chinese"), GuiConfig.language == 0, mouseX, mouseY,
                    () -> { GuiConfig.language = 0; GuiConfig.save(); });
            smallButton(g, cx + 210, cy + 15, 62, 16, "English", GuiConfig.language == 1, mouseX, mouseY,
                    () -> { GuiConfig.language = 1; GuiConfig.save(); });
            g.text(this.font, Component.literal(t("界面大小", "UI size") + "  " + Math.round(GuiConfig.uiScale * 100) + "%"),
                    cx, cy + 82, TEXT, false);
            smallButton(g, cx + 144, cy + 76, 28, 16, "-", false, mouseX, mouseY, () -> cycleUiScale(-0.05f));
            smallButton(g, cx + 176, cy + 76, 28, 16, "+", false, mouseX, mouseY, () -> cycleUiScale(0.05f));
            smallButton(g, cx + 208, cy + 76, 56, 16, t("默认", "RESET"), false, mouseX, mouseY,
                    () -> { GuiConfig.uiScale = 0.62f; GuiConfig.save(); });
            g.text(this.font, Component.literal(t("移动速度", "Move speed") + "  " + String.format(java.util.Locale.ROOT, "%.1fx", GuiConfig.speedMultiplier)),
                    cx, cy + 106, TEXT, false);
            smallButton(g, cx + 144, cy + 100, 28, 16, "-", false, mouseX, mouseY, () -> cycleSpeed(-0.1f));
            smallButton(g, cx + 176, cy + 100, 28, 16, "+", false, mouseX, mouseY, () -> cycleSpeed(0.1f));
            smallButton(g, cx + 208, cy + 100, 56, 16, t("滑条", "SLIDER"), false, mouseX, mouseY,
                    () -> Minecraft.getInstance().setScreenAndShow(new SpeedScreen()));
            g.text(this.font, Component.literal(t("跳跃高度", "Jump height") + "  "
                    + String.format(java.util.Locale.ROOT, "%.0fx", GuiConfig.jumpMultiplier)),
                    cx, cy + 130, TEXT, false);
            smallButton(g, cx + 144, cy + 124, 28, 16, "-", false, mouseX, mouseY, () -> cycleJump(-1f));
            smallButton(g, cx + 176, cy + 124, 28, 16, "+", false, mouseX, mouseY, () -> cycleJump(1f));
            smallButton(g, cx + 208, cy + 124, 56, 16, t("滑条", "SLIDER"), false, mouseX, mouseY,
                    () -> Minecraft.getInstance().setScreenAndShow(new SpeedScreen()));
            g.text(this.font, Component.literal(t("界面版本", "UI version")), cx, cy + 154, MUTED, false);
            smallButton(g, cx + 144, cy + 148, 28, 16, t("旧版", "OLD"), GuiConfig.uiVersion == 1, mouseX, mouseY,
                    this::switchToOldUi);
            smallButton(g, cx + 176, cy + 148, 28, 16, t("新版", "NEW"), GuiConfig.uiVersion == 0, mouseX, mouseY,
                    this::switchToNewUi);
        } else if (settingsTab == 1) {
            settingRow(g, cx, cy, pw - 28, t("攻击伤害", "Attack damage"),
                    GuiConfig.damageOn ? (int) GuiConfig.damageValue + " HP" : t("关闭", "OFF"),
                    mouseX, mouseY, this::cycleDamage);
            settingRow(g, cx, cy + 24, pw - 28, t("攻击间隔", "Attack delay"),
                    GuiConfig.attackInterval == 0 ? t("瞬间", "INSTANT") : GuiConfig.attackInterval + " tick",
                    mouseX, mouseY, this::cycleInterval);
            settingRow(g, cx, cy + 48, pw - 28, t("攻击距离", "Attack reach"),
                    (int) GuiConfig.attackReach + t(" 格", " blocks"), mouseX, mouseY, this::cycleReach);
            settingRow(g, cx, cy + 72, pw - 28, t("自动攻击", "Auto attack"),
                    AutoAttack.enabled ? t("开", "ON") : t("关", "OFF"), mouseX, mouseY,
                    () -> AutoAttack.enabled = !AutoAttack.enabled);
            settingRow(g, cx, cy + 96, pw - 28, t("自动瞄准", "Auto aim"),
                    AutoAttack.aimEnabled ? t("开", "ON") : t("关", "OFF"), mouseX, mouseY,
                    () -> AutoAttack.setAim(!AutoAttack.aimEnabled));
        } else {
            settingRow(g, cx, cy, pw - 28, t("快速回血", "Quick heal"), t("点击", "PRESS"), mouseX, mouseY,
                    () -> HealSender.heal(Minecraft.getInstance()));
            settingRow(g, cx, cy + 17, pw - 28, t("自动回血", "Auto heal"),
                    GuiConfig.autoHeal ? t("开", "ON") : t("关", "OFF"), mouseX, mouseY,
                    () -> ClientModules.toggle("自动回血"));
            settingRow(g, cx, cy + 34, pw - 28, t("无敌", "Invincibility"),
                    EspFlyClient.isInvEnabled() ? t("开", "ON") : t("关", "OFF"), mouseX, mouseY,
                    () -> EspFlyClient.toggleInvFromGui(Minecraft.getInstance()));
            settingRow(g, cx, cy + 51, pw - 28, t("小地图", "Minimap"),
                    ClientModules.minimap ? t("开", "ON") : t("关", "OFF"), mouseX, mouseY,
                    () -> ClientModules.toggle("小地图"));
            settingRow(g, cx, cy + 68, pw - 28, t("宝箱寻迹", "Chest tracker"),
                    ClientModules.chestTracker ? t("开", "ON") : t("关", "OFF"), mouseX, mouseY,
                    () -> ClientModules.toggle("宝箱寻迹"));
            settingRow(g, cx, cy + 85, pw - 28, t("玩家定位", "Player locator"),
                    ClientModules.playerLocator ? t("开", "ON") : t("关", "OFF"), mouseX, mouseY,
                    () -> ClientModules.toggle("玩家定位"));
            settingRow(g, cx, cy + 102, pw - 28, t("水面清晰", "Clear water"),
                    ClientModules.waterVision ? t("开", "ON") : t("关", "OFF"), mouseX, mouseY,
                    () -> ClientModules.toggle("水面清晰"));
            settingRow(g, cx, cy + 119, pw - 28, t("岩浆清晰", "Clear lava"),
                    LavaClearPack.active() ? t("开", "ON") : t("关", "OFF"), mouseX, mouseY,
                    () -> ClientModules.toggle("岩浆清晰"));
            settingRow(g, cx, cy + 136, pw - 28, t("血量小人", "Body health"),
                    ClientModules.healthBody ? t("开", "ON") : t("关", "OFF"), mouseX, mouseY,
                    () -> ClientModules.toggle("血量小人"));
        }

        int by = py + ph - 24;
        String close = t("关闭", "CLOSE");
        g.fill(px + pw - 76, by, px + pw - 14, by + 17, 0xCC1B6B45);
        g.text(this.font, Component.literal(close), px + pw - 46 - this.font.width(close) / 2, by + 5, 0xFFE9FFF2, false);
        hits.add(new Hit(px + pw - 76, by, 62, 17, () -> settingsOpen = false));
        // 旧版入口已经在「界面版本」行，底部不再重复，避免和关闭按钮重叠。
    }

    private void settingRow(GuiGraphicsExtractor g, int x, int y, int w, String label, String value,
                            int mouseX, int mouseY, Runnable action) {
        boolean hover = mouseX >= x && mouseX < x + w && mouseY >= y && mouseY < y + 20;
        g.fill(x, y, x + w, y + 20, hover ? ROW_HOVER : ROW);
        g.text(this.font, Component.literal(label), x + 8, y + 6, TEXT, false);
        int vw = this.font.width(value);
        g.text(this.font, Component.literal(value), x + w - vw - 8, y + 6, MUTED, false);
        hits.add(new Hit(x, y, w, 20, action));
    }

    private void cycleUiScale(float delta) {
        GuiConfig.uiScale = Math.max(0.55f, Math.min(1.0f, Math.round((GuiConfig.uiScale + delta) * 100f) / 100f));
        GuiConfig.save();
    }

    private void cycleSpeed(float delta) {
        GuiConfig.speedMultiplier = Math.max(0.5f, Math.min(GuiConfig.MAX_MOVE_MULT,
                Math.round((GuiConfig.speedMultiplier + delta) * 10f) / 10f));
        GuiConfig.save();
        ClientModules.applySpeed(Minecraft.getInstance().player);
        ReachSender.push();
        BodySender.push();
    }

    private void cycleJump(float delta) {
        GuiConfig.jumpMultiplier = Math.max(1.0f, Math.min(GuiConfig.MAX_MOVE_MULT,
                Math.round(GuiConfig.jumpMultiplier + delta)));
        GuiConfig.save();
        ClientModules.applySpeed(Minecraft.getInstance().player);
        BodySender.push();
    }

    private void cyclePlayerScale() {
        float[] values = {0.5f, 0.75f, 1.0f, 1.25f, 1.5f, 2.0f, 3.0f};
        int idx = 0;
        for (int i = 0; i < values.length; i++) {
            if (GuiConfig.playerScale >= values[i] - 0.01f) idx = i;
        }
        GuiConfig.playerScale = values[(idx + 1) % values.length];
        GuiConfig.save();
        LocalServerBridge.apply();
        BodySender.push();
        notify("玩家大小：" + String.format(java.util.Locale.ROOT, "%.2fx", GuiConfig.playerScale));
    }

    private void smallButton(GuiGraphicsExtractor g, int x, int y, int w, int h, String label, boolean on,
                             int mouseX, int mouseY, Runnable action) {
        boolean hover = mouseX >= x && mouseX < x + w && mouseY >= y && mouseY < y + h;
        g.fill(x, y, x + w, y + h, on ? GuiConfig.themeColor() : (hover ? HOVER : 0xCC101923));
        g.text(this.font, Component.literal(label), x + (w - this.font.width(label)) / 2, y + 5,
                on ? 0xFF071018 : TEXT, false);
        hits.add(new Hit(x, y, w, h, action));
    }

    private void switchToNewUi() {
        GuiConfig.uiVersion = 0;
        GuiConfig.save();
        settingsOpen = false;
    }

    private void switchToOldUi() {
        GuiConfig.uiVersion = 1;
        GuiConfig.save();
        Minecraft.getInstance().setScreenAndShow(new ClickGui());
    }

    private void useModule(int index) {
        Cat c = cats.get(activeCat);
        if (index < 0 || index >= c.mods.size()) return;
        Mod m = c.mods.get(index);
        selected = index;
        if (m.action == null) {
            notify(m.status == SERVER ? "该模块需要服务端支持，当前版本未实现"
                    : m.status == LOCAL ? "仅单人存档可用"
                    : m.status == ANY ? "客户端逻辑，好友服也能用（受服务器距离/权限限制）"
                    : m.status == MIXED ? "单人可用；好友服需要房主给你 OP" : "该模块尚未实现，未做假开关");
            return;
        }
        m.action.run();
    }

    private void drawSelectedHint(GuiGraphicsExtractor g, int w, int h) {
        if (page != Page.MODULES || w < 560) return;
        Cat c = cats.get(activeCat);
        if (selected < 0 || selected >= c.mods.size()) return;
        Mod m = c.mods.get(selected);
        String hint = m.zh + " · " + (m.status == REAL ? "真实"
                : m.status == LOCAL ? "单人可用"
                : m.status == ANY ? "全模式" : m.status == MIXED ? "单人/OP"
                : m.status == SERVER ? "需服务端" : "未实现");
        int tw = this.font.width(hint) + 16;
        g.fill(w - tw - 18, 98, w - 18, 114, 0xCC080D15);
        g.text(this.font, Component.literal(hint), w - tw - 10, 102, MUTED, false);
    }

    private void drawToast(GuiGraphicsExtractor g, int w, int h, int theme) {
        if (toast.isEmpty() || System.currentTimeMillis() >= toastUntil) return;
        int tw = this.font.width(toast);
        int x = (w - tw) / 2;
        int y = Math.max(32, h - 58);
        g.fill(x - 10, y - 6, x + tw + 10, y + 20, 0xEE080C12);
        g.text(this.font, Component.literal(toast), x, y, theme, false);
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        // SDL/26.3 的左键是 1；兼容 GLFW 风格的 0。
        if (event.button() != 1 && event.button() != 0) return super.mouseClicked(event, doubleClick);
        long now = System.currentTimeMillis();
        if (now - lastMouseAction < 80) return true;
        // 26.3 不同后端会给出 GUI 坐标、物理坐标或已经过 0.72 transform 的虚拟坐标。
        // 不再猜单一种类：把所有候选点都测一遍，命中后用“离按钮中心最近”的结果。
        performClick(event.x(), event.y());
        for (double[] p : clickPoints(event.x(), event.y())) {
            if (p[0] >= 108 && p[0] <= 277 && p[1] >= 10 && p[1] <= 28) {
                searchFocus = true;
                break;
            }
        }
        lastMouseAction = now;
        return true;
    }

    /**
     * 26.3 在某些环境/某些整合包里不会把 MouseButtonEvent 派发到自定义 Screen；
     * 这里用 GLFW 轮询做兜底，保证鼠标左键真的能点分类、模块和翻页。
     */
    @Override
    public void tick() {
        super.tick();
        Minecraft mc = Minecraft.getInstance();
        boolean down = mc.mouseHandler.isLeftPressed();
        if (down && !pollMouseDown) {
            long now = System.currentTimeMillis();
            if (now - lastMouseAction > 80) {
                double mx = mc.mouseHandler.getScaledXPos(mc.getWindow());
                double my = mc.mouseHandler.getScaledYPos(mc.getWindow());
                performClick(mx, my);
                lastMouseAction = now;
            }
        }
        pollMouseDown = down;
    }

    private int uiWidth() {
        Minecraft mc = Minecraft.getInstance();
        return Math.max(360, Math.round(mc.getWindow().getGuiScaledWidth() * uiScale()));
    }

    private int uiHeight() {
        Minecraft mc = Minecraft.getInstance();
        return Math.max(220, Math.round(mc.getWindow().getGuiScaledHeight() * uiScale()));
    }

    private int uiOffsetX() {
        Minecraft mc = Minecraft.getInstance();
        return (mc.getWindow().getGuiScaledWidth() - uiWidth()) / 2;
    }

    private int uiOffsetY() {
        Minecraft mc = Minecraft.getInstance();
        return (mc.getWindow().getGuiScaledHeight() - uiHeight()) / 2;
    }

    private double virtualX(double x) {
        return x - uiOffsetX();
    }

    private double virtualY(double y) {
        return y - uiOffsetY();
    }

    private double[][] clickPoints(double mx, double my) {
        return new double[][]{
                // 26.3 的 MouseButtonEvent 给的是 GUI 逻辑坐标；hits 记录的是缩小后画布坐标。
                {mx - uiOffsetX(), my - uiOffsetY()},
                // 某些后端直接给画布坐标，保留原始值兜底。
                {mx, my}
        };
    }

    private void performClick(double mx, double my) {
        // 按候选顺序测试：原始 GUI 坐标优先。只有原始坐标真的没命中时，才尝试
        // 物理像素/自定义缩放换算，避免高 DPI 兜底坐标“抢走”正常按钮的点击。
        for (double[] p : clickPoints(mx, my)) {
            Hit best = null;
            double bestDistance = Double.MAX_VALUE;
            for (int i = hits.size() - 1; i >= 0; i--) {
                Hit hit = hits.get(i);
                if (ClickHelper.in(p[0], p[1], hit.x(), hit.y(), hit.w(), hit.h(), 5)) {
                    double cx = hit.x() + hit.w() * 0.5;
                    double cy = hit.y() + hit.h() * 0.5;
                    double d = (p[0] - cx) * (p[0] - cx) + (p[1] - cy) * (p[1] - cy);
                    if (d < bestDistance) {
                        bestDistance = d;
                        best = hit;
                    }
                }
            }
            if (best != null) {
                com.daomu26.Daomu26Mod.LOGGER.info("ETC点击 raw={},{} 点={},{} 命中={},{} {}x{}", mx, my,
                        p[0], p[1], best.x(), best.y(), best.w(), best.h());
                best.action().run();
                return;
            }
        }
        com.daomu26.Daomu26Mod.LOGGER.info("ETC点击 raw={},{} 未命中", mx, my);
        searchFocus = false;
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        if (page != Page.MODULES) {
            return true;
        }
        Cat c = cats.get(activeCat);
        Minecraft mc = Minecraft.getInstance();
        int w = mc.getWindow().getGuiScaledWidth();
        int h = mc.getWindow().getGuiScaledHeight();
        int totalRows = (c.mods.size() + moduleCols(w) - 1) / moduleCols(w);
        int maxScroll = Math.max(0, totalRows - moduleVisibleRows(h, w));
        if (scrollY > 0) moduleScroll = Math.max(0, moduleScroll - 1);
        else if (scrollY < 0) moduleScroll = Math.min(maxScroll, moduleScroll + 1);
        return true;
    }

    /** 键盘移动选中项时，自动把对应行滚进可视区（没有分页）。 */
    private void ensureSelectedVisible() {
        Cat c = cats.get(activeCat);
        Minecraft mc = Minecraft.getInstance();
        int w = mc.getWindow().getGuiScaledWidth();
        int h = mc.getWindow().getGuiScaledHeight();
        int cols = moduleCols(w);
        int row = selected / Math.max(1, cols);
        int visible = moduleVisibleRows(h, w);
        if (row < moduleScroll) moduleScroll = row;
        else if (row >= moduleScroll + visible) moduleScroll = row - visible + 1;
        int totalRows = (c.mods.size() + cols - 1) / cols;
        moduleScroll = Math.max(0, Math.min(moduleScroll, Math.max(0, totalRows - visible)));
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        int k = event.key();
        int keyCode = event.keycode();
        // 界面内快捷入口，避免只依赖鼠标：F6 结构定位 / F7 设置 / F8 音乐 / F9 邮箱
        if (k == 72 || keyCode == 72 || k == 295 || keyCode == 295 || k == 80 || keyCode == 80) {
            Minecraft.getInstance().setScreenAndShow(new StructureLocatorScreen());
            return true;
        }
        if (k == 296 || keyCode == 296 || k == 85 || keyCode == 85) {
            settingsOpen = true;
            return true;
        }
        if (k == 71 || keyCode == 71 || k == 297 || keyCode == 297 || k == 89 || keyCode == 89) {
            Minecraft.getInstance().setScreenAndShow(new MusicScreen());
            return true;
        }
        if (k == 85 || keyCode == 85 || k == 298 || keyCode == 298 || k == 84 || keyCode == 84) {
            Minecraft.getInstance().setScreenAndShow(new MailScreen());
            return true;
        }
        if (k == 79 || keyCode == 79) {
            switchToOldUi();
            return true;
        }
        if (settingsOpen) {
            if (k == 256 || keyCode == 256 || k == 41 || keyCode == 27) {
                settingsOpen = false;
                return true;
            }
            return true;
        }
        if (k == 47 || keyCode == 47) { // / 聚焦搜索
            searchFocus = true;
            return true;
        }
        if (k == 93 || keyCode == 93) { // ] 下一个分类
            if (page == Page.MODULES) {
                activeCat = (activeCat + 1) % cats.size();
                moduleScroll = 0;
                selected = 0;
                return true;
            }
        }
        if (k == 91 || keyCode == 91) { // [ 上一个分类
            if (page == Page.MODULES) {
                activeCat = (activeCat - 1 + cats.size()) % cats.size();
                moduleScroll = 0;
                selected = 0;
                return true;
            }
        }
        if (k == 73 || keyCode == 73 || k == 12) { // I：再按一次直接关闭
            onClose();
            return true;
        }
        if (k == 256 || keyCode == 256 || k == 41 || keyCode == 27 || k == 27) { // ESC
            if (page == Page.MODULES) { page = Page.HOME; return true; }
            onClose();
            return true;
        }
        if (searchFocus) {
            int code = event.keycode();
            if (k == 42 || code == 8) {
                if (!search.isEmpty()) search = search.substring(0, search.length() - 1);
                return true;
            }
            if (k == 40 || code == 13 || code == 10) { searchFocus = false; return true; }
            if (code >= 32 && code < 127) {
                search += (char) code;
                return true;
            }
        }
        if (page == Page.HOME) {
            if ((k >= 49 && k <= 54) || (keyCode >= 49 && keyCode <= 54) || (k >= 30 && k <= 35)) { // 1-6 打开分类
                int n = (k >= 49 && k <= 54) ? k - 49 : (keyCode >= 49 && keyCode <= 54 ? keyCode - 49 : k - 30);
                activeCat = n;
                moduleScroll = 0;
                selected = 0;
                page = Page.MODULES;
                return true;
            }
        }
        if (page == Page.MODULES) {
            Cat c = cats.get(activeCat);
            if (k == 265 || k == 74 || k == 13 || keyCode == 265 || keyCode == 74) { // 上 / J
                selected = Math.max(0, selected - 1);
                ensureSelectedVisible();
                return true;
            }
            if (k == 264 || k == 75 || k == 14 || keyCode == 264 || keyCode == 75) { // 下 / K
                selected = Math.min(c.mods.size() - 1, selected + 1);
                ensureSelectedVisible();
                return true;
            }
            if (k == 257 || k == 335 || k == 40 || keyCode == 257 || keyCode == 335 || keyCode == 13 || keyCode == 10) {
                useModule(selected);
                return true;
            }
            if (k == 263 || k == 262 || keyCode == 263 || keyCode == 262) { // 左右切分类
                activeCat = (activeCat + ((k == 262 || keyCode == 262) ? 1 : -1) + cats.size()) % cats.size();
                moduleScroll = 0;
                selected = 0;
                return true;
            }
        }
        return super.keyPressed(event);
    }

    private void toggleCrit() {
        GuiConfig.damageOn = !GuiConfig.damageOn;
        GuiConfig.save();
        DamageSender.push();
        notify(GuiConfig.damageOn ? "刀刀暴击：开启" : "刀刀暴击：关闭");
    }

    private void cycleDamage() {
        float v = GuiConfig.damageValue;
        if (!GuiConfig.damageOn) {
            GuiConfig.damageOn = true;
            GuiConfig.damageValue = 20.0f;
        } else if (v < 100f) GuiConfig.damageValue = 100f;
        else if (v < 300f) GuiConfig.damageValue = 300f;
        else if (v < 600f) GuiConfig.damageValue = 600f;
        else GuiConfig.damageOn = false;
        GuiConfig.save();
        DamageSender.push();
        notify(GuiConfig.damageOn ? "攻击伤害：" + (int) GuiConfig.damageValue : "攻击伤害：关闭");
    }

    private void cycleInterval() {
        int v = GuiConfig.attackInterval;
        GuiConfig.attackInterval = v <= 0 ? 1 : (v == 1 ? 2 : (v == 2 ? 3 : (v == 3 ? 5 : 0)));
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

    private void notify(String message) {
        toast = message;
        toastUntil = System.currentTimeMillis() + 2200L;
    }

    @Override
    public void onClose() {
        Minecraft.getInstance().setScreenAndShow(null);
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
