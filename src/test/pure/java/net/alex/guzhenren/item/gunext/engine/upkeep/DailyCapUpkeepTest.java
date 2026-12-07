package net.alex.guzhenren.item.gunext.engine.upkeep;

import net.alex.guzhenren.gameplay.aperture.Rank;
import net.alex.guzhenren.item.gunext.stack.GuSatiety;
import net.alex.guzhenren.item.gunext.stack.GuSatiety.Notice;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 无需喂养 · 每日限次（{@link DailyCapUpkeep}）对设计表「养蛊」节与主会话裁定 Q2：每日 5 次，最多透支 2 次；透支罚后
 * 2 天（从透支次日起算），罚期内每日次数 = 5 − 透支次数且不能透支，罚期结束（第 3 天）才能再透支，不叠罚；耗尽每日
 * 次数与透支后拒绝使用、不死。期望值照表手抄。
 * <ul>
 *   <li>罚期存法：{@code penaltyDay} = 透支当日 + 1，{@code penaltyCut} = 透支次数。</li>
 *   <li>箱子里过夜（没赶上日切）与逐日日切得到同样的结果。</li>
 * </ul>
 */

class DailyCapUpkeepTest {

    private static final long DAY = 40L;
    private static final DailyCapUpkeep CAP = DailyCapUpkeep.INSTANCE;

    private static GuSatiety useTimes(GuSatiety satiety, long today, int times) {
        GuSatiety next = satiety;
        for (int i = 0; i < times; i++) next = CAP.spend(next, today);
        return next;
    }

    /** 当天用到次数与透支都尽，返回总共用了几次。 */
    private static int countUses(GuSatiety satiety, long today) {
        GuSatiety next = satiety;
        int uses = 0;
        while (CAP.canSpend(next, today)) {
            next = CAP.spend(next, today);
            uses++;
        }
        return uses;
    }

    private static GuSatiety overdrawn(int times) { return useTimes(CAP.full(Rank.FIVE), DAY, 5 + times); }

    //region a day [一天]
    @Test
    @DisplayName("a day holds five uses and two overdrafts, then refuses without dying")
    void aDay() {
        GuSatiety satiety = CAP.full(Rank.FIVE);
        assertEquals(5, CAP.getUsesLeftOn(satiety, DAY));
        satiety = useTimes(satiety, DAY, 5);
        assertEquals(0, CAP.getUsesLeftOn(satiety, DAY));
        assertTrue(CAP.canSpend(satiety, DAY), "the overdraft is still there");
        assertEquals(GuSatiety.NO_DAY, satiety.penaltyDay(), "five uses bring no penalty");

        GuSatiety first = CAP.spend(satiety, DAY);
        assertEquals(1, first.overdraftLeft());
        assertEquals(Notice.TIRED, CAP.getNotice(satiety, first, first));
        GuSatiety second = CAP.spend(first, DAY);
        assertEquals(0, second.overdraftLeft());
        assertEquals(Notice.EXHAUSTED, CAP.getNotice(first, second, second), "the last overdraft is exhaustion");

        assertFalse(CAP.canSpend(second, DAY), "both spent: the next use is refused");
        assertEquals(second, CAP.spend(second, DAY), "a refused use changes nothing");
        assertFalse(CAP.isStarved(second), "and the Gu does not die");
        assertFalse(CAP.wantsMeal(second));
        assertEquals(0, CAP.getRoom(second, Rank.FIVE), "it never eats");
        assertEquals(7, countUses(CAP.full(Rank.FIVE), DAY), "five uses and two overdrafts");
    }
    //endregion

    //region the penalty [罚期]
    @Test
    @DisplayName("the penalty starts the day after the overdraft and counts the overdrafts of that day")
    void penaltyIsStored() {
        GuSatiety once = overdrawn(1);
        assertEquals(DAY + 1, once.penaltyDay());
        assertEquals(1, once.penaltyCut());
        GuSatiety twice = overdrawn(2);
        assertEquals(DAY + 1, twice.penaltyDay(), "the second overdraft of the day joins the same penalty");
        assertEquals(2, twice.penaltyCut());
        assertFalse(CAP.isPenalizedOn(twice, DAY), "the overdraft day itself is not penalized");
        assertTrue(CAP.isPenalizedOn(twice, DAY + 1));
        assertTrue(CAP.isPenalizedOn(twice, DAY + 2));
        assertFalse(CAP.isPenalizedOn(twice, DAY + 3), "two days of penalty");
    }

    @Test
    @DisplayName("one overdraft leaves four uses and no overdraft on each of the next two days")
    void oneOverdraft() {
        GuSatiety satiety = overdrawn(1);
        for (long day = DAY + 1; day <= DAY + 2; day++) {
            satiety = CAP.turnDay(satiety, day);
            assertEquals(4, CAP.getUsesLeftOn(satiety, day), "day " + (day - DAY));
            assertEquals(4, countUses(satiety, day), "day " + (day - DAY) + " lets no overdraft through");
            satiety = useTimes(satiety, day, 4);
        }
        satiety = CAP.turnDay(satiety, DAY + 3);
        assertEquals(7, countUses(satiety, DAY + 3), "the third day is free again");
    }

    @Test
    @DisplayName("two overdrafts leave three uses on each of the next two days")
    void twoOverdrafts() {
        GuSatiety satiety = overdrawn(2);
        assertEquals(3, countUses(CAP.turnDay(satiety, DAY + 1), DAY + 1));
        assertEquals(3, countUses(CAP.turnDay(CAP.turnDay(satiety, DAY + 1), DAY + 2), DAY + 2));
        assertEquals(7, countUses(CAP.turnDay(satiety, DAY + 3), DAY + 3));
    }

    @Test
    @DisplayName("inside the penalty no overdraft is taken, so the penalty never stacks")
    void noOverdraftInThePenalty() {
        GuSatiety day1 = CAP.turnDay(overdrawn(1), DAY + 1);
        GuSatiety usedUp = useTimes(day1, DAY + 1, 4);
        assertEquals(0, CAP.getUsesLeftOn(usedUp, DAY + 1));
        assertFalse(CAP.canSpend(usedUp, DAY + 1), "the overdraft is closed in the penalty");
        GuSatiety refused = CAP.spend(usedUp, DAY + 1);
        assertEquals(usedUp, refused, "a refused use left a mark");
        assertEquals(DAY + 1, refused.penaltyDay(), "the penalty did not move");
        assertEquals(1, refused.penaltyCut(), "the penalty did not grow");
        assertNull(CAP.getNotice(usedUp, refused, refused));
        assertFalse(CAP.isStarved(refused), "exhaustion never kills");
    }

    @Test
    @DisplayName("an overdraft after the penalty starts a fresh penalty of its own")
    void overdraftAfterThePenalty() {
        GuSatiety third = CAP.turnDay(overdrawn(2), DAY + 3);
        assertEquals(GuSatiety.NO_DAY, third.penaltyDay(), "the day turn cleared the spent penalty");
        assertEquals(0, third.penaltyCut());
        GuSatiety again = useTimes(third, DAY + 3, 6);
        assertEquals(DAY + 4, again.penaltyDay());
        assertEquals(1, again.penaltyCut(), "the cut counts from one again");
        assertEquals(4, CAP.getUsesLeftOn(CAP.turnDay(again, DAY + 4), DAY + 4));
    }

    @Test
    @DisplayName("a Gu that skipped the day turns in a chest reads the same as one that turned each day")
    void staleReadsLikeTurned() {
        GuSatiety stale = overdrawn(2);
        assertEquals(3, CAP.getUsesLeftOn(stale, DAY + 1), "yesterday's share lapsed and the penalty holds");
        assertEquals(3, countUses(stale, DAY + 2));
        assertEquals(5, CAP.getUsesLeftOn(stale, DAY + 3));
        assertEquals(7, countUses(stale, DAY + 3));
        assertEquals(CAP.turnDay(stale, DAY + 1), CAP.refreshedOn(stale, DAY + 1));
        GuSatiety firstUse = CAP.spend(stale, DAY + 1);
        assertEquals(DAY + 1, firstUse.day());
        assertEquals(1, firstUse.usedToday(), "the first use of the day opens a fresh share");
    }
    //endregion

    //region display [显示]
    @Test
    @DisplayName("the bar shows today's uses out of five, then the overdraft, which is empty in the penalty")
    void bar() {
        GuSatiety full = CAP.full(Rank.FIVE);
        assertEquals(1.0F, CAP.getBarFraction(full, Rank.FIVE, DAY));
        assertEquals(0.4F, CAP.getBarFraction(useTimes(full, DAY, 3), Rank.FIVE, DAY), 1.0E-6F);
        GuSatiety usedUp = useTimes(full, DAY, 5);
        assertTrue(CAP.isOverdraftOnly(usedUp, DAY));
        assertEquals(1.0F, CAP.getBarFraction(usedUp, Rank.FIVE, DAY), "two overdrafts of two");
        assertEquals(0.5F, CAP.getBarFraction(overdrawn(1), Rank.FIVE, DAY));

        GuSatiety penalized = CAP.turnDay(overdrawn(2), DAY + 1);
        assertEquals(0.6F, CAP.getBarFraction(penalized, Rank.FIVE, DAY + 1), 1.0E-6F, "three uses of five");
        GuSatiety penalizedUsedUp = useTimes(penalized, DAY + 1, 3);
        assertTrue(CAP.isOverdraftOnly(penalizedUsedUp, DAY + 1));
        assertEquals(0.0F, CAP.getBarFraction(penalizedUsedUp, Rank.FIVE, DAY + 1), "no overdraft in the penalty");
    }
    //endregion
}
