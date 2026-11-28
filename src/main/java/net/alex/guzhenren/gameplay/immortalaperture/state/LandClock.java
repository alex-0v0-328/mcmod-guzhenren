package net.alex.guzhenren.gameplay.immortalaperture.state;

import net.alex.guzhenren.core.ModSavedData.StackIo;
import net.alex.guzhenren.gameplay.clock.DayClock;
import net.minecraft.nbt.CompoundTag;
import org.jetbrains.annotations.NotNull;

/**
 * 一处福地[Blissful Land]自己的时钟：昼夜时刻与福地已走过的刻数，都按福地时间记（福地每跑一遍进一刻，狐仙福地一个服务端
 * 刻跑 5 遍）。
 * <ul>
 *   <li>昼夜（{@link #getDayTime}）是挂在福地维度上的昼夜钟（{@code LevelClocks#attach}）：睡觉、{@code /time} 写的都是
 *       它，主世界不动；「昼夜更替」规则关着时 {@link #advance} 只进刻数。</li>
 *   <li>刻数（{@link #ticks}）给托管轮定节拍（{@link LandHostingJob#INTERVAL_TICKS} 是福地刻）；停服期间不走，不补算。</li>
 *   <li>本类是存档段 {@link #PART}（子项 {@code clock}），任何改动经回调通知所属存档置脏；失主不清零。</li>
 * </ul>
 */

public final class LandClock implements LandSavePart.State, DayClock {

    public static final LandSavePart<LandClock> PART = new LandSavePart<>("clock", LandClock::new);

    private final Runnable changed;
    private long dayTime;
    private long ticks;

    public LandClock(@NotNull Runnable changed) { this.changed = changed; }

    public static @NotNull LandClock of(@NotNull BlissfulLandData data) { return data.part(PART); }

    @Override
    public long getDayTime() { return dayTime; }

    @Override
    public void setDayTime(long time) {
        if (time == dayTime) return;
        dayTime = time;
        changed.run();
    }

    public long ticks() { return ticks; }

    public void advance(boolean daylight) {
        ticks++;
        if (daylight) dayTime++;
        changed.run();
    }

    @Override
    public void save(@NotNull CompoundTag tag, @NotNull String key, @NotNull StackIo stacks) {
        CompoundTag clock = new CompoundTag();
        clock.putLong("day_time", dayTime);
        clock.putLong("ticks", ticks);
        tag.put(key, clock);
    }

    @Override
    public void load(@NotNull CompoundTag tag, @NotNull String key, @NotNull StackIo stacks) {
        CompoundTag clock = tag.getCompound(key);
        dayTime = clock.getLong("day_time");
        ticks = clock.getLong("ticks");
    }
}
