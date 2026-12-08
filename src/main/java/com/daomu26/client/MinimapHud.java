package com.daomu26.client;

import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.entity.animal.fish.WaterAnimal;
import net.minecraft.world.entity.ambient.AmbientCreature;
import net.minecraft.world.entity.npc.villager.AbstractVillager;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.block.state.BlockState;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;

/**
 * 小地图 + 玩家定位 HUD。
 *
 * <p>地图按客户端已加载区块的真实高度图绘制；只显示真实在线玩家（tab 列表白名单），
 * 假人/NPC 不进入定位。宝箱用微型箱子图标，查询过的遗迹用微型遗迹图标，
 * 当前 16×16 区块有边框，中心箭头跟随玩家朝向。</p>
 */
public final class MinimapHud {
    private static final int SIZE = 72;
    private static final int MAP = 64;
    /** 2×2 像素合并绘制；6400 次 fill 是旧版小地图掉帧的主因之一。 */
    private static final int MAP_STEP = 2;

    private static final int[] MAP_COLORS = new int[MAP * MAP];
    private static long lastMapUpdate = 0L;
    private static int lastMapX = Integer.MIN_VALUE;
    private static int lastMapZ = Integer.MIN_VALUE;

    private MinimapHud() {
    }

    public static void render(GuiGraphicsExtractor g, DeltaTracker deltaTracker) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.level == null) {
            return;
        }
        if (ClientModules.minimap) {
            StructureAutoScanner.tick(mc);
            drawMinimap(g, mc);
        }
        if (ClientModules.playerLocator) {
            drawPlayerLocator(g, mc);
        }
    }

    private static void drawMinimap(GuiGraphicsExtractor g, Minecraft mc) {
        int x = g.guiWidth() - SIZE - 6;
        int y = 6;
        updateMap(mc);
        g.fill(x - 2, y - 2, x + SIZE + 2, y + SIZE + 2, 0xDD071018);
        g.fill(x, y, x + SIZE, y + SIZE, 0xAA0B1620);

        LocalPlayer p = mc.player;
        int half = MAP / 2;
        int bx = (int) Math.floor(p.getX());
        int bz = (int) Math.floor(p.getZ());
        // 合并 2×2 像素，减少每帧 GUI 绘制调用。
        for (int px = 0; px < MAP; px += MAP_STEP) {
            for (int pz = 0; pz < MAP; pz += MAP_STEP) {
                int c = MAP_COLORS[px + pz * MAP];
                if (c != 0) {
                    g.fill(x + px, y + pz, Math.min(x + MAP, x + px + MAP_STEP),
                            Math.min(y + MAP, y + pz + MAP_STEP), c);
                }
            }
        }

        // 16×16 区块网格：细线，不遮住地形颜色。
        int startWx = bx - half;
        int startWz = bz - half;
        for (int wx = (startWx >> 4) << 4; wx <= bx + half; wx += 16) {
            int px = half + wx - bx;
            if (px >= 0 && px < MAP) g.fill(x + px, y, x + px + 1, y + MAP, 0x22000000);
        }
        for (int wz = (startWz >> 4) << 4; wz <= bz + half; wz += 16) {
            int pz = half + wz - bz;
            if (pz >= 0 && pz < MAP) g.fill(x, y + pz, x + MAP, y + pz + 1, 0x22000000);
        }
        // 当前区块边框
        int chunkLeft = half + ((bx >> 4) << 4) - bx;
        int chunkTop = half + ((bz >> 4) << 4) - bz;
        int chunkRight = Math.min(MAP, chunkLeft + 16);
        int chunkBottom = Math.min(MAP, chunkTop + 16);
        if (chunkLeft >= 0 && chunkTop >= 0 && chunkRight > chunkLeft && chunkBottom > chunkTop) {
            g.fill(x + chunkLeft, y + chunkTop, x + chunkRight, y + chunkTop + 1, 0xAAFFFFFF);
            g.fill(x + chunkLeft, y + chunkBottom - 1, x + chunkRight, y + chunkBottom, 0xAAFFFFFF);
            g.fill(x + chunkLeft, y + chunkTop, x + chunkLeft + 1, y + chunkBottom, 0xAAFFFFFF);
            g.fill(x + chunkRight - 1, y + chunkTop, x + chunkRight, y + chunkBottom, 0xAAFFFFFF);
        }

        // 宝箱：微型箱子图标（只取最近 64 个，避免大量箱子时每帧遍历全部）
        List<ChestTracker.Chest> nearbyChests = ChestTracker.nearest(48);
        for (ChestTracker.Chest chest : nearbyChests) {
            int px = half + (chest.pos().getX() - bx);
            int pz = half + (chest.pos().getZ() - bz);
            if (px >= 2 && px < MAP - 2 && pz >= 2 && pz < MAP - 2) {
                drawChestIcon(g, x + px - 2, y + pz - 2, 0xFFFFD34D);
            }
        }

        // 动物/村民/敌对生物：画 5×5 像素剪影（牛/羊/猪/鸡/村民/怪），不再只是色点。
        List<LivingEntity> mobs = new ArrayList<>();
        for (Entity e : mc.level.entitiesForRendering()) {
            if (!(e instanceof LivingEntity) || e == p || !e.isAlive()) {
                continue;
            }
            if (e.distanceToSqr(p) > 48.0 * 48.0) {
                continue;
            }
            if (entityDotColor(e) != 0) {
                mobs.add((LivingEntity) e);
            }
        }
        mobs.sort(Comparator.comparingDouble(e -> e.distanceToSqr(p)));
        int passiveCount = 0;
        for (int i = 0; i < Math.min(24, mobs.size()); i++) {
            LivingEntity e = mobs.get(i);
            int c = entityDotColor(e);
            if (c == 0) {
                continue;
            }
            int px = half + ((int) e.getX() - bx);
            int pz = half + ((int) e.getZ() - bz);
            if (px < 3 || px >= MAP - 3 || pz < 3 || pz >= MAP - 3) {
                continue;
            }
            if (!(e instanceof Enemy)) {
                passiveCount++;
            }
            drawMobIcon(g, e, x + px - 3, y + pz - 3, c);
        }

        // 遗迹/村庄：按类型画不同缩略图（房子/金字塔/要塞/船/传送门/下界要塞/末地塔）。
        List<StructureMarkers.Mark> marks = StructureMarkers.list();
        marks.sort(Comparator.comparingDouble(m -> m.pos().distSqr(p.blockPosition())));
        int edgeMarks = 0;
        for (int i = 0; i < Math.min(12, marks.size()); i++) {
            StructureMarkers.Mark mark = marks.get(i);
            int dx = mark.pos().getX() - bx;
            int dz = mark.pos().getZ() - bz;
            int px = half + dx;
            int pz = half + dz;
            int c = mark.color();
            if (px >= 4 && px < MAP - 4 && pz >= 4 && pz < MAP - 4) {
                drawStructureIcon(g, mark.id(), x + px - 4, y + pz - 4, c);
            } else if (edgeMarks < 7) {
                // 远处已知结构也给出边缘方向小图标，否则超过 80 格后小地图上完全看不到村庄/遗迹。
                double ang = Math.atan2(dz, dx);
                int radius = half - 6;
                int ex = Math.max(5, Math.min(MAP - 6,
                        half + (int) Math.round(Math.cos(ang) * radius)));
                int ez = Math.max(5, Math.min(MAP - 6,
                        half + (int) Math.round(Math.sin(ang) * radius)));
                drawStructureIcon(g, mark.id(), x + ex - 4, y + ez - 4, c);
                edgeMarks++;
            }
        }

        // 目标指引：青色菱形
        BlockPos target = WaypointGuide.target();
        if (target != null) {
            int px = half + (target.getX() - bx);
            int pz = half + (target.getZ() - bz);
            if (px >= 0 && px < MAP && pz >= 0 && pz < MAP) {
                g.fill(x + px - 2, y + pz - 1, x + px + 3, y + pz + 1, 0xFF35D6FF);
                g.fill(x + px - 1, y + pz - 2, x + px + 2, y + pz + 2, 0xFF35D6FF);
            }
        }

        // 真实玩家点：自己绿色，其他真人蓝色；假人不显示。
        for (Player other : mc.level.players()) {
            if (!PlayerFilter.isRealPlayer(mc, other)) continue;
            int px = half + ((int) other.getX() - bx);
            int pz = half + ((int) other.getZ() - bz);
            if (px >= 0 && px < MAP && pz >= 0 && pz < MAP) {
                int color = other == p ? 0xFF6BF0A5 : 0xFF6FC8FF;
                g.fill(x + px - 2, y + pz - 2, x + px + 3, y + pz + 3, 0xDD071018);
                g.fill(x + px - 1, y + pz - 1, x + px + 2, y + pz + 2, color);
                if (other != p && other.distanceToSqr(p) < 24 * 24) {
                    g.text(mc.font, other.getName().getString(), x + px + 4, y + pz - 3, 0xDDDFF6FF, true);
                }
            }
        }

        // 中心朝向箭头：按 yaw 8 方向旋转，N 在上。
        String arrow = faceArrow(p.getYRot());
        g.text(mc.font, arrow, x + half - 3, y + half - 4, 0xFFFFFFFF, true);
        g.fill(x + half, y + half, x + half + 1, y + half + 1, 0xFFFFFFFF);
        g.text(mc.font, "N", x + half - 2, y + 1, 0xFFFFFFFF, true);
        // 坐标交给左上角 HUD；小地图底部只留一行统计，保持 72px 干净。
        String info = "箱" + nearbyChests.size() + " 兽" + passiveCount + " 遗" + marks.size();
        g.text(mc.font, info, x + (MAP - mc.font.width(info)) / 2,
                y + SIZE - 9, 0xFFFFD34D, false);
    }

    /** 小地图生物点颜色：村民金、动物绿、敌对红；其他不画。 */
    private static int entityDotColor(Entity e) {
        if (e instanceof AbstractVillager) {
            return 0xFFFFD34D;
        }
        if (e instanceof Animal || e instanceof WaterAnimal || e instanceof AmbientCreature) {
            return 0xFF6BF0A5;
        }
        if (e instanceof Enemy) {
            return 0xFFFF6B6B;
        }
        // 模组生物/中立生物：以前这里返回 0，外部模组的自定义 Mob 在小地图上直接消失。
        if (e instanceof LivingEntity) {
            return 0xFFB388FF;
        }
        return 0;
    }

    /** 5×5 生物剪影：村民有鼻子，动物有身体和四条腿，敌对生物有红色尖角。 */
    private static void drawMobIcon(GuiGraphicsExtractor g, LivingEntity e, int x, int y, int color) {
        g.fill(x, y, x + 7, y + 7, 0xB3071018);
        if (e instanceof AbstractVillager) {
            g.fill(x + 2, y + 1, x + 5, y + 3, color);       // 头
            g.fill(x + 1, y + 3, x + 6, y + 6, 0xFF6B5A3A);  // 袍
            g.fill(x + 2, y + 4, x + 5, y + 6, color);       // 衣服亮边
            g.fill(x + 3, y + 2, x + 4, y + 3, 0xFF5A3B1A);  // 鼻子
        } else if (e instanceof Enemy) {
            g.fill(x + 1, y + 1, x + 6, y + 2, 0xFFFF3B3B);  // 角
            g.fill(x + 2, y + 1, x + 5, y + 5, color);       // 头
            g.fill(x + 2, y + 2, x + 3, y + 3, 0xFF071018);  // 眼
            g.fill(x + 4, y + 2, x + 5, y + 3, 0xFF071018);
            g.fill(x + 2, y + 5, x + 5, y + 6, 0xFF3B1A1A);  // 嘴
        } else {
            int body = color;
            g.fill(x + 1, y + 2, x + 6, y + 5, body);        // 身体
            g.fill(x + 4, y + 1, x + 6, y + 3, body);        // 头
            g.fill(x + 5, y + 1, x + 6, y + 2, 0xFFF4E7C3);  // 耳朵/角
            g.fill(x + 1, y + 5, x + 2, y + 7, 0xFF3B2B1A);  // 腿
            g.fill(x + 4, y + 5, x + 5, y + 7, 0xFF3B2B1A);
            g.fill(x + 2, y + 3, x + 3, y + 4, 0x55000000);  // 斑纹
            if (color == 0xFFB388FF) {
                g.fill(x + 2, y + 1, x + 3, y + 2, 0xFFE6D7FF); // 模组生物标记角
            }
        }
    }

    /** 结构缩略图：不同类型的遗迹用不同像素轮廓，避免所有遗迹都像一个白心菱形。 */
    private static void drawStructureIcon(GuiGraphicsExtractor g, String id, int x, int y, int color) {
        g.fill(x, y, x + 9, y + 9, 0xD9071018);
        String k = id == null ? "" : id;
        if (k.contains("village")) {
            // 村庄缩略图：三栋房子 + 小路，而不是单个通用房屋点
            // 左侧大屋
            g.fill(x + 0, y + 3, x + 4, y + 4, color);
            g.fill(x + 1, y + 4, x + 4, y + 7, 0xFFE8D6A8);
            g.fill(x + 2, y + 5, x + 3, y + 7, 0xFF5A3B1A);
            // 右侧高屋
            g.fill(x + 4, y + 1, x + 8, y + 2, color);
            g.fill(x + 5, y + 2, x + 8, y + 5, 0xFFE8D6A8);
            g.fill(x + 6, y + 3, x + 7, y + 5, 0xFF5A3B1A);
            // 中间小路/广场
            g.fill(x + 3, y + 7, x + 7, y + 8, 0xFF8A6A3A);
            g.fill(x + 4, y + 6, x + 6, y + 7, color);
        } else if (k.contains("pyramid") || k.contains("temple")) {
            // 金字塔/神庙：三级台阶
            g.fill(x + 4, y + 1, x + 5, y + 2, color);
            g.fill(x + 3, y + 2, x + 6, y + 3, color);
            g.fill(x + 2, y + 3, x + 7, y + 4, color);
            g.fill(x + 1, y + 4, x + 8, y + 7, 0xFFB98A4A);
            g.fill(x + 4, y + 5, x + 5, y + 7, 0xFF2A1608);
        } else if (k.contains("monument")) {
            // 海底神殿：圆顶 + 门廊
            g.fill(x + 3, y + 1, x + 6, y + 2, color);
            g.fill(x + 2, y + 2, x + 7, y + 4, color);
            g.fill(x + 1, y + 4, x + 8, y + 7, 0xFF2C7F86);
            g.fill(x + 4, y + 4, x + 5, y + 7, 0xFF062A2E);
        } else if (k.contains("stronghold")) {
            // 要塞：砖墙 + 两座塔
            g.fill(x + 1, y + 1, x + 3, y + 7, color);
            g.fill(x + 6, y + 1, x + 8, y + 7, color);
            g.fill(x + 3, y + 3, x + 6, y + 7, 0xFF7D8794);
            g.fill(x + 4, y + 4, x + 5, y + 7, 0xFF20262E);
        } else if (k.contains("mineshaft")) {
            // 矿井：拱形坑道 + 铁轨
            g.fill(x + 1, y + 3, x + 2, y + 7, color);
            g.fill(x + 7, y + 3, x + 8, y + 7, color);
            g.fill(x + 2, y + 3, x + 7, y + 4, color);
            g.fill(x + 3, y + 5, x + 6, y + 6, 0xFF8A8A8A);
            g.fill(x + 2, y + 6, x + 7, y + 7, 0xFF5A3B1A);
        } else if (k.contains("shipwreck")) {
            // 沉船：船体 + 桅杆
            g.fill(x + 1, y + 4, x + 8, y + 6, color);
            g.fill(x + 2, y + 6, x + 7, y + 7, 0xFF5A3B1A);
            g.fill(x + 4, y + 1, x + 5, y + 4, 0xFFE8D6A8);
            g.fill(x + 2, y + 2, x + 4, y + 3, 0xFFE8D6A8);
        } else if (k.contains("ruined_portal")) {
            // 废弃传送门：拱门 + 紫色门芯
            g.fill(x + 2, y + 1, x + 3, y + 7, color);
            g.fill(x + 6, y + 1, x + 7, y + 7, color);
            g.fill(x + 3, y + 1, x + 6, y + 2, color);
            g.fill(x + 4, y + 3, x + 5, y + 6, 0xFFB96BFF);
        } else if (k.contains("fortress")) {
            // 下界要塞：黑红城墙 + 两座塔
            g.fill(x + 1, y + 2, x + 3, y + 7, 0xFF6B1E1E);
            g.fill(x + 6, y + 2, x + 8, y + 7, 0xFF6B1E1E);
            g.fill(x + 3, y + 4, x + 6, y + 7, color);
            g.fill(x + 3, y + 1, x + 4, y + 3, color);
            g.fill(x + 5, y + 1, x + 6, y + 3, color);
        } else if (k.contains("bastion")) {
            // 堡垒遗迹：厚重塔楼
            g.fill(x + 2, y + 1, x + 7, y + 7, color);
            g.fill(x + 1, y + 3, x + 8, y + 4, 0xFF8A5A2A);
            g.fill(x + 3, y + 4, x + 4, y + 7, 0xFF2A1608);
            g.fill(x + 5, y + 4, x + 6, y + 7, 0xFF2A1608);
        } else if (k.contains("end_city")) {
            // 末地城：高塔 + 侧翼
            g.fill(x + 3, y + 1, x + 6, y + 7, color);
            g.fill(x + 1, y + 4, x + 3, y + 6, 0xFFB96BFF);
            g.fill(x + 6, y + 4, x + 8, y + 6, 0xFFB96BFF);
            g.fill(x + 4, y + 2, x + 5, y + 3, 0xFF2A0B3A);
        } else if (k.contains("ancient_city")) {
            // 远古城市：深板岩城门
            g.fill(x + 1, y + 2, x + 8, y + 3, 0xFF5A6B7A);
            g.fill(x + 1, y + 3, x + 2, y + 7, 0xFF3A4652);
            g.fill(x + 7, y + 3, x + 8, y + 7, 0xFF3A4652);
            g.fill(x + 3, y + 4, x + 6, y + 7, 0xFF182A36);
            g.fill(x + 4, y + 5, x + 5, y + 7, color);
        } else if (k.contains("mansion")) {
            // 林地府邸：大屋顶 + 多窗
            g.fill(x + 1, y + 3, x + 8, y + 4, color);
            g.fill(x + 2, y + 4, x + 7, y + 7, 0xFF6B4A2A);
            g.fill(x + 2, y + 5, x + 3, y + 6, 0xFFFFD34D);
            g.fill(x + 5, y + 5, x + 6, y + 6, 0xFFFFD34D);
            g.fill(x + 4, y + 5, x + 5, y + 7, 0xFF2A1608);
        } else if (k.contains("outpost")) {
            // 掠夺者前哨站：高塔 + 旗帜
            g.fill(x + 3, y + 2, x + 6, y + 7, color);
            g.fill(x + 2, y + 4, x + 7, y + 5, 0xFF5A3B1A);
            g.fill(x + 5, y + 1, x + 6, y + 4, 0xFFE8D6A8);
            g.fill(x + 6, y + 1, x + 8, y + 2, 0xFFB03A3A);
        } else {
            // 通用遗迹：小菱形 + 白心，保留原来的识别性
            g.fill(x + 3, y + 2, x + 6, y + 3, color);
            g.fill(x + 2, y + 3, x + 7, y + 4, color);
            g.fill(x + 3, y + 4, x + 6, y + 6, color);
            g.fill(x + 4, y + 4, x + 5, y + 5, 0xFFFFFFFF);
        }
    }

    private static void drawChestIcon(GuiGraphicsExtractor g, int x, int y, int color) {
        g.fill(x, y, x + 5, y + 4, 0xCC071018);
        g.fill(x, y + 1, x + 5, y + 4, color);
        g.fill(x, y + 1, x + 5, y + 2, 0xFFFFF2B0);
        g.fill(x + 2, y + 2, x + 3, y + 3, 0xFF6A4A12);
    }

    private static void updateMap(Minecraft mc) {
        LocalPlayer p = mc.player;
        int bx = (int) Math.floor(p.getX());
        int bz = (int) Math.floor(p.getZ());
        long now = System.currentTimeMillis();
        if (now - lastMapUpdate < 1000L
                && Math.abs(bx - lastMapX) < 8 && Math.abs(bz - lastMapZ) < 8) {
            return;
        }
        lastMapUpdate = now;
        lastMapX = bx;
        lastMapZ = bz;
        int half = MAP / 2;
        for (int px = 0; px < MAP; px++) {
            for (int pz = 0; pz < MAP; pz++) {
                int wx = bx - half + px;
                int wz = bz - half + pz;
                try {
                    int y = mc.level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, wx, wz);
                    BlockState st = mc.level.getBlockState(new BlockPos(wx, Math.max(mc.level.getMinY(), y - 1), wz));
                    MAP_COLORS[px + pz * MAP] = colorOf(st);
                } catch (Throwable ignored) {
                    MAP_COLORS[px + pz * MAP] = 0;
                }
            }
        }
    }

    private static int colorOf(BlockState state) {
        String id = BuiltInRegistries.BLOCK.getKey(state.getBlock()).getPath().toLowerCase(Locale.ROOT);
        if (id.contains("water") || id.contains("ice")) return 0xCC2F6FA8;
        if (id.contains("lava")) return 0xCCFF6A1A;
        if (id.contains("grass") || id.contains("moss")) return 0xCC4E9B45;
        if (id.contains("leaves")) return 0xCC2E6B38;
        if (id.contains("sand") || id.contains("dirt") || id.contains("path")) return 0xCCB79A62;
        if (id.contains("snow")) return 0xCCEAF4FF;
        if (id.contains("deepslate") || id.contains("stone") || id.contains("cobble")) return 0xCC727A82;
        if (id.contains("plank") || id.contains("log") || id.contains("wood")) return 0xCC8A6843;
        if (id.contains("netherrack") || id.contains("crimson")) return 0xCC7A3B3B;
        if (id.contains("ore")) return 0xCCB8A15A;
        return 0xCC566B55;
    }

    private static void drawPlayerLocator(GuiGraphicsExtractor g, Minecraft mc) {
        LocalPlayer p = mc.player;
        List<Player> players = new ArrayList<>();
        for (Player other : mc.level.players()) {
            if (other != p && PlayerFilter.isRealPlayer(mc, other)) {
                players.add(other);
            }
        }
        players.sort(Comparator.comparingDouble(e -> e.distanceToSqr(p)));
        // 单人/附近没人时不画空条，避免屏幕顶部一直挂一条“没有真人玩家”遮挡视野。
        if (players.isEmpty()) {
            return;
        }
        int w = Math.min(210, g.guiWidth() - 150);
        int x = (g.guiWidth() - w) / 2;
        int y = 4;
        g.fill(x, y, x + w, y + 17, 0xCC071018);
        g.fill(x, y, x + 2, y + 17, GuiConfig.themeColor());
        String head = "玩家定位";
        g.text(mc.font, head, x + 6, y + 4, 0xFF6FC8FF, false);
        int tx = x + 52;
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < Math.min(2, players.size()); i++) {
            Player q = players.get(i);
            int d = (int) Math.sqrt(q.distanceToSqr(p));
            sb.append(arrow(p, q)).append(q.getName().getString()).append(" ").append(d).append("m  ");
        }
        String line = sb.toString().trim();
        if (mc.font.width(line) > w - 58) line = mc.font.plainSubstrByWidth(line, w - 62) + "…";
        g.text(mc.font, line, tx, y + 4, 0xFFEAF2FF, false);
    }

    private static String facing(float yaw) {
        int idx = (int) Math.round(((yaw % 360) + 360) % 360 / 45.0) & 7;
        return switch (idx) {
            case 0 -> "S";
            case 1 -> "SW";
            case 2 -> "W";
            case 3 -> "NW";
            case 4 -> "N";
            case 5 -> "NE";
            case 6 -> "E";
            default -> "SE";
        };
    }

    private static String faceArrow(float yaw) {
        int idx = (int) Math.round(((yaw % 360) + 360) % 360 / 45.0) & 7;
        return switch (idx) {
            case 0 -> "↓";
            case 1 -> "↙";
            case 2 -> "←";
            case 3 -> "↖";
            case 4 -> "↑";
            case 5 -> "↗";
            case 6 -> "→";
            default -> "↘";
        };
    }

    private static String arrow(LocalPlayer p, Player q) {
        double dx = q.getX() - p.getX();
        double dz = q.getZ() - p.getZ();
        double angle = Math.toDegrees(Math.atan2(dx, dz)) - p.getYRot();
        int idx = (int) Math.round(angle / 45.0) & 7;
        return switch (idx) {
            case 0 -> "↑";
            case 1 -> "↗";
            case 2 -> "→";
            case 3 -> "↘";
            case 4 -> "↓";
            case 5 -> "↙";
            case 6 -> "←";
            default -> "↖";
        };
    }
}
