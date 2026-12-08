package net.alex.guzhenren.item.gu.engine.upkeep;

import net.alex.guzhenren.gameplay.aperture.Rank;
import net.alex.guzhenren.item.gu.stack.GuSatiety;
import net.alex.guzhenren.item.gu.tag.GuRaise;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 游戏里刚到新的一天那一秒的记账回归（纯函数层）：每日结算由每秒心跳驱动，引擎按持有者日钟已结算到的日序号记账，游戏里
 * 已到新的一天、心跳到来前的催动仍记在昨天。本类只钉住「按哪一天记账会得到什么」；引擎确实取已结算日由整合后的 L2 测试
 * 守。
 * <ul>
 *   <li>按天计（二转高频，5 天）：昨天已开份，空档里的催动按已结算日只记次数，两天共扣 2 天；按实时日会再开今天的份、
 *       随即被每日结算清掉，两天扣掉 3 天。</li>
 *   <li>每日限次：昨天已用 2 次，空档里的催动按已结算日记第 3 次，仍留在昨天的份上，每日结算后今天 5 次照旧；按实时日则
 *       把昨天的份当作作废，今天从第 1 次记起，昨天已用尽的蛊也不被拒。</li>
 *   <li>时间被往回调后，蛊上「未来」日序号的开份仍算今天开着，催动只记次数。</li>
 * </ul>
 */

class UpkeepDayTurnTest {

    private static final long TODAY = 10L;
    private static final long YESTERDAY = TODAY - 1L;
    private static final DailyUpkeep HIGH = DailyUpkeep.HIGH;
    private static final DailyCapUpkeep CAP = DailyCapUpkeep.INSTANCE;
    private static final int DAYS = 5;
    private static final int OVERDRAFT = 5;

    @Test
    @DisplayName("a gap use booked on the settled day costs two days for two days")
    void gapOnSettledDay() {
        GuSatiety yesterday = HIGH.spend(HIGH.full(Rank.TWO), YESTERDAY);

        GuSatiety gap = HIGH.spend(yesterday, YESTERDAY);
        assertEquals(new GuSatiety(DAYS - 1, YESTERDAY, 2, OVERDRAFT, 0, GuSatiety.NO_DAY, 0), gap,
                "the gap use opened a second share");
        assertEquals(new GuSatiety(DAYS - 2, TODAY, 1, OVERDRAFT, 0, GuSatiety.NO_DAY, 0),
                HIGH.spend(HIGH.turnDay(gap, TODAY), TODAY), "yesterday and today are not one day each");
    }

    @Test
    @DisplayName("a gap use booked on the real day would cost three days for two days")
    void gapOnRealDay() {
        GuSatiety yesterday = HIGH.spend(HIGH.full(Rank.TWO), YESTERDAY);

        GuSatiety gap = HIGH.spend(yesterday, TODAY);
        assertEquals(DAYS - 2, gap.stock(), "a use on a new day opens a new share");
        assertEquals(DAYS - 3, HIGH.spend(HIGH.turnDay(gap, TODAY), TODAY).stock(),
                "the day turn clears whatever share is open, so the engine must book on the settled day");
    }

    @Test
    @DisplayName("a daily-capped gap use on the settled day stays on yesterday's share")
    void dailyCapGapOnSettledDay() {
        GuSatiety yesterday = CAP.spend(CAP.spend(CAP.full(Rank.FIVE), YESTERDAY), YESTERDAY);

        GuSatiety gap = CAP.spend(yesterday, YESTERDAY);
        assertEquals(new GuSatiety(0, YESTERDAY, 3, GuRaise.NO_NEED_DAILY.getOverdraft(), 0, GuSatiety.NO_DAY, 0), gap,
                "the gap use left yesterday's share");
        assertEquals(CAP.full(Rank.FIVE), CAP.turnDay(gap, TODAY), "the day turn did not refill the share");
        assertEquals(5, CAP.getUsesLeftOn(CAP.turnDay(gap, TODAY), TODAY), "today lost uses");
    }

    @Test
    @DisplayName("a daily-capped use on the real day would slip past an exhausted share")
    void dailyCapOnRealDay() {
        GuSatiety exhausted = new GuSatiety(0, YESTERDAY, 5, 0, 0, TODAY, 2);

        assertFalse(CAP.canSpend(exhausted, YESTERDAY), "the settled day must still refuse an exhausted share");
        assertTrue(CAP.canSpend(exhausted, TODAY), "the real day read yesterday's share as spent");
        assertEquals(new GuSatiety(0, TODAY, 1, 0, 0, TODAY, 2), CAP.spend(exhausted, TODAY),
                "the real day did not open today's share inside the penalty");
    }

    @Test
    @DisplayName("a share from a future day still counts as open after the clock is set back")
    void futureShare() {
        GuSatiety future = HIGH.spend(HIGH.full(Rank.TWO), TODAY + 5L);

        assertEquals(39, HIGH.getUsesLeftOn(future, TODAY), "the open share was not seen");
        assertEquals(new GuSatiety(DAYS - 1, TODAY + 5L, 2, OVERDRAFT, 0, GuSatiety.NO_DAY, 0),
                HIGH.spend(future, TODAY), "a use after the clock went back opened a second share");
    }
}
