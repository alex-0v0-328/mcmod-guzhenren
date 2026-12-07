package net.alex.guzhenren.item.gunext.engine.cast;

import net.minecraft.util.RandomSource;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * 注入流程定量算术（数值沿用旧框架注入）：真元池节奏每步取池 1/9 至 1/2，一周期付 8/9；蛊节奏每步一轮的 1/8 向上取整；
 * 池低于下限不注；一步不越过本轮剩余与灌注上限；炼化蛊节奏一次倒完；创造模式真元池至少为下限。
 */

class ChannelFlowTest {

    private static final double NORMAL = 1.0;
    private static final long ROUND = 40L;
    private static final long NO_LIMIT = Long.MAX_VALUE;
    private static final int STEP = ChannelFlow.STEP_TICKS;
    private final RandomSource random = RandomSource.create(1L);

    @Test
    @DisplayName("pool-paced steps run from a ninth up to a half of the pool")
    void poolPaced() {
        long[] expected = { 10, 11, 12, 15, 18, 22, 30, 45 };
        for (int index = 0; index < expected.length; index++) {
            assertEquals(expected[index], ChannelFlow.getPoolPacedStep(90, index * STEP, NORMAL, random));
        }
        assertEquals(10, ChannelFlow.getPoolPacedStep(90, 8 * STEP, NORMAL, random), "the cycle repeats each round");
    }

    @Test
    @DisplayName("a pool-paced cycle pays eight ninths of the pool")
    void cyclePays() {
        long pool = 9_000;
        for (int index = 0; index < 8; index++) {
            pool -= ChannelFlow.getPoolPacedStep(pool, index * STEP, NORMAL, random);
        }
        assertEquals(1_000, pool);
    }

    @Test
    @DisplayName("a faster clock scales the step but never past the pool")
    void timeFlow() {
        assertEquals(20, ChannelFlow.getPoolPacedStep(90, 0, 2.0, random));
        assertEquals(90, ChannelFlow.getPoolPacedStep(90, 7 * STEP, 3.0, random));
    }

    @Test
    @DisplayName("a Gu-paced step is an eighth of a round rounded up, capped by the pool")
    void guPaced() {
        assertEquals(5, ChannelFlow.getGuPacedStep(1_000, ROUND, NORMAL, random));
        assertEquals(10, ChannelFlow.getGuPacedStep(1_000, ROUND, 2.0, random));
        assertEquals(6, ChannelFlow.getGuPacedStep(1_000, 41, NORMAL, random));
        assertEquals(3, ChannelFlow.getGuPacedStep(3, ROUND, NORMAL, random));
    }

    @Test
    @DisplayName("a pool below the floor moves nothing")
    void floor() {
        long below = ChannelFlow.ESSENCE_FLOOR - 1;
        assertEquals(0L, ChannelFlow.getRefineStep(below, true, 0, NORMAL, random));
        assertEquals(0L, ChannelFlow.getRefineStep(below, false, 0, NORMAL, random));
        assertEquals(0L, ChannelFlow.getPourStep(below, true, 0, 0, NO_LIMIT, ROUND, NORMAL, random));
    }

    @Test
    @DisplayName("refining pours the whole pool when Gu-paced and the cycle step otherwise")
    void refine() {
        assertEquals(500L, ChannelFlow.getRefineStep(500, true, 0, NORMAL, random));
        assertEquals(55L, ChannelFlow.getRefineStep(500, false, 0, NORMAL, random));
    }

    @Test
    @DisplayName("a pour step never passes the end of the round and a full round opens a fresh one")
    void roundEnd() {
        assertEquals(5, ChannelFlow.getPourStep(1_000, true, 0, 0, NO_LIMIT, ROUND, NORMAL, random));
        assertEquals(2, ChannelFlow.getPourStep(1_000, true, 0, 38, NO_LIMIT, ROUND, NORMAL, random));
        assertEquals(35, ChannelFlow.getPourStep(1_000, false, 7 * STEP, 5, NO_LIMIT, ROUND, NORMAL, random));
        assertEquals(5, ChannelFlow.getPourStep(1_000, true, 0, ROUND, NO_LIMIT, ROUND, NORMAL, random));
    }

    @Test
    @DisplayName("a pour step is capped by the upkeep's pour limit")
    void limit() {
        assertEquals(3, ChannelFlow.getPourStep(1_000, true, 0, 0, 3, ROUND, NORMAL, random));
        assertEquals(0, ChannelFlow.getPourStep(1_000, true, 0, 0, 0, ROUND, NORMAL, random));
    }

    @Test
    @DisplayName("creative sizes from at least the floor")
    void creativePool() {
        assertEquals(ChannelFlow.ESSENCE_FLOOR, ChannelFlow.getStepPool(0, true));
        assertEquals(500, ChannelFlow.getStepPool(500, true));
        assertEquals(0, ChannelFlow.getStepPool(0, false));
    }
}
