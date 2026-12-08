package net.alex.guzhenren.item.gu.engine.upkeep;

import net.alex.guzhenren.gameplay.aperture.Rank;
import net.alex.guzhenren.item.gu.stack.GuSatiety;
import net.alex.guzhenren.item.gu.stack.GuSatiety.Notice;
import org.jetbrains.annotations.Nullable;

/**
 * 一种养蛊方式的蛊虫饱食度结算规则：纯函数，数值只读 {@code GuRaise}，不碰注册对象与世界，由
 * {@link UpkeepEngine#ruleOf} 按养蛊方式分派。
 * <ul>
 *   <li>四种实现：按天计三档 {@link DailyUpkeep}、按用计 {@link UsageUpkeep}、无需喂养 · 每日限次
 *       {@link DailyCapUpkeep}，无需喂养与一次性共用 {@link NoUpkeep}（不记饱食度）。</li>
 *   <li>带 {@code today} 的方法一律传持有者日钟已结算到的主世界日序号；{@link #refreshedOn} 把没赶上每日结算的状态（箱
 *       子与福地库藏里的蛊不过每日结算）读成今天的样子，引擎记账前先过它，再把结果当「扣之前」交给 {@link #getNotice}。
 *       </li>
 *   <li>催动 {@link #spend} 记 1 次（被动触发同样算 1 次）；{@link #canSpend} 为假即该拒绝催动（按用计另看身上有没有
 *       粮）。按用计不按次记账，按灌注进度扣格见 {@link UsageUpkeep#pour}。</li>
 *   <li>每日结算 {@link #turnDay} 只做「先扣」，喂食 {@link #feed} 与判死 {@link #isStarved} 由引擎随后按序调用；
 *       {@link #getRoom} 为此刻还吃得下的份数，{@link #wantsMeal} 为催动后该从身上吃 1 份的时候。</li>
 *   <li>提示 {@link #getNotice} 按「扣之前、扣之后、进食之后」判定；每日结算另走 {@link #getDayTurnNotice}。</li>
 *   <li>显示：{@link #getUsesLeftOn} 为今天还能用的次数（不计透支），{@link #isOverdraftOnly} 为只剩透支（物品条
 *       转红），{@link #getBarFraction} 为物品条比例：按天计与每日限次为今日剩余次数比每日次数，按用计为存粮份数比满格
 *       （{@code GuRaise.getSatietyCap}），只剩透支时画透支余量。</li>
 * </ul>
 */

public interface UpkeepRule {

    GuSatiety full(Rank rank);

    default GuSatiety refreshedOn(GuSatiety satiety, long today) { return satiety; }

    //region uses [催动]
    int getUsesLeftOn(GuSatiety satiety, long today);

    boolean canSpend(GuSatiety satiety, long today);

    GuSatiety spend(GuSatiety satiety, long today);

    boolean isStarved(GuSatiety satiety);
    //endregion

    //region the day turn and meals [每日结算与进食]
    GuSatiety turnDay(GuSatiety satiety, long today);

    int getRoom(GuSatiety satiety, Rank rank);

    GuSatiety feed(GuSatiety satiety, Rank rank, int shares);

    boolean wantsMeal(GuSatiety satiety);
    //endregion

    //region notices [提示]
    @Nullable Notice getNotice(GuSatiety before, GuSatiety taken, GuSatiety fed);

    default @Nullable Notice getDayTurnNotice(GuSatiety before, GuSatiety turned, GuSatiety fed) {
        return getNotice(before, turned, fed);
    }
    //endregion

    //region display [显示]
    boolean isOverdraftOnly(GuSatiety satiety, long today);

    float getBarFraction(GuSatiety satiety, Rank rank, long today);
    //endregion
}
