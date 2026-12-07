package net.alex.guzhenren.effect.timed;

import net.alex.guzhenren.core.Ticks;
import net.alex.guzhenren.effect.PeriodicEffect;
import net.alex.guzhenren.gameplay.path.PathEffect;
import net.alex.guzhenren.gameplay.path.PathEffectService;
import net.alex.guzhenren.registry.effect.ModPathEffectTypes;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import org.jetbrains.annotations.NotNull;

/**
 * 生机叶蛊[Vitality Leaf Gu]的限时周期治疗效果：每 0.5 秒回复一次生命值，每跳治疗量取流派效果
 * {@code ModPathEffectTypes.VITALITY_LEAF} 的载荷（基础 {@link #HEAL_PER_PULSE} 点；功倍蛊[Amplify Effect Gu]只延长持续
 * 时间），持续时长由蛊虫注册链声明（32 秒共 64 跳）；真值由流派效果 {@code TimedEffects.grantLeaf} 持有（图标被清除后会
 * 在 1 秒内补回），生效期间禁止重复催动，结束后不保留任何永久属性改动。
 */

public class VitalityLeafGuEffect extends PeriodicEffect {

    public static final int HEAL_INTERVAL_TICKS = Ticks.HALF_SECOND;
    public static final float HEAL_PER_PULSE = 1.0F;

    public VitalityLeafGuEffect(MobEffectCategory category, int color) {
        super(category, color, HEAL_INTERVAL_TICKS);
    }

    @Override
    protected void onPulse(@NotNull LivingEntity entity, int amplifier) {
        PathEffect<Float> leaf = entity instanceof Player player
                ? PathEffectService.find(player, ModPathEffectTypes.VITALITY_LEAF) : null;
        entity.heal(leaf == null ? HEAL_PER_PULSE : leaf.payload());
    }
}
