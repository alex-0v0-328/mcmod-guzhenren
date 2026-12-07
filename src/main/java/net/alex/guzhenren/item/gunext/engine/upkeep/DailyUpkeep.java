package net.alex.guzhenren.item.gunext.engine.upkeep;

import net.alex.guzhenren.gameplay.aperture.Rank;
import net.alex.guzhenren.item.gunext.stack.GuSatiety;
import net.alex.guzhenren.item.gunext.stack.GuSatiety.Notice;
import net.alex.guzhenren.item.gunext.tag.GuRaise;
import org.jetbrains.annotations.Nullable;

/**
 * 按天计养蛊（高 / 中 / 低频三档，{@link #HIGH}、{@link #MID}、{@link #LOW}）的饱食度规则：存粮 1 格 = 1 天，透支
 * 1 次 = 1 格；天数 {@code R(R+3)/2}、每日次数、透支与饿天全读 {@link GuRaise}。
 * <ul>
 *   <li>催动 {@link #spend}：今天已开份且没满次数就记 1 次；没开份且有存粮就扣 1 天开今天；否则扣 1 次透支。当天不用
 *       不扣；从不拒绝催动，透支归零即饿死（{@link #isStarved}），调用方先让当次效果生效再处死。</li>
 *   <li>⚠ 开份的日序号不早于今天就算今天开着（{@code GuSatiety.isOpenOn}）：时间被往回调后蛊上留着「未来」的日序号，
 *       只认相等会再开一份、多扣 1 天；昨天开的份过期作废，剩的次数不留。</li>
 *   <li>日切 {@link #turnDay}：清掉开着的份；存粮为 0 时每饿满 1 / 2 / 3 天扣 1 次透支。</li>
 *   <li>喂食 {@link #feed}：1 个食物先一次补满全部透支，透支已满才每个 +1 天，加到存粮即清零饿天数；透支剩 1 次才
 *       想吃（{@link #wantsMeal}）。</li>
 *   <li>提示 {@link #getNotice}：每扣 1 次透支必有 1 条：剩 1 次且没被进食补回为「下一次透支就会死亡」，当天次数用尽
 *       后为「今日已经疲惫」，否则为「十分饥饿」；当天份内的催动不提示。</li>
 * </ul>
 */

public final class DailyUpkeep implements UpkeepRule {

    public static final DailyUpkeep HIGH = new DailyUpkeep(GuRaise.DAILY_HIGH);
    public static final DailyUpkeep MID = new DailyUpkeep(GuRaise.DAILY_MID);
    public static final DailyUpkeep LOW = new DailyUpkeep(GuRaise.DAILY_LOW);
    private final GuRaise raise;

    private DailyUpkeep(GuRaise raise) { this.raise = raise; }

    public GuRaise getRaise() { return raise; }

    @Override
    public GuSatiety full(Rank rank) {
        return of(raise.getSatietyCap(rank), GuSatiety.NO_DAY, 0, raise.getOverdraft(), 0);
    }

    private static GuSatiety of(int stock, long day, int usedToday, int overdraftLeft, int hungryDays) {
        return new GuSatiety(stock, day, usedToday, overdraftLeft, hungryDays, GuSatiety.NO_DAY, 0);
    }

    //region uses [催动]
    @Override
    public int getUsesLeftOn(GuSatiety satiety, long today) {
        if (satiety.isOpenOn(today)) return Math.max(0, raise.getUsesPerDay() - satiety.usedToday());
        return satiety.stock() > 0 ? raise.getUsesPerDay() : 0;
    }

    @Override
    public boolean canSpend(GuSatiety satiety, long today) { return true; }

    @Override
    public GuSatiety spend(GuSatiety satiety, long today) {
        boolean open = satiety.isOpenOn(today);
        if (open && satiety.usedToday() < raise.getUsesPerDay()) {
            return of(satiety.stock(), satiety.day(), satiety.usedToday() + 1, satiety.overdraftLeft(),
                    satiety.hungryDays());
        }
        if (!open && satiety.stock() > 0) {
            return of(satiety.stock() - 1, today, 1, satiety.overdraftLeft(), satiety.hungryDays());
        }
        return of(satiety.stock(), open ? satiety.day() : GuSatiety.NO_DAY, open ? satiety.usedToday() : 0,
                satiety.overdraftLeft() - 1, satiety.hungryDays());
    }

    @Override
    public boolean isStarved(GuSatiety satiety) { return satiety.overdraftLeft() <= 0; }
    //endregion

    //region the day turn and meals [日切与进食]
    @Override
    public GuSatiety turnDay(GuSatiety satiety, long today) {
        if (satiety.stock() > 0) return of(satiety.stock(), GuSatiety.NO_DAY, 0, satiety.overdraftLeft(), 0);

        int hungry = satiety.hungryDays() + 1;
        if (hungry < raise.getHungryDaysPerOverdraft()) {
            return of(0, GuSatiety.NO_DAY, 0, satiety.overdraftLeft(), hungry);
        }
        return of(0, GuSatiety.NO_DAY, 0, satiety.overdraftLeft() - 1, 0);
    }

    @Override
    public int getRoom(GuSatiety satiety, Rank rank) {
        int refill = satiety.overdraftLeft() < raise.getOverdraft() ? 1 : 0;
        return refill + Math.max(0, raise.getSatietyCap(rank) - satiety.stock());
    }

    @Override
    public GuSatiety feed(GuSatiety satiety, Rank rank, int shares) {
        int cap = raise.getSatietyCap(rank);
        int stock = satiety.stock();
        int overdraft = satiety.overdraftLeft();
        for (int i = 0; i < shares; i++) {
            if (overdraft < raise.getOverdraft()) {
                overdraft = raise.getOverdraft();
            } else if (stock < cap) {
                stock++;
            } else {
                break;
            }
        }
        return of(stock, satiety.day(), satiety.usedToday(), overdraft, stock > 0 ? 0 : satiety.hungryDays());
    }

    @Override
    public boolean wantsMeal(GuSatiety satiety) { return satiety.overdraftLeft() <= 1; }
    //endregion

    //region notices [提示]
    @Override
    public @Nullable Notice getNotice(GuSatiety before, GuSatiety taken, GuSatiety fed) {
        if (taken.overdraftLeft() >= before.overdraftLeft()) return null;

        boolean refilled = fed.overdraftLeft() > taken.overdraftLeft();
        if (taken.overdraftLeft() == 1 && !refilled) return Notice.LAST_OVERDRAFT;

        boolean usedUpToday = before.day() != GuSatiety.NO_DAY && before.day() == taken.day()
                && before.usedToday() >= raise.getUsesPerDay();
        return usedUpToday ? Notice.TIRED : Notice.HUNGRY;
    }
    //endregion

    //region display [显示]
    @Override
    public boolean isOverdraftOnly(GuSatiety satiety, long today) { return getUsesLeftOn(satiety, today) <= 0; }

    @Override
    public float getBarFraction(GuSatiety satiety, Rank rank, long today) {
        if (isOverdraftOnly(satiety, today)) return satiety.overdraftLeft() / (float) raise.getOverdraft();

        long full = (long) raise.getSatietyCap(rank) * raise.getUsesPerDay();
        long openToday = satiety.isOpenOn(today) ? getUsesLeftOn(satiety, today) : 0L;
        long left = (long) satiety.stock() * raise.getUsesPerDay() + openToday;
        return Math.min(1.0F, left / (float) full);
    }
    //endregion
}
