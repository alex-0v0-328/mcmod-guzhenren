package net.alex.guzhenren.item.gunext.tag;

import java.util.Locale;

/**
 * 用蛊方式：设计表「用蛊」列，一只蛊可多选，标签路径为 {@code use/<方式>}。
 * <ul>
 *   <li>{@link #PASSIVE} 在背包、空窍存储与本命槽均生效；{@link #INFUSE} 只配按用计养蛊，{@link #CONSUMABLE} 只配一次性
 *       养蛊，搭配由行声明的启动校验把关。</li>
 * </ul>
 */

public enum GuUse {

    ACTIVE,
    PASSIVE,
    INFUSE,
    CONSUMABLE;

    private static final String ROOT = "use";

    public String getTagPath() { return ROOT + TagPaths.SEPARATOR + name().toLowerCase(Locale.ROOT); }

    public String getTranslationKey() { return TagPaths.toTranslationKey(getTagPath()); }
}
