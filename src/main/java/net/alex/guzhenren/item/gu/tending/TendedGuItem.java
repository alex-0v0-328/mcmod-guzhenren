package net.alex.guzhenren.item.gu.tending;

import java.util.List;
import net.alex.guzhenren.core.ActionBar;
import net.alex.guzhenren.core.Ticks;
import net.alex.guzhenren.display.ModDisplayText;
import net.alex.guzhenren.gameplay.clock.TimeFlow;
import net.alex.guzhenren.item.gu.GuBehavior;
import net.alex.guzhenren.item.gu.GuCooldowns;
import net.alex.guzhenren.item.gu.GuProperties;
import net.alex.guzhenren.item.gu.MortalGuItem;
import net.alex.guzhenren.item.gu.PrimevalStoneSupply;
import net.alex.guzhenren.item.gu.stack.GuCondition;
import net.alex.guzhenren.item.gu.stack.GuDailyUses;
import net.alex.guzhenren.item.gu.stack.RefinedGuState;
import net.alex.guzhenren.item.gu.stack.VitalGuState;
import net.alex.guzhenren.registry.item.ModDataComponents;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/**
 * 持续照顾型蛊[Tended Gu]基类：需要经过炼化、日常进食与照料维护的凡蛊[Mortal Gu]生命周期宿主。
 * <ul>
 *   <li>野生、炼化、进食与催动状态共用同一份物品栈数据组件，因此堆叠上限固定为 1（{@code Item.Properties} 由本宿主统
 *       一设定，不交由注册处决定）。</li>
 *   <li>行为模块 {@link GuBehavior} 响应 {@code checkEffect}、{@code applyEffect} 与各类放宽限制，具备独立生命周期的特
 *       殊蛊通过子类覆写扩展。</li>
 *   <li>本类负责蓄力阶梯、灌注[Channel]与催动扣费；饱食[Hunger]与进食归 {@link GuHunger}，伤势归 {@link GuHealth}（催
 *       动、后援与小光蛊灯灭经 {@link #endUse} 收尾：强行即力竭，否则经 {@link #wearUse} 计次；灌注满一轮直接计次），长
 *       冷却时间戳归 {@link GuCooldowns}，跨日维持归 {@link GuUpkeep}，灌注定额归 {@link GuChanneling}，长冷却门控归
 *       {@link GuRefineCooldown}。</li>
 *   <li>⚠ 已炼化的蛊仅通过 {@link #feed} 自动取食（规则见 {@link GuHunger}）：仅在催动前与每次扣减饱食后触发；扣减来
 *       源包括主动催动（{@link #drive}）、后援搭档扣费（{@link #billAsPartner}）、杀招[Killing Move]启动
 *       （{@link #takeUse}）、灌注每步、跨日心跳（{@link GuUpkeep}，涵盖随身与空窍内蛊虫）以及小光蛊[Little Light Gu]
 *       开启，其余场景均不进食。</li>
 *   <li>食物不走右键喂食交互，也没有单独的喂食手势；饱食条已空的道痕蚀刻类蛊仅在玩家背包完全没有对应食物时才会被拒绝
 *       继续灌注（{@link GuHunger#carriesFood}）。</li>
 *   <li>⚠ 创造模式下灌注不看饱食：饱食条仍会降至 0 用于界面展示，但蛊虫照常灌注。</li>
 *   <li>⚠ 进食后仍付不起饱食（{@code GuHunger.isShortOfUse}，含增幅倍数）即强行催动[Forced Use]，不警告（Alex 定）：
 *       {@code payAndApply} 生效后经 {@link #endUse} 力竭死亡，物品栈已由 {@link GuDeaths} 移除，{@code drive} 照常返回
 *       0。</li>
 *   <li>现任本命蛊[Vital Gu]（{@code VitalGuState.isLiveVital}，令牌失效的旧标记不算）只拒绝而绝不强行催动
 *       （{@code drive} 返回 {@code REFUSED}，{@code spend} 据此跳过冷却），作后援时同样只拒；创造模式不死亡，
 *       {@link #tryAutoUse} 则静默跳过饱食不足的催动。</li>
 *   <li>{@link #billAsPartner} 是功倍蛊[Amplify Effect Gu]后援的唯一扣费入口（杀招[Killing Move]辅蛊只在启动时经
 *       {@link #takeUse} 记 1 次，付不起即拒、创造模式不拒）：先进食，现任本命蛊付不起饱食即拒且不扣真元，否则扣除真
 *       元，饱食记 1 次催动并在扣后进食；付不起（天数条透支已满）同样力竭死亡。创造模式付不起真元也照常后援
 *       （{@code PrimevalStoneSupply.payOrCreative}），原地催动的真元门槛（{@code checkInPlaceUse}）同样对创造模式放
 *       行。</li>
 *   <li>⚠ 所有真元支出均经 {@code PrimevalStoneSupply.pay} 结算，每步灌注先补足至至少
 *       {@code GuChanneling.ESSENCE_FLOOR} （{@code topUpFor}）再做定量；灌注步会先进食以抬高饱食折算上限，炼化支持分期
 *       投入真元换取长期持有。</li>
 *   <li>{@link #isRefining} 与 {@link #isChanneling} 读取实体正在使用的物品栈，使服务端与可见范围内的客户端都能判断玩家
 *       是否正在按住炼化或灌注，供 Epic Fight 桥接切换对应动作姿态。</li>
 *   <li>⚠ {@link #canBeVital} 负责拦截催动即消失的一次性蛊成为本命蛊，防止玩家首次点击即失去本命蛊、绑定凭空消失；
 *       元老蛊[Primeval Elder Gu]与强行点亮中的小光蛊[Little Light Gu]同样经它拒入本命槽（Alex 定）。</li>
 *   <li>蛊的死亡（力竭、炼废、伤重）一律经 {@link GuDeaths}：死因豁免、公告、{@link VitalGuLostEvent} 与移除物品栈都在
 *       那里；拒绝门（{@link #stopsShortUse}、{@link #billAsPartner}、{@link #takeUse}）留在本类。</li>
 *   <li>本文件有意超过 300 行：除上述规则外余下为原版 {@code Item} 覆写与行为钩子；灌注本身即本类的 {@code onUseTick}，
 *       直接驱动进食、付费与效果，而 {@code GuChanneling} 仅做纯数值定量且不持有物品逻辑。</li>
 * </ul>
 */

public class TendedGuItem extends MortalGuItem {

    private static final String TOOLTIP_REFINE = "guzhenren.item.gu.refine_progress";
    private static final String TOOLTIP_INVESTED = "guzhenren.item.gu.invested";
    private static final String TOOLTIP_INJURED = "guzhenren.item.gu.condition.injured";
    private static final String TOOLTIP_DYING = "guzhenren.item.gu.condition.dying";
    private static final String CAPTION_CHANNELING = "guzhenren.hud.using";
    private static final String FAILED_VITAL_NO_FORCED_USE = "guzhenren.item.failed.vital_no_forced_use";
    private static final String TOOLTIP_RATION = "guzhenren.item.gu.ration";
    private static final String TOOLTIP_OVERDRAFT = "guzhenren.item.gu.ration_overdraft";
    private static final String TOOLTIP_DAILY = "guzhenren.item.gu.daily_uses";
    protected static final int REFUSED = -1;
    protected final GuHunger hunger;
    private final GuChanneling channeling;
    private final GuRefineCooldown refineCooldown;

    public TendedGuItem(GuProperties guProperties, GuBehavior... behaviors) {
        super(new Properties(), guProperties, behaviors);
        this.hunger = guProperties.getHunger();
        this.channeling = new GuChanneling(guProperties, hunger);
        this.refineCooldown = new GuRefineCooldown(guProperties);
    }

    //region what the behaviors answer [行为应答]
    protected @Nullable Refusal checkEffect(Player player, ItemStack stack) { return checkModules(player, stack); }

    protected void applyEffect(ServerPlayer player, ItemStack stack) { applyModules(player, stack); }

    public boolean canBeVital(ItemStack stack) { return true; }
    //endregion

    //region state [状态]
    public static RefinedGuState getState(ItemStack stack) {
        return stack.getOrDefault(ModDataComponents.REFINED_GU_STATE, RefinedGuState.WILD);
    }

    void store(ItemStack stack, RefinedGuState state) {
        stack.set(ModDataComponents.REFINED_GU_STATE, new RefinedGuState(state.refined(),
                Math.min(state.refineProgress(), getRefineCost()),
                Math.min(state.investedEssence(), guProperties.getEssenceCost()),
                state.hunger()));
    }

    public boolean isRefined(ItemStack stack) { return getState(stack).refined(); }

    public GuHunger getHunger() { return hunger; }
    //endregion

    //region Gu wounds [蛊虫伤势]
    /** 一次催动结算后为伤势计次（无饱食条的蛊不计）；伤重而亡时为 true，物品栈已由 {@link GuDeaths} 移除。 */
    protected final boolean wearUse(ServerPlayer player, ItemStack stack) {
        return !(hunger instanceof GuHunger.NoClock) && GuHealth.wearUse(player, stack);
    }
    //endregion

    //region refining [炼化]
    public static final int POST_REFINE_COOLDOWN_TICKS = Ticks.SECOND;

    private void refineStep(ServerPlayer player, ItemStack stack, int invest) {
        RefinedGuState s = getState(stack);
        int next = s.refineProgress() + invest;
        if (next < getRefineCost()) {
            store(stack, s.withRefine(next));
            return;
        }
        refineAtBirth(player, stack);
    }

    public void refineAtBirth(ServerPlayer player, ItemStack stack) {
        store(stack, new RefinedGuState(true, getRefineCost(), 0, 0));
        hunger.bind(player, stack);
        stack.set(ModDataComponents.REFINED_AT,
                GuCooldowns.createCooldownStamp(player, POST_REFINE_COOLDOWN_TICKS));
        GuCooldowns.applyPostRefineCooldown(player.getCooldowns(), this,
                TimeFlow.shortenWait(player, POST_REFINE_COOLDOWN_TICKS));
    }
    //endregion

    //region channeling [灌注]
    @Override
    public void onUseTick(@NotNull Level level, @NotNull LivingEntity entity, @NotNull ItemStack stack,
                          int remaining) {
        if (!(entity instanceof ServerPlayer player)) return;

        int elapsed = GuChanneling.CHANNEL_MAX_TICKS - remaining;
        if (elapsed < 0 || elapsed % GuChanneling.STEP_TICKS != 0) return;

        if (!isRefined(stack)) {
            refineTick(player, stack, elapsed);
            return;
        }
        if (!guProperties.isChanneled()) return;

        feed(player, stack);
        PrimevalStoneSupply.topUpFor(player, GuChanneling.ESSENCE_FLOOR);
        int take = channeling.stepAmount(player, stack, elapsed, isGuPaced(player));
        if (take <= 0 || !PrimevalStoneSupply.pay(player, take)) {
            if (channeling.getEssenceCoveredByHunger(player, stack) <= 0) ActionBar.refuse(player, Refusal.GU_HUNGRY);
            player.stopUsingItem();
            return;
        }
        channeling.pour(this, player, stack, take);
        if (!stack.isEmpty()) feed(player, stack);
    }

    private void refineTick(ServerPlayer player, ItemStack stack, int elapsed) {
        PrimevalStoneSupply.topUpFor(player, GuChanneling.ESSENCE_FLOOR);
        int left = getRefineCost() - getState(stack).refineProgress();
        int take = (int) Math.min(left, channeling.getPoured(player, elapsed, isGuPaced(player)));
        if (take <= 0 || !PrimevalStoneSupply.pay(player, take)) {
            player.stopUsingItem();
            return;
        }
        refineStep(player, stack, take);
        if (isRefined(stack)) player.stopUsingItem();
    }

    public static boolean isRefining(Player player) {
        return player.isUsingItem() && player.getUseItem().getItem() instanceof TendedGuItem gu
                && !gu.isRefined(player.getUseItem());
    }

    public static boolean isChanneling(Player player) {
        return player.isUsingItem() && player.getUseItem().getItem() instanceof TendedGuItem gu
                && gu.isRefined(player.getUseItem()) && gu.guProperties.isChanneled();
    }

    private boolean isGuPaced(Player player) { return getRankGap(player) > 0; }

    void applyEffectWithCooldown(ServerPlayer player, ItemStack stack) {
        applyEffect(player, stack);
        if (guProperties.getEffectCooldownTicks() > 0) {
            stack.set(ModDataComponents.USED_AT,
                    GuCooldowns.createCooldownStamp(player, guProperties.getEffectCooldownTicks()));
        }
    }
    //endregion

    //region the long cooldown [长冷却]
    @Override
    protected void spend(ServerPlayer player, ItemStack stack, int count) {
        if (count == REFUSED) return;

        super.spend(player, stack, count);
        refineCooldown.put(this, player, stack);
    }
    //endregion

    //region the clicks [点击]
    @Override
    protected boolean keepsRefusedClick() { return true; }

    @Override
    protected final @Nullable Refusal checkUse(Player player, ItemStack stack) {
        if (!isRefined(stack)) {
            return checkEssenceGate(player, Math.min(GuChanneling.ESSENCE_FLOOR, getRefineCost()),
                    Refusal.ESSENCE);
        }
        Refusal poor = checkEssenceGate(player, useThreshold(stack), Refusal.ESSENCE);
        if (poor != null) return poor;

        if (guProperties.isChanneled() && channeling.getEssenceCoveredByHunger(player, stack) <= 0
                && !hunger.carriesFood(this, player)) {
            return new Refusal(Refusal.GU_HUNGRY);
        }
        return checkCooldownThenOwnUse(player, stack);
    }

    private @Nullable Refusal checkCooldownThenOwnUse(Player player, ItemStack stack) {
        Refusal cooling = refineCooldown.check(this, player, stack);
        return cooling != null ? cooling : checkOwnUse(player, stack);
    }

    protected long useThreshold(ItemStack stack) {
        return guProperties.isChanneled() ? GuChanneling.ESSENCE_FLOOR : guProperties.getEssenceCost();
    }

    protected @Nullable Refusal checkOwnUse(Player player, ItemStack stack) { return checkEffect(player, stack); }

    @Override
    protected final int performUse(ServerPlayer player, ItemStack stack) {
        return isRefined(stack) ? performOwnUse(player, stack) : 0;
    }

    protected int performOwnUse(ServerPlayer player, ItemStack stack) {
        return guProperties.isChanneled() ? 0 : drive(player, stack);
    }

    @Override
    protected final int useDurationTicks(Player player, ItemStack stack) {
        if (!isRefined(stack)) return GuChanneling.CHANNEL_MAX_TICKS;
        return guProperties.isChanneled() ? GuChanneling.CHANNEL_MAX_TICKS : useChargeTicks(player, stack);
    }

    protected int useChargeTicks(Player player, ItemStack stack) { return useChargeByGap(player); }

    protected int drive(ServerPlayer player, ItemStack stack) {
        feed(player, stack);
        if (stopsShortUse(player, stack)) return REFUSED;
        int owedBefore = hunger.getOverdraft(stack);
        if (!endUse(player, stack, payAndApply(player, stack))) feedAndWarn(player, stack, owedBefore);
        return 0;
    }

    /** 饱食[Hunger]不足的催动在此停下时为 true：只有现任本命蛊直接拒，其余强行。 */
    protected final boolean stopsShortUse(ServerPlayer player, ItemStack stack) {
        return stopsShortUse(player, stack, getHungerCostMultiplier(player, stack));
    }

    private boolean stopsShortUse(ServerPlayer player, ItemStack stack, int multiplier) {
        if (!refusesForcedUse(player, stack, multiplier)) return false;

        ActionBar.refuse(player, FAILED_VITAL_NO_FORCED_USE);
        return true;
    }

    private boolean refusesForcedUse(ServerPlayer player, ItemStack stack, int multiplier) {
        return VitalGuState.isVital(stack) && isShortOfUse(player, stack, multiplier)
                && VitalGuState.isLiveVital(stack, player.server);
    }

    protected final boolean isShortOfUse(ServerPlayer player, ItemStack stack) {
        return isShortOfUse(player, stack, getHungerCostMultiplier(player, stack));
    }

    private boolean isShortOfUse(ServerPlayer player, ItemStack stack, int multiplier) {
        return !player.getAbilities().instabuild && hunger.isShortOfUse(player, stack, multiplier);
    }

    protected final boolean payAndApply(ServerPlayer player, ItemStack stack) {
        PrimevalStoneSupply.pay(player, guProperties.getEssenceCost());
        boolean forced = hunger.spendUse(player, stack, getHungerCostMultiplier(player, stack));
        applyEffectWithCooldown(player, stack);
        return forced;
    }

    protected final boolean endUse(ServerPlayer player, ItemStack stack, boolean forced) {
        if (forced && GuDeaths.exhaust(player, stack)) return true;
        return wearUse(player, stack);
    }

    /** 为他蛊效果付一次后援催动，自身无效果；现任本命蛊付不起饱食[Hunger]、或真元[Essence]池与元石[Primeval Stone]都不足时为 false。 */
    public final boolean billAsPartner(ServerPlayer player, ItemStack stack) {
        feed(player, stack);
        if (stopsShortUse(player, stack, 1)) return false;
        if (!PrimevalStoneSupply.payOrCreative(player, guProperties.getEssenceCost())) return false;

        int owedBefore = hunger.getOverdraft(stack);
        if (!endUse(player, stack, hunger.spendUse(player, stack, 1))) feedAndWarn(player, stack, owedBefore);
        return true;
    }

    @Override
    protected final @Nullable Refusal checkTapUse(Player player, ItemStack stack) {
        Refusal cooling = refineCooldown.check(this, player, stack);
        return cooling != null ? cooling : checkOwnTapUse(player, stack);
    }

    protected @Nullable Refusal checkOwnTapUse(Player player, ItemStack stack) { return null; }

    protected boolean canUseDuringEffectCooldown() {
        return getModules().stream().anyMatch(GuBehavior::canUseDuringEffectCooldown);
    }

    protected int getHungerCostMultiplier(Player player, ItemStack stack) {
        int multiplier = 1;
        for (GuBehavior behavior : getModules()) {
            multiplier = Math.max(multiplier, behavior.getHungerCostMultiplier(this, player, stack));
        }
        return multiplier;
    }

    public final boolean tryAutoUse(ServerPlayer player, ItemStack stack) {
        if (!isRefined(stack) || guProperties.isChanneled() || player.getCooldowns().isOnCooldown(this)) return false;
        if (checkInPlaceUse(player, stack) != null) return false;

        feed(player, stack);
        if (isShortOfUse(player, stack)) return false;
        spend(player, stack, performOwnUse(player, stack));
        return true;
    }

    @Override
    protected @Nullable Refusal checkInPlaceUse(Player player, ItemStack stack) {
        Refusal poor = checkInPlaceEssenceGate(player, useThreshold(stack));
        return poor != null ? poor : checkCooldownThenOwnUse(player, stack);
    }

    @Override
    protected int performInPlaceUse(ServerPlayer player, ItemStack stack) {
        return isRefined(stack) && !guProperties.isChanneled() ? performOwnUse(player, stack) : 0;
    }

    protected void feed(ServerPlayer player, ItemStack stack) { hunger.feed(this, player, stack); }

    /** 扣量后立即进食，再按饱食条的提示规则警告（{@code owedBefore} 为扣量前的透支次数）。 */
    protected final void feedAndWarn(ServerPlayer player, ItemStack stack, int owedBefore) {
        feed(player, stack);
        if (!isRefined(stack)) return;

        String warning = hunger.warning(stack, owedBefore);
        if (warning != null) announce(player, stack, warning);
    }

    /** 为不算催动的开销（杀招[Killing Move]启动）记一次使用的饱食[Hunger]，不耗真元，前后进食并提示透支；付不起（创造模式除外）时为 false。 */
    public final boolean takeUse(ServerPlayer player, ItemStack stack) {
        feed(player, stack);
        if (isShortOfUse(player, stack, 1)) return false;

        int owedBefore = hunger.getOverdraft(stack);
        hunger.spendUse(player, stack, 1);
        feedAndWarn(player, stack, owedBefore);
        return true;
    }

    //endregion

    //region display [显示]
    @Override
    public Component chargeCaption(ItemStack stack, int remainingTicks) {
        if (!isRefined(stack)) return refineCaption(getState(stack).refineProgress());
        return guProperties.isChanneled()
                ? Component.translatable(CAPTION_CHANNELING, getState(stack).investedEssence(),
                guProperties.getEssenceCost())
                : Component.translatable(CAPTION_USING_PLAIN);
    }

    @Override
    public @Nullable Float chargeFraction(ItemStack stack, int remainingTicks) {
        if (!isRefined(stack)) return refineFraction(stack);
        if (!guProperties.isChanneled()) return null;
        return getState(stack).investedEssence() / (float) guProperties.getEssenceCost();
    }

    @Override
    public @NotNull Component getName(@NotNull ItemStack stack) {
        return isRefined(stack) ? super.getName(stack) : ModDisplayText.formatWild(super.getName(stack));
    }

    @Override
    public void appendHoverText(@NotNull ItemStack stack, @NotNull TooltipContext context,
                                @NotNull List<Component> tooltip, @NotNull TooltipFlag flag) {
        super.appendHoverText(stack, context, tooltip, flag);
        GuCondition condition = GuHealth.get(stack);
        if (condition == null) return;

        boolean dying = condition.stage() == GuCondition.Stage.DYING;
        tooltip.add(Component.translatable(dying ? TOOLTIP_DYING : TOOLTIP_INJURED, condition.usesLeft())
                .withStyle(dying ? ChatFormatting.DARK_RED : ChatFormatting.RED));
    }

    @Override
    protected @Nullable MutableComponent formatProgressLine(ItemStack stack) {
        if (!isRefined(stack)) {
            return Component.translatable(TOOLTIP_REFINE, getState(stack).refineProgress(), getRefineCost());
        }
        return switch (hunger) {
            case GuHunger.HungerBar ignored -> Component.translatable(TOOLTIP_INVESTED,
                    getState(stack).investedEssence(), guProperties.getEssenceCost());
            case GuHunger.DayBar bar -> formatRationLine(bar, stack);
            case GuHunger.DailyBar bar -> formatDailyLine(bar, stack);
            case GuHunger.NoClock ignored -> null;
        };
    }

    private static MutableComponent formatRationLine(GuHunger.DayBar bar, ItemStack stack) {
        MutableComponent line = Component.translatable(TOOLTIP_RATION, bar.getDays(stack), bar.getUsedToday(stack),
                bar.perDay());
        return withOverdraft(line, bar.getOverdraft(stack), bar.maxOverdraft());
    }

    private static MutableComponent formatDailyLine(GuHunger.DailyBar bar, ItemStack stack) {
        GuDailyUses uses = GuHunger.DailyBar.getUses(stack);
        int cap = uses.day() == GuDailyUses.NO_DAY ? bar.perDay() : uses.cap();
        MutableComponent line = Component.translatable(TOOLTIP_DAILY, cap - bar.getLeft(stack), cap);
        return withOverdraft(line, uses.overdraft(), bar.maxOverdraft());
    }

    private static MutableComponent withOverdraft(MutableComponent line, int owed, int maxOverdraft) {
        return owed > 0 ? line.append(Component.translatable(TOOLTIP_OVERDRAFT, owed, maxOverdraft)) : line;
    }

    @Override
    public boolean isBarVisible(@NotNull ItemStack stack) {
        return isRefined(stack) ? hunger.isBarVisible(stack) : getState(stack).refineProgress() > 0;
    }

    @Override
    public int getBarWidth(@NotNull ItemStack stack) { return Math.round(getBarFraction(stack) * 13.0F); }

    @Override
    public int getBarColor(@NotNull ItemStack stack) {
        return Mth.hsvToRgb(getBarFraction(stack) / 3.0F, 1.0F, 1.0F);
    }

    private float getBarFraction(ItemStack stack) {
        return isRefined(stack) ? hunger.getBarFraction(stack) : refineFraction(stack);
    }

    private float refineFraction(ItemStack stack) {
        return getRefineCost() <= 0 ? 0.0F : getState(stack).refineProgress() / (float) getRefineCost();
    }
    //endregion

    //region the day clock [日钟]
    protected void payOwnUpkeep(ServerPlayer player, ItemStack stack) {}
    //endregion

    //region messages [公告]
    static void announce(ServerPlayer player, ItemStack stack, String key) {
        player.sendSystemMessage(Component.translatable(key, stack.getHoverName()));
    }
    //endregion
}
