package net.alex.guzhenren.gameplay.clock;

import java.util.function.BooleanSupplier;
import net.minecraft.Util;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import org.jetbrains.annotations.NotNull;

/**
 * 维度时钟的底层机制：给非主世界维度挂自己的昼夜钟[Day Clock]，以及让一个维度在同一服务端刻里多跑几遍（时间流速高于主世
 * 界的维度用）。哪个维度挂钟、跑几遍由调用方定（福地见 {@code BlissfulLands}）。
 * <ul>
 *   <li>⚠ 原版非主世界维度的 {@code DerivedLevelData#setDayTime} 是空方法、{@code getDayTime} 读主世界，睡醒跳到早晨的写
 *       入会被丢掉；{@link #attach} 之后该维度的昼夜读写改走传入的钟（{@code DerivedLevelDataMixin}），主世界维度挂不上，
 *       返回 {@code false}。</li>
 *   <li>⚠ {@link #runExtraPass} 整遍重跑 {@code ServerLevel#tick}：实体、方块实体、随机刻、区块与自然刷新都多跑一遍；计划
 *       刻（水流、红石）不会多跑，它们按与主世界共用的 {@code gameTime} 到期，而玩家身上的时间戳也都按它记，不能改。多跑
 *       的那遍不发 NeoForge 的 {@code LevelTickEvent}。</li>
 *   <li>⚠ 多跑的那遍跳过玩家与载着玩家的实体（{@link #skipsEntity}，由 {@code ServerLevelMixin} 在
 *       {@code tickNonPassenger} 开头问）：玩家本体只按 20 刻走，其自身时间倍率归 {@link TimeFlow}。{@link #asExtraPass}
 *       只立这面旗，测试用它单喂一个实体。</li>
 *   <li>{@link #markTickStart} 在服务端刻开头记时刻，{@link #hasBudget} 在本刻已用满 {@value #BUDGET_MILLIS} 毫秒后为
 *       假，调用方据此不再多跑（该维度的时间相应慢下来）；只在服务端线程调。</li>
 *   <li>两个可变静态（刻开头时刻 {@code tickStartNanos}、多跑旗 {@code extraPass}）是单个服务端刻内的瞬时值：每刻开头
 *       覆写、多跑结束即复位，不跨刻也不跨存档留存，Mixin 回调又只能静态查询，故不挂到维度或服务端对象上。</li>
 * </ul>
 */

public final class LevelClocks {

    private LevelClocks() {}

    public static final long BUDGET_MILLIS = 40L;
    private static final long BUDGET_NANOS = BUDGET_MILLIS * 1_000_000L;
    private static long tickStartNanos;
    private static boolean extraPass;

    //region The day clock [昼夜钟]
    public static boolean attach(@NotNull ServerLevel level, @NotNull DayClock clock) {
        if (!(level.getLevelData() instanceof DayClockHost host)) return false;
        host.guzhenren$setDayClock(clock);
        return true;
    }

    public static void detach(@NotNull ServerLevel level) {
        if (level.getLevelData() instanceof DayClockHost host) host.guzhenren$setDayClock(null);
    }
    //endregion

    //region Extra passes [多跑]
    public static void markTickStart() { tickStartNanos = Util.getNanos(); }

    public static boolean hasBudget() { return Util.getNanos() - tickStartNanos < BUDGET_NANOS; }

    public static void runExtraPass(@NotNull ServerLevel level, @NotNull BooleanSupplier hasTime) {
        level.getProfiler().push("guzhenrenExtraPass");
        try {
            asExtraPass(() -> level.tick(hasTime));
        } finally {
            level.getProfiler().pop();
        }
    }

    public static void asExtraPass(@NotNull Runnable pass) {
        extraPass = true;
        try {
            pass.run();
        } finally {
            extraPass = false;
        }
    }

    public static boolean skipsEntity(@NotNull Entity entity) {
        if (!extraPass) return false;
        if (entity instanceof Player) return true;

        for (Entity passenger : entity.getIndirectPassengers()) {
            if (passenger instanceof Player) return true;
        }
        return false;
    }
    //endregion
}
