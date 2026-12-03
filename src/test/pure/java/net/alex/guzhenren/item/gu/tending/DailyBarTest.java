package net.alex.guzhenren.item.gu.tending;

import java.util.List;
import net.alex.guzhenren.item.gu.stack.GuDailyUses;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * {@link GuHunger.DailyBar} 的纯算术（每天 5 次、透支 2、罚期 2 天）：新的一天开满；先用当天次数再透支并封顶；每笔透支
 * 让之后 2 天各少 1 次，过了罚期即清。
 */

class DailyBarTest {

    private static final long TODAY = 100L;
    private final GuHunger.DailyBar bar = new GuHunger.DailyBar(5, 2, 2);

    @Test
    void anUnopenedDayOpensWithEveryUse() {
        assertEquals(new GuDailyUses(TODAY, 5, 5, List.of()), bar.settled(GuDailyUses.NONE, TODAY));
        assertEquals(5L + 2, bar.coverable(GuDailyUses.NONE, TODAY));
    }

    @Test
    void usesComeFromTodayThenTheOverdraftWhichCaps() {
        GuDailyUses spent = bar.spent(GuDailyUses.NONE, TODAY, 9);
        assertEquals(0, spent.left());
        assertEquals(List.of(TODAY, TODAY), spent.debts());
        assertEquals(0L, bar.coverable(spent, TODAY));
    }

    @Test
    void eachDebtCutsTheNextDaysUntilItsPenaltyEnds() {
        GuDailyUses owed = new GuDailyUses(TODAY, 5, 0, List.of(TODAY));
        assertEquals(owed, bar.settled(owed, TODAY));
        assertEquals(4, bar.settled(owed, TODAY + 1).cap());
        assertEquals(4, bar.settled(owed, TODAY + 2).cap());
        assertEquals(5, bar.settled(owed, TODAY + 3).cap());
        assertTrue(bar.settled(owed, TODAY + 3).debts().isEmpty());
    }

    @Test
    void aSpendOnANewDaySettlesFirst() {
        GuDailyUses yesterday = new GuDailyUses(TODAY - 1, 5, 0, List.of(TODAY - 1));
        GuDailyUses spent = bar.spent(yesterday, TODAY, 1);
        assertEquals(new GuDailyUses(TODAY, 4, 3, List.of(TODAY - 1)), spent);
        assertEquals(3L + 1, bar.coverable(spent, TODAY));
    }
}
