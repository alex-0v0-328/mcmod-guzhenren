package net.alex.guzhenren.item.gu.tag;

import net.alex.guzhenren.core.Ticks;
import net.alex.guzhenren.gameplay.aperture.Rank;

/**
 * 下属形态的冷却公式：挂在 {@link GuType} 常量上，按蛊虫转数 R 算出冷却刻数，冷却归形态、不归单只蛊。
 * <ul>
 *   <li>三种写法：{@link #NONE} 无冷却，{@link #seconds} 固定秒数，{@link #ladder} 为 {@code perStep × (R + 1)} 秒；
 *       同一公式只取其一。</li>
 *   <li>放在标签包而非 {@code form}：{@link GuType} 带冷却，而标签包是蛊虫框架最底层，不得上引 {@code form}。</li>
 *   <li>⚠ 这里只有公式：冷却状态按「玩家 × {@link GuType}」记、经时间流速缩短，都归催动引擎；一次性蛊与炼化完成的 0.25
 *       秒是系统级输入保护（{@code CastFlow.INPUT_GUARD_TICKS}），不算冷却、不经时间流速缩短。</li>
 * </ul>
 */

public record Cooldown(int fixedTicks, int secondsPerStep) {

    public static final Cooldown NONE = new Cooldown(0, 0);

    public Cooldown {
        if (fixedTicks < 0 || secondsPerStep < 0) throw new IllegalArgumentException("a cooldown is never negative");
        if (fixedTicks > 0 && secondsPerStep > 0) {
            throw new IllegalArgumentException("a cooldown is either fixed or a ladder, not both");
        }
    }

    public static Cooldown seconds(double seconds) {
        double ticks = seconds * Ticks.SECOND;
        long whole = Math.round(ticks);
        if (whole <= 0L || whole > Integer.MAX_VALUE || Math.abs(ticks - whole) > 1.0E-9) {
            throw new IllegalArgumentException("a fixed cooldown of " + seconds + " s is not a whole number of ticks");
        }
        return new Cooldown((int) whole, 0);
    }

    public static Cooldown ladder(int secondsPerStep) {
        if (secondsPerStep <= 0) throw new IllegalArgumentException("a ladder climbs by a positive step");
        return new Cooldown(0, secondsPerStep);
    }

    public boolean isNone() { return fixedTicks == 0 && secondsPerStep == 0; }

    public int getTicks(Rank rank) {
        if (secondsPerStep == 0) return fixedTicks;
        return secondsPerStep * (MortalRank.getNumber(rank) + 1) * Ticks.SECOND;
    }
}
