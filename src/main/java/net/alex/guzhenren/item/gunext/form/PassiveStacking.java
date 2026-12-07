package net.alex.guzhenren.item.gunext.form;

/**
 * 同一下属形态的多只被动蛊怎样一起生效：被动扫描按它分组，形态只声明。
 * <ul>
 *   <li>{@link #HIGHEST_ONLY} 只启动转数最高的一只（自力更生蛊、苦力蛊）；{@link #STACKS} 各只叠加（天元宝莲族）；
 *       {@link #EACH} 各只独立结算（九叶生机草各株独立产叶）。</li>
 * </ul>
 */

public enum PassiveStacking {

    HIGHEST_ONLY,
    STACKS,
    EACH
}
