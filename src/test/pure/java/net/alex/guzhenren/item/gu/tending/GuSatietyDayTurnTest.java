package net.alex.guzhenren.item.gu.tending;

import net.alex.guzhenren.gameplay.aperture.Rank;
import net.alex.guzhenren.item.gu.GuProperties;
import net.alex.guzhenren.item.gu.stack.GuSatiety;
import net.alex.guzhenren.item.gu.stack.SatietySpec;
import net.alex.guzhenren.item.gu.tag.GuFrequency;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 换日那一秒的记账回归（纯函数层）：日切由每秒心跳驱动，宿主按持有者日钟已结算到的日序号记账，换日后、心跳到来前的催动
 * 仍记在昨天。本类只钉住「按哪一天记账会得到什么」；宿主三处取日（催动扣量、每日刷新类门槛、不耗真元的
 * {@code takeUse}）确实取已结算日，由 {@code GuDayClockGameTests} 守。
 * <ul>
 *   <li>天数类（二转，5 天）：昨天已开份，空档里的催动按已结算日只记次数，两天共扣 2 天；按实时日会再开今天的份、随即被
 *       日切清掉，两天扣掉 3 天。</li>
 *   <li>每日刷新类：昨天已用 2 次，空档里的催动按已结算日记第 3 次，仍留在昨天的份上，日切后回满；按实时日则把昨天的份
 *       当作没赶上日切读成满值，今天从第 1 次记起，昨天已用尽的蛊也不被拒。</li>
 *   <li>时间被往回调后，蛊上「未来」日序号的开份仍算今天开着，催动只记次数。</li>
 * </ul>
 */

class GuSatietyDayTurnTest {

    private static final long TODAY = 10L;
    private static final long YESTERDAY = TODAY - 1L;
    private static final SatietySpec HIGH = SatietySpec.days(GuProperties.getDays(Rank.TWO),
            GuFrequency.HIGH.getUsesPerDay(), GuFrequency.HIGH.getOverdraft(),
            GuFrequency.HIGH.getHungryDaysPerOverdraft());
    private static final SatietySpec DAILY = SatietySpec.daily(5, 2);

    @Test
    void aGapUseBookedOnTheSettledDayCostsTwoDaysForTwoDays() {
        GuSatiety yesterday = GuSatiety.full(HIGH).spend(HIGH, YESTERDAY);

        GuSatiety gap = yesterday.spend(HIGH, YESTERDAY);
        assertEquals(new GuSatiety(HIGH.cap() - 1, YESTERDAY, 2, HIGH.overdraft(), 0), gap,
                "the gap use opened a second share");

        assertEquals(new GuSatiety(HIGH.cap() - 2, TODAY, 1, HIGH.overdraft(), 0),
                gap.turnDay(HIGH).spend(HIGH, TODAY), "yesterday and today are not one day each");
    }

    @Test
    void aGapUseBookedOnTheRealDayWouldCostThreeDaysForTwoDays() {
        GuSatiety yesterday = GuSatiety.full(HIGH).spend(HIGH, YESTERDAY);

        GuSatiety gap = yesterday.spend(HIGH, TODAY);
        assertEquals(HIGH.cap() - 2, gap.stock(), "a use on a new day opens a new share");

        assertEquals(HIGH.cap() - 3, gap.turnDay(HIGH).spend(HIGH, TODAY).stock(),
                "the day turn clears whatever share is open, so the host must book on the settled day");
    }

    @Test
    void aDailyRefreshGapUseOnTheSettledDayStaysOnYesterdaysShare() {
        GuSatiety yesterday = GuSatiety.full(DAILY).spend(DAILY, YESTERDAY).spend(DAILY, YESTERDAY);

        GuSatiety gap = yesterday.spend(DAILY, YESTERDAY);

        assertEquals(new GuSatiety(0, YESTERDAY, 3, DAILY.overdraft(), 0), gap, "the gap use left yesterday's share");
        assertEquals(GuSatiety.full(DAILY), gap.turnDay(DAILY), "the day turn did not refill the share");
        assertEquals(DAILY.usesPerShare(), gap.turnDay(DAILY).getUsesLeftOn(DAILY, TODAY), "today lost uses");
    }

    @Test
    void aDailyRefreshUseOnTheRealDayWouldSlipPastAnExhaustedShare() {
        GuSatiety exhausted = new GuSatiety(0, YESTERDAY, DAILY.usesPerShare(), 0, 0);

        assertFalse(exhausted.canSpend(DAILY, YESTERDAY), "the settled day must still refuse an exhausted share");
        assertTrue(exhausted.canSpend(DAILY, TODAY), "the real day read yesterday's share as spent");
        assertEquals(new GuSatiety(0, TODAY, 1, DAILY.overdraft(), 0), exhausted.spend(DAILY, TODAY),
                "the real day did not open today's share from full");
    }

    @Test
    void aShareFromAFutureDayStillCountsAsOpenAfterTheClockIsSetBack() {
        GuSatiety future = GuSatiety.full(HIGH).spend(HIGH, TODAY + 5L);

        assertEquals(HIGH.usesPerShare() - 1, future.getUsesLeftOn(HIGH, TODAY), "the open share was not seen");
        assertEquals(new GuSatiety(HIGH.cap() - 1, TODAY + 5L, 2, HIGH.overdraft(), 0), future.spend(HIGH, TODAY),
                "a use after the clock went back opened a second share");
    }
}
