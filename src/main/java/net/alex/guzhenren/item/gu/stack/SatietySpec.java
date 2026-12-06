package net.alex.guzhenren.item.gu.stack;

/**
 * 单只蛊的蛊虫饱食度规格：注册链声明一次，{@link GuSatiety} 的全部结算都按它算。
 * <ul>
 *   <li>三项参数：上限（{@code cap} 份加 {@code overdraft} 次透支）、单份换算（{@code usesPerShare} 次催动，或道痕蚀刻
 *       类的 {@code essencePerShare} 真元）、每日自动扣除（{@code dailyDrain} 份；天数类存粮归零后改为每
 *       {@code hungryDaysPerOverdraft} 天扣 1 次透支）。</li>
 *   <li>天数类 {@link #days}：1 份即 1 天，当日用过才扣；道痕蚀刻类 {@link #carving}：一轮灌注 {@code sharesPerRound}
 *       份，剩 {@code stopAt} 份即停；每日刷新类 {@link #daily}：1 份加透支，不进食、不会饿死，耗尽后拒绝催动，换日
 *       回满。</li>
 *   <li>{@link #NONE} 为不记饱食度的蛊（一次性蛊、元老蛊、天元宝莲、九叶生机草）。</li>
 * </ul>
 */

public record SatietySpec(Kind kind, int cap, int usesPerShare, int overdraft, int hungryDaysPerOverdraft,
                          int dailyDrain, int sharesPerRound, int essencePerShare, int stopAt) {

    public static final SatietySpec NONE = new SatietySpec(Kind.NONE, 0, 0, 0, 0, 0, 0, 0, 0);
    private static final int DAILY_SHARES = 1;

    public enum Kind { NONE, DAYS, CARVING, DAILY }

    public static SatietySpec days(int days, int usesPerDay, int overdraft, int hungryDaysPerOverdraft) {
        return new SatietySpec(Kind.DAYS, days, usesPerDay, overdraft, hungryDaysPerOverdraft, 0, 0, 0, 0);
    }

    public static SatietySpec carving(int cap, int sharesPerRound, int essencePerShare, int stopAt) {
        return new SatietySpec(Kind.CARVING, cap, 0, 0, 0, 1, sharesPerRound, essencePerShare, stopAt);
    }

    public static SatietySpec daily(int usesPerDay, int overdraft) {
        return new SatietySpec(Kind.DAILY, DAILY_SHARES, usesPerDay, overdraft, 0, 0, 0, 0, 0);
    }

    public boolean isTracked() { return kind != Kind.NONE; }

    public boolean countsUses() { return kind == Kind.DAYS || kind == Kind.DAILY; }

    public boolean eats() { return kind == Kind.DAYS || kind == Kind.CARVING; }

    public boolean starves() { return eats(); }

    public int getRoundEssence() { return Math.multiplyExact(sharesPerRound, essencePerShare); }
}
