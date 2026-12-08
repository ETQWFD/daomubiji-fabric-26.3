package com.daomu26.client;

import net.minecraft.core.BlockPos;

import java.util.ArrayList;
import java.util.List;

/** 已查询到的遗迹/结构点，小地图用微型图标显示。 */
public final class StructureMarkers {
    public record Mark(String id, String name, BlockPos pos, int color) {
    }

    private static final List<Mark> MARKS = new ArrayList<>();

    private StructureMarkers() {
    }

    public static void add(String name, BlockPos pos, int color) {
        add("", name, pos, color);
    }

    public static void add(String id, String name, BlockPos pos, int color) {
        if (pos == null) return;
        String kind = id == null ? "" : id;
        synchronized (MARKS) {
            // 同一结构不同查询可能返回相差几格的中心点，按名称+32 格内去重。
            boolean existed = MARKS.stream()
                    .anyMatch(m -> m.name().equals(name) && m.pos().distSqr(pos) < 32.0 * 32.0);
            MARKS.removeIf(m -> m.name().equals(name) && m.pos().distSqr(pos) < 32.0 * 32.0);
            MARKS.add(new Mark(kind, name == null ? "遗迹" : name, pos.immutable(), color));
            if (!existed) {
                com.daomu26.Daomu26Mod.LOGGER.info("结构点 {} @ {} {} {}", name, pos.getX(), pos.getY(), pos.getZ());
            }
            while (MARKS.size() > 64) MARKS.remove(0);
        }
    }

    public static List<Mark> list() {
        synchronized (MARKS) {
            return new ArrayList<>(MARKS);
        }
    }

    public static void clear() {
        synchronized (MARKS) {
            MARKS.clear();
        }
    }
}
