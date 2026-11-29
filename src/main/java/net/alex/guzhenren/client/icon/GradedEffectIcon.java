package net.alex.guzhenren.client.icon;

import net.alex.guzhenren.registry.builder.EffectIconSpec;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.effect.MobEffectInstance;

/**
 * 按 {@code amplifier} 切换贴图的分级效果图标：同一效果的不同等级各自对应独立图标贴图，参数取自
 * {@link EffectIconSpec.Graded}。
 * <ul>
 *   <li>拼接路径 {@code <texture>_<转数>}，其中转数由 {@code amplifier + amplifierOffset} 钳制到区间内得出（默认偏移为
 *       1，仅起始转数高于一转的家族需要调整，例如恶念蛊[Malicious Thought Gu]从二转起算）；各转贴图位置在构造时预先建
 *       立，每帧渲染只做数组索引。</li>
 *   <li>⚠ 同一家族各等级仍必须保持为单个状态效果注册项：若按等级拆分为多个独立效果，会导致两个等级同时生效叠加。</li>
 * </ul>
 */

public final class GradedEffectIcon implements EffectIconLayout {

    private final EffectIconSpec.Graded spec;
    private final ResourceLocation[] locations;

    public GradedEffectIcon(EffectIconSpec.Graded spec) {
        this.spec = spec;
        this.locations = new ResourceLocation[spec.highestRank() - spec.lowestRank() + 1];
        for (int rank = spec.lowestRank(); rank <= spec.highestRank(); rank++) {
            locations[rank - spec.lowestRank()] = EffectIconLayout.getLocationOf(getTexture(rank));
        }
    }

    @Override
    public String getTextureFor(MobEffectInstance instance) { return getTexture(getRankOf(instance)); }

    @Override
    public ResourceLocation getLocationFor(MobEffectInstance instance) {
        return locations[getRankOf(instance) - spec.lowestRank()];
    }

    private int getRankOf(MobEffectInstance instance) {
        return Mth.clamp(instance.getAmplifier() + spec.amplifierOffset(), spec.lowestRank(), spec.highestRank());
    }

    private String getTexture(int rank) { return spec.texture() + "_" + rank; }
}
