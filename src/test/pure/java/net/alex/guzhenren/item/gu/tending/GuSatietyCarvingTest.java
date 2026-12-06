package net.alex.guzhenren.item.gu.tending;

import net.alex.guzhenren.item.gu.GuProperties;
import net.alex.guzhenren.item.gu.stack.GuSatiety;
import net.alex.guzhenren.item.gu.stack.SatietySpec;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 道痕蚀刻类蛊虫饱食度（{@link GuSatiety} 按 {@link SatietySpec#carving} 结算）的纯算术，以一转为例：上限 4 份、
 * 一轮 8 份、每份 200 真元、剩 2 份即停。
 * <ul>
 *   <li>灌注只许用到存粮高出停灌线的份数，存粮落到停灌线就想吃 1 份。</li>
 *   <li>日切每天扣 1 份，从满份起第 3 次日切提示「撑不过明天」（剩 1 份），第 4 次归零饿死；落到停灌线的日切提示「虚
 *       弱无法继续使用」由宿主压下，此处只验判出。</li>
 *   <li>提示按进食后的存粮判定：日切扣到停灌线或剩 1 份后，随后吃够了就不报；日切扣到 0 又只吃回 1 份的照报「撑不过
 *       明天」，灌注路径上同样的 1 → 0 → 1 不报（创造模式会循环）。</li>
 *   <li>不计次数：催动记账与透支对它无效，投喂只加份数。</li>
 * </ul>
 */

class GuSatietyCarvingTest {

    private static final int RANK_ONE = 1;
    private static final SatietySpec CARVING = SatietySpec.carving(2 * RANK_ONE + 2, 4 * RANK_ONE + 4, 200,
            GuProperties.CARVING_STOP_SHARES);

    @Test
    void aRankOneCarvingGuHoldsFourSharesOfAnEightShareRound() {
        assertEquals(new GuSatiety(4, GuSatiety.NO_DAY, 0, 0, 0), GuSatiety.full(CARVING));
        assertEquals(8, CARVING.sharesPerRound());
        assertEquals(2, CARVING.stopAt());
        assertEquals(1_600, CARVING.getRoundEssence(), "a round is 8 shares of 200");
        assertEquals(1, CARVING.dailyDrain());
    }

    @Test
    void pouringStopsAtTwoShares() {
        GuSatiety full = GuSatiety.full(CARVING);
        assertEquals(2, full.getPourableShares(CARVING), "4 shares over the stop line of 2");
        GuSatiety drained = full.drain(2);
        assertEquals(2, drained.stock());
        assertEquals(0, drained.getPourableShares(CARVING), "nothing more is poured on the stop line");
        assertTrue(drained.wantsMeal(CARVING), "on the stop line it wants a meal");
        assertFalse(full.drain(1).wantsMeal(CARVING), "above it, not yet");
        assertEquals(GuSatiety.Notice.TOO_WEAK, GuSatiety.getNotice(CARVING, full.drain(1), drained, drained));
    }

    @Test
    void everyDayTurnDrainsOneShareUntilItStarves() {
        GuSatiety satiety = GuSatiety.full(CARVING);
        satiety = satiety.turnDay(CARVING);
        assertEquals(3, satiety.stock());
        GuSatiety two = satiety.turnDay(CARVING);
        assertEquals(2, two.stock());
        GuSatiety one = two.turnDay(CARVING);
        assertEquals(1, one.stock());
        assertEquals(GuSatiety.Notice.ONE_SHARE_LEFT, GuSatiety.getNotice(CARVING, two, one, one));
        assertFalse(one.isStarved(CARVING));

        GuSatiety zero = one.turnDay(CARVING);
        assertEquals(0, zero.stock());
        assertTrue(zero.isStarved(CARVING), "an empty store starves");
        assertNull(GuSatiety.getNotice(CARVING, one, zero, zero), "the death speaks for itself");
    }

    @Test
    void aMealAfterTheDeductionSilencesTheNotice() {
        GuSatiety three = GuSatiety.full(CARVING).drain(1);
        GuSatiety weak = three.turnDay(CARVING);
        assertEquals(GuSatiety.Notice.TOO_WEAK, GuSatiety.getNotice(CARVING, three, weak, weak));
        assertNull(GuSatiety.getNotice(CARVING, three, weak, weak.feed(CARVING, 1)), "the meal lifted it off the line");

        GuSatiety two = weak;
        GuSatiety one = two.turnDay(CARVING);
        assertEquals(GuSatiety.Notice.ONE_SHARE_LEFT, GuSatiety.getNotice(CARVING, two, one, one));
        assertNull(GuSatiety.getNotice(CARVING, two, one, one.feed(CARVING, 1)), "the meal made tomorrow safe");
    }

    @Test
    void aMealBackToOneShareStillWarnsOfTomorrow() {
        GuSatiety one = new GuSatiety(1, GuSatiety.NO_DAY, 0, 0, 0);
        GuSatiety zero = one.turnDay(CARVING);
        assertEquals(0, zero.stock());
        GuSatiety fed = zero.feed(CARVING, 1);
        assertEquals(1, fed.stock());
        assertEquals(GuSatiety.Notice.ONE_SHARE_LEFT, GuSatiety.getDayTurnNotice(CARVING, one, zero, fed),
                "one share after the meal starves on the next day turn");
        assertNull(GuSatiety.getNotice(CARVING, one, zero, fed), "a pour that cycles one share warned of tomorrow");
        assertNull(GuSatiety.getDayTurnNotice(CARVING, one, one, one), "a day turn that took nothing warned again");
        assertNull(GuSatiety.getDayTurnNotice(CARVING, one, zero, zero.feed(CARVING, 2)),
                "two shares last past tomorrow");
        GuSatiety two = new GuSatiety(2, GuSatiety.NO_DAY, 0, 0, 0);
        assertEquals(GuSatiety.getNotice(CARVING, two, one, one), GuSatiety.getDayTurnNotice(CARVING, two, one, one),
                "the day turn changed the ordinary warning");
    }

    @Test
    void itCountsNoUsesAndHasNoOverdraft() {
        GuSatiety full = GuSatiety.full(CARVING);
        assertEquals(full, full.spend(CARVING, 5L), "a use bills nothing, the pour bills by the share");
        assertTrue(full.canSpend(CARVING, 5L));
        assertEquals(0, full.getUsesLeft(CARVING));
        assertFalse(new GuSatiety(0, GuSatiety.NO_DAY, 0, 0, 0).isOverdraftOnly(CARVING));
    }

    @Test
    void feedingAddsSharesUpToTheCap() {
        GuSatiety one = new GuSatiety(1, GuSatiety.NO_DAY, 0, 0, 0);
        assertEquals(3, one.getRoom(CARVING), "no overdraft to refill, three shares of room");
        assertEquals(3, one.feed(CARVING, 2).stock());
        assertEquals(4, one.feed(CARVING, 10).stock(), "feeding stops at the cap");
    }
}
