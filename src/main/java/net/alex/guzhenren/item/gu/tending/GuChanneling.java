package net.alex.guzhenren.item.gu.tending;

import net.alex.guzhenren.gameplay.aperture.ApertureEssenceService;
import net.alex.guzhenren.gameplay.clock.TimeFlow;
import net.alex.guzhenren.item.gu.GuProperties;
import net.alex.guzhenren.item.gu.PrimevalStoneSupply;
import net.alex.guzhenren.item.gu.stack.GuSatiety;
import net.alex.guzhenren.item.gu.stack.SatietySpec;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

/**
 * 需照顾蛊[Tended Gu]的灌注[Channel]定额计算器：只算道痕蚀刻类每步允许注入的真元与炼化野生蛊每步的注入量，不持有物品
 * 逻辑；进食、付费、扣份与生效都在宿主 {@link TendedGuItem}。
 * <ul>
 *   <li>道痕蚀刻类按份计：每份 {@code essencePerShare} 真元，一轮 {@code sharesPerRound} 份；本轮投入每跨过一个整份边界扣
 *       1 份存粮（{@link #getSharesCrossed}）。单步封顶 {@link #getCoverable}：只许跨过存粮高出停灌线的份数，故灌注停在
 *       整份边界上，存粮不会被灌到停灌线以下；创造模式不封顶。</li>
 *   <li>⚠ 炼化与灌注均每 {@link #STEP_TICKS}（2 tick）推进一次。当持有者转数高于蛊虫时按蛊虫节奏定速：灌注每步至多注入
 *       一轮的 1/{@link #STEPS_PER_ROUND}，每 {@link #ROUND_TICKS}（8 步，16 tick = 0.8 秒）完成一轮并经
 *       {@link TimeFlow} 缩放；炼化每步至多可注入整池真元。其余情况按真元池比例定速：8 步为一个周期，每步依次注入当前真
 *       元池的 1/9、1/8 直至 1/2，常速下一周期累计注入 8/9。</li>
 *   <li>⚠ 真元池低于 {@link #ESSENCE_FLOOR} 时每步定量为 0；由于创造模式下使用元石[Primeval Stone]不扣物品且补足无法抬
 *       高真元池，定量必须以补足后应余的真元池（{@link PrimevalStoneSupply#getPoolAfterTopUp}）为准；若改按裸池计算，创造
 *       模式空池每步仅能注入下限的 1/9（即 2 点），无法完成需要 51,200 点真元的三转炼化。</li>
 *   <li>所有定量方法均提供纯数值重载供单元测试直接调用（与 {@code TimeFlow} 算术一致），玩家重载仅在读取状态后委托给纯
 *       数值版本；当真元池低于下限时直接返回 0 且不掷随机数，否则仅在 {@code TimeFlow.scale} 产生小数余数时掷一次随
 *       机。</li>
 * </ul>
 */

final class GuChanneling {

    static final int CHANNEL_MAX_TICKS = 72_000;
    static final int STEP_TICKS = 2;
    static final int ESSENCE_FLOOR = 20;
    private static final int STEPS_PER_ROUND = 8;
    private static final int ROUND_TICKS = STEPS_PER_ROUND * STEP_TICKS;

    private final int essencePerRound;
    private final int essencePerShare;
    private final SatietySpec spec;

    GuChanneling(GuProperties guProperties) {
        this(guProperties.getEssenceCost(), guProperties.getSatiety());
    }

    GuChanneling(int essencePerRound, SatietySpec spec) {
        this.essencePerRound = essencePerRound;
        this.essencePerShare = spec.essencePerShare();
        this.spec = spec;
    }

    //region sizing a step [定量]
    int stepAmount(ServerPlayer player, ItemStack stack, int elapsed, boolean guPaced) {
        int invested = TendedGuItem.getState(stack).investedEssence();
        return stepAmount(getStepPool(player), guPaced, elapsed, invested, getCoverable(player, stack, invested),
                TimeFlow.getRate(player), player.getRandom());
    }

    int stepAmount(long pool, boolean guPaced, int elapsed, int invested, long coverable, double rate,
                   RandomSource random) {
        if (pool < ESSENCE_FLOOR || essencePerRound <= 0) return 0;

        int leftInThisRound = essencePerRound - invested % essencePerRound;
        long thisStep = Math.min(getMostThisStepMaySpend(pool, guPaced, elapsed, rate, random), coverable);

        return (int) Math.min(thisStep, leftInThisRound);
    }

    private long getCoverable(Player player, ItemStack stack, int invested) {
        GuSatiety satiety = TendedGuItem.getSatiety(stack);
        if (player.getAbilities().instabuild || satiety == null) return Long.MAX_VALUE;
        return getCoverable(essencePerShare, satiety.getPourableShares(spec), invested);
    }

    /** 不把存粮灌到停灌线以下时，本步还能注入的真元：只许跨过 {@code pourableShares} 个整份边界。 */
    static long getCoverable(int essencePerShare, int pourableShares, int invested) {
        if (essencePerShare <= 0) return Long.MAX_VALUE;
        return Math.max(0L, (long) pourableShares * essencePerShare - invested % essencePerShare);
    }

    /** 本轮投入从 {@code from} 增到 {@code to} 时跨过的整份边界数，即要扣的存粮份数。 */
    static int getSharesCrossed(int essencePerShare, int from, int to) {
        return essencePerShare <= 0 ? 0 : Math.max(0, to / essencePerShare - from / essencePerShare);
    }

    long getMostThisStepMaySpend(long pool, boolean guPaced, int elapsed, double rate, RandomSource random) {
        if (guPaced) {
            return Math.min(pool, TimeFlow.scale(rate, Math.ceilDiv((long) essencePerRound, STEPS_PER_ROUND), random));
        }
        return getPoolPacedStep(pool, elapsed, rate, random);
    }

    long getPoured(ServerPlayer player, int elapsed, boolean guPaced) {
        return getPoured(getStepPool(player), guPaced, elapsed, TimeFlow.getRate(player), player.getRandom());
    }

    long getPoured(long pool, boolean guPaced, int elapsed, double rate, RandomSource random) {
        if (pool < ESSENCE_FLOOR) return 0L;
        return guPaced ? pool : getPoolPacedStep(pool, elapsed, rate, random);
    }

    private static long getStepPool(ServerPlayer player) {
        boolean creative = player.getAbilities().instabuild;
        return getStepPool(creative ? PrimevalStoneSupply.getPoolAfterTopUp(player)
                : ApertureEssenceService.getSpendable(player), creative);
    }

    static long getStepPool(long spendable, boolean creative) {
        return creative ? Math.max(spendable, ESSENCE_FLOOR) : spendable;
    }

    static long getPoolPacedStep(long pool, int elapsed, double rate, RandomSource random) {
        int stepIndex = (elapsed % ROUND_TICKS) / STEP_TICKS;
        return Math.min(pool, TimeFlow.scale(rate, pool / (STEPS_PER_ROUND + 1 - stepIndex), random));
    }
    //endregion
}
