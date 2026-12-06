package net.alex.guzhenren.item.gu.mortal.path.wood;

import net.alex.guzhenren.effect.timed.VitalityLeafGuEffect;
import net.alex.guzhenren.item.GuItem.Refusal;
import net.alex.guzhenren.item.gu.GuBehavior;
import net.alex.guzhenren.item.gu.GuCast;
import net.alex.guzhenren.item.gu.MortalGuItem;
import net.alex.guzhenren.item.gu.mortal.behavior.TimedEffects;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;

/**
 * 生机叶蛊[Vitality Leaf Gu]行为：供一次性蛊（{@link net.alex.guzhenren.item.gu.OneShotGuItem}）赋予玩家生机叶持续
 * 回血效果（{@link TimedEffects#grantLeaf}），时长取蛊虫注册链声明的基础时长。
 * <ul>
 *   <li>{@link #checkEffect} 通过 {@link TimedEffects#hasLeaf} 拦截已有生机叶效果的玩家（持续期间再次催动直接拒绝而非刷
 *       新时长）。</li>
 *   <li>功倍蛊[Amplify Effect Gu]倍增每跳治疗量（{@link GuCast#scaleValue}，基础值
 *       {@link VitalityLeafGuEffect#HEAL_PER_PULSE}），不改持续时长；治疗量作为载荷写入流派效果，总回复生命量随之同倍增加。</li>
 * </ul>
 */

public record VitalityLeafBehavior() implements GuBehavior {

    @Override
    public @Nullable Refusal checkEffect(MortalGuItem gu, Player player, ItemStack stack) {
        return TimedEffects.hasLeaf(player) ? new Refusal(Refusal.EFFECT_ACTIVE) : null;
    }

    @Override
    public void applyEffect(MortalGuItem gu, ServerPlayer player, ItemStack stack) {
        TimedEffects.grantLeaf(player, gu, GuCast.scaleValue(player, gu, VitalityLeafGuEffect.HEAL_PER_PULSE),
                gu.getGuProperties().getDurationTicks());
    }
}
