package net.alex.guzhenren.item.gunext.engine.upkeep;

import java.util.function.LongSupplier;
import net.alex.guzhenren.gameplay.body.BodyService;
import net.alex.guzhenren.item.GuItem.Refusal;
import net.alex.guzhenren.item.gunext.row.GuRow;
import net.alex.guzhenren.item.gunext.stack.GuSatiety;
import net.alex.guzhenren.item.gunext.stack.GuSatiety.Notice;
import net.alex.guzhenren.item.gunext.stack.RefinedGuState;
import net.alex.guzhenren.item.gunext.tag.GuRaise;
import net.alex.guzhenren.registry.item.ModDataComponents;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/**
 * 养蛊引擎：凡蛊物品栈上蛊虫饱食度（{@code GU_SATIETY_NEXT} 组件）的唯一读写入口，按行的养蛊方式分派到
 * {@link UpkeepRule}（{@link #ruleOf}）；催动扣量、灌注扣格、日切与喂食都经这里。
 * <ul>
 *   <li>读：{@link #get} 只给已炼化、记饱食度的凡蛊（缺组件按满值读），其余为 {@code null}；炼化完成时宿主调
 *       {@link #setFull} 写满值（不记饱食度的蛊移除组件）。</li>
 *   <li>门槛 {@link #checkSatiety}：按用计存粮落到停用线且身上没粮时拒（虚弱），每日限次次数与透支都用尽时拒（力竭）；
 *       按天计从不拒；创造模式不拒。</li>
 *   <li>催动：门槛已过、扣过真元后调 {@link #recordUse} 记 1 次（被动触发同样调），效果生效后把它返回的「扣之前」交给
 *       {@link #settleUse} 收尾：饿死即经 {@link GuDeaths} 移除物品栈（效果已生效），否则想吃时从身上吃 1 份，再发提示
 *       （每扣 1 次透支必有 1 条）。</li>
 *   <li>按用计灌注：每步注入额封顶 {@link #getPourLimit}，存粮已在停用线时先 {@link #canPourOrEat}；付费后
 *       {@link #recordPour} 按已投入真元比例扣格，扣了格同样交 {@link #settleUse} 收尾。</li>
 *   <li>心跳 {@link #tickDay}（本命槽、随身、存储格各调一次）：跨日那一拍 {@link #turnDay} 先扣、再从身上补满、后判死，
 *       离线期间饿死用「离开期间」文案，只发饥饿、撑不过明天、末次透支、力竭四种提示；其余各拍 {@link #refreshStale}
 *       把每日限次没赶上日切的状态写回。</li>
 *   <li>⚠ 「今天」一律取持有者日钟已结算到的日序号（{@link #getToday}）：换日后、心跳日切前的催动仍记在昨天；换成实时
 *       日序号，昨天已开份时会再开今天的份、随后被日切清掉，多扣 1 天。日切那一拍须在日钟结算之后调。</li>
 *   <li>⚠ 客户端提示框、物品条与门槛按 {@link #showOnClient} 在客户端加载阶段注入一次的本机已结算日读
 *       （{@link #getShown}、{@link #getBarFraction}、{@link #isOverdraftOnly}、{@link #getShownUsesLeft}）；这个取数
 *       回调是本类唯一的可变静态字段，专用服务端不注入，读 {@link GuSatiety#NO_DAY}。</li>
 *   <li>⚠ 过渡期组件为临时 ID {@code gu_satiety_next}，整合时回 {@code gu_satiety}；提示与拒绝沿用旧框架的语言键。</li>
 * </ul>
 */

public final class UpkeepEngine {

    public static final String FAILED_EXHAUSTED = "guzhenren.item.gu.satiety.exhausted";
    public static final String MSG_TOO_WEAK = "guzhenren.item.gu.satiety.too_weak";
    private static final String MSG_HUNGRY = "guzhenren.item.gu.satiety.hungry";
    private static final String MSG_TIRED = "guzhenren.item.gu.satiety.tired";
    private static final String MSG_LAST_OVERDRAFT = "guzhenren.item.gu.satiety.last_overdraft";
    private static final String MSG_ONE_SHARE_LEFT = "guzhenren.item.gu.satiety.one_share_left";
    private static LongSupplier shownDay = () -> GuSatiety.NO_DAY;

    private UpkeepEngine() {}

    public static UpkeepRule ruleOf(GuRaise raise) {
        return switch (raise) {
            case DAILY_HIGH -> DailyUpkeep.HIGH;
            case DAILY_MID -> DailyUpkeep.MID;
            case DAILY_LOW -> DailyUpkeep.LOW;
            case BY_USAGE -> UsageUpkeep.INSTANCE;
            case NO_NEED_DAILY -> DailyCapUpkeep.INSTANCE;
            case NO_NEED, SINGLE_USE -> NoUpkeep.INSTANCE;
        };
    }

    //region the stack [物品栈]
    public static @Nullable GuSatiety get(ItemStack stack) {
        GuRow row = GuRow.of(stack);
        if (row == null || !row.getRaise().isTracked() || !RefinedGuState.isRefined(stack)) return null;
        return stack.getOrDefault(ModDataComponents.GU_SATIETY_NEXT, ruleOf(row.getRaise()).full(row.getRank()));
    }

    static void set(ItemStack stack, GuSatiety satiety) { stack.set(ModDataComponents.GU_SATIETY_NEXT, satiety); }

    public static void setFull(ItemStack stack) {
        GuRow row = GuRow.of(stack);
        if (row == null) return;
        if (row.getRaise().isTracked()) {
            set(stack, ruleOf(row.getRaise()).full(row.getRank()));
        } else {
            stack.remove(ModDataComponents.GU_SATIETY_NEXT);
        }
    }

    public static long getToday(ServerPlayer player) { return BodyService.getSettledDay(player); }
    //endregion

    //region the gate and a use [门槛与催动]
    public static @Nullable Refusal checkSatiety(Player player, ItemStack stack) {
        GuRow row = GuRow.of(stack);
        GuSatiety satiety = get(stack);
        if (row == null || satiety == null || player.getAbilities().instabuild) return null;

        long today = player instanceof ServerPlayer server ? getToday(server) : getShownDay();
        if (ruleOf(row.getRaise()).canSpend(satiety, today)) return null;
        if (!row.getRaise().eats()) return new Refusal(FAILED_EXHAUSTED, stack.getHoverName());
        return GuMeals.carriesFood(row, player) ? null : new Refusal(MSG_TOO_WEAK, stack.getHoverName());
    }

    /** 记 1 次使用，返回记之前（已按今天刷新）的饱食度，供 {@link #settleUse}；不记次数的蛊为 {@code null}。 */
    public static @Nullable GuSatiety recordUse(ServerPlayer player, ItemStack stack) {
        GuRow row = GuRow.of(stack);
        GuSatiety satiety = get(stack);
        if (row == null || satiety == null || row.getRaise() == GuRaise.BY_USAGE) return null;

        UpkeepRule rule = ruleOf(row.getRaise());
        long today = getToday(player);
        GuSatiety before = rule.refreshedOn(satiety, today);
        set(stack, rule.spend(before, today));
        return before;
    }

    /** 记过饱食度后的收尾：饿死则物品栈已移除并返回 true；否则想吃时从身上吃 1 份，再发提示。 */
    public static boolean settleUse(ServerPlayer player, ItemStack stack, GuSatiety before) {
        GuRow row = GuRow.of(stack);
        GuSatiety spent = get(stack);
        if (row == null || spent == null) return false;

        UpkeepRule rule = ruleOf(row.getRaise());
        if (rule.isStarved(spent) && GuDeaths.starve(player, stack)) return true;
        if (rule.wantsMeal(spent)) GuMeals.eat(row, player, stack, 1);
        GuSatiety fed = get(stack);
        if (fed != null) announce(player, stack, rule.getNotice(before, spent, fed));
        return false;
    }
    //endregion

    //region pouring [灌注]
    /** 本步还能注入的真元，不把存粮灌到停用线以下；非按用计、未炼化或创造模式不封顶。 */
    public static long getPourLimit(Player player, ItemStack stack, int invested) {
        GuRow row = GuRow.of(stack);
        GuSatiety satiety = get(stack);
        if (player.getAbilities().instabuild || row == null || satiety == null) return Long.MAX_VALUE;
        if (row.getRaise() != GuRaise.BY_USAGE) return Long.MAX_VALUE;
        return UsageUpkeep.INSTANCE.getPourLimit(satiety, row.getRank(), invested);
    }

    /** 存粮已落到停用线或更低时先从身上吃到够灌 1 格；仍灌不了为 false。创造模式不看饱食。 */
    public static boolean canPourOrEat(ServerPlayer player, ItemStack stack) {
        if (canPour(player, stack)) return true;

        GuRow row = GuRow.of(stack);
        GuSatiety satiety = get(stack);
        if (row == null || satiety == null) return false;
        GuMeals.eat(row, player, stack, Math.max(1, row.getRaise().getStopShares() + 1 - satiety.stock()));
        return canPour(player, stack);
    }

    private static boolean canPour(Player player, ItemStack stack) {
        GuRow row = GuRow.of(stack);
        GuSatiety satiety = get(stack);
        return player.getAbilities().instabuild || row == null || satiety == null
                || row.getRaise() != GuRaise.BY_USAGE || UsageUpkeep.INSTANCE.getPourableShares(satiety) > 0;
    }

    /** 本轮投入从 {@code from} 增到 {@code to}：按比例扣格，返回扣之前的饱食度供 {@link #settleUse}；没扣格为 null。 */
    public static @Nullable GuSatiety recordPour(ItemStack stack, int from, int to) {
        GuRow row = GuRow.of(stack);
        GuSatiety satiety = get(stack);
        if (row == null || satiety == null || row.getRaise() != GuRaise.BY_USAGE) return null;
        if (UsageUpkeep.INSTANCE.getSharesCrossed(row.getRank(), from, to) <= 0L) return null;

        set(stack, UsageUpkeep.INSTANCE.pour(satiety, row.getRank(), from, to));
        return satiety;
    }
    //endregion

    //region the day clock [日钟]
    public static void tickDay(ServerPlayer player, ItemStack stack, long days, boolean away) {
        if (get(stack) == null) return;
        if (days > 0L) {
            turnDay(player, stack, away);
        } else {
            refreshStale(player, stack);
        }
    }

    public static void turnDay(ServerPlayer player, ItemStack stack, boolean away) {
        GuRow row = GuRow.of(stack);
        GuSatiety before = get(stack);
        if (row == null || before == null) return;

        UpkeepRule rule = ruleOf(row.getRaise());
        GuSatiety turned = rule.turnDay(before, getToday(player));
        set(stack, turned);
        GuMeals.eat(row, player, stack, Integer.MAX_VALUE);

        GuSatiety fed = get(stack);
        if (fed == null) return;
        if (rule.isStarved(fed) && GuDeaths.starve(player, stack, away)) return;

        Notice notice = rule.getDayTurnNotice(before, turned, fed);
        if (notice != Notice.TIRED && notice != Notice.TOO_WEAK) announce(player, stack, notice);
    }

    public static void refreshStale(ServerPlayer player, ItemStack stack) {
        GuRow row = GuRow.of(stack);
        GuSatiety satiety = get(stack);
        if (row == null || satiety == null) return;

        GuSatiety fresh = ruleOf(row.getRaise()).refreshedOn(satiety, getToday(player));
        if (!fresh.equals(satiety)) set(stack, fresh);
    }
    //endregion

    //region display [显示]
    /** 换上显示用日序号的取数回调，返回换下的那个（测试用完还原）。 */
    public static @NotNull LongSupplier showOnClient(@NotNull LongSupplier day) {
        LongSupplier before = shownDay;
        shownDay = day;
        return before;
    }

    public static long getShownDay() { return shownDay.getAsLong(); }

    public static @Nullable GuSatiety getShown(ItemStack stack) {
        GuRow row = GuRow.of(stack);
        GuSatiety satiety = get(stack);
        return row == null || satiety == null ? null : ruleOf(row.getRaise()).refreshedOn(satiety, getShownDay());
    }

    public static int getShownUsesLeft(ItemStack stack) {
        GuRow row = GuRow.of(stack);
        GuSatiety satiety = get(stack);
        return row == null || satiety == null ? 0 : ruleOf(row.getRaise()).getUsesLeftOn(satiety, getShownDay());
    }

    public static boolean isOverdraftOnly(ItemStack stack) {
        GuRow row = GuRow.of(stack);
        GuSatiety satiety = get(stack);
        return row != null && satiety != null && ruleOf(row.getRaise()).isOverdraftOnly(satiety, getShownDay());
    }

    public static float getBarFraction(ItemStack stack) {
        GuRow row = GuRow.of(stack);
        GuSatiety satiety = get(stack);
        if (row == null || satiety == null) return 0.0F;
        return ruleOf(row.getRaise()).getBarFraction(satiety, row.getRank(), getShownDay());
    }
    //endregion

    //region messages [公告]
    private static void announce(ServerPlayer player, ItemStack stack, @Nullable Notice notice) {
        if (notice == null) return;

        GuDeaths.announce(player, stack, switch (notice) {
            case HUNGRY -> MSG_HUNGRY;
            case TIRED -> MSG_TIRED;
            case LAST_OVERDRAFT -> MSG_LAST_OVERDRAFT;
            case EXHAUSTED -> FAILED_EXHAUSTED;
            case ONE_SHARE_LEFT -> MSG_ONE_SHARE_LEFT;
            case TOO_WEAK -> MSG_TOO_WEAK;
        });
    }
    //endregion
}
