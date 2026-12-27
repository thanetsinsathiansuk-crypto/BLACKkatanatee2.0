package com.blackkatana.server;

import com.blackkatana.Config;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;

import java.util.*;

/** ทำลายบล็อกแบบแบ่งงานหลาย tick เพื่อไม่ให้เซิร์ฟเวอร์ค้าง */
public final class BlockDestroyer {
    private BlockDestroyer() {}

    private static final Map<ServerLevel, LinkedHashSet<BlockPos>> QUEUE = new HashMap<>();
    private static final List<Crater> CRATERS = new ArrayList<>();
    private static final Map<Integer, int[][]> COLUMNS = new HashMap<>();

    public static void add(ServerLevel level, BlockPos pos) {
        QUEUE.computeIfAbsent(level, k -> new LinkedHashSet<>()).add(pos);
    }

    public static void crater(ServerLevel level, BlockPos center, int radius) {
        CRATERS.add(new Crater(level, center, radius));
    }

    public static void clear() {
        QUEUE.clear();
        CRATERS.clear();
    }

    private static void destroy(ServerLevel level, BlockPos pos) {
        if (level.getChunkSource().getChunkNow(pos.getX() >> 4, pos.getZ() >> 4) == null) return;
        BlockState state = level.getBlockState(pos);
        if (state.isAir()) return;
        if (!Config.BREAK_UNBREAKABLE && state.getDestroySpeed(level, pos) < 0) return;
        // 2 = ส่งให้ client, 16 = ไม่อัปเดตรูปทรงข้างเคียง, 32 = ไม่ดรอปไอเทม
        level.setBlock(pos, Blocks.AIR.defaultBlockState(), 2 | 16 | 32);
    }

    public static void tick() {
        long end = System.nanoTime() + Config.DESTROY_BUDGET_MS * 1_000_000L;
        for (Map.Entry<ServerLevel, LinkedHashSet<BlockPos>> e : QUEUE.entrySet()) {
            Iterator<BlockPos> it = e.getValue().iterator();
            int n = 0;
            while (it.hasNext()) {
                destroy(e.getKey(), it.next());
                it.remove();
                if ((++n & 63) == 0 && System.nanoTime() > end) return;
            }
        }
        Iterator<Crater> it = CRATERS.iterator();
        while (it.hasNext()) {
            if (it.next().work(end)) it.remove();
            if (System.nanoTime() > end) return;
        }
    }

    /** เสาบล็อกทั้งหมดในวงกลม เรียงจากใกล้ไปไกล หลุมจึงขยายออกจากจุดระเบิด */
    private static int[][] columns(int r) {
        return COLUMNS.computeIfAbsent(r, k -> {
            List<int[]> list = new ArrayList<>();
            for (int x = -r; x <= r; x++)
                for (int z = -r; z <= r; z++)
                    if (x * x + z * z <= r * r) list.add(new int[]{x, z});
            list.sort(Comparator.comparingInt(a -> a[0] * a[0] + a[1] * a[1]));
            return list.toArray(new int[0][]);
        });
    }

    private static final class Crater {
        private final ServerLevel level;
        private final BlockPos center;
        private final int radius;
        private int column = 0;
        private int y = Integer.MIN_VALUE, bottom;

        Crater(ServerLevel level, BlockPos center, int radius) {
            this.level = level;
            this.center = center;
            this.radius = radius;
        }

        boolean work(long end) {
            int[][] cols = columns(radius);
            BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
            int n = 0;
            while (column < cols.length) {
                int dx = cols[column][0], dz = cols[column][1];
                int x = center.getX() + dx, z = center.getZ() + dz;
                LevelChunk chunk = level.getChunkSource().getChunkNow(x >> 4, z >> 4);
                if (chunk != null) {
                    int half = (int) Math.sqrt(radius * radius - dx * dx - dz * dz);
                    if (y == Integer.MIN_VALUE) {
                        y = Math.min(center.getY() + half, level.getMaxBuildHeight() - 1);
                        bottom = Math.max(center.getY() - half, level.getMinBuildHeight());
                    }
                    while (y >= bottom) {
                        // ข้ามช่วงความสูงที่เป็นอากาศทั้ง section
                        if (chunk.getSection(chunk.getSectionIndex(y)).hasOnlyAir()) {
                            y = (y & ~15) - 1;
                            continue;
                        }
                        destroy(level, pos.set(x, y, z));
                        y--;
                        if ((++n & 63) == 0 && System.nanoTime() > end) return false;
                    }
                }
                column++;
                y = Integer.MIN_VALUE;
                if (System.nanoTime() > end) return false;
            }
            return true;
        }
    }
}
