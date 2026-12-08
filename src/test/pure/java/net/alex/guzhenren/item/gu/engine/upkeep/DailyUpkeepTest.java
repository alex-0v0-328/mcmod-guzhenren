package net.alex.guzhenren.item.gu.engine.upkeep;

import net.alex.guzhenren.gameplay.aperture.Rank;
import net.alex.guzhenren.item.gu.stack.GuSatiety;
import net.alex.guzhenren.item.gu.stack.GuSatiety.Notice;
import net.alex.guzhenren.item.gu.tag.GuRaise;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 按天计养蛊（{@link DailyUpkeep}）对设计表「养蛊」节：天数 {@code R(R+3)/2}（一至五转 2 / 5 / 9 / 14 / 20 天），
 * 每日最高 40 / 10 / 5 次、最多透支 5 / 3 / 2 次，存粮为 0 后每 1 / 2 / 3 天扣 1 次透支，透支归 0 死亡；当天用了扣
 * 1 天、不用不扣；1 个食物先一次补满全部透支，透支满后每个 +1 天。期望值照表手抄。
 * <ul>
 *   <li>一转月光例（高频，2 天、每日 40 次、透支 5 次，每日使用且不喂）：第 1、2 天各 40 次；第 3 天每日结算先扣 1 剩
 *       4，用 3 次剩 1；第 4 天每日结算再扣 1，饿死。</li>
 *   <li>提示：每扣 1 次透支必有 1 条；剩 1 次且没被进食补回为「下一次透支就会死亡」，当天次数用尽后为「今日已经疲惫」，
 *       否则为「十分饥饿」；当天份内的催动不提示。</li>
 * </ul>
 */

class DailyUpkeepTest {

    private static final long DAY_ONE = 10L;
    private static final Rank[] MORTAL = {Rank.ONE, Rank.TWO, Rank.THREE, Rank.FOUR, Rank.FIVE};
    private static final DailyUpkeep HIGH = DailyUpkeep.HIGH;
    private static final DailyUpkeep MID = DailyUpkeep.MID;
    private static final DailyUpkeep LOW = DailyUpkeep.LOW;

    private static GuSatiety of(int stock, long day, int usedToday, int overdraftLeft, int hungryDays) {
        return new GuSatiety(stock, day, usedToday, overdraftLeft, hungryDays, GuSatiety.NO_DAY, 0);
    }

    private static GuSatiety hungry(int overdraftLeft) { return of(0, GuSatiety.NO_DAY, 0, overdraftLeft, 0); }

    private static GuSatiety useTimes(DailyUpkeep rule, GuSatiety satiety, long today, int times) {
        GuSatiety next = satiety;
        for (int i = 0; i < times; i++) next = rule.spend(next, today);
        return next;
    }

    private static int countDayTurnsToStarve(DailyUpkeep rule, int overdraft) {
        GuSatiety satiety = hungry(overdraft);
        for (int turns = 1; turns <= 100; turns++) {
            satiety = rule.turnDay(satiety, DAY_ONE + turns);
            if (rule.isStarved(satiety)) return turns;
        }
        return -1;
    }

    //region the table [表]
    @Test
    @DisplayName("a full daily Gu holds R(R+3)/2 days and its whole overdraft, by rank and frequency")
    void fullSatiety() {
        int[] days = {2, 5, 9, 14, 20};
        int[][] overdraft = {{5, 5, 5, 5, 5}, {3, 3, 3, 3, 3}, {2, 2, 2, 2, 2}};
        DailyUpkeep[] rules = {HIGH, MID, LOW};
        for (int frequency = 0; frequency < rules.length; frequency++) {
            int[] stock = new int[MORTAL.length];
            int[] left = new int[MORTAL.length];
            for (int i = 0; i < MORTAL.length; i++) {
                GuSatiety full = rules[frequency].full(MORTAL[i]);
                stock[i] = full.stock();
                left[i] = full.overdraftLeft();
                assertEquals(GuSatiety.NO_DAY, full.day(), "a full Gu has no open day");
            }
            assertArrayEquals(days, stock, rules[frequency].getRaise().name());
            assertArrayEquals(overdraft[frequency], left, rules[frequency].getRaise().name());
        }
    }

    @Test
    @DisplayName("a day holds 40 / 10 / 5 uses by frequency")
    void usesPerDay() {
        assertEquals(40, HIGH.getUsesLeftOn(HIGH.full(Rank.ONE), DAY_ONE));
        assertEquals(10, MID.getUsesLeftOn(MID.full(Rank.ONE), DAY_ONE));
        assertEquals(5, LOW.getUsesLeftOn(LOW.full(Rank.ONE), DAY_ONE));
    }

    @Test
    @DisplayName("the engine sends the three daily raises to their own rule")
    void ruleOf() {
        assertSame(HIGH, UpkeepEngine.ruleOf(GuRaise.DAILY_HIGH));
        assertSame(MID, UpkeepEngine.ruleOf(GuRaise.DAILY_MID));
        assertSame(LOW, UpkeepEngine.ruleOf(GuRaise.DAILY_LOW));
        assertSame(UsageUpkeep.INSTANCE, UpkeepEngine.ruleOf(GuRaise.BY_USAGE));
        assertSame(DailyCapUpkeep.INSTANCE, UpkeepEngine.ruleOf(GuRaise.NO_NEED_DAILY));
        assertSame(NoUpkeep.INSTANCE, UpkeepEngine.ruleOf(GuRaise.NO_NEED));
        assertSame(NoUpkeep.INSTANCE, UpkeepEngine.ruleOf(GuRaise.SINGLE_USE));
    }
    //endregion

    //region uses [催动]
    @Test
    @DisplayName("the rank-one moonlight example starves on the fourth day")
    void moonlightExample() {
        GuSatiety satiety = HIGH.full(Rank.ONE);
        assertEquals(of(2, GuSatiety.NO_DAY, 0, 5, 0), satiety, "two days and five overdrafts");

        satiety = useTimes(HIGH, satiety, DAY_ONE, 40);
        assertEquals(of(1, DAY_ONE, 40, 5, 0), satiety, "day 1: 40 uses open one day of the store");
        satiety = HIGH.turnDay(satiety, DAY_ONE + 1);
        satiety = useTimes(HIGH, satiety, DAY_ONE + 1, 40);
        assertEquals(of(0, DAY_ONE + 1, 40, 5, 0), satiety, "day 2: the last day of the store");

        satiety = HIGH.turnDay(satiety, DAY_ONE + 2);
        assertEquals(4, satiety.overdraftLeft(), "day 3 turns with an empty store and takes one overdraft");
        satiety = useTimes(HIGH, satiety, DAY_ONE + 2, 3);
        assertEquals(1, satiety.overdraftLeft(), "three uses on day 3 leave one");
        assertFalse(HIGH.isStarved(satiety), "one overdraft left still lives");

        satiety = HIGH.turnDay(satiety, DAY_ONE + 3);
        assertEquals(0, satiety.overdraftLeft());
        assertTrue(HIGH.isStarved(satiety), "day 4 turns and the Gu starves");
    }

    @Test
    @DisplayName("an unused day costs nothing")
    void unusedDay() {
        GuSatiety full = HIGH.full(Rank.ONE);
        assertEquals(full, HIGH.turnDay(full, DAY_ONE + 1));
        assertEquals(full, HIGH.turnDay(HIGH.turnDay(HIGH.turnDay(full, DAY_ONE + 1), DAY_ONE + 2), DAY_ONE + 3));
    }

    @Test
    @DisplayName("uses past the daily cap cost overdraft, not the next day")
    void pastTheCap() {
        GuSatiety usedUp = useTimes(HIGH, HIGH.full(Rank.ONE), DAY_ONE, 40);
        GuSatiety past = HIGH.spend(usedUp, DAY_ONE);
        assertEquals(of(1, DAY_ONE, 40, 4, 0), past, "the 41st use takes an overdraft");
        assertEquals(0, HIGH.getUsesLeftOn(past, DAY_ONE));
        assertEquals(Notice.TIRED, HIGH.getNotice(usedUp, past, past));
    }

    @Test
    @DisplayName("yesterday's leftover uses lapse")
    void leftoversLapse() {
        GuSatiety yesterday = of(1, DAY_ONE - 1, 7, 3, 0);
        assertEquals(3, MID.getUsesLeftOn(yesterday, DAY_ONE - 1));
        assertEquals(10, MID.getUsesLeftOn(yesterday, DAY_ONE), "a new day opens a fresh share");
        assertEquals(of(0, DAY_ONE, 1, 3, 0), MID.spend(yesterday, DAY_ONE));
    }

    @Test
    @DisplayName("a daily Gu is never refused, yet starves when its last overdraft is used")
    void neverRefused() {
        GuSatiety last = hungry(1);
        assertTrue(MID.canSpend(last, DAY_ONE));
        GuSatiety dead = MID.spend(last, DAY_ONE);
        assertTrue(MID.isStarved(dead), "the last overdraft lands, then the Gu starves");
        assertFalse(MID.isStarved(last));
    }
    //endregion

    //region hunger [饥饿]
    @Test
    @DisplayName("with an empty store a high / mid / low Gu starves on the 5th / 6th / 6th day turn")
    void hungryDays() {
        assertEquals(5, countDayTurnsToStarve(HIGH, 5), "five overdrafts, one every hungry day");
        assertEquals(6, countDayTurnsToStarve(MID, 3), "three overdrafts, one every 2 hungry days");
        assertEquals(6, countDayTurnsToStarve(LOW, 2), "two overdrafts, one every 3 hungry days");

        GuSatiety once = MID.turnDay(hungry(3), DAY_ONE);
        assertEquals(of(0, GuSatiety.NO_DAY, 0, 3, 1), once, "the first hungry day only counts");
        assertEquals(hungry(2), MID.turnDay(once, DAY_ONE + 1), "the second costs one");
    }
    //endregion

    //region meals [进食]
    @Test
    @DisplayName("one food refills the whole overdraft; only then does each food add a day")
    void feeding() {
        GuSatiety owed = of(0, GuSatiety.NO_DAY, 0, 1, 1);
        assertEquals(of(0, GuSatiety.NO_DAY, 0, 3, 1), MID.feed(owed, Rank.TWO, 1),
                "one food fills the whole overdraft, the hunger count stays");
        assertEquals(of(1, GuSatiety.NO_DAY, 0, 3, 0), MID.feed(owed, Rank.TWO, 2),
                "the second adds a day and clears the hunger count");
        assertEquals(1 + 5, MID.getRoom(owed, Rank.TWO), "room for one overdraft refill and five days");
        assertEquals(MID.full(Rank.TWO), MID.feed(owed, Rank.TWO, 100), "feeding stops at the cap");
        assertEquals(0, MID.getRoom(MID.full(Rank.TWO), Rank.TWO));
    }

    @Test
    @DisplayName("it wants a meal only with one overdraft left")
    void wantsMeal() {
        assertFalse(MID.wantsMeal(hungry(2)));
        assertTrue(MID.wantsMeal(hungry(1)));
        assertTrue(MID.wantsMeal(hungry(0)));
        assertFalse(MID.wantsMeal(MID.full(Rank.ONE)));
    }
    //endregion

    //region notices [提示]
    @Test
    @DisplayName("every overdraft taken speaks; a use from today says nothing")
    void notices() {
        GuSatiety three = hungry(3);
        GuSatiety taken = MID.spend(three, DAY_ONE);
        assertEquals(Notice.HUNGRY, MID.getNotice(three, taken, taken), "an empty store dips into the overdraft");
        GuSatiety turned = MID.turnDay(MID.turnDay(three, DAY_ONE), DAY_ONE + 1);
        assertEquals(Notice.HUNGRY, MID.getNotice(three, turned, turned), "so does a hungry day turn");

        GuSatiety two = hungry(2);
        GuSatiety last = MID.spend(two, DAY_ONE);
        assertEquals(Notice.LAST_OVERDRAFT, MID.getNotice(two, last, last));

        GuSatiety four = hungry(4);
        GuSatiety fourth = HIGH.spend(four, DAY_ONE);
        assertEquals(Notice.HUNGRY, HIGH.getNotice(four, fourth, fourth), "not only the first overdraft speaks");
        GuSatiety open = of(1, DAY_ONE, 3, 3, 0);
        GuSatiety used = MID.spend(open, DAY_ONE);
        assertNull(MID.getNotice(open, used, used), "a use from today says nothing");
    }

    @Test
    @DisplayName("a meal that refills the overdraft turns the last warning into hunger or tiredness")
    void refilledWarnings() {
        GuSatiety two = hungry(2);
        GuSatiety taken = MID.spend(two, DAY_ONE);
        GuSatiety fed = MID.feed(taken, Rank.ONE, 1);
        assertEquals(Notice.LAST_OVERDRAFT, MID.getNotice(two, taken, taken), "without a meal it warns of death");
        assertEquals(Notice.HUNGRY, MID.getNotice(two, taken, fed), "the overdraft taken still speaks");

        GuSatiety usedUp = of(0, DAY_ONE, 10, 2, 0);
        GuSatiety tired = MID.spend(usedUp, DAY_ONE);
        assertEquals(Notice.TIRED, MID.getNotice(usedUp, tired, MID.feed(tired, Rank.ONE, 1)));
    }
    //endregion

    //region display [显示]
    @Test
    @DisplayName("the bar draws today's uses left of the uses per day, and the overdraft only when none is left")
    void bar() {
        assertFalse(MID.isOverdraftOnly(MID.full(Rank.ONE), DAY_ONE));
        assertFalse(MID.isOverdraftOnly(of(0, DAY_ONE, 9, 3, 0), DAY_ONE), "one use left today");
        assertTrue(MID.isOverdraftOnly(of(0, DAY_ONE, 10, 3, 0), DAY_ONE));
        assertTrue(MID.isOverdraftOnly(hungry(3), DAY_ONE));
        assertEquals(1.0F, MID.getBarFraction(MID.full(Rank.ONE), Rank.ONE, DAY_ONE));
        assertEquals(1.0F, MID.getBarFraction(of(1, DAY_ONE - 1, 10, 3, 0), Rank.ONE, DAY_ONE),
                "yesterday's spent share does not count; today opens a fresh one");
        assertEquals(0.9F, MID.getBarFraction(MID.spend(MID.full(Rank.ONE), DAY_ONE), Rank.ONE, DAY_ONE), 1.0E-6F,
                "the first use of a day takes one use of ten, not one whole day");
        assertEquals(0.5F, MID.getBarFraction(of(1, DAY_ONE, 5, 3, 0), Rank.ONE, DAY_ONE),
                "days in store are left to the tooltip");
        assertEquals(0.1F, MID.getBarFraction(of(0, DAY_ONE, 9, 3, 0), Rank.ONE, DAY_ONE), 1.0E-6F,
                "an empty store with a use left today still draws that use, not the overdraft");
        assertEquals(2.0F / 3.0F, MID.getBarFraction(hungry(2), Rank.ONE, DAY_ONE), 1.0E-6F);

        GuSatiety high = HIGH.full(Rank.ONE);
        for (int i = 0; i < 20; i++) high = HIGH.spend(high, DAY_ONE);
        assertEquals(0.5F, HIGH.getBarFraction(high, Rank.ONE, DAY_ONE), "a high-frequency Gu moves with every use");
        for (int i = 0; i < 20; i++) high = HIGH.spend(high, DAY_ONE);
        assertTrue(HIGH.isOverdraftOnly(high, DAY_ONE));
        assertEquals(1.0F, HIGH.getBarFraction(high, Rank.ONE, DAY_ONE), "forty uses spent, five overdrafts of five");
        for (int i = 0; i < 3; i++) high = HIGH.spend(high, DAY_ONE);
        assertEquals(0.4F, HIGH.getBarFraction(high, Rank.ONE, DAY_ONE), 1.0E-6F, "two overdrafts of five");
        assertEquals(1, high.stock(), "tomorrow's day is still in store");
    }
    //endregion
}
