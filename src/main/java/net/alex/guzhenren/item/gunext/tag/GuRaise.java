package net.alex.guzhenren.item.gunext.tag;

import com.google.common.math.LongMath;
import net.alex.guzhenren.gameplay.aperture.Rank;

/**
 * 养蛊方式：设计表「养蛊」列，标签路径为 {@code raise/<方式>}，并是该蛊真元费用与饱食度参数的唯一来源（R 为蛊虫转数）。
 * <ul>
 *   <li>真元：炼化 {@link #getRefineEssence}（一次性为 0）；单次 {@link #getUseEssence}（按天计三档、每日限次；其余为
 *       0）；按用计一轮 {@link #getRoundEssence}（其余为 0）。</li>
 *   <li>饱食度：{@link #getSatietyCap} 为饱食度条格数（按天计为天数，按用计为份数，每日限次为每日次数）；透支、每日
 *       次数、饿天、罚期、按用计一轮份数与停用线各有读取方法，不适用的方式一律为 0。</li>
 *   <li>⚠ 这里只给参数，扣量、日切、喂食与罚期的结算归养蛊引擎；按用计的已扣格数按已投入真元比例取整（主会话裁定），
 *       不在这里折算每格真元。</li>
 * </ul>
 */

public enum GuRaise {

    DAILY_HIGH("daily/high", 40, 5, 1),
    DAILY_MID("daily/mid", 10, 3, 2),
    DAILY_LOW("daily/low", 5, 2, 3),
    BY_USAGE("by_usage", 0, 0, 0),
    NO_NEED_DAILY("no_need/daily", 5, 2, 0),
    NO_NEED("no_need", 0, 0, 0),
    SINGLE_USE("single_use", 0, 0, 0);

    private static final String ROOT = "raise";
    private static final long REFINE_BASE = 800L;
    private static final long DAILY_HIGH_BASE = 10L;
    private static final long DAILY_MID_BASE = 40L;
    private static final long DAILY_LOW_BASE = 80L;
    private static final long DAILY_CAP_BASE = 100L;
    private static final long ROUND_BASE = 1_600L;
    private static final long ESSENCE_GROWTH = 8L;
    private static final long ROUND_GROWTH = 10L;
    private static final int USAGE_STOP_SHARES = 2;
    private static final int USAGE_DAILY_DRAIN = 1;
    private static final int DAILY_CAP_PENALTY_DAYS = 2;
    private final String subPath;
    private final int usesPerDay;
    private final int overdraft;
    private final int hungryDaysPerOverdraft;

    GuRaise(String subPath, int usesPerDay, int overdraft, int hungryDaysPerOverdraft) {
        this.subPath = subPath;
        this.usesPerDay = usesPerDay;
        this.overdraft = overdraft;
        this.hungryDaysPerOverdraft = hungryDaysPerOverdraft;
    }

    public String getTagPath() { return ROOT + TagPaths.SEPARATOR + subPath; }

    public String getTranslationKey() { return TagPaths.toTranslationKey(getTagPath()); }

    //region the kind [方式]
    /** 按天计三档之一。 */
    public boolean isDaily() { return this == DAILY_HIGH || this == DAILY_MID || this == DAILY_LOW; }

    /** 吃食物：按天计三档与按用计。 */
    public boolean eats() { return isDaily() || this == BY_USAGE; }

    /** 记饱食度：吃食物的四种加每日限次。 */
    public boolean isTracked() { return eats() || this == NO_NEED_DAILY; }
    //endregion

    //region essence [真元]
    public long getRefineEssence(Rank rank) {
        return this == SINGLE_USE ? 0L : REFINE_BASE * grow(ESSENCE_GROWTH, rank);
    }

    public long getUseEssence(Rank rank) {
        long base = switch (this) {
            case DAILY_HIGH -> DAILY_HIGH_BASE;
            case DAILY_MID -> DAILY_MID_BASE;
            case DAILY_LOW -> DAILY_LOW_BASE;
            case NO_NEED_DAILY -> DAILY_CAP_BASE;
            case BY_USAGE, NO_NEED, SINGLE_USE -> 0L;
        };
        return base == 0L ? 0L : base * grow(ESSENCE_GROWTH, rank);
    }

    public long getRoundEssence(Rank rank) { return this == BY_USAGE ? ROUND_BASE * grow(ROUND_GROWTH, rank) : 0L; }

    private static long grow(long factor, Rank rank) {
        return LongMath.checkedPow(factor, MortalRank.getNumber(rank) - 1);
    }
    //endregion

    //region satiety [饱食度]
    public int getSatietyCap(Rank rank) {
        int r = MortalRank.getNumber(rank);
        if (isDaily()) return r * (r + 3) / 2;
        if (this == BY_USAGE) return 2 * r + 2;
        return this == NO_NEED_DAILY ? usesPerDay : 0;
    }

    public int getUsesPerDay() { return usesPerDay; }

    public int getOverdraft() { return overdraft; }

    public int getHungryDaysPerOverdraft() { return hungryDaysPerOverdraft; }

    public int getRoundShares(Rank rank) { return this == BY_USAGE ? 4 * MortalRank.getNumber(rank) + 4 : 0; }

    public int getStopShares() { return this == BY_USAGE ? USAGE_STOP_SHARES : 0; }

    public int getDailyDrain() { return this == BY_USAGE ? USAGE_DAILY_DRAIN : 0; }

    public int getPenaltyDays() { return this == NO_NEED_DAILY ? DAILY_CAP_PENALTY_DAYS : 0; }
    //endregion
}
