package net.alex.guzhenren.item.gu.tag;

import java.util.Locale;

/**
 * 蛊虫的功倍标签（手写列）：功倍[Amplify Effect]修饰落在这只蛊的哪一项上。
 * <ul>
 *   <li>{@link #REFUSE} 禁止功倍；{@link #DURATION} 乘时长，只有限时形态可挂；{@link #VALUE} 乘主数值，只有带主数值
 *       的功能可挂；{@link #RADIUS} 加半径，只有改地形可挂。搭配是否合法由注册期校验把关。</li>
 * </ul>
 */

public enum GuAmplify implements GuTag {

    REFUSE,
    DURATION,
    VALUE,
    RADIUS;

    @Override
    public String getTagName() { return "amplify_" + name().toLowerCase(Locale.ROOT); }

    @Override
    public long getBit() { return 1L << (GuTags.AMPLIFY_SHIFT + ordinal()); }
}
