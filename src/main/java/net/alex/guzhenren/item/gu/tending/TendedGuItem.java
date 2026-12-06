package net.alex.guzhenren.item.gu.tending;

import java.util.function.LongSupplier;
import net.alex.guzhenren.core.ActionBar;
import net.alex.guzhenren.core.Ticks;
import net.alex.guzhenren.display.ModDisplayText;
import net.alex.guzhenren.gameplay.body.BodyService;
import net.alex.guzhenren.gameplay.clock.TimeFlow;
import net.alex.guzhenren.item.gu.GuBehavior;
import net.alex.guzhenren.item.gu.GuCast;
import net.alex.guzhenren.item.gu.GuCooldowns;
import net.alex.guzhenren.item.gu.GuProperties;
import net.alex.guzhenren.item.gu.MortalGuItem;
import net.alex.guzhenren.item.gu.PrimevalStoneSupply;
import net.alex.guzhenren.item.gu.stack.GuSatiety;
import net.alex.guzhenren.item.gu.stack.RefinedGuState;
import net.alex.guzhenren.item.gu.stack.SatietySpec;
import net.alex.guzhenren.registry.item.ModDataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/**
 * 需照顾蛊[Tended Gu]基类：经炼化、按蛊虫饱食度养用的凡蛊[Mortal Gu]生命周期宿主。
 * <ul>
 *   <li>{@code Item.Properties} 由本宿主统一设定、不交由注册处决定：野生、炼化、饱食与冷却状态共用一份物品栈数据组件，
 *       堆叠上限固定为 1。行为模块 {@link GuBehavior} 响应 {@code checkEffect}、{@code applyEffect}，具备独立生命周期
 *       的特殊蛊通过子类覆写钩子扩展。</li>
 *   <li>物品栈状态只有三份组件：炼化状态 {@link RefinedGuState}、蛊虫饱食度 {@link GuSatiety}（{@link #refineAtBirth}
 *       写满，规格取 {@code GuProperties#getSatiety}，不记饱食度的蛊没有）与唯一冷却到期刻 {@code COOLDOWN_UNTIL}
 *       （{@link GuCooldowns}，原版物品冷却只是镜像）。</li>
 *   <li>催动门槛依次为真元（{@link GuCast#getEssenceCost}，含杀招倍数）、冷却、每日刷新类耗尽（提示力竭、不扣费）、行为
 *       {@code checkEffect}；按住与原地催动、自动催动、轻点都在生效前重判同一串门槛。{@link #drive} 依次扣真元、记 1 次
 *       饱食度、生效，再收尾：饿死即经 {@link GuDeaths} 移除物品栈（效果已生效），否则想吃时从身上吃 1 份，再按
 *       {@link GuSatiety#getNotice} 发提示（每扣 1 次透支必有 1 条）；冷却与 {@code GuUsedEvent} 随后由 {@link #spend}
 *       写入与发布。</li>
 *   <li>⚠ 自动进食只在三处（{@link GuMeals}）：催动、灌注或 {@link #takeUse} 后想吃时吃 1 份；道痕蚀刻类每步灌注前存
 *       粮不够灌时先吃到够灌 1 份；日切时补满。其余催动前不进食。
 *       创造模式照常记饱食度但不死、照常催动，灌注不看饱食。</li>
 *   <li>道痕蚀刻类按份灌注：本轮投入每跨过一份扣 1 份存粮，存粮剩到停灌线先吃到够灌 1 份，吃不到即停并提示；满一轮生效并清零
 *       投入，饿死时未完的一轮随物品栈作废。灌注本身即本类的 {@code onUseTick}，{@link GuChanneling} 只做纯数值定量。</li>
 *   <li>日切由 {@link GuUpkeep} 调 {@link #turnDay}：先扣、再喂（吃食的补满，每日刷新类直接回满）、后判死，离线期间饿死
 *       用「离开期间」文案；只发饥饿、撑不过明天、末次透支三种提示。没赶上日切的每日刷新类（箱子里过夜）由
 *       {@link #refreshStale} 每秒写回满值。</li>
 *   <li>提示框、物品条与客户端催动门槛读 {@link #getShownSatiety}：每日刷新类按本机玩家日钟已结算到的日序号（随肉体数据
 *       同步，经 {@link #showOnClient} 在客户端加载阶段注入一次）先照满值读，箱子与福地库藏里没赶上日切的蛊不必另加同
 *       步；专用服务端不注入，读存值。这个取数回调是本类唯一的可变静态字段。</li>
 *   <li>{@link #takeUse} 不耗真元记 1 次饱食度（杀招辅助蛊虫），每日刷新类耗尽或未炼化时为 false，返回 true 后可能已饿死
 *       （调用方用 {@code stack.isEmpty()} 判断）。</li>
 *   <li>{@link #isRefining} 与 {@link #isChanneling} 读取实体正在使用的物品栈，使服务端与可见范围内的客户端都能判断玩家
 *       是否正在按住炼化或灌注，供 Epic Fight 桥接切换对应动作姿态。</li>
 *   <li>{@link #canBeVital} 拦住不该进本命槽的蛊（如元老蛊[Primeval Elder Gu]）；本命蛊同样会饿死。</li>
 *   <li>本文件有意超过 300 行：门槛、催动收尾、灌注、日切与显示都围绕同一份饱食度组件，拆开反而要把组件读写散到多处。</li>
 * </ul>
 */

public class TendedGuItem extends MortalGuItem {

    public static final int REFINE_COOLDOWN_TICKS = Ticks.HALF_SECOND;
    private static final String TOOLTIP_REFINE = "guzhenren.item.gu.refine_progress";
    private static final String TOOLTIP_DAYS = "guzhenren.item.gu.satiety.days";
    private static final String TOOLTIP_SHARES = "guzhenren.item.gu.satiety.shares";
    private static final String TOOLTIP_DAILY = "guzhenren.item.gu.satiety.daily";
    private static final String MSG_HUNGRY = "guzhenren.item.gu.satiety.hungry";
    private static final String MSG_TIRED = "guzhenren.item.gu.satiety.tired";
    private static final String MSG_LAST_OVERDRAFT = "guzhenren.item.gu.satiety.last_overdraft";
    private static final String MSG_ONE_SHARE_LEFT = "guzhenren.item.gu.satiety.one_share_left";
    private static final String MSG_TOO_WEAK = "guzhenren.item.gu.satiety.too_weak";
    public static final String FAILED_EXHAUSTED = "guzhenren.item.gu.satiety.exhausted";
    private static final String FAILED_COOLDOWN = "guzhenren.item.failed.gu_cooldown";
    private static final String CAPTION_CHANNELING = "guzhenren.hud.using";
    private static final float BAR_STEPS = 13.0F;
    private static final float BAR_HUE_FULL = 1.0F / 3.0F;
    private static final float BAR_HUE_EMPTY = 1.0F / 6.0F;
    private static final float BAR_HUE_OVERDRAFT = 0.0F;
    private static LongSupplier shownDay = () -> GuSatiety.NO_DAY;
    private final GuChanneling channeling;

    public TendedGuItem(GuProperties guProperties, GuBehavior... behaviors) {
        super(new Properties(), guProperties, behaviors);
        this.channeling = new GuChanneling(guProperties);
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

    private void store(ItemStack stack, RefinedGuState state) {
        stack.set(ModDataComponents.REFINED_GU_STATE, new RefinedGuState(state.refined(),
                Math.min(state.refineProgress(), getRefineCost()),
                Math.min(state.investedEssence(), guProperties.getEssenceCost())));
    }

    public boolean isRefined(ItemStack stack) { return getState(stack).refined(); }

    /** 读 {@code GU_SATIETY}；未炼化或不记饱食度的蛊为 null，已炼化却缺组件的按满值读。 */
    public static @Nullable GuSatiety getSatiety(ItemStack stack) {
        if (!(stack.getItem() instanceof TendedGuItem gu) || !gu.isRefined(stack)) return null;

        SatietySpec spec = gu.guProperties.getSatiety();
        return spec.isTracked() ? stack.getOrDefault(ModDataComponents.GU_SATIETY, GuSatiety.full(spec)) : null;
    }

    private static void setSatiety(ItemStack stack, GuSatiety satiety) {
        stack.set(ModDataComponents.GU_SATIETY, satiety);
    }

    /** 换上显示用日序号的取数回调，返回换下的那个（测试用完还原）。 */
    public static @NotNull LongSupplier showOnClient(@NotNull LongSupplier day) {
        LongSupplier before = shownDay;
        shownDay = day;
        return before;
    }

    /** 显示用的饱食度：每日刷新类开着的份早于本机玩家已结算到的日序号时照满值读，其余同 {@link #getSatiety}。 */
    private @Nullable GuSatiety getShownSatiety(ItemStack stack) {
        GuSatiety satiety = getSatiety(stack);
        return satiety == null ? null : satiety.refreshedOn(guProperties.getSatiety(), shownDay.getAsLong());
    }

    /** 饱食度记账用的「今天」：取持有者日钟已结算到的日序号，换日后、心跳日切前的催动仍记在昨天。 */
    private static long today(ServerPlayer player) { return BodyService.getSettledDay(player); }
    //endregion

    //region refining [炼化]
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
        store(stack, new RefinedGuState(true, getRefineCost(), 0));
        SatietySpec spec = guProperties.getSatiety();
        if (spec.isTracked()) {
            setSatiety(stack, GuSatiety.full(spec));
        } else {
            stack.remove(ModDataComponents.GU_SATIETY);
        }
        stack.set(ModDataComponents.COOLDOWN_UNTIL, GuCooldowns.createUntil(player, REFINE_COOLDOWN_TICKS));
        GuCooldowns.mirror(player.getCooldowns(), this, TimeFlow.shortenWait(player, REFINE_COOLDOWN_TICKS));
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
        if (guProperties.isChanneled()) channelStep(player, stack, elapsed);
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

    private void channelStep(ServerPlayer player, ItemStack stack, int elapsed) {
        if (!canPourOrEat(player, stack)) {
            ActionBar.refuse(player, MSG_TOO_WEAK, stack.getHoverName());
            player.stopUsingItem();
            return;
        }
        PrimevalStoneSupply.topUpFor(player, GuChanneling.ESSENCE_FLOOR);
        int take = channeling.stepAmount(player, stack, elapsed, isGuPaced(player));
        if (take <= 0 || !PrimevalStoneSupply.pay(player, take)) {
            player.stopUsingItem();
            return;
        }
        pour(player, stack, take);
    }

    /** 存粮已落到停灌线或更低时先从身上吃到够灌 1 份；仍灌不了为 false。创造模式不看饱食。 */
    private boolean canPourOrEat(ServerPlayer player, ItemStack stack) {
        if (canPour(player, stack)) return true;

        GuSatiety satiety = getSatiety(stack);
        int stopAt = guProperties.getSatiety().stopAt();
        GuMeals.eat(this, player, stack, satiety == null ? 1 : Math.max(1, stopAt + 1 - satiety.stock()));
        return canPour(player, stack);
    }

    private boolean canPour(Player player, ItemStack stack) {
        GuSatiety satiety = getSatiety(stack);
        return player.getAbilities().instabuild || satiety == null
                || satiety.getPourableShares(guProperties.getSatiety()) > 0;
    }

    private void pour(ServerPlayer player, ItemStack stack, int amount) {
        int pouredBefore = getState(stack).investedEssence();
        int pouredAfter = pouredBefore + amount;
        GuSatiety before = getSatiety(stack);
        int crossed = GuChanneling.getSharesCrossed(guProperties.getSatiety().essencePerShare(), pouredBefore,
                pouredAfter);
        boolean billed = before != null && crossed > 0;
        if (billed) setSatiety(stack, before.drain(crossed));
        store(stack, getState(stack).withInvested(pouredAfter));

        boolean round = pouredAfter >= guProperties.getEssenceCost();
        if (round) {
            applyEffect(player, stack);
            store(stack, getState(stack).withInvested(0));
        }
        if (billed && settleUse(player, stack, before)) {
            player.stopUsingItem();
            return;
        }
        if ((round && checkEffect(player, stack) != null) || !canPour(player, stack)) player.stopUsingItem();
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
    //endregion

    //region the gates [门槛]
    @Override
    protected int getCooldownTicks(ItemStack stack) { return guProperties.getCooldownTicks(); }

    private @Nullable Refusal checkReady(Player player, ItemStack stack) {
        Refusal cooling = checkCooldown(player, stack);
        if (cooling != null) return cooling;

        Refusal weary = checkSatiety(player, stack);
        return weary != null ? weary : checkOwnUse(player, stack);
    }

    /** 原地动作的静默冷却门：原版冷却在走，或物品栈时间戳未到期（顺手补回重登后丢掉的镜像）。 */
    protected final boolean isCooling(Player player, ItemStack stack) {
        return player.getCooldowns().isOnCooldown(this) || checkCooldown(player, stack) != null;
    }

    private @Nullable Refusal checkCooldown(Player player, ItemStack stack) {
        int window = Math.max(guProperties.getCooldownTicks(), REFINE_COOLDOWN_TICKS);
        int left = GuCooldowns.getCooldownLeft(player, stack.get(ModDataComponents.COOLDOWN_UNTIL), window);
        if (left <= 0) return null;

        if (player instanceof ServerPlayer server) GuCooldowns.mirror(server.getCooldowns(), this, left);
        return new Refusal(FAILED_COOLDOWN,
                Component.literal(String.valueOf(ModDisplayText.getCountdownSeconds(left))));
    }

    /** 道痕蚀刻类存粮在停灌线上且身上没粮时拒；每日刷新类次数与透支都用尽时拒（客户端读显示值）。创造模式不拒。 */
    private @Nullable Refusal checkSatiety(Player player, ItemStack stack) {
        GuSatiety satiety = getSatiety(stack);
        if (satiety == null || player.getAbilities().instabuild) return null;

        SatietySpec spec = guProperties.getSatiety();
        if (spec.kind() == SatietySpec.Kind.CARVING) {
            boolean weak = satiety.getPourableShares(spec) <= 0 && !GuMeals.carriesFood(this, player);
            return weak ? new Refusal(MSG_TOO_WEAK, stack.getHoverName()) : null;
        }
        if (spec.starves()) return null;

        boolean spent = player instanceof ServerPlayer server ? !satiety.canSpend(spec, today(server))
                : isShownSpent(stack);
        return spent ? new Refusal(FAILED_EXHAUSTED, stack.getHoverName()) : null;
    }

    private boolean isShownSpent(ItemStack stack) {
        GuSatiety shown = getShownSatiety(stack);
        return shown != null && shown.getUsesLeft(guProperties.getSatiety()) <= 0 && shown.overdraftLeft() <= 0;
    }

    /** 催动前的真元门槛基数：道痕蚀刻类为单步下限，其余为单次价；覆写为 0 即免费催动。 */
    protected long useThreshold(ItemStack stack) {
        return guProperties.isChanneled() ? GuChanneling.ESSENCE_FLOOR : guProperties.getEssenceCost();
    }

    /** 门槛兼实付价：道痕蚀刻类与免费催动取 {@link #useThreshold}，其余经 {@link GuCast#getEssenceCost} 乘杀招倍数。 */
    private long getUseCost(Player player, ItemStack stack) {
        long threshold = useThreshold(stack);
        return guProperties.isChanneled() || threshold <= 0L ? threshold : GuCast.getEssenceCost(player, this);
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
        Refusal poor = checkEssenceGate(player, getUseCost(player, stack), Refusal.ESSENCE);
        return poor != null ? poor : checkReady(player, stack);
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

    /** 门槛已过的一次催动：扣真元、记 1 次饱食度、生效、收尾；返回扣栈数，饿死时物品栈已移除。 */
    protected int drive(ServerPlayer player, ItemStack stack) {
        PrimevalStoneSupply.pay(player, getUseCost(player, stack));
        GuSatiety before = getSatiety(stack);
        if (before != null) setSatiety(stack, before.spend(guProperties.getSatiety(), today(player)));
        applyEffect(player, stack);
        if (before != null) settleUse(player, stack, before);
        return 0;
    }

    @Override
    protected void spend(ServerPlayer player, ItemStack stack, int count) {
        int ticks = getCooldownTicks(stack);
        if (ticks > 0 && !stack.isEmpty()) {
            stack.set(ModDataComponents.COOLDOWN_UNTIL, GuCooldowns.createUntil(player, ticks));
        }
        super.spend(player, stack, count);
    }

    @Override
    protected final @Nullable Refusal checkTapUse(Player player, ItemStack stack) {
        Refusal cooling = checkCooldown(player, stack);
        if (cooling != null) return cooling;

        Refusal weary = checkSatiety(player, stack);
        return weary != null ? weary : checkOwnTapUse(player, stack);
    }

    protected @Nullable Refusal checkOwnTapUse(Player player, ItemStack stack) { return null; }

    public final boolean tryAutoUse(ServerPlayer player, ItemStack stack) {
        if (!isRefined(stack) || guProperties.isChanneled() || player.getCooldowns().isOnCooldown(this)) return false;
        if (checkInPlaceUse(player, stack) != null) return false;

        spend(player, stack, performOwnUse(player, stack));
        return true;
    }

    @Override
    protected @Nullable Refusal checkInPlaceUse(Player player, ItemStack stack) {
        if (!isRefined(stack)) return new Refusal(Refusal.CANNOT_USE);

        Refusal poor = checkInPlaceEssenceGate(player, getUseCost(player, stack));
        return poor != null ? poor : checkReady(player, stack);
    }

    @Override
    protected int performInPlaceUse(ServerPlayer player, ItemStack stack) {
        return isRefined(stack) && !guProperties.isChanneled() ? performOwnUse(player, stack) : 0;
    }

    /** 不耗真元记 1 次饱食度（杀招辅助蛊虫）；每日刷新类耗尽或未炼化时为 false，返回 true 后可能已饿死。 */
    public final boolean takeUse(ServerPlayer player, ItemStack stack) {
        if (!isRefined(stack)) return false;

        GuSatiety before = getSatiety(stack);
        if (before == null) return true;

        SatietySpec spec = guProperties.getSatiety();
        long today = today(player);
        boolean exhausted = !spec.starves() && !before.canSpend(spec, today);
        if (exhausted && !player.getAbilities().instabuild) return false;

        setSatiety(stack, before.spend(spec, today));
        settleUse(player, stack, before);
        return true;
    }
    //endregion

    //region satiety [饱食度]
    /** 记过饱食度后的收尾：饿死则物品栈已移除并返回 true；否则想吃时从身上吃 1 份，再发提示。 */
    private boolean settleUse(ServerPlayer player, ItemStack stack, GuSatiety before) {
        SatietySpec spec = guProperties.getSatiety();
        GuSatiety spent = getSatiety(stack);
        if (spent == null) return false;
        if (spent.isStarved(spec) && GuDeaths.starve(player, stack)) return true;

        if (spent.wantsMeal(spec)) GuMeals.eat(this, player, stack, 1);
        GuSatiety fed = getSatiety(stack);
        if (fed != null) announceNotice(player, stack, GuSatiety.getNotice(spec, before, spent, fed));
        return false;
    }

    /** 日切：先扣（每日刷新类回满）、再喂（吃食的从身上补满）、后判死；离线期间饿死用「离开期间」文案。 */
    void turnDay(ServerPlayer player, ItemStack stack, boolean away) {
        GuSatiety before = getSatiety(stack);
        if (before == null) return;

        SatietySpec spec = guProperties.getSatiety();
        GuSatiety turned = before.turnDay(spec);
        setSatiety(stack, turned);
        GuMeals.eat(this, player, stack, Integer.MAX_VALUE);

        GuSatiety fed = getSatiety(stack);
        if (fed == null) return;
        if (fed.isStarved(spec) && GuDeaths.starve(player, stack, away)) return;

        GuSatiety.Notice notice = GuSatiety.getDayTurnNotice(spec, before, turned, fed);
        if (notice != GuSatiety.Notice.TIRED && notice != GuSatiety.Notice.TOO_WEAK) {
            announceNotice(player, stack, notice);
        }
    }

    /** 每秒心跳：每日刷新类没赶上日切的份（如在箱子里过夜）写回满值。 */
    void refreshStale(ServerPlayer player, ItemStack stack) {
        SatietySpec spec = guProperties.getSatiety();
        if (spec.kind() != SatietySpec.Kind.DAILY) return;

        GuSatiety satiety = getSatiety(stack);
        if (satiety == null) return;
        GuSatiety fresh = satiety.refreshedOn(spec, today(player));
        if (fresh != satiety) setSatiety(stack, fresh);
    }

    private static void announceNotice(ServerPlayer player, ItemStack stack, @Nullable GuSatiety.Notice notice) {
        if (notice == null) return;

        announce(player, stack, switch (notice) {
            case HUNGRY -> MSG_HUNGRY;
            case TIRED -> MSG_TIRED;
            case LAST_OVERDRAFT -> MSG_LAST_OVERDRAFT;
            case EXHAUSTED -> FAILED_EXHAUSTED;
            case ONE_SHARE_LEFT -> MSG_ONE_SHARE_LEFT;
            case TOO_WEAK -> MSG_TOO_WEAK;
        });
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
    protected @Nullable MutableComponent formatProgressLine(ItemStack stack) {
        if (!isRefined(stack)) {
            return Component.translatable(TOOLTIP_REFINE, getState(stack).refineProgress(), getRefineCost());
        }
        GuSatiety satiety = getShownSatiety(stack);
        if (satiety == null) return null;

        SatietySpec spec = guProperties.getSatiety();
        return switch (spec.kind()) {
            case DAYS -> Component.translatable(TOOLTIP_DAYS, satiety.stock(), satiety.getUsesLeft(spec),
                    satiety.overdraftLeft());
            case CARVING -> Component.translatable(TOOLTIP_SHARES, satiety.stock());
            case DAILY -> Component.translatable(TOOLTIP_DAILY, satiety.getUsesLeft(spec), satiety.overdraftLeft());
            case NONE -> null;
        };
    }

    @Override
    public boolean isBarVisible(@NotNull ItemStack stack) {
        if (!isRefined(stack)) return getState(stack).refineProgress() > 0;

        GuSatiety satiety = getShownSatiety(stack);
        if (satiety == null) return false;
        SatietySpec spec = guProperties.getSatiety();
        return satiety.isOverdraftOnly(spec) || getSatietyFraction(satiety, spec) < 1.0F;
    }

    @Override
    public int getBarWidth(@NotNull ItemStack stack) { return Math.round(getBarFraction(stack) * BAR_STEPS); }

    @Override
    public int getBarColor(@NotNull ItemStack stack) {
        GuSatiety satiety = getShownSatiety(stack);
        if (satiety != null && satiety.isOverdraftOnly(guProperties.getSatiety())) {
            return Mth.hsvToRgb(BAR_HUE_OVERDRAFT, 1.0F, 1.0F);
        }
        return Mth.hsvToRgb(Mth.lerp(getBarFraction(stack), BAR_HUE_EMPTY, BAR_HUE_FULL), 1.0F, 1.0F);
    }

    /** 仅余透支时画透支余量，否则画饱食占比；未炼化画炼化进度。 */
    private float getBarFraction(ItemStack stack) {
        if (!isRefined(stack)) return refineFraction(stack);

        GuSatiety satiety = getShownSatiety(stack);
        if (satiety == null) return 0.0F;
        SatietySpec spec = guProperties.getSatiety();
        if (!satiety.isOverdraftOnly(spec)) return getSatietyFraction(satiety, spec);
        return spec.overdraft() <= 0 ? 0.0F : satiety.overdraftLeft() / (float) spec.overdraft();
    }

    /** 计次的按剩余次数比满次数（今天开着的份算当天余次），道痕蚀刻类按存粮比上限。 */
    private static float getSatietyFraction(GuSatiety satiety, SatietySpec spec) {
        if (!spec.countsUses()) return spec.cap() <= 0 ? 0.0F : Math.min(1.0F, satiety.stock() / (float) spec.cap());

        long full = (long) spec.cap() * spec.usesPerShare();
        long today = satiety.day() == GuSatiety.NO_DAY ? 0L : satiety.getUsesLeft(spec);
        long left = (long) satiety.stock() * spec.usesPerShare() + today;
        return full <= 0L ? 0.0F : Math.min(1.0F, left / (float) full);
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
