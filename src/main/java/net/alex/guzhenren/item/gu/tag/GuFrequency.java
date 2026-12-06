package net.alex.guzhenren.item.gu.tag;

import java.util.Locale;
import net.alex.guzhenren.core.NamedEnum;

/**
 * 蛊虫的频率标签（推导列）：注册链声明天数类饱食度时定下，同时给出该档的三个饱食参数。
 * <ul>
 *   <li>高 / 中 / 低频：每日上限 40 / 10 / 5 次，透支上限 5 / 3 / 2 次，存粮归零后每 1 / 2 / 3 天扣 1 次透支。</li>
 *   <li>道痕蚀刻类、每日刷新类、不进食的蛊与一次性蛊没有频率标签。</li>
 * </ul>
 */

public enum GuFrequency implements GuTag, NamedEnum {

    HIGH(40, 5, 1),
    MID(10, 3, 2),
    LOW(5, 2, 3);

    private final int usesPerDay;
    private final int overdraft;
    private final int hungryDaysPerOverdraft;

    GuFrequency(int usesPerDay, int overdraft, int hungryDaysPerOverdraft) {
        this.usesPerDay = usesPerDay;
        this.overdraft = overdraft;
        this.hungryDaysPerOverdraft = hungryDaysPerOverdraft;
    }

    public int getUsesPerDay() { return usesPerDay; }

    public int getOverdraft() { return overdraft; }

    public int getHungryDaysPerOverdraft() { return hungryDaysPerOverdraft; }

    @Override
    public String getTagName() { return "freq_" + name().toLowerCase(Locale.ROOT); }

    @Override
    public long getBit() { return 1L << (GuTags.FREQUENCY_SHIFT + ordinal()); }

    @Override
    public String getTranslationPrefix() { return "guzhenren.enum.gu.frequency."; }
}
