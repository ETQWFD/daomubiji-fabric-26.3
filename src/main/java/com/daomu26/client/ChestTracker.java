package com.daomu26.client;

import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.entity.BarrelBlockEntity;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.block.entity.ShulkerBoxBlockEntity;
import net.minecraft.world.level.chunk.LevelChunk;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * 宝箱寻迹（v1.83）：扫描客户端已加载的箱子/木桶/潜影盒方块实体。
 *
 * <p>它只能看到客户端已经收到的区块；不会请求服务端下发隐藏坐标，
 * 也不会把未加载的宝藏“猜”出来。小地图和屏幕图标共用这份列表。</p>
 */
public final class ChestTracker {
    public record Chest(BlockPos pos, String label) {
    }

    private static final List<Chest> CHESTS = new ArrayList<>();
    private static int tick = 0;

    /** 单次最多保留的箱子数；大量箱子的存档只保留最近的，避免每帧遍历几千个。 */
    private static final int MAX_CHESTS = 320;
    /** 扫描 9×9 区块；每 40 tick（约 2 秒）一次，不再每帧/每秒全量扫。 */
    private static final int SCAN_RADIUS = 4;
    private static final int SCAN_INTERVAL = 40;

    private ChestTracker() {
    }

    /** 返回按距离排序的快照；调用方直接遍历，不要修改。 */
    public static List<Chest> chests() {
        synchronized (CHESTS) {
            return new ArrayList<>(CHESTS);
        }
    }

    /** 只要最近的 N 个，避免 HUD/小地图在箱子多时画几千个图标。 */
    public static List<Chest> nearest(int limit) {
        synchronized (CHESTS) {
            if (limit >= CHESTS.size()) return new ArrayList<>(CHESTS);
            return new ArrayList<>(CHESTS.subList(0, Math.max(0, limit)));
        }
    }

    public static int count() {
        synchronized (CHESTS) {
            return CHESTS.size();
        }
    }

    public static void tick(Minecraft mc) {
        if (!ClientModules.chestTracker || mc.player == null || mc.level == null) {
            synchronized (CHESTS) {
                CHESTS.clear();
            }
            return;
        }
        if (++tick % SCAN_INTERVAL != 0) {
            return;
        }
        List<Chest> next = new ArrayList<>();
        Set<BlockPos> seen = new HashSet<>();
        try {
            int pcx = mc.player.blockPosition().getX() >> 4;
            int pcz = mc.player.blockPosition().getZ() >> 4;
            for (int cx = pcx - SCAN_RADIUS; cx <= pcx + SCAN_RADIUS; cx++) {
                for (int cz = pcz - SCAN_RADIUS; cz <= pcz + SCAN_RADIUS; cz++) {
                    // hasChunk 为 false 时不调用 getChunk，避免扫描把远处区块同步加载出来。
                    if (!mc.level.hasChunk(cx, cz)) {
                        continue;
                    }
                    LevelChunk chunk = mc.level.getChunk(cx, cz);
                    if (chunk == null) {
                        continue;
                    }
                    for (BlockEntity be : chunk.getBlockEntities().values()) {
                        addChest(mc, be, next, seen);
                    }
                }
            }
        } catch (Throwable ignored) {
            // 客户端区块未就绪时保留上一轮结果，下一轮再扫
        }
        BlockPos player = mc.player.blockPosition();
        next.sort(java.util.Comparator.comparingDouble(c -> c.pos().distSqr(player)));
        if (next.size() > MAX_CHESTS) {
            next = new ArrayList<>(next.subList(0, MAX_CHESTS));
        }
        synchronized (CHESTS) {
            CHESTS.clear();
            CHESTS.addAll(next);
        }
    }

    private static void addChest(Minecraft mc, BlockEntity be, List<Chest> out, Set<BlockPos> seen) {
        if (be == null || be.isRemoved()) {
            return;
        }
        String label;
        if (be instanceof ChestBlockEntity) {
            label = "箱子";
        } else if (be instanceof BarrelBlockEntity) {
            label = "木桶";
        } else if (be instanceof ShulkerBoxBlockEntity) {
            label = "潜影盒";
        } else {
            return;
        }
        BlockPos pos = be.getBlockPos();
        if (mc.player == null || mc.player.blockPosition().distSqr(pos) > 96.0 * 96.0) {
            return;
        }
        if (seen.add(pos)) {
            out.add(new Chest(pos, label));
        }
    }
}
