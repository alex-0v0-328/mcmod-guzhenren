package net.alex.guzhenren.registry.entity;

import net.alex.guzhenren.registry.world.ModDimensions;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceKey;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.ServerLevelAccessor;

/**
 * 本模组野生实体自然生成位置的静态谓词检查（由 {@link EntityRegistrationEvents} 挂载）。
 * <ul>
 *   <li>飞行蛊家族不在狐仙福地自然生成（{@link #spawnsWildGu}，福地暂不自然刷野生蛊，Alex 定）：福地用原版群系 ID，
 *       刷怪标签按群系挂，不挡就会跟进去；四域照常。</li>
 *   <li>飞行蛊家族要求生成高度不低于维度区块生成器的海平面，刻意不使用 {@code canSeeSky}（避免树叶遮挡清空整片森林）也
 *       不使用已弃用的固定海平面常量 63（{@code Level#getSeaLevel}）；同时向下探测至首个非空气方块，确保生成点不在流体
 *       内部或流体上方，防止三维陆地群系延伸到海面或湖面时将野生蛊刷在水上。</li>
 *   <li>全部野兽要求脚下方块符合 {@code BlockTags.ANIMALS_SPAWNABLE_ON} 且原始亮度严格高于
 *       {@value #ANIMAL_MIN_LIGHT}，且不在 Gu World 的锚定维度（{@link ModDimensions#ANCHORED_DIMENSIONS}：四域、福地、
 *       宝黄天）：四域与福地直接用原版群系，野兽刷怪标签按群系挂，不挡就会跟进去（四域不生成熊、虎、野猪，Alex 定）。
 *       代价：野兽刷怪项仍在原版群系的刷怪表里，在这些维度被本谓词全部拒绝，挤掉约三成原版动物的生成轮次
 *       （按森林群系刷怪权重估），不改实现。</li>
 * </ul>
 */

public final class SpawnRules {

    private static final int ANIMAL_MIN_LIGHT = 8;

    private SpawnRules() {}

    static boolean onAnimalGround(ServerLevelAccessor level, BlockPos pos) {
        return !ModDimensions.ANCHORED_DIMENSIONS.containsKey(level.getLevel().dimension())
                && level.getBlockState(pos.below()).is(BlockTags.ANIMALS_SPAWNABLE_ON)
                && level.getRawBrightness(pos, 0) > ANIMAL_MIN_LIGHT;
    }

    static boolean onTheSurface(ServerLevelAccessor level, BlockPos pos) {
        return spawnsWildGu(level.getLevel().dimension()) && pos.getY() >= level.getLevel().getChunkSource().getGenerator().getSeaLevel()
                && !isInOrOverFluid(level, pos);
    }

    static boolean spawnsWildGu(ResourceKey<Level> dimension) {
        return !dimension.equals(ModDimensions.BLISSFUL_LAND_FOX_IMMORTAL);
    }

    private static boolean isInOrOverFluid(LevelReader level, BlockPos pos) {
        BlockPos.MutableBlockPos cursor = pos.mutable();
        while (cursor.getY() > level.getMinBuildHeight() && level.getBlockState(cursor).isAir()) {
            cursor.move(Direction.DOWN);
        }
        return !level.getFluidState(cursor).isEmpty();
    }
}
