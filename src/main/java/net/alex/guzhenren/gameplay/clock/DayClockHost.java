package net.alex.guzhenren.gameplay.clock;

import org.jetbrains.annotations.Nullable;

/**
 * 能挂昼夜钟[Day Clock]的维度数据，由 {@code DerivedLevelDataMixin} 实现在原版 {@code DerivedLevelData} 上；业务代码不直接
 * 调，走 {@link LevelClocks#attach} 与 {@link LevelClocks#detach}。{@code dayTimePerTick} 是发给客户端的每刻昼夜步长，
 * 钟为空时不用。
 */

public interface DayClockHost {

    void guzhenren$setDayClock(@Nullable DayClock clock, float dayTimePerTick);
}
