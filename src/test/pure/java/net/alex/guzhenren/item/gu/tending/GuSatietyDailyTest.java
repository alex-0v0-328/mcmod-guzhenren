package net.alex.guzhenren.item.gu.tending;

import net.alex.guzhenren.item.gu.stack.GuSatiety;
import net.alex.guzhenren.item.gu.stack.SatietySpec;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 每日刷新类蛊虫饱食度（{@link GuSatiety} 按 {@link SatietySpec#daily} 结算，1 份即当日 5 次，另有 2 次透支）的纯算术。
 * <ul>
 *   <li>一天能催 5 次加 2 次透支；第 1 次透支提示「今日已经疲惫」，扣到透支 0 的那次提示「力竭今日需要恢复」；次数与
 *       透支都用尽后 {@code canSpend} 为假（宿主拒绝催动），且从不饿死、不进食。</li>
 *   <li>日切直接回满：前一天用了几次、扣了几次透支都不论，次日一律是 1 份加 2 次透支。</li>
 *   <li>惰性回满 {@code refreshedOn}：开着的份早于今天（没赶上日切，如箱子里过夜）读作满值，催动与门槛的结算先按满值
 *       算；日序号不早于今天的份、没开份的状态与天数类、道痕蚀刻类都不动。</li>
 * </ul>
 */

class GuSatietyDailyTest {

    private static final long TODAY = 30L;
    private static final SatietySpec DAILY = SatietySpec.daily(5, 2);

    @Test
    void aDayHoldsFiveUsesAndTwoOverdrafts() {
        GuSatiety satiety = GuSatiety.full(DAILY);
        assertEquals(new GuSatiety(1, GuSatiety.NO_DAY, 0, 2, 0), satiety, "one share and two overdrafts");
        assertEquals(5, satiety.getUsesLeftOn(DAILY, TODAY));

        for (int i = 0; i < 5; i++) satiety = satiety.spend(DAILY, TODAY);
        assertEquals(new GuSatiety(0, TODAY, 5, 2, 0), satiety);
        assertTrue(satiety.canSpend(DAILY, TODAY), "the overdraft is still there");

        GuSatiety firstOverdraft = satiety.spend(DAILY, TODAY);
        assertEquals(1, firstOverdraft.overdraftLeft());
        assertEquals(GuSatiety.Notice.TIRED, GuSatiety.getNotice(DAILY, satiety, firstOverdraft, firstOverdraft));
        GuSatiety exhausted = firstOverdraft.spend(DAILY, TODAY);
        assertEquals(0, exhausted.overdraftLeft());
        assertEquals(GuSatiety.Notice.EXHAUSTED, GuSatiety.getNotice(DAILY, firstOverdraft, exhausted, exhausted),
                "the last overdraft says it is exhausted, never that it will die");

        assertFalse(exhausted.canSpend(DAILY, TODAY), "both spent: the next use is refused");
        assertFalse(exhausted.isStarved(DAILY), "and the Gu does not die");
    }

    @Test
    void itNeitherEatsNorStarves() {
        GuSatiety exhausted = new GuSatiety(0, TODAY, 5, 0, 0);
        assertFalse(exhausted.wantsMeal(DAILY));
        assertFalse(DAILY.eats());
        assertFalse(DAILY.starves());
        assertTrue(DAILY.countsUses());
    }

    @Test
    void theNextDayIsFullWhateverWasUsed() {
        GuSatiety exhausted = new GuSatiety(0, TODAY, 5, 0, 0);
        GuSatiety partly = new GuSatiety(0, TODAY, 3, 2, 0);
        GuSatiety overdraftOnly = new GuSatiety(0, GuSatiety.NO_DAY, 0, 2, 0);
        GuSatiety dipped = new GuSatiety(0, GuSatiety.NO_DAY, 0, 1, 0);

        for (GuSatiety satiety : new GuSatiety[] {exhausted, partly, overdraftOnly, dipped, GuSatiety.full(DAILY)}) {
            GuSatiety next = satiety.turnDay(DAILY);
            assertEquals(GuSatiety.full(DAILY), next, "the day turn did not refill " + satiety);
            assertEquals(5, next.getUsesLeftOn(DAILY, TODAY + 1), "the five uses of the day");
            assertFalse(next.isOverdraftOnly(DAILY));
        }
    }

    @Test
    void anOpenShareOfAnEarlierDayReadsFull() {
        GuSatiety stale = new GuSatiety(0, TODAY - 1L, 5, 0, 0);

        assertEquals(GuSatiety.full(DAILY), stale.refreshedOn(DAILY, TODAY));
        assertEquals(5, stale.getUsesLeftOn(DAILY, TODAY), "the share of yesterday was not refilled");
        assertTrue(stale.canSpend(DAILY, TODAY), "an exhausted share of yesterday still refuses");
        assertEquals(0, stale.getUsesLeftOn(DAILY, TODAY - 1L), "yesterday itself is still spent");
        assertFalse(stale.canSpend(DAILY, TODAY - 1L));
    }

    @Test
    void aUseOnAStaleShareOpensTodaysShareFromFull() {
        GuSatiety stale = new GuSatiety(0, TODAY - 1L, 5, 0, 0);

        assertEquals(new GuSatiety(0, TODAY, 1, 2, 0), stale.spend(DAILY, TODAY),
                "the use did not open today's share with the overdraft full");
    }

    @Test
    void aShareOpenedTodayOrLaterIsUntouched() {
        GuSatiety today = new GuSatiety(0, TODAY, 5, 0, 0);
        GuSatiety future = new GuSatiety(0, TODAY + 3L, 5, 0, 0);
        GuSatiety notOpen = new GuSatiety(0, GuSatiety.NO_DAY, 0, 1, 0);

        assertEquals(today, today.refreshedOn(DAILY, TODAY));
        assertEquals(future, future.refreshedOn(DAILY, TODAY), "a share from a set-back clock was refilled");
        assertEquals(notOpen, notOpen.refreshedOn(DAILY, TODAY), "a state without an open share was refilled");
        assertFalse(today.canSpend(DAILY, TODAY));
        assertFalse(future.canSpend(DAILY, TODAY));
    }

    @Test
    void otherKindsAreNeverRefreshed() {
        SatietySpec days = SatietySpec.days(2, 40, 5, 1);
        SatietySpec carving = SatietySpec.carving(4, 8, 200, 2);
        GuSatiety stale = new GuSatiety(0, TODAY - 1L, 40, 0, 0);

        assertEquals(stale, stale.refreshedOn(days, TODAY), "a days Gu was refilled");
        assertEquals(stale, stale.refreshedOn(carving, TODAY), "a carving Gu was refilled");
        assertEquals(0, stale.getUsesLeftOn(days, TODAY), "a days Gu read yesterday's share as fresh");
    }
}
