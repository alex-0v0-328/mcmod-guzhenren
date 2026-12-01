package net.alex.guzhenren.block;

import com.mojang.serialization.MapCodec;
import net.alex.guzhenren.registry.item.ModItems;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.ItemLike;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jetbrains.annotations.NotNull;

/**
 * 蓝度草耕地作物方块：单格高、2 个生长阶段（刚种下、成熟），对应种子为蓝度草籽，成熟株碰到即中毒
 * （{@link BlueDegreeGrassPoison}）。
 * <ul>
 *   <li>生长：每随机刻先过 1/{@value #GROWTH_SLOWDOWN} 判定再走父类 {@link CropBlock} 的小麦生长判定（光照、耕地湿润
 *       度与同种邻格减速照旧），只需长 1 个阶段，期望耗时约为小麦全程的 2/7；骨粉一次即熟。</li>
 *   <li>⚠ 年龄属性换成 {@link #AGE}（0–1），必须同时覆写 {@link #getAgeProperty}、{@link #getMaxAge} 与
 *       {@link #createBlockStateDefinition}（照原版甜菜根），否则状态定义里会残留小麦的 0–7 年龄。</li>
 *   <li>减速判定放在 {@link #randomTick} 入口（同 {@link IntimateGrassCropBlock}），黑土耕地补发的随机刻也逐次过判定。</li>
 * </ul>
 */

public final class BlueDegreeGrassCropBlock extends CropBlock {

    public static final MapCodec<BlueDegreeGrassCropBlock> CODEC = simpleCodec(BlueDegreeGrassCropBlock::new);
    public static final IntegerProperty AGE = BlockStateProperties.AGE_1;
    public static final int MAX_AGE = 1;
    public static final int GROWTH_SLOWDOWN = 2;
    private static final VoxelShape[] SHAPE_BY_AGE = {
            Block.box(0.0D, 0.0D, 0.0D, 16.0D, 6.0D, 16.0D),
            Block.box(0.0D, 0.0D, 0.0D, 16.0D, 16.0D, 16.0D)
    };

    public BlueDegreeGrassCropBlock(Properties properties) { super(properties); }

    @Override
    public @NotNull MapCodec<BlueDegreeGrassCropBlock> codec() { return CODEC; }

    @Override
    protected @NotNull IntegerProperty getAgeProperty() { return AGE; }

    @Override
    public int getMaxAge() { return MAX_AGE; }

    @Override
    protected @NotNull ItemLike getBaseSeedId() { return ModItems.BLUE_DEGREE_GRASS_SEEDS.get(); }

    @Override
    protected void randomTick(@NotNull BlockState state, @NotNull ServerLevel level, @NotNull BlockPos pos,
                              @NotNull RandomSource random) {
        if (random.nextInt(GROWTH_SLOWDOWN) == 0) super.randomTick(state, level, pos, random);
    }

    @Override
    protected void entityInside(@NotNull BlockState state, @NotNull Level level, @NotNull BlockPos pos,
                                @NotNull Entity entity) {
        if (isMaxAge(state)) BlueDegreeGrassPoison.touch(level, entity);
        super.entityInside(state, level, pos, entity);
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.@NotNull Builder<Block, BlockState> builder) {
        builder.add(AGE);
    }

    @Override
    protected @NotNull VoxelShape getShape(@NotNull BlockState state, @NotNull BlockGetter level,
                                           @NotNull BlockPos pos, @NotNull CollisionContext context) {
        return SHAPE_BY_AGE[getAge(state)];
    }
}
