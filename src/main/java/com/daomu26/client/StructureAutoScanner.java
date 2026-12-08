package com.daomu26.client;

import com.daomu26.StructureQueryPayload;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.status.ChunkStatus;

import java.util.ArrayDeque;
import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * 小地图遗迹自动扫描：
 * 1) 先扫客户端已加载区块里的 structure starts（如果服务器下发了）；
 * 2) 单人/房主用集成服务端，好友服用 StructureQueryPayload，按类型查最近结构。
 * 纯原版远程服没有结构数据，只能等服务器装同款 mod；不会伪造坐标。
 */
public final class StructureAutoScanner {
    private static final long QUERY_INTERVAL_MS = 30_000L;
    private static final int QUERY_RADIUS_CHUNKS = 8;
    private static final int QUERY_MOVE_BLOCKS = 256;

    private static final Map<Integer, String> PENDING = new HashMap<>();
    private static final AtomicInteger NEXT_REQUEST = new AtomicInteger(500_000);
    private static long lastQuery = 0L;
    /** 服务端结构查询逐个排队，避免 20 个 findNearestMapStructure 在同一 tick 卡服。 */
    private static final ArrayDeque<String> QUERY_QUEUE = new ArrayDeque<>();
    private static long lastQueryStep = 0L;
    private static long lastChunkScan = 0L;
    private static int lastX = Integer.MIN_VALUE;
    private static int lastZ = Integer.MIN_VALUE;
    private static String lastDim = "";
    private static ClientLevel lastLevel;

    private StructureAutoScanner() {
    }

    public static void tick(Minecraft mc) {
        if (mc.player == null || mc.level == null) {
            return;
        }
        // 换世界/换维度时清掉上一张地图的结构点，避免主世界村庄出现在下界小地图上。
        if (mc.level != lastLevel) {
            lastLevel = mc.level;
            StructureMarkers.clear();
            QUERY_QUEUE.clear();
            lastQuery = 0L;
            lastQueryStep = 0L;
            lastChunkScan = 0L;
        }
        String dimId = mc.level.dimension().identifier().toString();
        long now = System.currentTimeMillis();
        if (now - lastChunkScan >= 1000L) {
            lastChunkScan = now;
            scanLoadedChunks(mc);
        }
        // 单机查询逐个发，每 350ms 一个；20 个结构约 7 秒走完，服务器不会一次性卡住。
        if (mc.hasSingleplayerServer() && !QUERY_QUEUE.isEmpty() && now - lastQueryStep >= 350L) {
            lastQueryStep = now;
            String id = QUERY_QUEUE.pollFirst();
            if (id != null) {
                LocalServerBridge.findNearestStructure(id, pos -> {
                    if (pos != null) add(id, pos);
                });
            }
        }
        String dim = mc.level.dimension().identifier().toString();
        int px = mc.player.getBlockX();
        int pz = mc.player.getBlockZ();
        boolean moved = Math.abs(px - lastX) >= QUERY_MOVE_BLOCKS || Math.abs(pz - lastZ) >= QUERY_MOVE_BLOCKS;
        if (now - lastQuery < QUERY_INTERVAL_MS && !moved && dim.equals(lastDim)) {
            return;
        }
        lastQuery = now;
        lastX = px;
        lastZ = pz;
        lastDim = dim;

        int dimKind = StructureCatalog.dimensionOf(dimId);
        if (mc.hasSingleplayerServer()) {
            QUERY_QUEUE.clear();
            // 只查询当前维度存在的结构：主世界不查下界要塞/末地城，下界不查村庄/要塞。
            for (StructureCatalog.Entry entry : StructureCatalog.forDimension(dimKind)) {
                QUERY_QUEUE.addLast(entry.id());
            }
        } else if (ClientPlayNetworking.canSend(StructureQueryPayload.TYPE)) {
            for (StructureCatalog.Entry entry : StructureCatalog.forDimension(dimKind)) {
                int request = NEXT_REQUEST.incrementAndGet();
                PENDING.put(request, entry.id());
                try {
                    ClientPlayNetworking.send(new StructureQueryPayload(request, entry.id()));
                } catch (Throwable ignored) {
                    PENDING.remove(request);
                }
            }
        }
    }

    /** 服务端查询回包；请求号不在本类里就说明是定位界面自己发的，忽略。 */
    public static void accept(int requestId, String structureId, boolean found, int x, int y, int z) {
        String id = PENDING.remove(requestId);
        if (id == null || !found) {
            return;
        }
        add(id, new BlockPos(x, y, z));
    }

    private static void add(String id, BlockPos pos) {
        StructureMarkers.add(id, StructureCatalog.name(id), pos, StructureCatalog.color(id));
    }

    /** 读取客户端已加载区块的 structure starts；没有数据时静默跳过。 */
    private static void scanLoadedChunks(Minecraft mc) {
        try {
            ClientLevel level = mc.level;
            var registry = level.registryAccess().lookupOrThrow(Registries.STRUCTURE);
            var center = mc.player.chunkPosition();
            for (int dx = -QUERY_RADIUS_CHUNKS; dx <= QUERY_RADIUS_CHUNKS; dx++) {
                for (int dz = -QUERY_RADIUS_CHUNKS; dz <= QUERY_RADIUS_CHUNKS; dz++) {
                    LevelChunk chunk = level.getChunkSource().getChunk(
                            center.x() + dx, center.z() + dz, ChunkStatus.FULL, false);
                    if (chunk == null) {
                        continue;
                    }
                    for (var start : chunk.getAllStarts().values()) {
                        if (start == null || !start.isValid()) {
                            continue;
                        }
                        var key = registry.getKey(start.getStructure());
                        if (key != null) {
                            add(key.toString(), start.getBoundingBox().getCenter());
                        }
                    }
                }
            }
        } catch (Throwable ignored) {
            // 某些服务端不下发结构数据，交给服务端查询兜底。
        }
    }
}
