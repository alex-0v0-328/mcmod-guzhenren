package net.alex.guzhenren.gameplay.clock;

import org.jetbrains.annotations.Nullable;

/**
 * 能挂昼夜钟[Day Clock]的维度数据，由 {@code DerivedLevelDataMixin} 实现在原版 {@code DerivedLevelData} 上；业务代码不直接
 * 调，走 {@link LevelClocks#attach} 与 {@link LevelClocks#detach}。
 */

public interface DayClockHost {

    void guzhenren$setDayClock(@Nullable DayClock clock);
}
