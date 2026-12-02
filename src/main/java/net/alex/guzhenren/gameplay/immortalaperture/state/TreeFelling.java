package net.alex.guzhenren.gameplay.immortalaperture.state;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import org.jetbrains.annotations.NotNull;

/**
 * 开垦（{@code FarmWork#reclaim}）与圈地（{@code PastureWork#enclose}）当刻的砍树：区域里有原木，就把整棵树砍倒、离它
 * 更近的树叶当场打碎，原木与树叶都按方块战利品表掉落，全部交给调用方（福地库藏），地上不留掉落物。
 * <ul>
 *   <li>找树：调用方给每列的真实地面，从地面上一格往上至多 {@value #SCAN_HEIGHT} 格（同开垦清空高度）、到地表为止找原木；
 *       整棵树 = 26 邻相连的原木（伸出区域的也算），每棵至多 {@value #MAX_LOGS} 格，由近及远。连着的原木一块都不挨天然
 *       树叶的不算树（多半是玩家搭的），不动。</li>
 *   <li>碎叶照原版 {@code distance}（沿 6 邻的树叶走到最近原木的步数，7 起腐烂）：离被砍原木至多 {@value #LEAF_REACH} 步、
 *       且比离任何剩下的原木都近（一样近算别的树）的天然树叶打碎，每棵至多 {@value #MAX_LEAVES} 格，由近及远。玩家放的树
 *       叶（{@code persistent=true}）不碎，但照原版仍传距离。</li>
 *   <li>只读已加载的区块，不为找树叶同步加载区块；每棵树的树叶搜索至多 {@value #SEARCH_LIMIT} 格，搜到 2 ×
 *       {@value #LEAF_REACH} 步为止（找得到同一树冠里别的树的原木即可）。</li>
 *   <li>⚠ 拆方块带 {@code UPDATE_SUPPRESS_DROPS}：树上的可可豆、藤蔓跟着脱落时不落地。改地形前调用方已过
 *       {@code ModEvents#canGrief}；只在开垦、圈地当刻各跑一次，不巡检。</li>
 * </ul>
 */

public final class TreeFelling {

    private TreeFelling() {}

    public static final int SCAN_HEIGHT = LandRules.CLEAR_HEIGHT;
    public static final int MAX_LOGS = 256;
    public static final int MAX_LEAVES = 1024;
    public static final int LEAF_REACH = LeavesBlock.DECAY_DISTANCE - 1;
    public static final int SEARCH_LIMIT = 4 * MAX_LEAVES;
    private static final int REMOVE = Block.UPDATE_ALL | Block.UPDATE_SUPPRESS_DROPS;

    public record Felled(int trees, int logs, int leaves) {}

    /** 砍倒各列地面（{@code grounds}，每列一格，取其 x、z 与地面高度）以上的树，掉落交给 {@code drops}。 */
    public static @NotNull Felled fell(@NotNull ServerLevel level, @NotNull Consumer<ItemStack> drops,
                                       @NotNull Iterable<BlockPos> grounds) {
        Set<BlockPos> seen = new HashSet<>();
        int trees = 0;
        int logs = 0;
        int leaves = 0;
        for (BlockPos ground : grounds) {
            int top = Math.min(level.getHeight(Heightmap.Types.WORLD_SURFACE, ground.getX(), ground.getZ()) - 1,
                    ground.getY() + SCAN_HEIGHT);
            for (int y = ground.getY() + 1; y <= top; y++) {
                BlockPos pos = ground.atY(y);
                if (seen.contains(pos) || !level.getBlockState(pos).is(BlockTags.LOGS)) continue;

                List<BlockPos> tree = trunk(level, pos, seen);
                if (!hasNaturalLeaf(level, tree)) continue;
                List<BlockPos> crown = crown(level, new HashSet<>(tree));
                for (BlockPos log : tree) remove(level, drops, log);
                for (BlockPos leaf : crown) remove(level, drops, leaf);
                trees++;
                logs += tree.size();
                leaves += crown.size();
            }
        }
        return new Felled(trees, logs, leaves);
    }

    private static List<BlockPos> trunk(ServerLevel level, BlockPos start, Set<BlockPos> seen) {
        List<BlockPos> tree = new ArrayList<>();
        ArrayDeque<BlockPos> queue = new ArrayDeque<>();
        seen.add(start);
        queue.add(start);
        while (!queue.isEmpty() && tree.size() < MAX_LOGS) {
            BlockPos log = queue.poll();
            tree.add(log);
            for (BlockPos next : BlockPos.betweenClosed(log.offset(-1, -1, -1), log.offset(1, 1, 1))) {
                if (seen.contains(next) || !level.isLoaded(next) || !level.getBlockState(next).is(BlockTags.LOGS)) {
                    continue;
                }
                BlockPos found = next.immutable();
                seen.add(found);
                queue.add(found);
            }
        }
        return tree;
    }

    private static boolean hasNaturalLeaf(ServerLevel level, List<BlockPos> tree) {
        for (BlockPos log : tree) {
            for (Direction direction : Direction.values()) {
                BlockPos next = log.relative(direction);
                if (level.isLoaded(next) && isNatural(level.getBlockState(next))) return true;
            }
        }
        return false;
    }

    /** 要打碎的树叶，由近及远：离 {@code felled} 至多 {@link #LEAF_REACH} 步且比离别的原木近的天然树叶。 */
    private static List<BlockPos> crown(ServerLevel level, Set<BlockPos> felled) {
        Map<BlockPos, Integer> fromFelled = new HashMap<>();
        List<BlockPos> order = new ArrayList<>();
        Set<BlockPos> others = new HashSet<>();
        ArrayDeque<BlockPos> queue = new ArrayDeque<>();
        for (BlockPos log : felled) reach(level, log, 0, felled, fromFelled, order, others, queue);
        while (!queue.isEmpty()) {
            BlockPos leaf = queue.poll();
            int steps = fromFelled.get(leaf);
            if (steps < 2 * LEAF_REACH) reach(level, leaf, steps, felled, fromFelled, order, others, queue);
        }

        Map<BlockPos, Integer> fromOthers = new HashMap<>();
        for (BlockPos log : others) {
            fromOthers.put(log, 0);
            queue.add(log);
        }
        while (!queue.isEmpty()) {
            BlockPos at = queue.poll();
            int steps = fromOthers.get(at);
            if (steps >= LEAF_REACH) continue;
            for (Direction direction : Direction.values()) {
                BlockPos next = at.relative(direction);
                if (fromFelled.containsKey(next) && !fromOthers.containsKey(next)) {
                    fromOthers.put(next, steps + 1);
                    queue.add(next);
                }
            }
        }

        List<BlockPos> crown = new ArrayList<>();
        for (BlockPos leaf : order) {
            if (crown.size() >= MAX_LEAVES) break;
            int steps = fromFelled.get(leaf);
            if (steps > LEAF_REACH || steps >= fromOthers.getOrDefault(leaf, Integer.MAX_VALUE)) continue;
            if (isNatural(level.getBlockState(leaf))) crown.add(leaf);
        }
        return crown;
    }

    private static void reach(ServerLevel level, BlockPos from, int steps, Set<BlockPos> felled,
                              Map<BlockPos, Integer> fromFelled, List<BlockPos> order, Set<BlockPos> others,
                              ArrayDeque<BlockPos> queue) {
        for (Direction direction : Direction.values()) {
            BlockPos next = from.relative(direction);
            if (fromFelled.containsKey(next) || felled.contains(next) || !level.isLoaded(next)) continue;
            BlockState state = level.getBlockState(next);
            if (state.is(BlockTags.LOGS)) {
                others.add(next);
            } else if (state.is(BlockTags.LEAVES) && order.size() < SEARCH_LIMIT) {
                fromFelled.put(next, steps + 1);
                order.add(next);
                queue.add(next);
            }
        }
    }

    private static boolean isNatural(BlockState state) {
        return state.is(BlockTags.LEAVES) && state.hasProperty(LeavesBlock.PERSISTENT)
                && !state.getValue(LeavesBlock.PERSISTENT);
    }

    private static void remove(ServerLevel level, Consumer<ItemStack> drops, BlockPos pos) {
        BlockState state = level.getBlockState(pos);
        for (ItemStack drop : Block.getDrops(state, level, pos, null)) drops.accept(drop);
        level.setBlock(pos, Blocks.AIR.defaultBlockState(), REMOVE);
    }
}
