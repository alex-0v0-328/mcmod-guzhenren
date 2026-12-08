package net.alex.guzhenren.item.gu.form;

/**
 * 下属形态的操作方式：宿主按它把右键分派给催动流程，形态自己不碰输入。
 * <ul>
 *   <li>{@link #HOLD} 按住蓄满再催动（默认）；{@link #INSTANT} 一按即用（一次性蛊）；{@link #TAP_AND_HOLD} 轻点与按住各有
 *       用途（九叶生机草）；{@link #TAP_IN_PLACE} 轻点原地催动（元老蛊）；{@link #WHEEL} 开轮盘选目标（功倍蛊）；
 *       {@link #OWN_CHAIN} 走形态自带的输入链（月刃）。</li>
 *   <li>⚠ 这里不带任何等待：一次性蛊的 0.25 秒系统级输入保护挂在 {@code use/consumable} 上，归催动流程
 *       （{@code CastFlow.INPUT_GUARD_TICKS}），与操作方式无关。</li>
 * </ul>
 */

public enum InputProfile {

    HOLD,
    INSTANT,
    TAP_AND_HOLD,
    TAP_IN_PLACE,
    WHEEL,
    OWN_CHAIN
}
