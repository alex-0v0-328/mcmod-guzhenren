package net.alex.guzhenren.gameplay.aperture;

import com.mojang.serialization.Codec;
import net.alex.guzhenren.core.NamedEnum;
import net.alex.guzhenren.registry.world.ModDimensions;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/**
 * 五域枚举：空窍区域气息[Regional Aura]与各域境界记录的键，由所在维度推出。
 * <ul>
 *   <li>中州即原版主世界，其余四域取 {@link ModDimensions} 的维度键。</li>
 *   <li>⚠ {@link #of} 给五域之外的维度（下界、末地、宝黄天、福地）回 {@code null}：调用方按该空窍的气息域结算（不受压
 *       制），在那里开窍则经 {@link #ofOrCentral} 记中州。</li>
 *   <li>封闭词汇枚举，兄弟模组不得新增；序列化名写入玩家存档。</li>
 * </ul>
 */

public enum Region implements NamedEnum {

    CENTRAL_CONTINENT(ResourceKey.create(Registries.DIMENSION, ResourceLocation.withDefaultNamespace("overworld"))),
    SOUTHERN_BORDER(ModDimensions.SOUTHERN_BORDER),
    WESTERN_DESERT(ModDimensions.WESTERN_DESERT),
    EASTERN_SEA(ModDimensions.EASTERN_SEA),
    NORTHERN_PLAINS(ModDimensions.NORTHERN_PLAINS);

    public static final Codec<Region> CODEC = StringRepresentable.fromEnum(Region::values);
    private final ResourceKey<Level> level;

    Region(ResourceKey<Level> level) {
        this.level = level;
    }

    public ResourceKey<Level> getLevel() { return level; }

    public static @Nullable Region of(@NotNull ResourceKey<Level> level) {
        for (Region region : values()) if (region.level == level) return region;
        return null;
    }

    public static @NotNull Region ofOrCentral(@NotNull ResourceKey<Level> level) {
        Region region = of(level);
        return region != null ? region : CENTRAL_CONTINENT;
    }

    @Override
    public String getTranslationPrefix() { return "guzhenren.enum.aperture.region."; }
}
