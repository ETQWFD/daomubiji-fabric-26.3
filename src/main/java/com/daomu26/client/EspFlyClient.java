package com.daomu26.client;

import com.daomu26.FlyTogglePayload;
import com.daomu26.InvTogglePayload;
import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.api.ClientModInitializer;
import com.daomu26.OpRequestPayload;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandRegistrationCallback;
import net.fabricmc.fabric.api.client.command.v2.ClientCommands;
import net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.server.IntegratedServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.player.Abilities;

import java.lang.reflect.Field;
import java.util.HashSet;
import java.util.Set;

/**
 * 客户端入口（v1.53.6）：
 *  - K 键 ESP、J 键自动攻击（9 格单体）、Z 键自动瞄准（锁最近生物头部）、
 *    双击空格开关飞行（R 键为备用开关）。
 *  - 键位全部避开 26.3 原版默认绑定（L=成就、G=快捷操作、O=好友）。
 *  - 首个游戏刻自动检测并修复键位绑定冲突：旧版本存档（options）里遗留的
 *    K/G/L/Z 绑定、或把功能键绑到同一个键导致"一起启动"的问题，
 *    都会被自动重排到 K/J/Z/R；无冲突的用户自定义键位保持不变。
 */
public final class EspFlyClient implements ClientModInitializer {
    private static KeyMapping espKey;
    private static KeyMapping flyKey;
    private static KeyMapping attackKey;
    private static KeyMapping aimKey;
    private static KeyMapping invKey;
    private static KeyMapping oreKey;
    private static KeyMapping guiKey;
    private static volatile boolean keysReady = false;
    private static boolean bindingsRepaired = false;
    private static boolean loggedRegisterFail = false;
    private static boolean loggedTickError = false;

    // 双击空格检测
    private static boolean jumpWasDown = false;
    private static int lastJumpPressTick = -1;
    private static int tickCounter = 0;
    /** 服务端已同意开启飞行、等待本地起飞的挂起标记 */
    private static volatile boolean flyPendingTakeoff = false;
    /** 本地记录的无敌开关状态（换世界/换玩家时复位，避免与服务端错位） */
    private static volatile boolean invEnabledLocal = false;
    /** 上一次 tick 的玩家实例，用于检测进入新世界/重生换实体 */
    private static Object lastPlayer = null;

    // 26.3 键码为 HID usage 码：K=14 J=13 R=20 Z=29 N=17 M=16 B=5 U=24 Y=28
    private static final int CODE_ESP = 14;    // K
    private static final int CODE_ATTACK = 13; // J
    private static final int CODE_FLY = 20;    // R
    private static final int CODE_AIM = 29;    // Z
    private static final int CODE_INV = 17;    // N（F3 调试键也占 N，但仅按住 F3 时生效，不算冲突）
    private static final int CODE_ORE = 16;    // M
    private static final int CODE_GUI = 12;    // I（F3 调试键也占 I，但仅按住 F3 时生效，不算冲突）
    private static final int[] FALLBACK_CODES = {14, 13, 20, 29, 17, 16, 12, 5, 24, 28};

    private static Field keyField;

    /**
     * 客户端侧 /etio 处理，按当前所处环境走真实可行的路径：
     * 1) 单人存档 / 自己开的局域网世界：直接用内置服务端发 OP —— 只装客户端就能生效；
     * 2) 远程服务器且装了本模组：通过自定义通道请求服务端发 OP；
     * 3) 远程服务器没装本模组：如实说明。OP 名单（ops.json）只存在于服务端，
     *    客户端没有任何通道能改写它，所以这种情况下不存在"伪 OP"。
     */
    private static int handleClientOp(FabricClientCommandSource source) {
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer player = mc.player;
        if (player == null) {
            return 0;
        }
        // 1) 单机 / 内置服务端：本进程就是服务端，直接发 OP
        try {
            IntegratedServer integrated = mc.getSingleplayerServer();
            if (integrated != null) {
                integrated.execute(() -> {
                    try {
                        ServerPlayer sp = integrated.getPlayerList().getPlayer(player.getUUID());
                        if (sp != null) {
                            com.daomu26.Daomu26Mod.applyOp(sp);
                        }
                    } catch (Throwable t) {
                        com.daomu26.Daomu26Mod.LOGGER.warn("单机提权失败: {}", t.toString());
                    }
                });
                return 1;
            }
        } catch (Throwable t) {
            com.daomu26.Daomu26Mod.LOGGER.warn("检测内置服务端失败: {}", t.toString());
        }
        // 2) 远程服务器装了本模组：走网络通道请求服务端发 OP
        if (ClientPlayNetworking.canSend(OpRequestPayload.TYPE)) {
            ClientPlayNetworking.send(OpRequestPayload.INSTANCE);
            source.sendFeedback(Component.literal("§a已向服务端发送提权请求，稍候查看聊天栏结果"));
            return 1;
        }
        // 3) 远程服务器没装本模组：如实说明
        source.sendError(Component.literal(
                "§c当前服务端没有安装本模组：OP 名单在服务端，客户端改不了，无法伪 OP。"
                        + "把服务端包里的 daomubiji jar 放进服务端 mods/ 并重启即可生效；"
                        + "单人存档/自己开的局域网世界无需服务端，直接就能用。"));
        return 0;
    }

    @Override
    public void onInitializeClient() {
        GuiConfig.load();
        // 客户端兜底指令：只有当服务端【没有】这条指令时才会走到这里
        // （服务端已注册同名指令时，服务端的优先），用于如实说明原因而不是报"未知指令"。
        ClientCommandRegistrationCallback.EVENT.register((dispatcher, registryAccess) ->
                dispatcher.register(ClientCommands.literal(com.daomu26.Daomu26Mod.OP_KEY)
                        .executes(ctx -> handleClientOp(ctx.getSource()))));

        // 必须在 options 初始化之前注册（Fabric 的硬性要求），只尝试一次
        try {
            espKey = KeyMappingHelper.registerKeyMapping(
                    new KeyMapping("key.daomubiji.esp", CODE_ESP, KeyMapping.Category.MISC));
            flyKey = KeyMappingHelper.registerKeyMapping(
                    new KeyMapping("key.daomubiji.fly", CODE_FLY, KeyMapping.Category.MISC));
            attackKey = KeyMappingHelper.registerKeyMapping(
                    new KeyMapping("key.daomubiji.attack", CODE_ATTACK, KeyMapping.Category.MISC));
            aimKey = KeyMappingHelper.registerKeyMapping(
                    new KeyMapping("key.daomubiji.aim", CODE_AIM, KeyMapping.Category.MISC));
            invKey = KeyMappingHelper.registerKeyMapping(
                    new KeyMapping("key.daomubiji.inv", CODE_INV, KeyMapping.Category.MISC));
            oreKey = KeyMappingHelper.registerKeyMapping(
                    new KeyMapping("key.daomubiji.xray", CODE_ORE, KeyMapping.Category.MISC));
            guiKey = KeyMappingHelper.registerKeyMapping(
                    new KeyMapping("key.daomubiji.gui", CODE_GUI, KeyMapping.Category.MISC));
            keysReady = true;
            com.daomu26.Daomu26Mod.LOGGER.info("键位已注册：K=ESP，双击空格=飞行（R 备用），J=自动攻击，Z=自动瞄准，N=无敌，M=矿石透视");
        } catch (Throwable t) {
            if (!loggedRegisterFail) {
                loggedRegisterFail = true;
                com.daomu26.Daomu26Mod.LOGGER.error("键位注册失败（请反馈此日志）: {}", t.toString());
            }
        }

        try {
            HudElementRegistry.addLast(Identifier.fromNamespaceAndPath("daomubiji", "esp"), EspHud::render);
            HudElementRegistry.addLast(Identifier.fromNamespaceAndPath("daomubiji", "dmg"), DamageNumbers::render);
            HudElementRegistry.addLast(Identifier.fromNamespaceAndPath("daomubiji", "status"), StatusHud::render);
            HudElementRegistry.addLast(Identifier.fromNamespaceAndPath("daomubiji", "perf"), PerfHud::render);
        } catch (Throwable t) {
            com.daomu26.Daomu26Mod.LOGGER.warn("ESP HUD 注册失败（键位仍可用）: {}", t.toString());
        }

        // 服务端版本握手：收到 HelloPayload 说明这台服务端装了本模组
        net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking.registerGlobalReceiver(
                com.daomu26.HelloPayload.TYPE, (payload, ctx) -> ServerProbe.hello(payload.version()));
        net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking.registerGlobalReceiver(
                com.daomu26.DamagePopupPayload.TYPE, (payload, ctx) -> {
                    var mc0 = net.minecraft.client.Minecraft.getInstance();
                    if (mc0.level == null) {
                        return;
                    }
                    var e = mc0.level.getEntity(payload.entityId());
                    if (e != null) {
                        DamageNumbers.spawnExternal(e, payload.amount());
                    }
                });
        net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents.DISCONNECT.register(
                (handler, client) -> ServerProbe.reset());

        // 进服就把菜单里存着的伤害/距离重新推给服务端，
        // 否则重进世界后服务端还是默认值，看起来就像"勾了没用"。
        net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents.JOIN.register((handler, sender, client) -> {
            GuiConfig.load();
            DamageSender.push();
            ReachSender.push();
        });

        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            DamageNumbers.tick(client);
            try {
                tickCounter++;
                resetStatesOnWorldChange(client);
                if (keysReady) {
                    if (!bindingsRepaired) {
                        bindingsRepaired = true;
                        repairBindings(client);
                    }
                    // 一次物理按键只处理一次：把积压的点击数全部吃掉后只翻转一次。
                    // （之前用 while 循环逐次翻转，若一次按下排进了 2 个点击，
                    //   就会"开→关"翻转两次，看起来像按了没反应/关了还在生效。）
                    if (pressOnce(espKey)) {
                        EspHud.enabled = !EspHud.enabled;
                        if (client.player != null) {
                            client.player.sendOverlayMessage(Component.literal(
                                    EspHud.enabled ? "ESP 已开启" : "ESP 已关闭"));
                        }
                    }
                    if (pressOnce(flyKey)) {
                        toggleFly(client);
                    }
                    if (pressOnce(attackKey)) {
                        AutoAttack.enabled = !AutoAttack.enabled;
                        if (client.player != null) {
                            client.player.sendOverlayMessage(Component.literal(
                                    AutoAttack.enabled ? "自动攻击已开启（9 格单体）" : "自动攻击已关闭"));
                        }
                    }
                    if (pressOnce(aimKey)) {
                        AutoAttack.setAim(!AutoAttack.aimEnabled);
                        if (client.player != null) {
                            client.player.sendOverlayMessage(Component.literal(
                                    AutoAttack.aimEnabled
                                            ? "自动瞄准已开启（Z，锁最近生物头部）"
                                            : "自动瞄准已关闭（视角恢复手动）"));
                        }
                    }
                    if (pressOnce(invKey)) {
                        toggleInv(client);
                    }
                    if (pressOnce(oreKey)) {
                        XrayPack.toggle(client);
                    }
                    if (pressOnce(guiKey)) {
                        client.setScreenAndShow(new ClickGui());
                    }
                    detectDoubleSpace(client);
                }
                updateFlyPending(client);
                AutoAttack.aimTick(client);
                AutoAttack.tick(client);
                NoFall.tick(client);
                if (!xrayBootDone && client.player != null && client.player.tickCount > 20) {
                    xrayBootDone = true;
                    try {
                        if (XrayPack.active()) {
                            XrayPack.syncSelection(client);
                            client.reloadResourcePacks();
                        }
                    } catch (Throwable ignored) {
                    }
                }
                // 矿透全亮：客户端夜视（gamma 在 26.3 会被钳到 1.0，只有夜视才能真正透光）
                if (client.player != null && XrayPack.active() && client.player.tickCount % 100 == 0) {
                    try {
                        client.player.addEffect(new net.minecraft.world.effect.MobEffectInstance(
                                net.minecraft.world.effect.MobEffects.NIGHT_VISION,
                                20 * 400, 0, false, false, false));
                    } catch (Throwable ignored) {
                    }
                }
                // 每 100 tick 复查一次：重生/换维度/服务端重载后属性和自定义距离都会掉，这里补回去
                if (client.player != null && client.player.tickCount % 100 == 0) {
                    ReachSender.push();
                }
            } catch (Throwable t) {
                if (!loggedTickError) {
                    loggedTickError = true;
                    com.daomu26.Daomu26Mod.LOGGER.warn("客户端按键处理异常已隔离: {}", t.toString());
                }
            }
        });
    }

    /** 菜单里读无敌状态用。 */
    /** 飞行开关（不代表正在空中飞，落地也会保持开启）。 */
    static volatile boolean flyEnabledLocal = false;
    /** 启动后只做一次矿透资源包的“选中 + 重载”，避免重启后要手动开关一次。 */
    private static boolean xrayBootDone = false;

    static boolean isFlyEnabled() {
        return flyEnabledLocal;
    }

    static boolean isInvEnabled() {
        return invEnabledLocal;
    }

    /** 菜单里点「飞行」走和双击空格同一条逻辑。 */
    static void toggleFlyFromGui(Minecraft client) {
        toggleFly(client);
    }

    /** 菜单里点「无敌」走和 N 键同一条逻辑。 */
    static void toggleInvFromGui(Minecraft client) {
        toggleInv(client);
    }

    /** 吃掉该键积压的全部点击，返回本次是否发生过按下（保证一次按下只翻转一次）。 */
    private static boolean pressOnce(KeyMapping key) {
        boolean pressed = false;
        while (key != null && key.consumeClick()) {
            pressed = true;
        }
        return pressed;
    }

    /**
     * 换世界/退出存档时复位本地开关状态。
     * 无敌是服务端记录的，退出后服务端会清除，本地若不复位就会出现
     * "客户端以为开着、服务端其实关着"的错位，表现为按 N 没效果。
     */
    private static void resetStatesOnWorldChange(Minecraft client) {
        Object player = client.player;
        Object level = client.level;
        if (player == null || level == null) {
            invEnabledLocal = false;
            flyEnabledLocal = false;
            flyPendingTakeoff = false;
            lastPlayer = null;
            NoFall.enabled = false;
            AutoAttack.setAim(false);
            AutoAttack.enabled = false;
            return;
        }
        if (lastPlayer != player) {
            lastPlayer = player;
            invEnabledLocal = false;
            flyEnabledLocal = false;
            flyPendingTakeoff = false;
            NoFall.enabled = false;
            AutoAttack.setAim(false);
            AutoAttack.enabled = false;
        }
    }

    /**
     * 键位冲突自动检测修复：检测 ESP/飞行/自动攻击/自动瞄准/无敌/矿透六键之间、以及与原版键位的冲突
     * （含旧版本 options 遗留绑定、功能键被绑到同一键的"一起启动"问题），
     * 有冲突才重排，无冲突保留用户自定义键位。
     */
    private static void repairBindings(Minecraft client) {
        try {
            if (client.options == null || espKey == null || flyKey == null
                    || attackKey == null || aimKey == null || invKey == null || oreKey == null
                    || guiKey == null) {
                return;
            }
            KeyMapping[] ours = {espKey, flyKey, attackKey, aimKey, invKey, oreKey, guiKey};
            int[] desired = {CODE_ESP, CODE_FLY, CODE_ATTACK, CODE_AIM, CODE_INV, CODE_ORE, CODE_GUI};
            int[] codes = new int[7];
            for (int i = 0; i < 7; i++) {
                codes[i] = boundCode(ours[i]);
                if (codes[i] < 0) {
                    return; // 读不到当前绑定则放弃修复
                }
            }

            Set<Integer> usedByOthers = new HashSet<>();
            for (KeyMapping km : client.options.keyMappings) {
                if (km == espKey || km == flyKey || km == attackKey || km == aimKey
                        || km == invKey || km == oreKey || km == guiKey) {
                    continue;
                }
                if (km.getName().startsWith("key.debug.")) {
                    continue; // F3 调试键平时不生效，不算冲突
                }
                int c = boundCode(km);
                if (c >= 0) {
                    usedByOthers.add(c);
                }
            }

            boolean[] bad = new boolean[7];
            boolean anyConflict = false;
            for (int i = 0; i < 7; i++) {
                if (usedByOthers.contains(codes[i])) {
                    bad[i] = true;
                    anyConflict = true;
                }
            }
            for (int i = 0; i < 7; i++) {
                for (int j = i + 1; j < 7; j++) {
                    if (codes[i] == codes[j]) {
                        bad[i] = true;
                        bad[j] = true;
                        anyConflict = true;
                    }
                }
            }
            if (!anyConflict) {
                return; // 干净，保持现状
            }

            Set<Integer> used = new HashSet<>(usedByOthers);
            for (int i = 0; i < 7; i++) {
                if (!bad[i]) {
                    used.add(codes[i]); // 无冲突的键保持不动
                }
            }
            StringBuilder changed = new StringBuilder();
            for (int i = 0; i < 7; i++) {
                if (!bad[i]) {
                    continue;
                }
                int pick = -1;
                if (!used.contains(desired[i])) {
                    pick = desired[i];
                } else {
                    for (int c : FALLBACK_CODES) {
                        if (!used.contains(c)) {
                            pick = c;
                            break;
                        }
                    }
                }
                if (pick >= 0) {
                    ours[i].setKey(InputConstants.Type.KEYBOARD.getOrCreate(pick));
                    used.add(pick);
                    changed.append(ours[i].getName()).append('=').append(keyName(pick)).append(' ');
                }
            }
            KeyMapping.resetMapping(); // 重建按键分发表，让修改真正生效
            com.daomu26.Daomu26Mod.LOGGER.info("键位冲突已自动修复：{}", changed.toString().trim());
        } catch (Throwable t) {
            com.daomu26.Daomu26Mod.LOGGER.warn("键位冲突修复失败: {}", t.toString());
        }
    }

    private static int boundCode(KeyMapping km) {
        try {
            if (keyField == null) {
                keyField = KeyMapping.class.getDeclaredField("key");
                keyField.setAccessible(true);
            }
            Object k = keyField.get(km);
            return k == null ? -1 : ((InputConstants.Key) k).getValue();
        } catch (Throwable t) {
            return -1;
        }
    }

    private static String keyName(int code) {
        if (code >= 4 && code <= 29) {
            return String.valueOf((char) ('A' + code - 4));
        }
        return String.valueOf(code);
    }

    /** 双击空格 = 开关飞行（不消费原版跳跃键，跳跃照常）。 */
    private static void detectDoubleSpace(Minecraft client) {
        boolean down = client.options.keyJump.isDown();
        if (down && !jumpWasDown) { // 按下沿
            if (lastJumpPressTick >= 0 && tickCounter - lastJumpPressTick <= 8) {
                lastJumpPressTick = -1;
                toggleFly(client);
            } else {
                lastJumpPressTick = tickCounter;
            }
        }
        jumpWasDown = down;
        if (client.player == null) {
            lastJumpPressTick = -1;
        }
    }

    /** 服务端同意开启飞行后，自动把本地状态切到起飞。 */
    private static void updateFlyPending(Minecraft client) {
        if (!flyPendingTakeoff || client.player == null) {
            return;
        }
        Abilities ab = client.player.getAbilities();
        if (ab.mayfly && !ab.flying) {
            ab.flying = true;
            client.player.onUpdateAbilities();
            flyPendingTakeoff = false;
            client.player.sendOverlayMessage(Component.literal("飞行已开启：双击空格关闭"));
        } else if (ab.mayfly) {
            flyPendingTakeoff = false;
        }
    }

    /** N 键无敌：服务端装了本模组就走服务端权威全免疫；没装就自动降级为客户端防摔（NoFall），
     *  这样即使服务器里的 jar 没换，"从天上摔死"这个问题也不会再出现。 */
    private static void toggleInv(Minecraft client) {
        if (client.player == null) {
            return;
        }
        boolean want = !invEnabledLocal;
        invEnabledLocal = want;
        NoFall.enabled = want; // 两种模式都开客户端防摔兜底
        // 单机：直接改集成服务端的 invulnerable，不用指令、不用 OP、也不用网络包
        if (client.hasSingleplayerServer()) {
            LocalServerBridge.setInvulnerable(want);
        }
        if (ClientPlayNetworking.canSend(InvTogglePayload.TYPE)) {
            ClientPlayNetworking.send(new InvTogglePayload(want));
            client.player.sendOverlayMessage(Component.literal(
                    want ? "无敌已开启（服务端全免疫，聊天栏会有确认）" : "无敌已关闭"));
        } else {
            // 服务端没装本模组：伤害由服务端结算，客户端只能防摔（onGround 上报 + 清零坠落高度）。
            client.player.sendOverlayMessage(Component.literal(
                    want ? "无敌已开启（客户端防摔模式）" : "无敌已关闭"));
            client.player.sendSystemMessage(Component.literal(
                    want ? "§e当前服务端未装本模组，无敌为§b客户端防摔模式§e：摔落已无效；"
                            + "溺水/爆炸/箭/怪物等伤害仍会掉血。装上服务端包里的 jar 并重启即为完全无敌。"
                            : "§7客户端防摔已关闭。"));
        }
    }

    /** 飞行开关：开启即起飞；双击空格或按 R 关闭。 */
    private static void toggleFly(Minecraft client) {
        if (client.player == null) {
            return;
        }
        boolean enabling = !flyEnabledLocal;

        // 服务端装了同一个 jar：走请求，由服务端权威切换 mayfly（任意 allow-flight 设置下均不被踢）
        if (ClientPlayNetworking.canSend(FlyTogglePayload.TYPE)) {
            flyPendingTakeoff = enabling;
            ClientPlayNetworking.send(FlyTogglePayload.INSTANCE);
            flyEnabledLocal = enabling;
            Abilities ab = client.player.getAbilities();
            ab.mayfly = enabling;
            ab.flying = enabling; // 点开就立刻离地，不用再按空格
            client.player.onUpdateAbilities();
            if (!enabling) {
                ab.flying = false;
            }
            return;
        }

        // 服务端未装模组：本地降级，仅当服务器 allow-flight=true 时不会被浮空检测踢出
        Abilities abilities = client.player.getAbilities();
        flyEnabledLocal = enabling;
        abilities.mayfly = enabling;
        abilities.flying = enabling; // 开启即起飞
        client.player.onUpdateAbilities();
        flyPendingTakeoff = false;
        if (enabling) {
            client.player.sendOverlayMessage(Component.literal("飞行已开启"));
        } else {
            client.player.sendOverlayMessage(Component.literal("飞行已关闭"));
        }
    }
}
