package net.alex.guzhenren.gameplay.clock;

import com.google.common.math.LongMath;
import net.alex.guzhenren.gameplay.path.PathEffect;
import net.alex.guzhenren.gameplay.path.PathEffectService;
import net.alex.guzhenren.registry.effect.ModPathEffectTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.player.Player;
import org.jetbrains.annotations.NotNull;

/**
 * 玩家时间流速服务：所有随自身时间缩放的数值均须经此类的三个入口换算。
 * <ul>
 *   <li>{@link #getSelfRate} 遍历玩家身上的更蛊流派效果（真值，不读原版药水图标），按层数取
 *       {@link TimeRateContributor} 的倍率；两更与三更互斥不并存，万一同在也只取最大者，倍率从不相加。</li>
 *   <li>⚠ 所在维度的时间倍率不进玩家换算：福地的倍率只让福地维度自己多跑（{@link LevelClocks}）。</li>
 *   <li>⚠ 业务调用处只允许按语义选用三个换算方法之一，切勿自行读取倍率手写乘除（仅界面 {@code InfoModel} 可直接读
 *       {@link #getSelfRate} 展示）：{@link #shortenWait} 缩短蓄力、冷却或仪式等等待时长；{@link #scale(Player, long)}
 *       放大每秒心跳的产出与消耗；{@link #getSteps} 计算温养[Nourish]、炼蛊等进度与扣费耦合的系统在本拍应执行的
 *       整步数。</li>
 *   <li>非整数倍率对整数的缩放（{@link #scale(double, long, RandomSource)} 与 {@link #getSteps(double, RandomSource)}）
 *       按小数部分作概率进位以保持数学期望精确，整数倍率不消耗随机数；{@link #scale(double, double)} 保留浮点数供调用方
 *       自行累积余数（如真元回复的 {@code essenceCarry}）。</li>
 *   <li>每秒心跳通过 {@link Beat} 在拍初采样一次倍率；纯算术重载方法直接接收 {@code rate}，供无世界环境的单元测试
 *       调用。</li>
 * </ul>
 */

public final class TimeFlow {

    private TimeFlow() {}

    public static final int NORMAL_RATE = 1;
    public static final double MIN_RATE = 0.125;

    //region the rate [速率]
    public static int getSelfRate(@NotNull Player player) {
        int rate = 0;
        long now = player.level().getGameTime();
        for (PathEffect<?> effect : PathEffectService.getEffects(player)) {
            if (effect.type() != ModPathEffectTypes.WATCH_RATE || effect.hasRunOut(now)) continue;

            ResourceLocation form = (ResourceLocation) effect.payload();
            if (BuiltInRegistries.MOB_EFFECT.get(form) instanceof TimeRateContributor contributor) {
                rate = Math.max(rate, contributor.timeRate(effect.layers() - 1));
            }
        }
        //   TODO(宙道造诣): a grade term joins HERE, so that no caller has to learn about it.
        return Math.max(NORMAL_RATE, rate);
    }

    public static double getRate(@NotNull Player player) { return getSelfRate(player); }
    //endregion

    //region the three verbs [三个动词]
    public static int shortenWait(@NotNull Player player, int ticks) { return shortenWait(getRate(player), ticks); }

    public static long scale(@NotNull Player player, long amount) {
        return scale(getRate(player), amount, player.getRandom());
    }

    public static int getSteps(@NotNull Player player) { return getSteps(getRate(player), player.getRandom()); }
    //endregion

    //region the arithmetic alone [纯算术]
    public static int shortenWait(double rate, int ticks) {
        return ticks <= 0 ? ticks : Math.clamp((long) (ticks / rate), 1, Integer.MAX_VALUE);
    }

    public static long scale(double rate, long amount, @NotNull RandomSource random) {
        if (rate == Math.rint(rate)) return LongMath.saturatedMultiply(amount, (long) rate);
        return roll(amount * rate, random);
    }

    public static double scale(double rate, double amount) { return amount * rate; }

    public static int getSteps(double rate, @NotNull RandomSource random) { return (int) roll(rate, random); }

    private static long roll(double value, RandomSource random) {
        long whole = (long) Math.floor(value);
        double fraction = value - whole;
        return fraction > 0.0 && random.nextDouble() < fraction ? whole + 1 : whole;
    }
    //endregion
}
