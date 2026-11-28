package net.alex.guzhenren.gameplay.immortalaperture.state;

import net.alex.guzhenren.core.Ticks;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/**
 * 福地托管任务[Land Hosting Job]：一个功能在托管轮里替主人干的活，每 {@value #INTERVAL_TICKS} 福地刻（{@link LandClock}）、
 * 有主时由组装层按顺序调一次；各任务用自己的预算，互不挤占，返回本轮处理的对象数，经营状态记在功能自己的存档段里。
 * <ul>
 *   <li>{@code owner} 是在线的主人，不在线为空（宰杀、捕获的掉落照样进库藏）。</li>
 *   <li>{@link #secondsUntilNext} 给面板倒计时用，按福地此刻的速度折成现实秒（主人在福地里看面板时即福地秒），与组装层
 *       的触发刻对齐。</li>
 * </ul>
 */

@FunctionalInterface
public interface LandHostingJob {

    int INTERVAL_TICKS = 60 * Ticks.SECOND;

    int host(@NotNull ServerLevel level, @NotNull BlissfulLandData data, @Nullable ServerPlayer owner);

    static int secondsUntilNext(@NotNull BlissfulLandData data) {
        LandClock clock = LandClock.of(data);
        int left = INTERVAL_TICKS - (int) (clock.ticks() % INTERVAL_TICKS);
        return Ticks.ceilSeconds(Math.ceilDiv(left, clock.speed()));
    }
}
