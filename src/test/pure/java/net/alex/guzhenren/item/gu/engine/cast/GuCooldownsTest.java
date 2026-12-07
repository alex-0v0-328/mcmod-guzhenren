package net.alex.guzhenren.item.gu.engine.cast;

import java.util.Map;
import net.alex.guzhenren.gameplay.aperture.Rank;
import net.alex.guzhenren.item.gu.tag.GuType;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;

/**
 * 共用冷却对设计表冷却列：时长取 {@link GuType} 的冷却公式（阶梯 {@code 每档秒数 × (R + 1)}），按「玩家 × 下属形态」
 * 记一条到期刻，{@link GuCooldownData#without} 只去掉一种形态的条目；时间流速缩短等待；没写、已到期、窗口为 0 都算无
 * 冷却，超前量越过最慢流速（1/8）拉长后的窗口判为别的存档的时间戳。
 */

class GuCooldownsTest {

    private static final long NOW = 50_000L;
    private static final int WINDOW = 600;

    @Test
    @DisplayName("the cooldown follows the form's formula and the Gu's rank")
    void ticksFromTheTable() {
        assertEquals(1_200, GuCooldowns.getTicks(GuType.SHIELD, Rank.ONE), "ladder 30 s at rank one is 60 s");
        assertEquals(3_600, GuCooldowns.getTicks(GuType.SHIELD, Rank.FIVE), "ladder 30 s at rank five is 180 s");
        assertEquals(10, GuCooldowns.getTicks(GuType.MOON_BLADE, Rank.THREE), "moon blade is a fixed 0.5 s");
        assertEquals(1_200, GuCooldowns.getTicks(GuType.SELF_RELIANCE, Rank.ONE), "self-reliance is a fixed 60 s");
        assertEquals(0, GuCooldowns.getTicks(GuType.HEAL, Rank.FIVE), "no cooldown");
    }

    @Test
    @DisplayName("the sanity window is the rank-five cooldown")
    void windowIsRankFive() {
        assertEquals(3_600, GuCooldowns.getWindow(GuType.SHIELD));
        assertEquals(10, GuCooldowns.getWindow(GuType.MOON_BLADE));
        assertEquals(0, GuCooldowns.getWindow(GuType.HEAL));
    }

    @Test
    @DisplayName("a faster clock shortens the wait")
    void timeFlowShortens() {
        assertEquals(NOW + 600, GuCooldowns.createUntil(NOW, 1.0, 600));
        assertEquals(NOW + 300, GuCooldowns.createUntil(NOW, 2.0, 600));
        assertEquals(NOW + 4_800, GuCooldowns.createUntil(NOW, 0.125, 600));
    }

    @Test
    @DisplayName("only the timestamp says how long is left")
    void timestampAlone() {
        assertEquals(WINDOW, GuCooldowns.untilLeft(NOW, NOW + WINDOW, WINDOW));
        assertEquals(1, GuCooldowns.untilLeft(NOW + WINDOW - 1, NOW + WINDOW, WINDOW));
        assertEquals(0, GuCooldowns.untilLeft(NOW + WINDOW, NOW + WINDOW, WINDOW), "due is ready");
        assertEquals(0, GuCooldowns.untilLeft(NOW + WINDOW + 100, NOW + WINDOW, WINDOW), "long past is ready");
    }

    @Test
    @DisplayName("no timestamp or no window is no cooldown")
    void noneOrNoWindow() {
        assertEquals(0, GuCooldowns.untilLeft(NOW, GuCooldownData.NO_UNTIL, WINDOW));
        assertEquals(0, GuCooldowns.untilLeft(NOW, NOW + 10, 0));
    }

    @Test
    @DisplayName("a timestamp past the slowest clock's window is foreign")
    void foreignStamp() {
        int slowest = WINDOW * 8;
        assertEquals(slowest, GuCooldowns.untilLeft(NOW, NOW + slowest, WINDOW));
        assertEquals(0, GuCooldowns.untilLeft(NOW, NOW + slowest + 1, WINDOW));
    }

    @Test
    @DisplayName("one entry per form, shared by every Gu of it; expired entries drop on write")
    void sharedPerForm() {
        GuCooldownData data = GuCooldownData.DEFAULT.with(GuType.SHIELD, NOW + 100, NOW);
        assertEquals(NOW + 100, data.getUntil(GuType.SHIELD));
        assertEquals(GuCooldownData.NO_UNTIL, data.getUntil(GuType.MOON_BLADE));

        GuCooldownData later = data.with(GuType.MOON_BLADE, NOW + 210, NOW + 200);
        assertEquals(Map.of(GuType.MOON_BLADE.getTagPath(), NOW + 210), later.until(), "the due shield entry drops");
        assertEquals(NOW + 300, later.with(GuType.MOON_BLADE, NOW + 300, NOW + 200).getUntil(GuType.MOON_BLADE));
    }

    @Test
    @DisplayName("clearing a form drops only its entry; clearing an absent one returns the same data")
    void withoutDropsOneForm() {
        GuCooldownData both = GuCooldownData.DEFAULT.with(GuType.SHIELD, NOW + 100, NOW)
                .with(GuType.MOON_BLADE, NOW + 10, NOW);
        GuCooldownData cleared = both.without(GuType.SHIELD);
        assertEquals(GuCooldownData.NO_UNTIL, cleared.getUntil(GuType.SHIELD));
        assertEquals(Map.of(GuType.MOON_BLADE.getTagPath(), NOW + 10), cleared.until(), "the other form stays");
        assertSame(cleared, cleared.without(GuType.SHIELD), "nothing to clear");
        assertSame(GuCooldownData.DEFAULT, GuCooldownData.DEFAULT.without(GuType.HEAL));
        assertEquals(GuCooldownData.DEFAULT, cleared.without(GuType.MOON_BLADE), "the last entry cleared is empty");
        assertEquals(NOW + 100, both.getUntil(GuType.SHIELD), "the source data is unchanged");
    }
}
