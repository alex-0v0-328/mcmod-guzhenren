package net.alex.guzhenren.item.gunext.engine.upkeep;

import net.alex.guzhenren.gameplay.aperture.Rank;
import net.alex.guzhenren.item.gunext.stack.GuSatiety;
import net.alex.guzhenren.item.gunext.stack.GuSatiety.Notice;
import net.alex.guzhenren.item.gunext.tag.GuRaise;
import org.jetbrains.annotations.Nullable;

/**
 * 无需喂养 · 每日限次的饱食度规则：每日 5 次、最多透支 2 次，透支后罚 2 天；不进食、不饿死，次数与透支都用尽即拒绝
 * 催动；参数全读 {@link GuRaise#NO_NEED_DAILY}，不用存粮格（{@code stock} 恒为 0）。
 * <ul>
 *   <li>罚期存法（主会话补充裁定）：{@code penaltyDay} 为罚期首日 = 透支当日 + 1，{@code penaltyCut} 为透支次数；今天
 *       落在 {@code [penaltyDay, penaltyDay + 2)} 即在罚期（{@link #isPenalizedOn}），罚期内每日次数为
 *       {@code 5 − penaltyCut}（{@link #getUsesPerDayOn}）且不能透支。透支当日仍可再透支 1 次，次数记进同一罚期。</li>
 *   <li>罚期结束（第 3 天起）才能再透支，所以不叠罚；新的透支另起一段罚期，罚减从 1 记起。</li>
 *   <li>⚠ 全部结算按「今天」惰性算（{@link #refreshedOn}）：开着的份早于今天即作废、罚期按日序号判定，箱子与福地库藏里
 *       没赶上日切的蛊也读得对；日切 {@link #turnDay} 只是把同样的结果写回，过期罚期顺手清掉。</li>
 *   <li>提示只在扣透支时发：扣到 0 为「力竭」，否则为「今日已经疲惫」。</li>
 *   <li>物品条画当日剩余次数比每日 5 次（罚期内随之变短）；只剩透支时画透支余量（罚期内为空）。</li>
 * </ul>
 */

public final class DailyCapUpkeep implements UpkeepRule {

    public static final DailyCapUpkeep INSTANCE = new DailyCapUpkeep();
    private static final GuRaise RAISE = GuRaise.NO_NEED_DAILY;

    private DailyCapUpkeep() {}

    @Override
    public GuSatiety full(Rank rank) {
        return new GuSatiety(0, GuSatiety.NO_DAY, 0, RAISE.getOverdraft(), 0, GuSatiety.NO_DAY, 0);
    }

    //region the penalty [罚期]
    public boolean isPenalizedOn(GuSatiety satiety, long today) {
        long first = satiety.penaltyDay();
        return first != GuSatiety.NO_DAY && today >= first && today < first + RAISE.getPenaltyDays();
    }

    public int getUsesPerDayOn(GuSatiety satiety, long today) {
        int cut = isPenalizedOn(satiety, today) ? satiety.penaltyCut() : 0;
        return Math.max(0, RAISE.getUsesPerDay() - cut);
    }

    @Override
    public GuSatiety refreshedOn(GuSatiety satiety, long today) {
        boolean over = satiety.penaltyDay() != GuSatiety.NO_DAY
                && today >= satiety.penaltyDay() + RAISE.getPenaltyDays();
        long penaltyDay = over ? GuSatiety.NO_DAY : satiety.penaltyDay();
        int penaltyCut = over ? 0 : satiety.penaltyCut();
        if (satiety.isOpenOn(today)) {
            return new GuSatiety(0, satiety.day(), satiety.usedToday(), satiety.overdraftLeft(), 0, penaltyDay,
                    penaltyCut);
        }
        GuSatiety closed = new GuSatiety(0, GuSatiety.NO_DAY, 0, 0, 0, penaltyDay, penaltyCut);
        int overdraft = isPenalizedOn(closed, today) ? 0 : RAISE.getOverdraft();
        return new GuSatiety(0, GuSatiety.NO_DAY, 0, overdraft, 0, penaltyDay, penaltyCut);
    }
    //endregion

    //region uses [催动]
    @Override
    public int getUsesLeftOn(GuSatiety satiety, long today) {
        GuSatiety now = refreshedOn(satiety, today);
        return Math.max(0, getUsesPerDayOn(now, today) - now.usedToday());
    }

    private int getOverdraftLeftOn(GuSatiety now, long today) {
        return isPenalizedOn(now, today) ? 0 : now.overdraftLeft();
    }

    @Override
    public boolean canSpend(GuSatiety satiety, long today) {
        GuSatiety now = refreshedOn(satiety, today);
        return getUsesLeftOn(now, today) > 0 || getOverdraftLeftOn(now, today) > 0;
    }

    @Override
    public GuSatiety spend(GuSatiety satiety, long today) {
        GuSatiety now = refreshedOn(satiety, today);
        long day = now.isOpenOn(today) ? now.day() : today;
        if (now.usedToday() < getUsesPerDayOn(now, today)) {
            return new GuSatiety(0, day, now.usedToday() + 1, now.overdraftLeft(), 0, now.penaltyDay(),
                    now.penaltyCut());
        }
        if (getOverdraftLeftOn(now, today) <= 0) return now;

        long penaltyDay = today + 1L;
        int penaltyCut = now.penaltyDay() == penaltyDay ? now.penaltyCut() + 1 : 1;
        return new GuSatiety(0, day, now.usedToday(), now.overdraftLeft() - 1, 0, penaltyDay, penaltyCut);
    }

    @Override
    public boolean isStarved(GuSatiety satiety) { return false; }
    //endregion

    //region the day turn and meals [日切与进食]
    @Override
    public GuSatiety turnDay(GuSatiety satiety, long today) {
        GuSatiety closed = new GuSatiety(0, GuSatiety.NO_DAY, 0, 0, 0, satiety.penaltyDay(), satiety.penaltyCut());
        return refreshedOn(closed, today);
    }

    @Override
    public int getRoom(GuSatiety satiety, Rank rank) { return 0; }

    @Override
    public GuSatiety feed(GuSatiety satiety, Rank rank, int shares) { return satiety; }

    @Override
    public boolean wantsMeal(GuSatiety satiety) { return false; }
    //endregion

    //region notices [提示]
    @Override
    public @Nullable Notice getNotice(GuSatiety before, GuSatiety taken, GuSatiety fed) {
        if (taken.overdraftLeft() >= before.overdraftLeft()) return null;
        return taken.overdraftLeft() == 0 ? Notice.EXHAUSTED : Notice.TIRED;
    }
    //endregion

    //region display [显示]
    @Override
    public boolean isOverdraftOnly(GuSatiety satiety, long today) { return getUsesLeftOn(satiety, today) <= 0; }

    @Override
    public float getBarFraction(GuSatiety satiety, Rank rank, long today) {
        GuSatiety now = refreshedOn(satiety, today);
        if (isOverdraftOnly(now, today)) return getOverdraftLeftOn(now, today) / (float) RAISE.getOverdraft();
        return Math.min(1.0F, getUsesLeftOn(now, today) / (float) RAISE.getUsesPerDay());
    }
    //endregion
}
