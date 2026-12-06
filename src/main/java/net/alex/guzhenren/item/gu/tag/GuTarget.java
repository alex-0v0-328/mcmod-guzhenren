package net.alex.guzhenren.item.gu.tag;

import java.util.Locale;
import net.alex.guzhenren.core.NamedEnum;

/** 蛊虫的对象标签（手写列）：效果落在自身、单体、范围、地形还是另一只蛊上。 */

public enum GuTarget implements GuTag, NamedEnum {

    SELF,
    SINGLE,
    AREA,
    TERRAIN,
    GU;

    @Override
    public String getTagName() { return "target_" + name().toLowerCase(Locale.ROOT); }

    @Override
    public long getBit() { return 1L << (GuTags.TARGET_SHIFT + ordinal()); }

    @Override
    public String getTranslationPrefix() { return "guzhenren.enum.gu.target."; }
}
