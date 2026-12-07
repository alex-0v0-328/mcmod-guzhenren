package net.alex.guzhenren.item.gunext.engine.upkeep;

import net.alex.guzhenren.gameplay.aperture.Rank;
import net.alex.guzhenren.item.gunext.stack.GuSatiety;
import net.alex.guzhenren.item.gunext.stack.GuSatiety.Notice;
import net.alex.guzhenren.item.gunext.tag.GuRaise;
import org.jetbrains.annotations.Nullable;

/**
 * 按用计养蛊的饱食度规则（道痕蚀刻类）：存粮上限 {@code 2R+2} 格，一轮灌注 {@code 4R+4} 格、一轮真元
 * {@code 1600×10^(R-1)}，剩 2 格停止使用，不可透支；参数全读 {@link GuRaise#BY_USAGE}。
 * <ul>
 *   <li>按轮进度扣格（主会话裁定 Q1）：本轮已投入真元为 E 时已扣格数为 {@code floor(E × 一轮格数 / 一轮真元)}
 *       （{@link #getSharesPoured}），全程 {@code long} 整数运算、不折算每格真元；投入从 a 增到 b 扣
 *       {@link #getSharesCrossed} 格，一轮扣满恰为一轮格数，不丢不多。</li>
 *   <li>灌注只许用到存粮高出停用线的格数（{@link #getPourableShares}）；单步封顶 {@link #getPourLimit} 让投入恰好
 *       停在把存粮扣到停用线的格界上，存粮从不被灌到停用线以下；落到停用线即想吃 1 格（{@link #wantsMeal}）。</li>
 *   <li>催动不按次记账（{@link #spend} 原样返回），{@link #canSpend} 为存粮高于停用线；日切固定扣 1 格，归 0 饿死；
 *       喂食 1 个食物 +1 格，到上限为止。</li>
 *   <li>提示按进食后的存粮判定：从多于 1 格落到 1 格报「撑不过明天」，落到停用线报「虚弱无法继续使用」。</li>
 *   <li>⚠ 日切扣到 0 又只吃回 1 格的另报「撑不过明天」，只在 {@link #getDayTurnNotice}：创造模式灌注不饿死、进食
 *       不耗粮，存粮在 1 → 0 → 1 间循环，放进 {@link #getNotice} 会每跨一格报一次。</li>
 * </ul>
 */

public final class UsageUpkeep implements UpkeepRule {

    public static final UsageUpkeep INSTANCE = new UsageUpkeep();
    private static final GuRaise RAISE = GuRaise.BY_USAGE;

    private UsageUpkeep() {}

    @Override
    public GuSatiety full(Rank rank) {
        return new GuSatiety(RAISE.getSatietyCap(rank), GuSatiety.NO_DAY, 0, 0, 0, GuSatiety.NO_DAY, 0);
    }

    private static GuSatiety withStock(int stock) {
        return new GuSatiety(stock, GuSatiety.NO_DAY, 0, 0, 0, GuSatiety.NO_DAY, 0);
    }

    //region uses [催动]
    @Override
    public int getUsesLeftOn(GuSatiety satiety, long today) { return 0; }

    @Override
    public boolean canSpend(GuSatiety satiety, long today) { return getPourableShares(satiety) > 0; }

    @Override
    public GuSatiety spend(GuSatiety satiety, long today) { return satiety; }

    @Override
    public boolean isStarved(GuSatiety satiety) { return satiety.stock() <= 0; }
    //endregion

    //region pouring [灌注]
    public int getPourableShares(GuSatiety satiety) { return Math.max(0, satiety.stock() - RAISE.getStopShares()); }

    public long getSharesPoured(Rank rank, long invested) {
        long round = RAISE.getRoundEssence(rank);
        long clamped = Math.clamp(invested, 0L, round);
        return clamped * RAISE.getRoundShares(rank) / round;
    }

    public long getSharesCrossed(Rank rank, long from, long to) {
        return Math.max(0L, getSharesPoured(rank, to) - getSharesPoured(rank, from));
    }

    public long getPourLimit(GuSatiety satiety, Rank rank, long invested) {
        long round = RAISE.getRoundEssence(rank);
        long shares = RAISE.getRoundShares(rank);
        long from = Math.clamp(invested, 0L, round);
        long lastLine = getSharesPoured(rank, from) + getPourableShares(satiety);
        if (lastLine >= shares) return round - from;

        long reach = Math.ceilDiv(lastLine * round, shares);
        return Math.max(0L, reach - from);
    }

    public GuSatiety pour(GuSatiety satiety, Rank rank, long from, long to) {
        return withStock((int) Math.max(0L, satiety.stock() - getSharesCrossed(rank, from, to)));
    }
    //endregion

    //region the day turn and meals [日切与进食]
    @Override
    public GuSatiety turnDay(GuSatiety satiety, long today) {
        return withStock(satiety.stock() - RAISE.getDailyDrain());
    }

    @Override
    public int getRoom(GuSatiety satiety, Rank rank) {
        return Math.max(0, RAISE.getSatietyCap(rank) - satiety.stock());
    }

    @Override
    public GuSatiety feed(GuSatiety satiety, Rank rank, int shares) {
        return withStock(Math.min(RAISE.getSatietyCap(rank), satiety.stock() + Math.max(0, shares)));
    }

    @Override
    public boolean wantsMeal(GuSatiety satiety) { return satiety.stock() <= RAISE.getStopShares(); }
    //endregion

    //region notices [提示]
    @Override
    public @Nullable Notice getNotice(GuSatiety before, GuSatiety taken, GuSatiety fed) {
        if (fed.stock() == 1 && before.stock() > 1) return Notice.ONE_SHARE_LEFT;
        int stop = RAISE.getStopShares();
        return fed.stock() <= stop && before.stock() > stop ? Notice.TOO_WEAK : null;
    }

    @Override
    public @Nullable Notice getDayTurnNotice(GuSatiety before, GuSatiety turned, GuSatiety fed) {
        boolean backToOne = turned.stock() < 1 && fed.stock() == 1;
        return backToOne ? Notice.ONE_SHARE_LEFT : getNotice(before, turned, fed);
    }
    //endregion

    //region display [显示]
    @Override
    public boolean isOverdraftOnly(GuSatiety satiety, long today) { return false; }

    @Override
    public float getBarFraction(GuSatiety satiety, Rank rank, long today) {
        return Math.min(1.0F, satiety.stock() / (float) RAISE.getSatietyCap(rank));
    }
    //endregion
}
