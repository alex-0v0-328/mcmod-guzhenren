package net.alex.guzhenren.item.gu.tag;

import java.util.Locale;
import net.alex.guzhenren.core.NamedEnum;

/**
 * 蛊虫的用法标签（推导列）：用后即毁的一次性蛊为 {@link #ONCE}，其余可反复催动的为 {@link #CONTINUOUS}。
 * 提示框只对 {@link #ONCE} 显示「一次性」，占频率的位置。
 */

public enum GuUse implements GuTag, NamedEnum {

    CONTINUOUS,
    ONCE;

    @Override
    public String getTagName() { return "use_" + name().toLowerCase(Locale.ROOT); }

    @Override
    public long getBit() { return 1L << (GuTags.USE_SHIFT + ordinal()); }

    @Override
    public String getTranslationPrefix() { return "guzhenren.enum.gu.use."; }
}
