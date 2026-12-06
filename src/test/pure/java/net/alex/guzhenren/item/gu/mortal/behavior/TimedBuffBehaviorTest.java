package net.alex.guzhenren.item.gu.mortal.behavior;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.assertEquals;

/** 限时增益再催的时长取舍：同档取较晚到期而不累加，高档顶替低档，低档不压高档。 */

class TimedBuffBehaviorTest {

    @Test
    void aRecastTakesTheLaterEndAndNeverSumsAndAHigherGradeOverrides() {
        assertEquals(600, TimedBuffBehavior.getNextDuration(600, 0, 600, 0));
        assertEquals(600, TimedBuffBehavior.getNextDuration(300, 0, 600, 0));
        assertEquals(900, TimedBuffBehavior.getNextDuration(900, 0, 600, 0));
        assertEquals(1_200, TimedBuffBehavior.getNextDuration(600, 3, 1_200, 4));
        assertEquals(1_200, TimedBuffBehavior.getNextDuration(1_200, 4, 600, 3));
        assertEquals(600, TimedBuffBehavior.getNextDuration(1_200, 3, 600, 4));
    }
}
