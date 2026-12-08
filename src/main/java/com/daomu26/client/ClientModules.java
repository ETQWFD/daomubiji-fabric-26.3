package com.daomu26.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

import java.util.Locale;

/**
 * 26.3 客户端功能集合（只在单人存档 / 自己本地测试服使用）。
 *
 * 这里只实现客户端真的能直接做到、且不依赖服务端授权的功能；
 * 需要服务端属性、OP、服务端反作弊放行的功能仍由 EtcFullGui 标注“需服务端”，
 * 不伪造开关。所有开关关闭时必须在下一 tick 完全停止。
 */
public final class ClientModules {

    public static volatile boolean autoClick = false;
    public static volatile boolean infiniteAura = false;
    public static volatile boolean autoCrit = false;
    public static volatile boolean airJump = false;
    public static volatile boolean waterWalk = false;
    public static volatile boolean autoSprint = false;
    public static volatile boolean wallClimb = false;
    public static volatile boolean noClip = false;
    public static volatile boolean autoMine = false;
    public static volatile boolean autoEat = false;
    public static volatile boolean showCoords = false;
    public static volatile boolean playerPanel = false;
    public static volatile boolean watermark = false;
    public static volatile boolean moduleList = false;
    public static volatile boolean keyHud = false;
    public static volatile boolean movementHud = false;
    public static volatile boolean spin = false;
    public static volatile boolean swing = false;
    public static volatile boolean trail = false;
    public static volatile boolean jumpCircle = false;
    public static volatile boolean hitbox = false;
    public static volatile boolean waterVision = false;
    public static volatile boolean lavaClear = false;
    public static volatile boolean healthBody = true;
    public static volatile boolean noKnockback = false;
    public static volatile boolean autoScaffold = false;
    public static volatile boolean autoTime = false;
    public static volatile boolean clickTp = false;
    public static volatile boolean areaBreak = false;
    public static volatile boolean inventorySprint = false;
    public static volatile boolean zoom = false;
    public static volatile boolean smoothCamera = false;
    public static volatile boolean darkProtect = false;
    public static volatile boolean hudCompact = false;
    public static volatile boolean chatEnhance = false;
    public static volatile boolean damageParticles = false;
    public static volatile boolean hitEffects = false;
    public static volatile boolean heartbeat = false;
    public static volatile boolean gameRender = false;
    public static volatile boolean antiScreenshot = false;
    public static volatile boolean killAura = false;
    public static volatile boolean maceAura = false;
    public static volatile boolean counterKnockback = false;
    public static volatile boolean moveJump = false;
    public static volatile boolean lockBack = false;
    public static volatile boolean orbit = false;
    public static volatile boolean noSlowdown = false;
    public static volatile boolean chestAura = false;
    public static volatile boolean antiFake = false;
    /** ESP 是否也画村民/动物；默认只画敌对、玩家和大型生物，避免村庄里满屏框。 */
    public static volatile boolean espPassive = false;
    public static volatile boolean nightVision = false;
    public static volatile boolean autoRespawn = false;
    public static volatile boolean latencyHud = false;
    public static volatile boolean autoHeal = false;
    public static volatile boolean chestTracker = false;
    public static volatile boolean minimap = false;
    public static volatile boolean playerLocator = false;
    public static volatile String lastChat = "";
    private static boolean guiConfigSynced = false;

    /** 把用户上次保存的 HUD 开关同步到内存；只做一次，之后由 toggle 写回。 */
    public static void syncConfig() {
        if (guiConfigSynced) return;
        guiConfigSynced = true;
        chestTracker = GuiConfig.chestTrackerOn;
        autoMine = GuiConfig.autoMineOn;
        minimap = GuiConfig.minimapOn;
        playerLocator = GuiConfig.playerLocatorOn;
        healthBody = GuiConfig.healthBodyOn;
    }

    private static int clickCd = 0;
    private static int auraCd = 0;
    private static int mineCd = 0;
    private static int jumpCd = 0;
    private static int eatCd = 0;
    private static int swingCd = 0;
    private static int useCd = 0;
    private static int areaCd = 0;
    private static int chestCd = 0;
    private static int healCd = 0;
    private static float orbitAngle = 0.0f;
    private static boolean wasUse = false;
    private static boolean wasOnGround = true;
    private static boolean oldNoPhysics = false;
    private static boolean oldSprint = false;
    private static int savedFov = 0;
    private static boolean oldSmoothCamera = false;
    private static net.minecraft.client.CloudStatus oldCloudStatus;
    private static Boolean oldBobView;
    private static Boolean oldEntityShadows;
    private static Integer oldWeatherRadius;
    private static net.minecraft.server.level.ParticleStatus oldParticles;
    private static Object speedPlayer;
    private static double speedBase = -1.0;

    private ClientModules() {
    }

    public static boolean state(String name) {
        return switch (name) {
            case "自动点击" -> autoClick;
            case "无限光环" -> infiniteAura;
            case "刀刀暴击" -> GuiConfig.damageOn;
            case "空中跳跃" -> airJump;
            case "水上行走" -> waterWalk;
            case "自动疾跑" -> autoSprint;
            case "爬行者" -> wallClimb;
            case "穿墙" -> noClip;
            case "自动挖矿" -> autoMine;
            case "金苹果" -> autoEat;
            case "显示坐标" -> showCoords;
            case "人物面板" -> playerPanel;
            case "水印 by ETC" -> watermark;
            case "模块列表" -> moduleList;
            case "按键" -> keyHud;
            case "移动检测" -> movementHud;
            case "大陀螺" -> spin;
            case "挥手动画" -> swing;
            case "拖尾" -> trail;
            case "跳跃圈" -> jumpCircle;
            case "碰撞箱" -> hitbox;
            case "水面清晰" -> waterVision;
            case "岩浆清晰" -> LavaClearPack.active();
            case "血量小人" -> healthBody;
            case "无受伤击退" -> noKnockback;
            case "自动搭路" -> autoScaffold;
            case "游戏时间" -> autoTime;
            case "点击传送" -> clickTp;
            case "范围破坏" -> areaBreak;
            case "冲刺背包" -> inventorySprint;
            case "放大镜变焦" -> zoom;
            case "运动相机" -> smoothCamera;
            case "暗镜保护" -> darkProtect;
            case "HUD 编辑" -> hudCompact;
            case "聊天增强" -> chatEnhance;
            case "伤害粒子" -> damageParticles;
            case "命中特效" -> hitEffects;
            case "心跳" -> heartbeat;
            case "性能优化" -> gameRender;
            case "防截图" -> antiScreenshot;
            case "杀灵光环" -> killAura;
            case "重锤光环" -> maceAura;
            case "反击退" -> counterKnockback;
            case "移动跳跃" -> moveJump;
            case "锁背" -> lockBack;
            case "环绕" -> orbit;
            case "无减速" -> noSlowdown;
            case "箱子光环" -> chestAura;
            case "反假人" -> antiFake;
            case "夜视" -> nightVision;
            case "自动重生" -> autoRespawn;
            case "延迟显示" -> latencyHud;
            case "自动回血" -> GuiConfig.autoHeal;
            case "宝箱寻迹" -> chestTracker;
            case "小地图" -> minimap;
            case "玩家定位" -> playerLocator;
            case "ESP显示动物" -> espPassive;
            default -> false;
        };
    }

    /** 返回 true 表示这个模块有客户端实现，已经切换。 */
    public static boolean toggle(String name) {
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer p = mc.player;
        switch (name) {
            case "自动点击" -> autoClick = !autoClick;
            case "无限光环" -> infiniteAura = !infiniteAura;
            case "刀刀暴击" -> {
                GuiConfig.damageOn = !GuiConfig.damageOn;
                GuiConfig.save();
                DamageSender.push();
            }
            case "空中跳跃" -> airJump = !airJump;
            case "水上行走" -> waterWalk = !waterWalk;
            case "自动疾跑" -> autoSprint = !autoSprint;
            case "爬行者" -> wallClimb = !wallClimb;
            case "穿墙" -> {
                noClip = !noClip;
                if (p != null) {
                    if (noClip) {
                        oldNoPhysics = p.noPhysics;
                        p.noPhysics = true;
                    } else {
                        p.noPhysics = oldNoPhysics;
                    }
                }
            }
            case "自动挖矿" -> { autoMine = !autoMine; GuiConfig.autoMineOn = autoMine; GuiConfig.save(); }
            case "金苹果" -> autoEat = !autoEat;
            case "显示坐标" -> showCoords = !showCoords;
            case "人物面板" -> playerPanel = !playerPanel;
            case "水印 by ETC" -> watermark = !watermark;
            case "模块列表" -> moduleList = !moduleList;
            case "按键" -> keyHud = !keyHud;
            case "移动检测" -> movementHud = !movementHud;
            case "大陀螺" -> spin = !spin;
            case "挥手动画" -> swing = !swing;
            case "拖尾" -> trail = !trail;
            case "跳跃圈" -> jumpCircle = !jumpCircle;
            case "碰撞箱" -> {
                hitbox = !hitbox;
                if (hitbox) EspHud.enabled = true;
            }
            case "水面清晰" -> waterVision = !waterVision;
            case "岩浆清晰" -> LavaClearPack.toggle(mc);
            case "血量小人" -> {
                healthBody = !healthBody;
                GuiConfig.healthBodyOn = healthBody;
                GuiConfig.save();
            }
            case "无受伤击退" -> noKnockback = !noKnockback;
            case "自动搭路" -> autoScaffold = !autoScaffold;
            case "点击传送" -> clickTp = !clickTp;
            case "范围破坏" -> areaBreak = !areaBreak;
            case "冲刺背包" -> inventorySprint = !inventorySprint;
            case "放大镜变焦" -> {
                zoom = !zoom;
                if (!zoom) {
                    // 关闭时恢复用户原来的 FOV
                    if (savedFov > 0) {
                        mc.options.fov().set(savedFov);
                        savedFov = 0;
                    }
                }
            }
            case "运动相机" -> {
                smoothCamera = !smoothCamera;
                if (smoothCamera) {
                    oldSmoothCamera = mc.options.smoothCamera;
                    mc.options.smoothCamera = true;
                } else {
                    mc.options.smoothCamera = oldSmoothCamera;
                }
            }
            case "暗镜保护" -> darkProtect = !darkProtect;
            case "HUD 编辑" -> hudCompact = !hudCompact;
            case "聊天增强" -> chatEnhance = !chatEnhance;
            case "伤害粒子" -> damageParticles = !damageParticles;
            case "命中特效" -> hitEffects = !hitEffects;
            case "心跳" -> heartbeat = !heartbeat;
            case "防截图" -> antiScreenshot = !antiScreenshot;
            case "性能优化" -> {
                gameRender = !gameRender;
                if (gameRender) {
                    oldCloudStatus = mc.options.cloudStatus().get();
                    oldBobView = mc.options.bobView().get();
                    oldEntityShadows = mc.options.entityShadows().get();
                    oldWeatherRadius = mc.options.weatherRadius().get();
                    oldParticles = mc.options.particles().get();
                    mc.options.cloudStatus().set(net.minecraft.client.CloudStatus.OFF);
                    mc.options.bobView().set(false);
                    mc.options.entityShadows().set(false);
                    mc.options.weatherRadius().set(5);
                    mc.options.particles().set(net.minecraft.server.level.ParticleStatus.MINIMAL);
                } else {
                    if (oldCloudStatus != null) mc.options.cloudStatus().set(oldCloudStatus);
                    if (oldBobView != null) mc.options.bobView().set(oldBobView);
                    if (oldEntityShadows != null) mc.options.entityShadows().set(oldEntityShadows);
                    if (oldWeatherRadius != null) mc.options.weatherRadius().set(oldWeatherRadius);
                    if (oldParticles != null) mc.options.particles().set(oldParticles);
                }
            }
            case "杀灵光环" -> killAura = !killAura;
            case "重锤光环" -> maceAura = !maceAura;
            case "反击退" -> counterKnockback = !counterKnockback;
            case "移动跳跃" -> moveJump = !moveJump;
            case "锁背" -> lockBack = !lockBack;
            case "环绕" -> orbit = !orbit;
            case "无减速" -> noSlowdown = !noSlowdown;
            case "箱子光环" -> chestAura = !chestAura;
            case "反假人" -> antiFake = !antiFake;
            case "夜视" -> nightVision = !nightVision;
            case "自动重生" -> autoRespawn = !autoRespawn;
            case "延迟显示" -> latencyHud = !latencyHud;
            case "自动回血" -> {
                GuiConfig.autoHeal = !GuiConfig.autoHeal;
                autoHeal = GuiConfig.autoHeal;
                GuiConfig.save();
            }
            case "宝箱寻迹" -> {
                chestTracker = !chestTracker;
                GuiConfig.chestTrackerOn = chestTracker;
                GuiConfig.save();
            }
            case "小地图" -> {
                minimap = !minimap;
                GuiConfig.minimapOn = minimap;
                GuiConfig.save();
            }
            case "玩家定位" -> {
                playerLocator = !playerLocator;
                GuiConfig.playerLocatorOn = playerLocator;
                GuiConfig.save();
            }
            case "ESP显示动物" -> espPassive = !espPassive;
            case "一键取物" -> takeAllFromContainer();
            case "游戏模式" -> cycleGameMode(p);
            case "Blink" -> {
                if (p != null) {
                    Vec3 look = p.getLookAngle();
                    p.setPos(p.getX() + look.x * 3.0, p.getY(), p.getZ() + look.z * 3.0);
                }
            }
            case "游戏时间" -> {
                autoTime = !autoTime;
                if (p != null) {
                    CommandRunner.run(autoTime ? "time set day" : "time set night");
                }
            }
            case "背包整理" -> sortInventory(p);
            case "自杀光环" -> {
                if (p != null) CommandRunner.run("kill @s");
            }
            case "一键停服" -> {
                if (mc.getSingleplayerServer() != null) {
                    mc.getSingleplayerServer().halt(false);
                } else if (p != null) {
                    p.sendOverlayMessage(net.minecraft.network.chat.Component.literal(
                            "§e一键停服只对本地单人存档生效，远程服务器不会执行。"));
                }
            }
            default -> {
                return false;
            }
        }
        if (p != null) {
            p.sendOverlayMessage(net.minecraft.network.chat.Component.literal(
                    "§bETC §7" + name + " §f" + (state(name) ? "开启" : "关闭")));
        }
        return true;
    }

    /** 玩家移速/跳跃倍率：直接写属性基础值，1.0 恢复原版。 */
    public static void applySpeed(LocalPlayer p) {
        try {
            speedPlayer = p;
            var move = p.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.MOVEMENT_SPEED);
            if (move != null) {
                // 用原版基础值 0.1 计算，避免服务端已经放大后再乘一次导致越乘越大。
                double want = 0.1 * Math.max(0.5f, Math.min(GuiConfig.MAX_MOVE_MULT, GuiConfig.speedMultiplier));
                if (Math.abs(move.getBaseValue() - want) > 1.0E-6) {
                    move.setBaseValue(want);
                }
            }
            var jump = p.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.JUMP_STRENGTH);
            if (jump != null) {
                // 跳跃高度 ∝ 起跳速度²，所以倍率开根号；50x 高度对应约 7.07 倍初速度。
                double want = 0.42 * Math.sqrt(Math.max(1.0f, Math.min(GuiConfig.MAX_MOVE_MULT, GuiConfig.jumpMultiplier)));
                if (Math.abs(jump.getBaseValue() - want) > 1.0E-6) {
                    jump.setBaseValue(want);
                }
            }
        } catch (Throwable ignored) {
        }
    }

    public static void tick(Minecraft mc) {
        syncConfig();
        LocalPlayer p = mc.player;
        if (p == null || mc.level == null) {
            return;
        }
        ChestTracker.tick(mc);
        HealthBodyHud.tick(mc);
        LocalSkinManager.loadSaved();
        applySpeed(p);
        if (clickCd > 0) clickCd--;
        if (auraCd > 0) auraCd--;
        if (mineCd > 0) mineCd--;
        if (jumpCd > 0) jumpCd--;
        if (eatCd > 0) eatCd--;
        if (swingCd > 0) swingCd--;
        if (useCd > 0) useCd--;
        if (areaCd > 0) areaCd--;
        if (chestCd > 0) chestCd--;

        // 冲刺背包：背包界面打开时仍然维持冲刺状态（不移动就不耗饥饿）
        if (inventorySprint && mc.gui.screen() instanceof net.minecraft.client.gui.screens.inventory.InventoryScreen
                && p.getFoodData().getFoodLevel() > 6) {
            p.setSprinting(true);
        }

        // 放大镜：开启时把 FOV 收到 30，关闭时恢复原值
        if (zoom) {
            if (savedFov == 0) {
                savedFov = Math.max(30, mc.options.fov().get());
            }
            if (mc.options.fov().get() != 30) {
                mc.options.fov().set(30);
            }
        } else if (savedFov > 0) {
            mc.options.fov().set(savedFov);
            savedFov = 0;
        }

        if (autoRespawn && mc.gui.screen() instanceof net.minecraft.client.gui.screens.DeathScreen) {
            try {
                p.respawn();
            } catch (Throwable ignored) {
            }
        }

        if (nightVision) {
            if (!p.hasEffect(net.minecraft.world.effect.MobEffects.NIGHT_VISION)) {
                p.addEffect(new net.minecraft.world.effect.MobEffectInstance(
                        net.minecraft.world.effect.MobEffects.NIGHT_VISION, 20 * 600, 0, false, false, false));
            }
        }

        // 暗镜保护：持续给自己夜视，避免洞穴/夜间完全看不见
        if (darkProtect && p.tickCount % 100 == 0) {
            p.addEffect(new net.minecraft.world.effect.MobEffectInstance(
                    net.minecraft.world.effect.MobEffects.NIGHT_VISION, 300, 0, false, false, false));
        }

        // 飞行：菜单/快捷键开启后强制保持 mayfly/flying，空格上升、Shift 下降
        if (EspFlyClient.isFlyEnabled()) {
            var ab = p.getAbilities();
            ab.mayfly = true;
            ab.flying = true;
            if (mc.options.keyJump.isDown()) {
                Vec3 v = p.getDeltaMovement();
                p.setDeltaMovement(v.x, 0.30, v.z);
            } else if (mc.options.keyShift.isDown()) {
                Vec3 v = p.getDeltaMovement();
                p.setDeltaMovement(v.x, -0.30, v.z);
            }
        }

        // 点击传送：右键准星指向的方块/实体，落点上方 1 格（单人存档有效；远程服可能被拉回）
        boolean useDown = mc.options.keyUse.isDown();
        if (clickTp && useDown && !wasUse && useCd == 0 && mc.hitResult != null) {
            Vec3 hit = mc.hitResult.getLocation();
            p.setPos(hit.x, hit.y + 1.0, hit.z);
            useCd = 10;
        }
        wasUse = useDown;

        // 范围破坏：按住左键时，挖脚边 3×3×2 的方块（不碰基岩/空气）
        if (areaBreak && mc.options.keyAttack.isDown() && areaCd == 0 && mc.gameMode != null) {
            BlockPos base = p.blockPosition();
            for (int dx = -1; dx <= 1; dx++) {
                for (int dz = -1; dz <= 1; dz++) {
                    for (int dy = -1; dy <= 0; dy++) {
                        BlockPos pos = base.offset(dx, dy, dz);
                        var st = mc.level.getBlockState(pos);
                        if (st.isAir() || st.getBlock().getName().getString().contains("基岩")) continue;
                        mc.gameMode.destroyBlock(pos);
                    }
                }
            }
            areaCd = 15;
        }

        // 无减速：清掉缓慢效果；使用物品时的原版减速仍由客户端预测，单人最稳
        if (noSlowdown && p.hasEffect(net.minecraft.world.effect.MobEffects.SLOWNESS)) {
            p.removeEffect(net.minecraft.world.effect.MobEffects.SLOWNESS);
        }

        // 环绕：单人存档里绕最近生物转圈；多人服可能被服务端拉回
        if (orbit && p.tickCount % 2 == 0) {
            LivingEntity orbitTarget = null;
            double bestOrbit = 144.0;
            for (Entity e : mc.level.entitiesForRendering()) {
                if (e == p || !(e instanceof LivingEntity le) || !le.isAlive()) continue;
                double d = e.distanceToSqr(p);
                if (d < bestOrbit) { bestOrbit = d; orbitTarget = le; }
            }
            if (orbitTarget != null) {
                orbitAngle += 0.18f;
                p.setPos(orbitTarget.getX() + Math.cos(orbitAngle) * 1.8,
                        orbitTarget.getY(),
                        orbitTarget.getZ() + Math.sin(orbitAngle) * 1.8);
            }
        }

        // 箱子光环：附近有箱子/木桶/潜影盒时，自动右键打开最近的一个
        if (chestAura && chestCd == 0 && mc.gui.screen() == null && mc.gameMode != null) {
            BlockPos base = p.blockPosition();
            BlockPos bestChest = null;
            double reach = Math.max(3.0, p.blockInteractionRange());
            double bestChestD = reach * reach;
            for (int dx = -5; dx <= 5; dx++) {
                for (int dy = -3; dy <= 3; dy++) {
                    for (int dz = -5; dz <= 5; dz++) {
                        BlockPos pos = base.offset(dx, dy, dz);
                        String id = BuiltInRegistries.BLOCK.getKey(mc.level.getBlockState(pos).getBlock())
                                .getPath().toLowerCase(Locale.ROOT);
                        if (!(id.contains("chest") || id.contains("barrel") || id.contains("shulker"))) continue;
                        double d = pos.distSqr(base);
                        if (d < bestChestD) { bestChestD = d; bestChest = pos; }
                    }
                }
            }
            if (bestChest != null) {
                var hit = new net.minecraft.world.phys.BlockHitResult(
                        net.minecraft.world.phys.Vec3.atCenterOf(bestChest),
                        net.minecraft.core.Direction.UP, bestChest, false);
                mc.gameMode.useItemOn(p, InteractionHand.MAIN_HAND, hit);
                chestCd = 40;
            }
        }

        // 自动疾跑：只在真的移动时设置，避免站着也耗饥饿
        if (autoSprint) {
            if (p.getDeltaMovement().horizontalDistanceSqr() > 0.0025 && !p.isShiftKeyDown()) {
                p.setSprinting(true);
                oldSprint = true;
            }
        } else if (oldSprint) {
            p.setSprinting(false);
            oldSprint = false;
        }

        // 空中跳跃：落地/刚起跳后有 10 tick 冷却，避免连跳刷屏
        if (airJump && mc.options.keyJump.isDown() && !p.onGround() && jumpCd == 0 && !p.isInWater()) {
            Vec3 v = p.getDeltaMovement();
            p.setDeltaMovement(v.x, Math.max(v.y, 0.42), v.z);
            jumpCd = 10;
        }

        // 水上行走：持续给一个很小的向上速度，脚踩水面
        if (waterWalk && p.isInWater()) {
            Vec3 v = p.getDeltaMovement();
            p.setDeltaMovement(v.x, Math.max(v.y, 0.10), v.z);
        }

        // 爬行者：贴墙且按跳跃时向上爬
        if (wallClimb && p.horizontalCollision && mc.options.keyJump.isDown()) {
            Vec3 v = p.getDeltaMovement();
            p.setDeltaMovement(v.x, Math.max(v.y, 0.16), v.z);
        }

        // 穿墙：关闭时恢复原 noPhysics 值
        if (!noClip && p.noPhysics && oldNoPhysics != p.noPhysics) {
            p.noPhysics = oldNoPhysics;
        }

        // 自动点击：每 2 tick 打一次准星目标（不改变视角）
        if (autoClick && clickCd == 0 && mc.gameMode != null) {
            Entity target = mc.crosshairPickEntity;
            if (target instanceof LivingEntity && target.isAlive()) {
                mc.gameMode.attack(p, target);
                p.swing(InteractionHand.MAIN_HAND, net.minecraft.world.item.component.SwingAnimation.DEFAULT, true);
                clickCd = 2;
            }
        }

        // 杀灵光环：锁定 4.5 格内最近的生物，2 tick 攻击一次
        if (killAura && clickCd == 0 && mc.gameMode != null) {
            LivingEntity best = null;
            double bestD = 20.25;
            for (Entity e : mc.level.entitiesForRendering()) {
                if (e == p || !(e instanceof LivingEntity le) || !le.isAlive()) continue;
                if (e instanceof Player pl && (pl.isCreative() || pl.isSpectator())) continue;
                double d = e.distanceToSqr(p);
                if (d < bestD) { bestD = d; best = le; }
            }
            if (best != null) {
                mc.gameMode.attack(p, best);
                p.swing(InteractionHand.MAIN_HAND, net.minecraft.world.item.component.SwingAnimation.DEFAULT, true);
                clickCd = 2;
            }
        }

        // 重锤光环：主手是重锤时，对 4 格内生物逐个攻击，6 tick 一次
        if (maceAura && auraCd == 0 && mc.gameMode != null
                && p.getMainHandItem().is(net.minecraft.world.item.Items.MACE)) {
            boolean hit = false;
            for (Entity e : mc.level.entitiesForRendering()) {
                if (e == p || !(e instanceof LivingEntity le) || !le.isAlive()) continue;
                if (e.distanceToSqr(p) > 16.0) continue;
                mc.gameMode.attack(p, e);
                hit = true;
            }
            if (hit) { p.swing(InteractionHand.MAIN_HAND, net.minecraft.world.item.component.SwingAnimation.DEFAULT, true); auraCd = 6; }
        }

        // 反击退：受击瞬间把攻击者往外推
        if (counterKnockback && p.hurtTime == 9 && p.getLastHurtByMob() != null) {
            Entity attacker = p.getLastHurtByMob();
            Vec3 away = p.position().subtract(attacker.position()).normalize();
            attacker.push(away.x * 0.45, 0.18, away.z * 0.45);
        }

        // 移动跳跃：起跳瞬间保留水平速度，避免跳跃后急停
        if (moveJump && mc.options.keyJump.isDown() && p.onGround()
                && p.getDeltaMovement().horizontalDistanceSqr() > 0.0025) {
            Vec3 v = p.getDeltaMovement();
            p.setDeltaMovement(v.x * 1.12, Math.max(v.y, 0.42), v.z * 1.12);
        }

        // 锁背：把视角锁到最近目标背后
        if (lockBack) {
            LivingEntity best = null;
            double bestD = 64.0;
            for (Entity e : mc.level.entitiesForRendering()) {
                if (e == p || !(e instanceof LivingEntity le) || !le.isAlive()) continue;
                double d = e.distanceToSqr(p);
                if (d < bestD) { bestD = d; best = le; }
            }
            if (best != null) p.setYRot(best.getYRot() + 180.0f);
        }

        // 无限光环：对 3.5 格内全部生物各打一次，4 tick 冷却
        if (infiniteAura && auraCd == 0 && mc.gameMode != null) {
            boolean hit = false;
            for (Entity e : mc.level.entitiesForRendering()) {
                if (e == p || !(e instanceof LivingEntity le) || !le.isAlive()) continue;
                if (e instanceof Player pl && (pl.isCreative() || pl.isSpectator())) continue;
                if (e.distanceToSqr(p) > 12.25) continue;
                mc.gameMode.attack(p, e);
                hit = true;
            }
            if (hit) {
                p.swing(InteractionHand.MAIN_HAND, net.minecraft.world.item.component.SwingAnimation.DEFAULT, true);
                auraCd = 4;
            }
        }

        // 刀刀暴击的客户端表现：攻击前起跳（真实暴击由服务端结算）
        if (autoCrit && p.onGround() && mc.options.keyAttack.isDown()) {
            p.jumpFromGround();
        }

        // 自动挖矿：4 格内找名字带 ore/debris 的方块，8 tick 挖一个
        if (autoMine && mineCd == 0 && mc.gameMode != null) {
            BlockPos best = null;
            double bestD = 25.0;
            BlockPos base = p.blockPosition();
            for (int dx = -4; dx <= 4; dx++) {
                for (int dy = -3; dy <= 3; dy++) {
                    for (int dz = -4; dz <= 4; dz++) {
                        BlockPos pos = base.offset(dx, dy, dz);
                        var st = mc.level.getBlockState(pos);
                        if (st.isAir()) continue;
                        String id = BuiltInRegistries.BLOCK.getKey(st.getBlock()).getPath().toLowerCase(Locale.ROOT);
                        if (!(id.contains("ore") || id.contains("debris") || id.contains("ancient"))) continue;
                        double d = pos.distSqr(base);
                        if (d < bestD) {
                            bestD = d;
                            best = pos;
                        }
                    }
                }
            }
            if (best != null) {
                com.daomu26.Daomu26Mod.LOGGER.info("自动挖矿目标 {}", best);
                boolean handled = false;
                try {
                    // 优先走 vanilla 命令通道（最稳，26.3 Fabric 的自定义 payload 在单人服上会误报不可发送）。
                    if (mc.player.connection != null
                            && mc.player.connection.getCommands().getRoot().getChild("dmauto") != null) {
                        mc.player.connection.sendCommand("dmauto " + best.getX() + " " + best.getY() + " " + best.getZ());
                        handled = true;
                    }
                } catch (Throwable ignored) {
                }
                if (!handled) {
                    try {
                        net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking.send(
                                new com.daomu26.AutoMinePayload(best));
                        handled = true;
                    } catch (Throwable ignored) {
                    }
                }
                if (!handled) {
                    // 远程原版服没有服务端结算，至少自动切到背包里的镐，避免空手挖矿只掉方块不掉矿。
                    try {
                        var inv = mc.player.getInventory();
                        var state = mc.level.getBlockState(best);
                        if (!inv.getSelectedItem().isCorrectToolForDrops(state)) {
                            for (int slot = 0; slot < 9; slot++) {
                                if (inv.getItem(slot).isCorrectToolForDrops(state)) {
                                    inv.setSelectedSlot(slot);
                                    break;
                                }
                            }
                        }
                    } catch (Throwable ignored) {
                    }
                    mc.gameMode.destroyBlock(best);
                }
                mineCd = 8;
            }
        }

        // 金苹果：饥饿值低于 18 时从背包找金苹果，切到当前快捷栏再吃
        if (autoEat && eatCd == 0 && p.getFoodData().getFoodLevel() < 18) {
            var inv = p.getInventory();
            int slot = inv.getSelectedSlot();
            for (int i = 0; i < 36; i++) {
                var st = inv.getItem(i);
                if (st.is(net.minecraft.world.item.Items.GOLDEN_APPLE)
                        || st.is(net.minecraft.world.item.Items.ENCHANTED_GOLDEN_APPLE)) {
                    if (i < 9) {
                        inv.setSelectedSlot(i);
                    } else {
                        var old = inv.getItem(slot);
                        inv.setItem(i, old);
                        inv.setItem(slot, st);
                        inv.setSelectedSlot(slot);
                    }
                    mc.gameMode.useItem(p, InteractionHand.MAIN_HAND);
                    eatCd = 40;
                    break;
                }
            }
        }

        // 自动回血：血量低于 50% 时优先用背包里的回血物品；
        // 单人/服务端模组/OP 的情况交给 HealSender 逐级选择，不伪造血量。
        if (healCd > 0) healCd--;
        if (GuiConfig.autoHeal && healCd == 0 && p.getHealth() <= p.getMaxHealth() * 0.5f
                && mc.gui.screen() == null) {
            HealSender.heal(mc);
            healCd = 80;
        }

        // 大陀螺 / 挥手
        if (spin) p.setYRot(p.getYRot() + 18.0f);
        if (swing && swingCd == 0) {
            p.swing(InteractionHand.MAIN_HAND, net.minecraft.world.item.component.SwingAnimation.DEFAULT, true);
            swingCd = 3;
        }

        // 拖尾
        if (trail && p.tickCount % 2 == 0) {
            mc.level.addParticle(ParticleTypes.END_ROD, p.getX(), p.getY() + 0.9, p.getZ(),
                    0.0, 0.01, 0.0);
        }

        // 跳跃圈：从地面起跳的瞬间画一圈
        boolean onGround = p.onGround();
        if (jumpCircle && wasOnGround && !onGround) {
            for (int i = 0; i < 24; i++) {
                double a = i * Math.PI * 2.0 / 24.0;
                mc.level.addParticle(ParticleTypes.CLOUD,
                        p.getX() + Math.cos(a) * 0.9, p.getY() + 0.05, p.getZ() + Math.sin(a) * 0.9,
                        0.0, 0.0, 0.0);
            }
        }
        wasOnGround = onGround;

        // 防水效果：水下给夜视 + 水下呼吸，只在本客户端生效
        if (waterVision && p.isInWater() && p.tickCount % 100 == 0) {
            p.addEffect(new net.minecraft.world.effect.MobEffectInstance(
                    net.minecraft.world.effect.MobEffects.NIGHT_VISION, 300, 0, false, false, false));
            p.addEffect(new net.minecraft.world.effect.MobEffectInstance(
                    net.minecraft.world.effect.MobEffects.WATER_BREATHING, 300, 0, false, false, false));
        }

        // 自动搭路：脚下空、再下一格有实体方块时，对着它上表面放方块
        if (autoScaffold && p.tickCount % 3 == 0 && mc.gameMode != null
                && p.getMainHandItem().getItem() instanceof net.minecraft.world.item.BlockItem) {
            BlockPos feet = p.blockPosition();
            BlockPos support = feet.below(2);
            if (mc.level.getBlockState(feet).isAir()
                    && !mc.level.getBlockState(support).isAir()) {
                var hit = new net.minecraft.world.phys.BlockHitResult(
                        net.minecraft.world.phys.Vec3.atCenterOf(support).add(0, 0.5, 0),
                        net.minecraft.core.Direction.UP, support, false);
                mc.gameMode.useItemOn(p, InteractionHand.MAIN_HAND, hit);
            }
        }

        // 无受伤击退：客户端把受击水平速度吃掉（服务端仍可能修正，单人存档最稳）
        if (noKnockback && p.hurtTime > 0) {
            Vec3 v = p.getDeltaMovement();
            p.setDeltaMovement(v.x * 0.2, v.y, v.z * 0.2);
        }
    }

    /** 自动攻击命中时调用：伤害粒子 / 命中特效都是纯客户端表现。 */
    public static void onAttack(net.minecraft.world.entity.LivingEntity target) {
        Minecraft mc = Minecraft.getInstance();
        if (target == null || mc.level == null) return;
        double x = target.getX();
        double y = target.getY() + target.getBbHeight() * 0.5;
        double z = target.getZ();
        if (damageParticles) {
            for (int i = 0; i < 6; i++) {
                mc.level.addParticle(ParticleTypes.CRIT,
                        x + (mc.player.getRandom().nextDouble() - 0.5) * 0.7,
                        y + (mc.player.getRandom().nextDouble() - 0.5) * 0.7,
                        z + (mc.player.getRandom().nextDouble() - 0.5) * 0.7,
                        0.0, 0.02, 0.0);
            }
        }
        if (hitEffects) {
            for (int i = 0; i < 8; i++) {
                double a = i * Math.PI * 2.0 / 8.0;
                mc.level.addParticle(ParticleTypes.SWEEP_ATTACK,
                        x + Math.cos(a) * 0.5, y, z + Math.sin(a) * 0.5,
                        0.0, 0.0, 0.0);
            }
        }
    }

    /** 聊天增强：只缓存最后一条客户端收到的消息，供 HUD 显示，不改原消息。 */
    public static void onChat(String message) {
        if (message != null && !message.isBlank()) {
            lastChat = message.length() > 80 ? message.substring(0, 80) + "…" : message;
        }
    }

    /** 一键取物：容器界面打开时，把容器里的每个槽位都快速移到背包。 */
    public static void takeAllFromContainer() {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null) return;
        if (!(mc.gui.screen() instanceof net.minecraft.client.gui.screens.inventory.AbstractContainerScreen<?> cs)
                || mc.gameMode == null) {
            if (mc.player != null) {
                mc.player.sendOverlayMessage(net.minecraft.network.chat.Component.literal(
                        "§e先打开一个箱子/容器，再点一键取物"));
            }
            return;
        }
        int moved = 0;
        int id = cs.getMenu().containerId;
        for (var slot : cs.getMenu().slots) {
            if (slot.container == mc.player.getInventory() || !slot.hasItem()) continue;
            mc.gameMode.handleContainerInput(id, slot.index, 0,
                    net.minecraft.world.inventory.ContainerInput.QUICK_MOVE, mc.player);
            moved++;
        }
        mc.player.sendOverlayMessage(net.minecraft.network.chat.Component.literal(
                "§bETC §7一键取物：已移动 " + moved + " 组"));
    }

    /** 游戏模式：单人存档里按 生存→创造→冒险→旁观 循环，不依赖 OP。 */
    public static void cycleGameMode(LocalPlayer p) {
        if (p == null) return;
        var current = p.gameMode();
        var next = switch (current) {
            case CREATIVE -> net.minecraft.world.level.GameType.SURVIVAL;
            case SURVIVAL -> net.minecraft.world.level.GameType.ADVENTURE;
            case ADVENTURE -> net.minecraft.world.level.GameType.SPECTATOR;
            default -> net.minecraft.world.level.GameType.CREATIVE;
        };
        CommandRunner.run("gamemode " + next.getSerializedName());
        p.sendOverlayMessage(net.minecraft.network.chat.Component.literal(
                "§bETC §7游戏模式 → " + next.getName()));
    }

    private static void sortInventory(LocalPlayer p) {
        if (p == null) return;
        var inv = p.getInventory();
        // 只做一次简单的同类合并：把空槽后的物品往前挪，不触碰盔甲/副手
        for (int i = 9; i < 36; i++) {
            if (inv.getItem(i).isEmpty()) {
                for (int j = i + 1; j < 36; j++) {
                    if (!inv.getItem(j).isEmpty()) {
                        inv.setItem(i, inv.getItem(j));
                        inv.setItem(j, net.minecraft.world.item.ItemStack.EMPTY);
                        break;
                    }
                }
            }
        }
        p.sendOverlayMessage(net.minecraft.network.chat.Component.literal("§bETC §7背包已整理"));
    }
}
