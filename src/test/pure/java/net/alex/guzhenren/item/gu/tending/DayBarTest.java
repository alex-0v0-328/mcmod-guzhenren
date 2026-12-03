package net.alex.guzhenren.item.gu.tending;

import net.alex.guzhenren.item.gu.stack.GuRation;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * {@link GuHunger.DayBar} 的纯算术（存粮 5 天、当天 10 次、透支 3）：先用当天次数、再开新一天、最后透支并封顶；昨天剩下的
 * 次数作废；能付的次数为三者之和。
 */

class DayBarTest {

    private static final long TODAY = 100L;
    private final GuHunger.DayBar bar = new GuHunger.DayBar(5, 10, 3);

    @Test
    void theFirstUseOpensADayFromTheStore() {
        assertEquals(new GuRation(1, TODAY, 9, 0), bar.spent(GuRation.NONE.withDays(2), TODAY, 1));
    }

    @Test
    void usesComeFromTodayBeforeTheStore() {
        GuRation open = new GuRation(2, TODAY, 3, 0);
        assertEquals(new GuRation(2, TODAY, 0, 0), bar.spent(open, TODAY, 3));
        assertEquals(new GuRation(1, TODAY, 9, 0), bar.spent(open, TODAY, 4));
    }

    @Test
    void yesterdaysLeftoverUsesLapse() {
        GuRation yesterday = new GuRation(1, TODAY - 1, 7, 0);
        assertEquals(7L + 10 + 3, bar.coverable(yesterday, TODAY - 1));
        assertEquals(10L + 3, bar.coverable(yesterday, TODAY));
        assertEquals(new GuRation(0, TODAY, 9, 0), bar.spent(yesterday, TODAY, 1));
    }

    @Test
    void theOverdraftCapsAndNothingIsLeftToCover() {
        assertEquals(3L, bar.coverable(GuRation.NONE, TODAY));
        GuRation owed = bar.spent(GuRation.NONE, TODAY, 5);
        assertEquals(3, owed.overdraft());
        assertEquals(0L, bar.coverable(owed, TODAY));
    }

    @Test
    void coverableAddsTodayTheStoreAndTheOverdraftRoom() {
        assertEquals(4L + 2 * 10 + 2, bar.coverable(new GuRation(2, TODAY, 4, 1), TODAY));
    }
}
