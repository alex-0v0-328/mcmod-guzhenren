package net.alex.guzhenren.gameplay.clock;

/**
 * 一个维度自己的昼夜钟[Day Clock]：挂上后该维度的 {@code dayTime} 读写都走它，不再读主世界、也不再丢写入；挂接见
 * {@link LevelClocks#attach}。{@link #getDayTimePerTick} 是发给客户端的每刻昼夜步长（负数 = 原版每刻一步），客户端据此在两
 * 次同步之间自己推进。
 */

public interface DayClock {

    long getDayTime();

    void setDayTime(long time);

    float getDayTimePerTick();
}
