package net.alex.guzhenren.gameplay.clock;

/**
 * 一个维度自己的昼夜钟[Day Clock]：挂上后该维度的 {@code dayTime} 读写都走它，不再读主世界、也不再丢写入；挂接见
 * {@link LevelClocks#attach}。
 */

public interface DayClock {

    long getDayTime();

    void setDayTime(long time);
}
