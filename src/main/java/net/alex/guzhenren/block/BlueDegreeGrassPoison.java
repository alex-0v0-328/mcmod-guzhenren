package net.alex.guzhenren.block;

import net.minecraft.world.Difficulty;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;

/**
 * 蓝度草的接触毒：生物碰到野生蓝度草或成熟蓝度草作物即中毒 I {@value #POISON_TICKS} 刻，站在里面每刻续满。
 * <ul>
 *   <li>照原版凋灵玫瑰：只在服务端、非和平难度生效，对魔法伤害无敌的生物（创造、旁观玩家）不施加；亡灵等免疫中毒的
 *       生物由原版 {@code addEffect} 自行拒绝。</li>
 * </ul>
 */

public final class BlueDegreeGrassPoison {

    public static final int POISON_TICKS = 60;

    private BlueDegreeGrassPoison() {}

    public static void touch(Level level, Entity entity) {
        if (level.isClientSide || level.getDifficulty() == Difficulty.PEACEFUL) return;
        if (!(entity instanceof LivingEntity living) || living.isInvulnerableTo(level.damageSources().magic())) return;

        living.addEffect(new MobEffectInstance(MobEffects.POISON, POISON_TICKS));
    }
}
