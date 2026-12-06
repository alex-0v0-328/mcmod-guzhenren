package net.alex.guzhenren.item.gu.mortal.path.water;

import net.alex.guzhenren.gameplay.body.ShieldService;
import net.alex.guzhenren.gameplay.body.ShieldType;
import net.alex.guzhenren.item.gu.GuBehavior;
import net.alex.guzhenren.item.gu.GuCast;
import net.alex.guzhenren.item.gu.MortalGuItem;
import net.alex.guzhenren.item.gu.mortal.behavior.TimedEffects;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;

/**
 * 护盾授予行为：通过 {@link ShieldService#raise} 为玩家升起一层指定类型与护盾值的护盾，持续时长取蛊虫注册链声明的基
 * 础时长（{@code TimedEffects} 通过检索本行为反查赋予某类护盾的蛊虫）。
 * <ul>
 *   <li>由天蓬蛊[Heavenly Mugwort Gu]携带，为限时形态：物品冷却等于基础时长。</li>
 *   <li>每次催动均将护盾值补满并重置持续时间（覆盖刷新而非叠加护盾值）；功倍蛊[Amplify Effect Gu]倍增的是护盾值
 *       （{@link GuCast#scaleValue}），不倍增持续时长。</li>
 * </ul>
 */

public record ShieldBehavior(ShieldType type, float points) implements GuBehavior {

    @Override
    public void applyEffect(MortalGuItem gu, ServerPlayer player, ItemStack stack) {
        float scaled = GuCast.scaleValue(player, gu, points);
        ShieldService.raise(player, type, scaled, gu.getGuProperties().getDurationTicks());
        TimedEffects.markShieldAmplified(player, gu, type);
    }
}
