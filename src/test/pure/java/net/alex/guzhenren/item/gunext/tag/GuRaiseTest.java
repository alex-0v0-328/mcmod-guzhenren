package net.alex.guzhenren.item.gunext.tag;

import java.util.Arrays;
import java.util.Set;
import java.util.stream.Collectors;
import net.alex.guzhenren.gameplay.aperture.Rank;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

/**
 * 养蛊方式对设计表「养蛊」节逐个转数：炼化 {@code 800×8^(R-1)}（一次性为 0）；按天计单次 {@code 10/40/80×8^(R-1)}；
 * 每日限次单次 {@code 100×8^(R-1)}；按用计一轮 {@code 1600×10^(R-1)}；无需喂养与一次性单次为 0；饱食度格数、每日次数、
 * 透支、饿天、罚期、一轮份数与停用线；标签路径；一至五转以外拒算。期望值全部照表手抄。
 */

class GuRaiseTest {

    private static final Rank[] MORTAL = {Rank.ONE, Rank.TWO, Rank.THREE, Rank.FOUR, Rank.FIVE};
    private static final long[] ZERO = {0L, 0L, 0L, 0L, 0L};

    private static long[] useEssence(GuRaise raise) {
        return Arrays.stream(MORTAL).mapToLong(raise::getUseEssence).toArray();
    }

    private static long[] roundEssence(GuRaise raise) {
        return Arrays.stream(MORTAL).mapToLong(raise::getRoundEssence).toArray();
    }

    private static long[] refineEssence(GuRaise raise) {
        return Arrays.stream(MORTAL).mapToLong(raise::getRefineEssence).toArray();
    }

    private static int[] satietyCap(GuRaise raise) {
        return Arrays.stream(MORTAL).mapToInt(raise::getSatietyCap).toArray();
    }

    //region essence [真元]
    @Test
    @DisplayName("refining costs 800 x 8^(R-1) except for a single-use Gu, which refines for free")
    void refineEssence() {
        long[] table = {800L, 6_400L, 51_200L, 409_600L, 3_276_800L};
        for (GuRaise raise : GuRaise.values()) {
            assertArrayEquals(raise == GuRaise.SINGLE_USE ? ZERO : table, refineEssence(raise), raise.name());
        }
    }

    @Test
    @DisplayName("a daily Gu costs 10 / 40 / 80 x 8^(R-1) a use by frequency")
    void dailyUseEssence() {
        assertArrayEquals(new long[] {10L, 80L, 640L, 5_120L, 40_960L}, useEssence(GuRaise.DAILY_HIGH));
        assertArrayEquals(new long[] {40L, 320L, 2_560L, 20_480L, 163_840L}, useEssence(GuRaise.DAILY_MID));
        assertArrayEquals(new long[] {80L, 640L, 5_120L, 40_960L, 327_680L}, useEssence(GuRaise.DAILY_LOW));
    }

    @Test
    @DisplayName("a daily-capped Gu costs 100 x 8^(R-1) a use")
    void dailyCapUseEssence() {
        assertArrayEquals(new long[] {100L, 800L, 6_400L, 51_200L, 409_600L}, useEssence(GuRaise.NO_NEED_DAILY));
    }

    @Test
    @DisplayName("a usage Gu costs 1600 x 10^(R-1) a round and nothing a use")
    void usageRoundEssence() {
        assertArrayEquals(new long[] {1_600L, 16_000L, 160_000L, 1_600_000L, 16_000_000L},
                roundEssence(GuRaise.BY_USAGE));
        assertArrayEquals(ZERO, useEssence(GuRaise.BY_USAGE));
    }

    @Test
    @DisplayName("no-need and single-use Gu cost nothing a use, and only usage Gu pay by the round")
    void freeUses() {
        assertArrayEquals(ZERO, useEssence(GuRaise.NO_NEED));
        assertArrayEquals(ZERO, useEssence(GuRaise.SINGLE_USE));
        for (GuRaise raise : GuRaise.values()) {
            if (raise != GuRaise.BY_USAGE) assertArrayEquals(ZERO, roundEssence(raise), raise.name());
        }
    }
    //endregion

    //region satiety [饱食度]
    @Test
    @DisplayName("a daily Gu holds R(R+3)/2 days, 40/10/5 uses a day, 5/3/2 overdrafts, one per 1/2/3 hungry days")
    void dailySatiety() {
        int[] days = {2, 5, 9, 14, 20};
        assertArrayEquals(days, satietyCap(GuRaise.DAILY_HIGH));
        assertArrayEquals(days, satietyCap(GuRaise.DAILY_MID));
        assertArrayEquals(days, satietyCap(GuRaise.DAILY_LOW));
        assertEquals(40, GuRaise.DAILY_HIGH.getUsesPerDay());
        assertEquals(10, GuRaise.DAILY_MID.getUsesPerDay());
        assertEquals(5, GuRaise.DAILY_LOW.getUsesPerDay());
        assertEquals(5, GuRaise.DAILY_HIGH.getOverdraft());
        assertEquals(3, GuRaise.DAILY_MID.getOverdraft());
        assertEquals(2, GuRaise.DAILY_LOW.getOverdraft());
        assertEquals(1, GuRaise.DAILY_HIGH.getHungryDaysPerOverdraft());
        assertEquals(2, GuRaise.DAILY_MID.getHungryDaysPerOverdraft());
        assertEquals(3, GuRaise.DAILY_LOW.getHungryDaysPerOverdraft());
    }

    @Test
    @DisplayName("a usage Gu holds 2R+2 shares, pours 4R+4 a round, stops at 2, drains 1 a day and never overdraws")
    void usageSatiety() {
        assertArrayEquals(new int[] {4, 6, 8, 10, 12}, satietyCap(GuRaise.BY_USAGE));
        assertArrayEquals(new int[] {8, 12, 16, 20, 24},
                Arrays.stream(MORTAL).mapToInt(GuRaise.BY_USAGE::getRoundShares).toArray());
        assertEquals(2, GuRaise.BY_USAGE.getStopShares());
        assertEquals(1, GuRaise.BY_USAGE.getDailyDrain());
        assertEquals(0, GuRaise.BY_USAGE.getOverdraft());
    }

    @Test
    @DisplayName("a daily-capped Gu has 5 uses a day as 5 cells, 2 overdrafts and a 2-day penalty")
    void dailyCapSatiety() {
        assertArrayEquals(new int[] {5, 5, 5, 5, 5}, satietyCap(GuRaise.NO_NEED_DAILY));
        assertEquals(5, GuRaise.NO_NEED_DAILY.getUsesPerDay());
        assertEquals(2, GuRaise.NO_NEED_DAILY.getOverdraft());
        assertEquals(2, GuRaise.NO_NEED_DAILY.getPenaltyDays());
    }

    @Test
    @DisplayName("only daily and usage Gu eat; no-need and single-use Gu keep no satiety")
    void whoEats() {
        assertEquals(Set.of(GuRaise.DAILY_HIGH, GuRaise.DAILY_MID, GuRaise.DAILY_LOW, GuRaise.BY_USAGE),
                Arrays.stream(GuRaise.values()).filter(GuRaise::eats).collect(Collectors.toSet()));
        assertEquals(Set.of(GuRaise.DAILY_HIGH, GuRaise.DAILY_MID, GuRaise.DAILY_LOW, GuRaise.BY_USAGE,
                GuRaise.NO_NEED_DAILY), Arrays.stream(GuRaise.values()).filter(GuRaise::isTracked)
                .collect(Collectors.toSet()));
        for (GuRaise raise : Set.of(GuRaise.NO_NEED, GuRaise.SINGLE_USE)) {
            assertArrayEquals(new int[5], satietyCap(raise), raise.name());
            assertEquals(0, raise.getUsesPerDay(), raise.name());
            assertEquals(0, raise.getOverdraft(), raise.name());
            assertEquals(0, raise.getPenaltyDays(), raise.name());
        }
    }
    //endregion

    @Test
    @DisplayName("raise tag paths follow the table")
    void tagPaths() {
        assertArrayEquals(new String[] {"raise/daily/high", "raise/daily/mid", "raise/daily/low", "raise/by_usage",
                        "raise/no_need/daily", "raise/no_need", "raise/single_use"},
                Arrays.stream(GuRaise.values()).map(GuRaise::getTagPath).toArray(String[]::new));
        assertEquals("guzhenren.enum.gu.raise.no_need.daily", GuRaise.NO_NEED_DAILY.getTranslationKey());
    }

    @Test
    @DisplayName("no formula answers for a rank no mortal Gu has")
    void onlyMortalRanks() {
        assertThrows(IllegalArgumentException.class, () -> GuRaise.DAILY_HIGH.getUseEssence(Rank.NONE));
        assertThrows(IllegalArgumentException.class, () -> GuRaise.BY_USAGE.getRoundEssence(Rank.SIX));
        assertThrows(IllegalArgumentException.class, () -> GuRaise.NO_NEED.getRefineEssence(Rank.NONE));
    }
}
