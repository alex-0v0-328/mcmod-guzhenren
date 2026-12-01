package net.alex.guzhenren.block;

import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.DoublePlantBlock;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.NotNull;

/**
 * 野生蓝度草：两格高草丛（照原版高草丛、贴图自带蓝色不随群系染色），上下两半碰到都中毒
 * （{@link BlueDegreeGrassPoison}）；掉落同野生知心草，见 {@code ModBlockLootProvider}。
 */

public final class BlueDegreeGrassBlock extends DoublePlantBlock {

    public static final MapCodec<BlueDegreeGrassBlock> CODEC = simpleCodec(BlueDegreeGrassBlock::new);

    public BlueDegreeGrassBlock(Properties properties) { super(properties); }

    @Override
    public @NotNull MapCodec<BlueDegreeGrassBlock> codec() { return CODEC; }

    @Override
    protected void entityInside(@NotNull BlockState state, @NotNull Level level, @NotNull BlockPos pos,
                                @NotNull Entity entity) {
        BlueDegreeGrassPoison.touch(level, entity);
    }
}
