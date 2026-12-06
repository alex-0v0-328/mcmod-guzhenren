package net.alex.guzhenren.gameplay.rewind;

import java.util.BitSet;
import java.util.Collection;
import net.alex.guzhenren.Guzhenren;
import net.alex.guzhenren.registry.block.ModBlockTags;
import net.minecraft.core.BlockPos;
import net.minecraft.core.SectionPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.LevelChunkSection;
import net.minecraft.world.level.chunk.PalettedContainer;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/**
 * 区块地形回溯还原服务：将山如故[Mountain As Before Gu]与江如故[River As Before Gu]作用范围内的地面恢复为初始裸地形。
 * <ul>
 *   <li>{@link #rewindAround} 经 {@link ChunkOriginGenerator} 在后台按给定区块半径（平常 {@link #RESTORE_RADIUS}，功倍
 *       [Amplify Effect]加持时更大）重生成，完毕后回服务端主线程把本次催动作为一批交给
 *       {@link ChunkRestoreQueue}，由 {@link #tickQueue} 每服务端 tick 按区段预算渐进还原。</li>
 *   <li>{@link #restore} 一次还原整区块，分摊队列逐区段调同一 {@link #restoreSection}：只写与裸地形不同的格。</li>
 *   <li>⚠ 性能：只有某个区段可能含 {@link ModBlockTags#MORTAL_AS_BEFORE_IMMUNE} 方块（原貌跳过结构起点、不含荡魂山）
 *       时，{@link #findKept} 才自上而下逐列扫一遍整区块算出保留位，每区块一次；其余区块不额外扫。</li>
 *   <li>⚠ 写入时抑制邻居更新，因此方阵边界被截断的树木外侧半边会保留枝叶，填平坑洞旁的水流也会保持静止直至下次
 *       受扰动。</li>
 *   <li>⚠ 待还原队列与私有 {@code Jobs}（在途生成数、纪元号）是全服共享的内存静态状态，只在服务端主线程读写：停服时
 *       {@link #clear} 清空剩余批次并递增纪元号，停服后才完成的后台生成自动丢弃；后台生成因第三方世界生成模组异常失败
 *       只记错误日志。</li>
 * </ul>
 */

public final class ChunkRewindService {

    private ChunkRewindService() {}

    public static final int RESTORE_RADIUS = 2;
    public static final int RESTORE_FLAGS =
            Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE | Block.UPDATE_SUPPRESS_DROPS;
    private static final ChunkRestoreQueue QUEUE = new ChunkRestoreQueue();
    private static final Jobs JOBS = new Jobs();

    //region generating [生成]
    public static void rewindAround(@NotNull ServerLevel level, @NotNull ChunkPos center, int radius,
                                    @NotNull Collection<ChunkPos> targets) {
        if (targets.isEmpty()) return;

        MinecraftServer server = level.getServer();
        int started = beginGeneration();
        ChunkOriginGenerator.generate(level, center, radius).whenComplete((origins, error) ->
                server.execute(() -> {
                    if (!endGeneration(started)) return;
                    if (error != null) {
                        Guzhenren.LOGGER.error("As Before Gu could not generate the land around {} again", center,
                                error);
                        return;
                    }
                    QUEUE.add(level, center, targets, origins);
                }));
    }

    public static int getGenerating() { return JOBS.generating; }

    static int beginGeneration() {
        JOBS.generating++;
        return JOBS.epoch;
    }

    static boolean endGeneration(int started) {
        if (started != JOBS.epoch) return false;

        JOBS.generating--;
        return true;
    }

    static void clear() {
        QUEUE.clear();
        JOBS.generating = 0;
        JOBS.epoch++;
    }
    //endregion

    //region restoring [还原]
    public static int restore(@NotNull ServerLevel level, @NotNull LevelChunk chunk, @NotNull ChunkAccess origin) {
        if (origin.getMinSection() != chunk.getMinSection()) return 0;

        int changed = 0;
        int count = Math.min(chunk.getSectionsCount(), origin.getSectionsCount());
        BitSet kept = findKept(chunk);
        for (int index = 0; index < count; index++) {
            changed += restoreSection(level, chunk, index, origin.getSection(index).getStates(), kept);
        }
        return changed;
    }

    static @Nullable BitSet findKept(@NotNull LevelChunk chunk) {
        boolean any = false;
        for (LevelChunkSection section : chunk.getSections()) {
            if (!section.hasOnlyAir() && section.maybeHas(state -> state.is(ModBlockTags.MORTAL_AS_BEFORE_IMMUNE))) {
                any = true;
                break;
            }
        }
        if (!any) return null;

        int minY = chunk.getMinBuildHeight();
        BitSet kept = new BitSet(chunk.getHeight() << 8);
        BlockPos.MutableBlockPos cursor = new BlockPos.MutableBlockPos();
        for (int z = 0; z < SectionPos.SECTION_SIZE; z++) {
            for (int x = 0; x < SectionPos.SECTION_SIZE; x++) {
                boolean holding = false;
                for (int y = chunk.getMaxBuildHeight() - 1; y >= minY; y--) {
                    BlockState state = chunk.getBlockState(cursor.set(x, y, z));
                    if (state.is(ModBlockTags.MORTAL_AS_BEFORE_IMMUNE)) holding = true;
                    else if (holding && state.canBeReplaced()) holding = false;
                    if (holding) kept.set(keptIndex(x, y - minY, z));
                }
            }
        }
        return kept;
    }

    private static int keptIndex(int x, int height, int z) { return height << 8 | z << 4 | x; }

    static int restoreSection(@NotNull ServerLevel level, @NotNull LevelChunk chunk, int index,
                              @NotNull PalettedContainer<BlockState> was, @Nullable BitSet kept) {
        int changed = 0;
        ChunkPos pos = chunk.getPos();
        int minY = SectionPos.sectionToBlockCoord(chunk.getSectionYFromSectionIndex(index));
        int height = minY - chunk.getMinBuildHeight();
        BlockPos.MutableBlockPos cursor = new BlockPos.MutableBlockPos();
        for (int y = 0; y < SectionPos.SECTION_SIZE; y++) {
            for (int z = 0; z < SectionPos.SECTION_SIZE; z++) {
                for (int x = 0; x < SectionPos.SECTION_SIZE; x++) {
                    BlockState before = was.get(x, y, z);
                    if (before == chunk.getSection(index).getBlockState(x, y, z)) continue;
                    if (kept != null && kept.get(keptIndex(x, height + y, z))) continue;

                    cursor.set(pos.getMinBlockX() + x, minY + y, pos.getMinBlockZ() + z);
                    if (level.setBlock(cursor, before, RESTORE_FLAGS)) changed++;
                }
            }
        }
        return changed;
    }
    //endregion

    //region the queue [队列]
    public static int getQueued() { return QUEUE.getQueued(); }

    public static void tickQueue(@NotNull MinecraftServer server) { QUEUE.tick(server); }
    //endregion

    private static final class Jobs {

        private int generating;
        private int epoch;
    }
}
