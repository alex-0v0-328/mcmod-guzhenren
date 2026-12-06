package net.alex.guzhenren.item.gu.tending;

import net.alex.guzhenren.gameplay.aperture.Rank;
import net.alex.guzhenren.item.gu.GuProperties;
import net.alex.guzhenren.item.gu.stack.GuSatiety;
import net.alex.guzhenren.item.gu.stack.SatietySpec;
import net.alex.guzhenren.item.gu.tag.GuFrequency;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 天数类蛊虫饱食度（{@link GuSatiety} 按 {@link SatietySpec#days} 结算）的纯算术。
 * <ul>
 *   <li>规格第六节一转月光例（高频，2 天、每日 40 次、透支 5 次，每日使用且不喂）：第 1、2 天各 40 次；第 3 天日切先扣
 *       1 剩 4，用 3 次剩 1；第 4 天日切再扣 1，饿死。</li>
 *   <li>当日用过才扣 1 天、未用不扣；超过当日次数改扣透支；昨天开的份过期作废。</li>
 *   <li>存粮归零后高 / 中 / 低频每饿满 1 / 2 / 3 天扣 1 次透支，故从透支满起分别在第 5 / 6 / 6 次日切饿死。</li>
 *   <li>投喂每份先补满透支、透支已满才加 1 天，加到存粮即清零饿天数；透支剩 1 次才想吃。</li>
 *   <li>每扣 1 次透支都提示：剩 1 次为「下一次透支就会死亡」，当日次数用尽后为「今日已经疲惫」，否则为「十分饥饿」；
 *       当日份内的催动不提示。扣完随后进食把透支补回的（催动后想吃，或日切扣了透支又吃），不再报「下一次透支就会
 *       死亡」，改按当日次数报「今日已经疲惫」或「十分饥饿」，仍必有 1 条。</li>
 * </ul>
 */

class GuSatietyDaysTest {

    private static final long DAY_ONE = 10L;
    private static final SatietySpec MOONLIGHT = days(Rank.ONE, GuFrequency.HIGH);
    private static final SatietySpec MID = days(Rank.ONE, GuFrequency.MID);
    private static final SatietySpec LOW = days(Rank.ONE, GuFrequency.LOW);

    @Test
    void theRankOneMoonlightExampleStarvesOnTheFourthDay() {
        GuSatiety satiety = GuSatiety.full(MOONLIGHT);
        assertEquals(new GuSatiety(2, GuSatiety.NO_DAY, 0, 5, 0), satiety, "two days and five overdrafts");

        satiety = useTimes(satiety, DAY_ONE, 40);
        assertEquals(new GuSatiety(1, DAY_ONE, 40, 5, 0), satiety, "day 1: 40 uses open one day of the store");
        satiety = satiety.turnDay(MOONLIGHT);
        satiety = useTimes(satiety, DAY_ONE + 1, 40);
        assertEquals(new GuSatiety(0, DAY_ONE + 1, 40, 5, 0), satiety, "day 2: the last day of the store");

        satiety = satiety.turnDay(MOONLIGHT);
        assertEquals(4, satiety.overdraftLeft(), "day 3 turns with an empty store and takes one overdraft");
        assertFalse(satiety.isStarved(MOONLIGHT));
        satiety = useTimes(satiety, DAY_ONE + 2, 3);
        assertEquals(1, satiety.overdraftLeft(), "three uses on day 3 leave one");
        assertFalse(satiety.isStarved(MOONLIGHT), "one overdraft left still lives");

        satiety = satiety.turnDay(MOONLIGHT);
        assertEquals(0, satiety.overdraftLeft());
        assertTrue(satiety.isStarved(MOONLIGHT), "day 4 turns and the Gu starves");
    }

    @Test
    void anUnusedDayCostsNothing() {
        GuSatiety full = GuSatiety.full(MOONLIGHT);
        assertEquals(full, full.turnDay(MOONLIGHT));
        assertEquals(full, full.turnDay(MOONLIGHT).turnDay(MOONLIGHT).turnDay(MOONLIGHT));
    }

    @Test
    void usesPastTheDailyCapCostOverdraftNotTheNextDay() {
        GuSatiety usedUp = useTimes(GuSatiety.full(MOONLIGHT), DAY_ONE, 40);
        GuSatiety past = usedUp.spend(MOONLIGHT, DAY_ONE);
        assertEquals(new GuSatiety(1, DAY_ONE, 40, 4, 0), past, "the 41st use takes an overdraft");
        assertEquals(0, past.getUsesLeftOn(MOONLIGHT, DAY_ONE));
        assertEquals(GuSatiety.Notice.TIRED, notice(MOONLIGHT, usedUp, past));
    }

    @Test
    void yesterdaysLeftoverUsesLapse() {
        GuSatiety yesterday = new GuSatiety(1, DAY_ONE - 1, 7, 3, 0);
        assertEquals(3, yesterday.getUsesLeftOn(MID, DAY_ONE - 1));
        assertEquals(10, yesterday.getUsesLeftOn(MID, DAY_ONE), "a new day opens a fresh share");
        assertEquals(new GuSatiety(0, DAY_ONE, 1, 3, 0), yesterday.spend(MID, DAY_ONE));
    }

    @Test
    void aMidFrequencyGuStarvesOnTheSixthHungryDay() {
        assertEquals(6, countDayTurnsToStarve(MID), "three overdrafts, one every 2 hungry days");
        GuSatiety once = new GuSatiety(0, GuSatiety.NO_DAY, 0, 3, 0).turnDay(MID);
        assertEquals(new GuSatiety(0, GuSatiety.NO_DAY, 0, 3, 1), once, "the first hungry day only counts");
        assertEquals(new GuSatiety(0, GuSatiety.NO_DAY, 0, 2, 0), once.turnDay(MID), "the second costs one");
    }

    @Test
    void aLowFrequencyGuStarvesOnTheSixthHungryDay() {
        assertEquals(6, countDayTurnsToStarve(LOW), "two overdrafts, one every 3 hungry days");
    }

    @Test
    void aHighFrequencyGuStarvesOnTheFifthHungryDay() {
        assertEquals(5, countDayTurnsToStarve(MOONLIGHT), "five overdrafts, one every hungry day");
    }

    @Test
    void feedingRefillsTheOverdraftBeforeTheStore() {
        GuSatiety owed = new GuSatiety(0, GuSatiety.NO_DAY, 0, 1, 1);
        assertEquals(new GuSatiety(0, GuSatiety.NO_DAY, 0, 3, 1), owed.feed(MID, 1),
                "one share fills the whole overdraft, the hunger count stays");
        assertEquals(new GuSatiety(1, GuSatiety.NO_DAY, 0, 3, 0), owed.feed(MID, 2),
                "the second share adds a day and clears the hunger count");
        assertEquals(1 + MID.cap(), owed.getRoom(MID), "room for one overdraft refill and a full store");
        assertEquals(GuSatiety.full(MID), owed.feed(MID, 100), "feeding stops at the cap");
        assertEquals(0, GuSatiety.full(MID).getRoom(MID));
    }

    @Test
    void itWantsAMealOnlyWithOneOverdraftLeft() {
        assertFalse(new GuSatiety(0, GuSatiety.NO_DAY, 0, 2, 0).wantsMeal(MID));
        assertTrue(new GuSatiety(0, GuSatiety.NO_DAY, 0, 1, 0).wantsMeal(MID));
        assertTrue(new GuSatiety(0, GuSatiety.NO_DAY, 0, 0, 0).wantsMeal(MID));
        assertFalse(GuSatiety.full(MID).wantsMeal(MID));
    }

    @Test
    void theNoticesFollowTheOverdraft() {
        GuSatiety hungry = new GuSatiety(0, GuSatiety.NO_DAY, 0, 3, 0);
        assertEquals(GuSatiety.Notice.HUNGRY, notice(MID, hungry, hungry.spend(MID, DAY_ONE)),
                "an empty store dips into the overdraft");
        assertEquals(GuSatiety.Notice.HUNGRY, notice(MID, hungry, hungry.turnDay(MID).turnDay(MID)),
                "so does a hungry day turn");

        GuSatiety two = new GuSatiety(0, GuSatiety.NO_DAY, 0, 2, 0);
        assertEquals(GuSatiety.Notice.LAST_OVERDRAFT, notice(MID, two, two.spend(MID, DAY_ONE)));

        GuSatiety four = new GuSatiety(0, GuSatiety.NO_DAY, 0, 4, 0);
        assertEquals(GuSatiety.Notice.HUNGRY, notice(MOONLIGHT, four, four.spend(MOONLIGHT, DAY_ONE)),
                "every overdraft taken speaks, not only the first one");
        GuSatiety open = new GuSatiety(1, DAY_ONE, 3, 3, 0);
        assertNull(notice(MID, open, open.spend(MID, DAY_ONE)), "a use from today says nothing");
    }

    @Test
    void aMealThatRefillsTheOverdraftReplacesTheLastWarningWithHunger() {
        GuSatiety two = new GuSatiety(0, GuSatiety.NO_DAY, 0, 2, 0);
        GuSatiety taken = two.spend(MID, DAY_ONE);
        GuSatiety fed = taken.feed(MID, 1);
        assertEquals(1, taken.overdraftLeft());
        assertEquals(MID.overdraft(), fed.overdraftLeft(), "the meal did not refill the overdraft");

        assertEquals(GuSatiety.Notice.LAST_OVERDRAFT, GuSatiety.getNotice(MID, two, taken, taken),
                "without a meal the last overdraft warns of death");
        assertEquals(GuSatiety.Notice.HUNGRY, GuSatiety.getNotice(MID, two, taken, fed),
                "the overdraft taken must speak even though the meal refilled it");
    }

    @Test
    void aMealAfterTheDaysUsesAreSpentReportsTiredNotLastOverdraft() {
        GuSatiety usedUp = new GuSatiety(0, DAY_ONE, MID.usesPerShare(), 2, 0);
        GuSatiety taken = usedUp.spend(MID, DAY_ONE);
        GuSatiety fed = taken.feed(MID, 1);
        assertEquals(1, taken.overdraftLeft());
        assertEquals(MID.overdraft(), fed.overdraftLeft(), "the meal did not refill the overdraft");

        assertEquals(GuSatiety.Notice.TIRED, GuSatiety.getNotice(MID, usedUp, taken, fed));
    }

    @Test
    void aDayTurnThatTakesAnOverdraftThenEatsReportsHunger() {
        GuSatiety owed = new GuSatiety(0, GuSatiety.NO_DAY, 0, 1, 1);
        GuSatiety taken = owed.turnDay(MID);
        GuSatiety fed = taken.feed(MID, 1);
        assertEquals(0, taken.overdraftLeft(), "the second hungry day did not take the last overdraft");
        assertTrue(taken.isStarved(MID));
        assertFalse(fed.isStarved(MID), "the meal did not save the Gu");

        assertEquals(GuSatiety.Notice.HUNGRY, GuSatiety.getNotice(MID, owed, taken, fed));
    }

    @Test
    void theBarTurnsToOverdraftOnlyWhenNoUseIsLeft() {
        assertFalse(GuSatiety.full(MID).isOverdraftOnly(MID));
        assertFalse(new GuSatiety(0, DAY_ONE, 9, 3, 0).isOverdraftOnly(MID), "one use left today");
        assertTrue(new GuSatiety(0, DAY_ONE, 10, 3, 0).isOverdraftOnly(MID));
        assertTrue(new GuSatiety(0, GuSatiety.NO_DAY, 0, 3, 0).isOverdraftOnly(MID));
    }

    @Test
    void aDaysGuIsNeverRefusedYetStarvesAtZeroOverdraft() {
        GuSatiety last = new GuSatiety(0, GuSatiety.NO_DAY, 0, 1, 0);
        assertTrue(last.canSpend(MID, DAY_ONE));
        GuSatiety dead = last.spend(MID, DAY_ONE);
        assertTrue(dead.isStarved(MID), "the last overdraft lands, then the Gu starves");
        assertFalse(last.isStarved(MID));
    }

    @Test
    void negativeCountsClampToZero() {
        assertEquals(new GuSatiety(0, GuSatiety.NO_DAY, 0, 0, 0), new GuSatiety(-1, GuSatiety.NO_DAY, -2, -3, -4));
    }

    private static SatietySpec days(Rank rank, GuFrequency frequency) {
        return SatietySpec.days(GuProperties.getDays(rank), frequency.getUsesPerDay(), frequency.getOverdraft(),
                frequency.getHungryDaysPerOverdraft());
    }

    /** 没进食的提示：进食之后的状态即扣之后的状态。 */
    private static GuSatiety.Notice notice(SatietySpec spec, GuSatiety before, GuSatiety taken) {
        return GuSatiety.getNotice(spec, before, taken, taken);
    }

    private static GuSatiety useTimes(GuSatiety satiety, long today, int times) {
        GuSatiety next = satiety;
        for (int i = 0; i < times; i++) next = next.spend(MOONLIGHT, today);
        return next;
    }

    private static int countDayTurnsToStarve(SatietySpec spec) {
        GuSatiety satiety = new GuSatiety(0, GuSatiety.NO_DAY, 0, spec.overdraft(), 0);
        for (int turns = 1; turns <= 100; turns++) {
            satiety = satiety.turnDay(spec);
            if (satiety.isStarved(spec)) return turns;
        }
        return -1;
    }
}
