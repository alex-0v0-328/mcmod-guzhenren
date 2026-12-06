package net.alex.guzhenren.item.gu.tending;

import net.alex.guzhenren.item.gu.GuCooldowns;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * {@link GuCooldowns#untilLeft}：唯一物品冷却只比对物品栈上的到期刻 {@code COOLDOWN_UNTIL} 与当前游戏刻，重登、换容器后照
 * 样生效；没写、已到期、窗口为 0 都算无冷却；超前量越过最慢流速（1/8）拉长后的窗口，即判为跨存档的异世界时间戳，也算无
 * 冷却。
 */

class GuCooldownsTest {

    private static final long NOW = 50_000L;
    private static final int WINDOW = 600;

    @Test
    void theTimestampAloneSaysHowLongIsLeft() {
        assertEquals(WINDOW, GuCooldowns.untilLeft(NOW, NOW + WINDOW, WINDOW));
        assertEquals(1, GuCooldowns.untilLeft(NOW + WINDOW - 1, NOW + WINDOW, WINDOW));
        assertEquals(0, GuCooldowns.untilLeft(NOW + WINDOW, NOW + WINDOW, WINDOW), "due is ready");
        assertEquals(0, GuCooldowns.untilLeft(NOW + WINDOW + 100, NOW + WINDOW, WINDOW), "long past is ready");
    }

    @Test
    void aRelogKeepsTheCooldownBecauseOnlyTheTimestampCounts() {
        long until = NOW + WINDOW;
        long afterRelog = NOW + 200;
        assertEquals(400, GuCooldowns.untilLeft(afterRelog, until, WINDOW),
                "200 ticks offline or in a chest still count down the same timestamp");
    }

    @Test
    void noTimestampOrNoWindowIsNoCooldown() {
        assertEquals(0, GuCooldowns.untilLeft(NOW, null, WINDOW));
        assertEquals(0, GuCooldowns.untilLeft(NOW, NOW + 10, 0));
        assertEquals(0, GuCooldowns.untilLeft(NOW, NOW + 10, -1));
    }

    @Test
    void aTimestampFromAnotherWorldIsIgnored() {
        int slowest = WINDOW * 8;
        assertEquals(slowest, GuCooldowns.untilLeft(NOW, NOW + slowest, WINDOW),
                "the slowest clock (1/8) may stretch the wait eightfold");
        assertEquals(0, GuCooldowns.untilLeft(NOW, NOW + slowest + 1, WINDOW), "past that it is a foreign stamp");
        assertEquals(0, GuCooldowns.untilLeft(0L, 9_000_000L, 10), "a stamp from a much older save");
    }
}
