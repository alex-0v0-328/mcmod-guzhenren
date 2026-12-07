package net.alex.guzhenren.item.gunext.engine.cast;

import net.alex.guzhenren.core.ActionBar;
import net.alex.guzhenren.core.Ticks;
import net.alex.guzhenren.gameplay.aperture.ApertureEssenceService;
import net.alex.guzhenren.gameplay.aperture.ApertureService;
import net.alex.guzhenren.gameplay.clock.TimeFlow;
import net.alex.guzhenren.item.GuItem.Refusal;
import net.alex.guzhenren.item.gunext.engine.upkeep.UpkeepEngine;
import net.alex.guzhenren.item.gunext.form.CastContext;
import net.alex.guzhenren.item.gunext.form.SubForm;
import net.alex.guzhenren.item.gunext.row.GuRow;
import net.alex.guzhenren.item.gunext.stack.GuSatiety;
import net.alex.guzhenren.item.gunext.stack.RefinedGuState;
import net.alex.guzhenren.item.gunext.supply.PrimevalStoneSupply;
import net.alex.guzhenren.item.gunext.tag.GuUse;
import net.alex.guzhenren.registry.item.ModDataComponents;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;

/**
 * 凡蛊按住注入真元的唯一流程：野生蛊的炼化与按用计（道痕蚀刻类）的灌注，宿主在 {@code onUseTick} 每刻转交 {@link #tick}，
 * 每 {@link #STEP_TICKS} 刻推进一步。
 * <ul>
 *   <li>门槛：炼化只看真元（{@link #checkRefine}，下限 {@link #ESSENCE_FLOOR} 与炼化价取小）；灌注按催动的门槛先后
 *       （{@link #checkPour}，真元门槛为单步下限）。</li>
 *   <li>炼化：每步先补池到下限，注入 {@link #getRefineStep}；进度满即 {@link #completeRefine}、停手，并给这只物品挂
 *       0.5 秒原版冷却防松手前连催（输入防抖，不进形态冷却）。</li>
 *   <li>{@link #completeRefine} 是「炼化完成」的唯一写入口，按住炼化与炼蛊台出炉即炼化共用：写已炼化
 *       （{@code REFINED_GU_STATE_NEXT}，进度记满、已投入清零）并 {@code UpkeepEngine.setFull} 写满饱食度；不写任何冷却
 *       （防抖只属按住炼化）。不是凡蛊、免炼化（一次性养蛊）或已炼化的物品栈原样返回。</li>
 *   <li>灌注（对接要求）：每步先 {@code UpkeepEngine.canPourOrEat}（false 即停并提示虚弱）；步长 =
 *       min(定额, {@code getPourLimit}, 本轮剩余)（{@link #getPourStep}）；付费后 {@code recordPour(投入前, 投入后)}、写回
 *       已投入；投满一轮让形态 {@code apply} 生效并清零投入；扣过格则 {@code settleUse}，饿死即停。一轮后形态
 *       {@code check} 拒绝或再灌不了 1 格即停手。灌注轮次不记次数、不发催动事件。</li>
 *   <li>⚠ 定额（照搬旧框架）：持有者转数高于蛊时按蛊节奏，每步至多一轮的 1/8（经时间流速缩放），炼化每步可注整池；否则按
 *       池节奏，8 步一周期依次注当前池的 1/9 至 1/2。池低于下限每步为 0；创造模式按模拟补给后的池算，至少为下限。纯算术
 *       方法供单测直接调。</li>
 *   <li>{@link #isRefining}、{@link #isChanneling} 读实体正在用的物品栈，两端都能判断，供 Epic Fight 切换姿态。</li>
 * </ul>
 */

public final class ChannelFlow {

    public static final int CHANNEL_MAX_TICKS = 72_000;
    public static final int STEP_TICKS = 2;
    public static final int ESSENCE_FLOOR = 20;
    public static final int REFINE_DEBOUNCE_TICKS = Ticks.HALF_SECOND;
    private static final int STEPS_PER_ROUND = 8;
    private static final int ROUND_TICKS = STEPS_PER_ROUND * STEP_TICKS;

    private ChannelFlow() {}

    //region the gates [门槛]
    public static @Nullable Refusal checkRefine(Player player, ItemStack stack) {
        GuRow row = GuRow.of(stack);
        long floor = row == null ? ESSENCE_FLOOR : Math.min(ESSENCE_FLOOR, row.getRefineEssence());
        return floor <= 0L || PrimevalStoneSupply.canAfford(player, floor) ? null : new Refusal(Refusal.ESSENCE);
    }

    public static @Nullable Refusal checkPour(Player player, ItemStack stack) {
        GuRow row = GuRow.of(stack);
        return row == null ? null : CastFlow.checkGates(player, stack, row, ESSENCE_FLOOR, false, true,
                CastContext.NO_ARGUMENT, SubForm::check);
    }

    public static boolean isRefining(Player player) {
        return player.isUsingItem() && GuRow.of(player.getUseItem()) != null && !CastFlow.isReady(player.getUseItem());
    }

    public static boolean isChanneling(Player player) {
        GuRow row = GuRow.of(player.getUseItem());
        return player.isUsingItem() && row != null && row.has(GuUse.INFUSE) && CastFlow.isReady(player.getUseItem());
    }
    //endregion

    //region refining done [炼化完成]
    public static void completeRefine(ItemStack stack) {
        GuRow row = GuRow.of(stack);
        if (row == null || CastFlow.isReady(stack)) return;
        stack.set(ModDataComponents.REFINED_GU_STATE_NEXT,
                new RefinedGuState(true, (int) row.getRefineEssence(), 0));
        UpkeepEngine.setFull(stack);
    }
    //endregion

    //region the steps [逐步]
    public static void tick(ServerPlayer player, ItemStack stack, int remaining) {
        GuRow row = GuRow.of(stack);
        int elapsed = CHANNEL_MAX_TICKS - remaining;
        if (row == null || elapsed < 0 || elapsed % STEP_TICKS != 0) return;

        if (!CastFlow.isReady(stack)) {
            refineStep(player, stack, row, elapsed);
        } else if (row.has(GuUse.INFUSE)) {
            pourStep(player, stack, row, elapsed);
        }
    }

    private static void refineStep(ServerPlayer player, ItemStack stack, GuRow row, int elapsed) {
        PrimevalStoneSupply.topUpFor(player, ESSENCE_FLOOR);
        RefinedGuState state = RefinedGuState.get(stack);
        long cost = row.getRefineEssence();
        long take = Math.min(cost - state.refineProgress(), getRefineStep(getStepPool(player), isGuPaced(player, row),
                elapsed, TimeFlow.getRate(player), player.getRandom()));
        if (take <= 0L || !PrimevalStoneSupply.pay(player, take)) {
            player.stopUsingItem();
            return;
        }
        long progress = state.refineProgress() + take;
        if (progress < cost) {
            stack.set(ModDataComponents.REFINED_GU_STATE_NEXT, state.withRefine((int) progress));
            return;
        }
        completeRefine(stack);
        player.getCooldowns().addCooldown(stack.getItem(), TimeFlow.shortenWait(player, REFINE_DEBOUNCE_TICKS));
        player.stopUsingItem();
    }

    private static void pourStep(ServerPlayer player, ItemStack stack, GuRow row, int elapsed) {
        if (!UpkeepEngine.canPourOrEat(player, stack)) {
            ActionBar.refuse(player, UpkeepEngine.MSG_TOO_WEAK, stack.getHoverName());
            player.stopUsingItem();
            return;
        }
        PrimevalStoneSupply.topUpFor(player, ESSENCE_FLOOR);
        int invested = RefinedGuState.get(stack).investedEssence();
        long round = row.getRoundEssence();
        long take = getPourStep(getStepPool(player), isGuPaced(player, row), elapsed, invested,
                UpkeepEngine.getPourLimit(player, stack, invested), round, TimeFlow.getRate(player),
                player.getRandom());
        if (take <= 0L || !PrimevalStoneSupply.pay(player, take)) {
            player.stopUsingItem();
            return;
        }
        int poured = (int) (invested + take);
        GuSatiety before = UpkeepEngine.recordPour(stack, invested, poured);
        boolean full = poured >= round;
        stack.set(ModDataComponents.REFINED_GU_STATE_NEXT, RefinedGuState.get(stack).withInvested(full ? 0 : poured));
        if (full) row.getForm().apply(CastFlow.createContext(player, stack, row));
        if (before != null && UpkeepEngine.settleUse(player, stack, before)) {
            player.stopUsingItem();
            return;
        }
        boolean refused = full && row.getForm().check(CastFlow.createContext(player, stack, row)) != null;
        if (refused || UpkeepEngine.getPourLimit(player, stack, full ? 0 : poured) <= 0L) player.stopUsingItem();
    }

    private static boolean isGuPaced(Player player, GuRow row) {
        return ApertureService.getRank(player).ordinal() > row.getRank().ordinal();
    }

    private static long getStepPool(ServerPlayer player) {
        boolean creative = player.getAbilities().instabuild;
        return getStepPool(creative ? PrimevalStoneSupply.getPoolAfterTopUp(player)
                : ApertureEssenceService.getSpendable(player), creative);
    }
    //endregion

    //region the arithmetic [纯算术]
    public static long getStepPool(long spendable, boolean creative) {
        return creative ? Math.max(spendable, ESSENCE_FLOOR) : spendable;
    }

    public static long getPoolPacedStep(long pool, int elapsed, double rate, RandomSource random) {
        int stepIndex = (elapsed % ROUND_TICKS) / STEP_TICKS;
        return Math.min(pool, TimeFlow.scale(rate, pool / (STEPS_PER_ROUND + 1 - stepIndex), random));
    }

    public static long getGuPacedStep(long pool, long roundEssence, double rate, RandomSource random) {
        return Math.min(pool, TimeFlow.scale(rate, Math.ceilDiv(roundEssence, STEPS_PER_ROUND), random));
    }

    public static long getRefineStep(long pool, boolean guPaced, int elapsed, double rate, RandomSource random) {
        if (pool < ESSENCE_FLOOR) return 0L;
        return guPaced ? pool : getPoolPacedStep(pool, elapsed, rate, random);
    }

    public static long getPourStep(long pool, boolean guPaced, int elapsed, long invested, long limit,
                                   long roundEssence, double rate, RandomSource random) {
        if (pool < ESSENCE_FLOOR || roundEssence <= 0L) return 0L;

        long leftInThisRound = roundEssence - invested % roundEssence;
        long most = guPaced ? getGuPacedStep(pool, roundEssence, rate, random)
                : getPoolPacedStep(pool, elapsed, rate, random);
        return Math.min(Math.min(most, limit), leftInThisRound);
    }
    //endregion
}
