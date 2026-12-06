package net.alex.guzhenren.item.gu.tag;

import java.util.Locale;

/**
 * 蛊虫的形态标签（推导列）：由 {@link #derive} 按注册链与宿主推出，不手写。
 * <ul>
 *   <li>推导顺序：道痕蚀刻类为 {@link #MARKS}；被动心跳宿主为 {@link #PASSIVE}；带自动催动行为为 {@link #AUTO}；
 *       声明了时长为 {@link #BUFF}；其余为 {@link #INSTANT}。</li>
 *   <li>{@link #BUFF} 走统一限时管线，必有时长、到期结束；{@link #AUTO} 受伤时由服务端自动触发，拒绝手动右键。</li>
 * </ul>
 */

public enum GuForm implements GuTag {

    INSTANT,
    BUFF,
    AUTO,
    MARKS,
    PASSIVE;

    public static GuForm derive(boolean carving, boolean passive, boolean automatic, boolean timed) {
        if (carving) return MARKS;
        if (passive) return PASSIVE;
        if (automatic) return AUTO;
        return timed ? BUFF : INSTANT;
    }

    @Override
    public String getTagName() { return "form_" + name().toLowerCase(Locale.ROOT); }

    @Override
    public long getBit() { return 1L << (GuTags.FORM_SHIFT + ordinal()); }
}
