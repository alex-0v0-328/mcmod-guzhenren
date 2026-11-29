package net.alex.guzhenren.block;

import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.level.pathfinder.PathType;
import net.neoforged.neoforge.common.NeoForgeMod;
import net.neoforged.neoforge.fluids.FluidType;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/**
 * 纯水流体类型（{@link FluidType}）：在 {@code ModFluidTypes} 复刻原版水属性的基础上，补齐 NeoForge 按流体类型身份分派
 * 的回调。
 * <ul>
 *   <li>当 NeoForge 在流体标签之外查询实体能否游泳（{@link #canSwim(Entity)}）、是否溺水（{@link #canDrownIn}）、水下是
 *       否脱离载具（{@link #canRideVehicleUnder}）以及无限水源转化
 *       （{@link #canConvertToSource(FluidState, LevelReader, BlockPos)}）时，统一对齐原版水类型的判定逻辑（例如怕水生物
 *       不可游、具备水下呼吸能力的生物不溺水、跟随 {@code waterSourceConversion} 游戏规则）。</li>
 *   <li>⚠ {@link #canDrownIn} 以原版水类型调用 {@code canDrownInFluidType}，使实体对原版水的溺水判定（含其覆写）原样
 *       用于纯水；若传入本类型，NeoForge 会回调 {@link #canDrownIn} 造成无限递归。</li>
 * </ul>
 */

public class PureWaterFluidType extends FluidType {

    public PureWaterFluidType(Properties properties) {
        super(properties);
    }

    @Override
    public boolean canConvertToSource(@NotNull FluidState state, @NotNull LevelReader reader, @NotNull BlockPos pos) {
        if (reader instanceof Level level) {
            return level.getGameRules().getBoolean(GameRules.RULE_WATER_SOURCE_CONVERSION);
        }
        return super.canConvertToSource(state, reader, pos);
    }

    @Override
    public boolean canSwim(@NotNull Entity entity) {
        return entity instanceof LivingEntity living ? !living.isSensitiveToWater() : super.canSwim(entity);
    }

    @Override
    public boolean canDrownIn(@NotNull LivingEntity entity) {
        return entity.canDrownInFluidType(NeoForgeMod.WATER_TYPE.value());
    }

    @Override
    public boolean canRideVehicleUnder(@NotNull Entity vehicle, @NotNull Entity rider) {
        return !vehicle.dismountsUnderwater();
    }

    @Override
    public @Nullable PathType getBlockPathType(@NotNull FluidState state, @NotNull BlockGetter level,
                                               @NotNull BlockPos pos, @Nullable Mob mob, boolean canFluidLog) {
        return canFluidLog ? super.getBlockPathType(state, level, pos, mob, true) : null;
    }
}
