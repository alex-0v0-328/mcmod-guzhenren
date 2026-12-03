package net.alex.guzhenren.gametest;

import net.alex.guzhenren.gameplay.path.PathEffectService;
import net.alex.guzhenren.gameplay.path.timed.TimedBuff;
import net.alex.guzhenren.item.gu.MortalGuItem;
import net.alex.guzhenren.item.gu.mortal.behavior.Amplification;
import net.alex.guzhenren.item.gu.mortal.behavior.TimedEffects;
import net.alex.guzhenren.registry.effect.ModEffects;
import net.alex.guzhenren.registry.item.ModItems;
import net.minecraft.core.Holder;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffect;

/**
 * GameTest 共用的限时增益夹具：经 {@link TimedEffects#grantBuff} 挂上真值（限时增益流派效果），原版药水图标随之投影；规
 * 则只读真值，因此场景不得直接 {@code addEffect} 图标造势。
 */

final class GameTestBuffs {

    private GameTestBuffs() {}

    /** 以五转全力以赴蛊[All-Out Effort Gu]挂上档位 {@code tier} 的全力以赴增益。 */
    static void allOut(ServerPlayer player, int tier, int ticks) {
        grant(player, (MortalGuItem) ModItems.ALL_OUT_EFFORT_GU_5.get(), ModEffects.ALL_OUT_EFFORT_GU, tier, ticks);
    }

    /** 以三转力气蛊[Strength Qi Gu]挂上力气增益。 */
    static void strengthQi(ServerPlayer player, int ticks) {
        grant(player, (MortalGuItem) ModItems.STRENGTH_QI_GU_3.get(), ModEffects.STRENGTH_QI_GU, 0, ticks);
    }

    static void grant(ServerPlayer player, MortalGuItem gu, Holder<MobEffect> effect, int amplifier, int ticks) {
        TimedEffects.grantBuff(player, gu, effect, amplifier, ticks, Amplification.NONE);
    }

    /** 摘除该药水效果对应的限时增益流派效果（图标随之撤下）。 */
    static void end(ServerPlayer player, Holder<MobEffect> effect) {
        PathEffectService.remove(player, found -> found.payload() instanceof TimedBuff buff && buff.is(effect));
    }
}
