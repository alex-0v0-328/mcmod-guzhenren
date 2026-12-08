package net.alex.guzhenren.item.gu.engine.upkeep;

import net.alex.guzhenren.item.gu.row.GuRow;
import net.alex.guzhenren.item.gu.stack.GuSatiety;
import net.alex.guzhenren.item.gu.supply.GuFoodSources;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

/**
 * 凡蛊[Mortal Gu]从身上进食的唯一通道：1 件蛊粮（行声明的食物标签，{@link GuRow#eats}）即 1 格，吃下的格数经
 * {@link UpkeepRule#feed} 记入饱食度。
 * <ul>
 *   <li>调用时机只有三个，由 {@link UpkeepEngine} 决定：催动或灌注后饱食度想吃（{@link UpkeepRule#wantsMeal}）时吃
 *       1 格；按用计每步灌注前存粮不够灌时先吃到够灌 1 格；每日结算时补满。其余催动前不进食。</li>
 *   <li>蛊粮从哪取、按什么顺序取只看 {@link GuFoodSources#ORDER}（先随身背包，再人在自己当主人的福地里时的库藏）；
 *       {@link #carriesFood} 只在服务端算上库藏。⚠ 真福地维度里的库藏取食仍需实机验收（GameTest 进不了福地维度，只换掉
 *       库藏查找验了顺序）。</li>
 * </ul>
 */

final class GuMeals {

    private GuMeals() {}

    /** 从身上吃至多 {@code wanted} 格（不超过此刻还吃得下的格数），返回吃下的格数；不吃食或未炼化的蛊为 0。 */
    static int eat(GuRow row, ServerPlayer player, ItemStack stack, int wanted) {
        GuSatiety satiety = UpkeepEngine.get(stack);
        if (satiety == null || !row.getRaise().eats()) return 0;

        UpkeepRule rule = UpkeepEngine.ruleOf(row.getRaise());
        int goal = Math.min(wanted, rule.getRoom(satiety, row.getRank()));
        if (goal <= 0) return 0;

        int eaten = GuFoodSources.take(GuFoodSources.ORDER, player, row::eats, goal);
        if (eaten > 0) UpkeepEngine.set(stack, rule.feed(satiety, row.getRank(), eaten));
        return eaten;
    }

    static boolean carriesFood(GuRow row, Player player) {
        return GuFoodSources.has(GuFoodSources.ORDER, player, row::eats);
    }
}
