package net.alex.guzhenren.gameplay.clock;

/**
 * 提升玩家自身时间流速的药水效果接口：{@link TimeFlow#getSelfRate} 遍历玩家的更蛊流派效果，按层数取此接口返回的倍率并
 * 只用最大者（不相加），使 {@code gameplay.clock} 无需依赖 {@code effect} 包；维度时间倍率
 * （{@code ModDimensions.AnchoredDimension#timeRate}）不走此接口。
 */

public interface TimeRateContributor {

    int timeRate(int amplifier);
}
