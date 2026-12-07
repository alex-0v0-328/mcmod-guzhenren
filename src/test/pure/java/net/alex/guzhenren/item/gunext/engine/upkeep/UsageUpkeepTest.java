package net.alex.guzhenren.item.gunext.engine.upkeep;

import net.alex.guzhenren.gameplay.aperture.Rank;
import net.alex.guzhenren.item.gunext.stack.GuSatiety;
import net.alex.guzhenren.item.gunext.stack.GuSatiety.Notice;
import net.alex.guzhenren.item.gunext.tag.GuRaise;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 按用计养蛊（{@link UsageUpkeep}）对设计表「养蛊」节：饱食度 {@code 2R+2}（一至五转 4 / 6 / 8 / 10 / 12 格），一轮
 * {@code 4R+4}（8 / 12 / 16 / 20 / 24 格），一轮真元 {@code 1600×10^(R-1)}（1,600 / 16,000 / 160,000 / 1,600,000 /
 * 16,000,000），不可透支；按轮进度扣，剩 2 格停止使用；日切固定扣 1 格，归 0 饿死。期望值照表手抄。
 * <ul>
 *   <li>按比例扣格（主会话裁定 Q1）：已扣格数 = {@code floor(已投入 × 一轮格数 / 一轮真元)}，二转第 1 格在投入 1,334
 *       真元时扣（16,000 × 1 / 12 = 1,333.3…）；任意切分一整轮都恰好扣满一轮格数，不丢不多。</li>
 *   <li>单步封顶让投入停在把存粮扣到停用线的格界上；存粮在停用线时既不能灌也想吃 1 格。</li>
 * </ul>
 */

class UsageUpkeepTest {

    private static final long TODAY = 20L;
    private static final Rank[] MORTAL = {Rank.ONE, Rank.TWO, Rank.THREE, Rank.FOUR, Rank.FIVE};
    private static final UsageUpkeep USAGE = UsageUpkeep.INSTANCE;

    private static GuSatiety withStock(int stock) {
        return new GuSatiety(stock, GuSatiety.NO_DAY, 0, 0, 0, GuSatiety.NO_DAY, 0);
    }

    //region the table [表]
    @Test
    @DisplayName("a full by-usage Gu holds 2R+2 shares of a 4R+4-share round of 1600 x 10^(R-1) essence")
    void table() {
        int[] cap = new int[MORTAL.length];
        long[] sharesPerRound = new long[MORTAL.length];
        long[] roundEssence = new long[MORTAL.length];
        for (int i = 0; i < MORTAL.length; i++) {
            GuSatiety full = USAGE.full(MORTAL[i]);
            cap[i] = full.stock();
            assertEquals(0, full.overdraftLeft(), "a by-usage Gu has no overdraft");
            roundEssence[i] = GuRaise.BY_USAGE.getRoundEssence(MORTAL[i]);
            sharesPerRound[i] = USAGE.getSharesPoured(MORTAL[i], roundEssence[i]);
        }
        assertArrayEquals(new int[] {4, 6, 8, 10, 12}, cap);
        assertArrayEquals(new long[] {8L, 12L, 16L, 20L, 24L}, sharesPerRound, "a whole round bills its shares");
        assertArrayEquals(new long[] {1_600L, 16_000L, 160_000L, 1_600_000L, 16_000_000L}, roundEssence);
    }
    //endregion

    //region pouring [灌注]
    @Test
    @DisplayName("a share is billed when the poured essence reaches its proportional line, not rounded per share")
    void proportionalLines() {
        assertEquals(0L, USAGE.getSharesPoured(Rank.ONE, 199L));
        assertEquals(1L, USAGE.getSharesPoured(Rank.ONE, 200L), "1600 / 8 = 200 a share at rank one");
        assertEquals(0L, USAGE.getSharesPoured(Rank.TWO, 1_333L));
        assertEquals(1L, USAGE.getSharesPoured(Rank.TWO, 1_334L), "16000 / 12 = 1333.3 at rank two");
        assertEquals(11L, USAGE.getSharesPoured(Rank.TWO, 15_999L));
        assertEquals(12L, USAGE.getSharesPoured(Rank.TWO, 16_000L));
        assertEquals(1L, USAGE.getSharesPoured(Rank.FIVE, 666_667L), "16,000,000 / 24 = 666,666.6 at rank five");
        assertEquals(0L, USAGE.getSharesPoured(Rank.FIVE, 666_666L));
    }

    @Test
    @DisplayName("any split of a whole round bills exactly its shares, none lost and none extra")
    void wholeRoundSplits() {
        int[] steps = {1, 7, 333, 1_999, 12_345, 2, 999_983};
        for (Rank rank : MORTAL) {
            long round = GuRaise.BY_USAGE.getRoundEssence(rank);
            long billed = 0L;
            long poured = 0L;
            for (int i = 0; poured < round; i++) {
                long next = Math.min(round, poured + steps[i % steps.length]);
                billed += USAGE.getSharesCrossed(rank, poured, next);
                poured = next;
            }
            assertEquals(GuRaise.BY_USAGE.getRoundShares(rank), billed, rank.name());
        }
    }

    @Test
    @DisplayName("a pour stops on the share line that brings the store down to two")
    void pourStopsAtTwo() {
        GuSatiety full = USAGE.full(Rank.ONE);
        assertEquals(2, USAGE.getPourableShares(full), "4 shares over the stop line of 2");
        assertEquals(400L, USAGE.getPourLimit(full, Rank.ONE, 0L), "two shares of 200");
        assertEquals(250L, USAGE.getPourLimit(full, Rank.ONE, 150L), "the share under way counts as one of them");

        GuSatiety two = USAGE.pour(full, Rank.ONE, 0L, 400L);
        assertEquals(withStock(2), two);
        assertEquals(0, USAGE.getPourableShares(two));
        assertEquals(0L, USAGE.getPourLimit(two, Rank.ONE, 400L), "nothing more is poured on the stop line");
        assertFalse(USAGE.canSpend(two, TODAY), "two shares left: it stops");
        assertTrue(USAGE.canSpend(USAGE.feed(two, Rank.ONE, 1), TODAY));
        assertTrue(USAGE.wantsMeal(two), "on the stop line it wants a meal");
        assertFalse(USAGE.wantsMeal(withStock(3)), "above it, not yet");
        assertEquals(Notice.TOO_WEAK, USAGE.getNotice(withStock(3), two, two));
    }

    @Test
    @DisplayName("the pour limit never crosses more share lines than the store holds over the stop line")
    void pourLimitHoldsForEveryRank() {
        for (Rank rank : MORTAL) {
            long round = GuRaise.BY_USAGE.getRoundEssence(rank);
            GuSatiety three = withStock(3);
            for (long invested : new long[] {0L, 1L, round / 3, round / 2 + 1, round - 1}) {
                long limit = USAGE.getPourLimit(three, rank, invested);
                assertEquals(1L, USAGE.getSharesCrossed(rank, invested, invested + limit),
                        rank + " at " + invested + " did not stop on the next share line");
                assertEquals(0L, USAGE.getSharesCrossed(rank, invested, invested + limit - 1),
                        rank + " at " + invested + " went past the next share line");
            }
        }
    }

    @Test
    @DisplayName("a use bills nothing and nothing is counted as uses")
    void noUses() {
        GuSatiety full = USAGE.full(Rank.ONE);
        assertEquals(full, USAGE.spend(full, TODAY), "the pour bills by the share");
        assertEquals(0, USAGE.getUsesLeftOn(full, TODAY));
        assertFalse(USAGE.isOverdraftOnly(withStock(0), TODAY));
        assertEquals(0.5F, USAGE.getBarFraction(withStock(2), Rank.ONE, TODAY));
    }
    //endregion

    //region the day turn and meals [日切与进食]
    @Test
    @DisplayName("every day turn takes one share until an empty store starves")
    void dayTurns() {
        GuSatiety satiety = USAGE.turnDay(USAGE.full(Rank.ONE), TODAY);
        assertEquals(3, satiety.stock());
        GuSatiety two = USAGE.turnDay(satiety, TODAY + 1);
        GuSatiety one = USAGE.turnDay(two, TODAY + 2);
        assertEquals(1, one.stock());
        assertEquals(Notice.ONE_SHARE_LEFT, USAGE.getNotice(two, one, one));
        assertFalse(USAGE.isStarved(one));

        GuSatiety zero = USAGE.turnDay(one, TODAY + 3);
        assertEquals(0, zero.stock());
        assertTrue(USAGE.isStarved(zero), "an empty store starves");
        assertNull(USAGE.getNotice(one, zero, zero), "the death speaks for itself");
    }

    @Test
    @DisplayName("a meal after the deduction silences the notice, except back to one share on a day turn")
    void mealsAndNotices() {
        GuSatiety three = withStock(3);
        GuSatiety weak = USAGE.turnDay(three, TODAY);
        assertEquals(Notice.TOO_WEAK, USAGE.getNotice(three, weak, weak));
        assertNull(USAGE.getNotice(three, weak, USAGE.feed(weak, Rank.ONE, 1)), "the meal lifted it off the line");

        GuSatiety one = withStock(1);
        GuSatiety zero = USAGE.turnDay(one, TODAY);
        GuSatiety fed = USAGE.feed(zero, Rank.ONE, 1);
        assertEquals(Notice.ONE_SHARE_LEFT, USAGE.getDayTurnNotice(one, zero, fed), "one share starves tomorrow");
        assertNull(USAGE.getNotice(one, zero, fed), "a pour that cycles one share warned of tomorrow");
        assertNull(USAGE.getDayTurnNotice(one, zero, USAGE.feed(zero, Rank.ONE, 2)), "two shares last");
    }

    @Test
    @DisplayName("a food adds one share up to the cap, with no overdraft to refill")
    void feeding() {
        GuSatiety one = withStock(1);
        assertEquals(3, USAGE.getRoom(one, Rank.ONE));
        assertEquals(3, USAGE.feed(one, Rank.ONE, 2).stock());
        assertEquals(4, USAGE.feed(one, Rank.ONE, 10).stock(), "feeding stops at the cap");
        assertEquals(12, USAGE.feed(one, Rank.FIVE, 100).stock());
    }
    //endregion
}
