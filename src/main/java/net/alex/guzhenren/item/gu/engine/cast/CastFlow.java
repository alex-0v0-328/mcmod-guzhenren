package net.alex.guzhenren.item.gu.engine.cast;

import java.util.List;
import java.util.function.BiFunction;
import net.alex.guzhenren.core.ActionBar;
import net.alex.guzhenren.core.ModEvents;
import net.alex.guzhenren.core.Ticks;
import net.alex.guzhenren.display.ModDisplayText;
import net.alex.guzhenren.gameplay.aperture.ApertureService;
import net.alex.guzhenren.gameplay.clock.TimeFlow;
import net.alex.guzhenren.item.GuItem.Refusal;
import net.alex.guzhenren.item.gu.engine.amplify.AmplifyEngine;
import net.alex.guzhenren.item.gu.engine.upkeep.UpkeepEngine;
import net.alex.guzhenren.item.gu.form.CastContext;
import net.alex.guzhenren.item.gu.form.PassiveContext;
import net.alex.guzhenren.item.gu.form.SubForm;
import net.alex.guzhenren.item.gu.row.GuRow;
import net.alex.guzhenren.item.gu.row.GuRows;
import net.alex.guzhenren.item.gu.stack.GuSatiety;
import net.alex.guzhenren.item.gu.stack.RefinedGuState;
import net.alex.guzhenren.item.gu.supply.PrimevalStoneSupply;
import net.alex.guzhenren.item.gu.tag.GuRaise;
import net.alex.guzhenren.item.gu.tag.GuType;
import net.alex.guzhenren.item.gu.tag.GuUse;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;

/**
 * 凡蛊催动流程的唯一入口：门槛、催动与收尾的先后都在这里，宿主、客户端意图与被动引擎都经它催动；形态自己不扣费、不记次、
 * 不扣增幅、不记冷却。
 * <ul>
 *   <li>门槛依次为 {@link #GATES}：真元 → 冷却 → 养蛊（{@code UpkeepEngine.checkSatiety}）→ 形态 {@code check}，首个拒
 *       绝即返回。真元门槛经 {@code PrimevalStoneSupply.canAfford} 计入随身元石；原地催动与被动免创造模式的真元门槛，手
 *       持右键不免；轻点与取出不付真元。</li>
 *   <li>⚠ 形态 {@code check} 要服务端上下文（{@link CastContext} 带 {@link ServerPlayer}），客户端只判前三道；形态的拒绝
 *       由服务端在动作栏提示，按住类的客户端此时可能已开始蓄力。</li>
 *   <li>催动（门槛已过，{@link #cast}）：扣真元 → {@code UpkeepEngine.recordUse} 记 1 次 → 形态 {@code apply} → 行带功倍
 *       标记则 {@code AmplifyEngine.consume} → 记过次数则 {@code UpkeepEngine.settleUse}（饿死即不再碰物品栈）→ 记冷却
 *       （{@link GuCooldowns#start}）→ 一次性蛊挂输入保护并扣 1 个（创造模式不扣）→ 发 {@link GuUsedEvent}。轻点
 *       （{@link #tap}）同序，只是不付真元、改调 {@code applyTap}。⚠ 催动与被动扣真元失败（过门槛后真元被别处花掉）即
 *       返回：不生效、不记次、不记冷却；创造模式付不起时照常免费生效（原地催动与被动本就免它的真元门槛）。</li>
 *   <li>客户端意图的入口带下属形态与一个整数参数（{@link CastContext#argument()}，无参数为
 *       {@link CastContext#NO_ARGUMENT}），意图处理只需取参数、调一个入口：{@link #castInPlace} 原地催动（功倍轮盘的目标格、
 *       月刃的锁定目标、元老蛊存入），{@link #withdrawInPlace} 原地取出（元老蛊取出组数）。两者先静默放过主手不是该形态
 *       已就绪的蛊（{@link #accepts}）或该物品原版冷却在走的点击，再过门槛（拒绝在动作栏提示）。</li>
 *   <li>取出（{@link #withdrawInPlace}）过同样的门槛（形态一道改问 {@code checkWithdraw}），生效改调
 *       {@code applyWithdraw}，之后记冷却并发非被动的 {@link GuUsedEvent}（Epic Fight 靠它播伸手动作）：不付真元、不记次、
 *       不扣增幅。</li>
 *   <li>只被动的行手持右键（{@link #checkPassiveOnlyClick}）照旧过真元（按被动计价）→ 冷却（只问记冷却的行）→ 养蛊三道，
 *       都过才回「该蛊自动生效」，真元不足先报真元不足。</li>
 *   <li>被动（{@link #firePassive}）门槛只有真元、养蛊与（只启动最高转时的）冷却，真元按形态的被动计价
 *       （{@link #getPassiveEssence}，与主动的 {@link #getUseEssence} 分开），生效改调形态 {@code tickPassive}，同样记次与
 *       收尾；叠加与各算各的被动每秒结算，不读、不记冷却，也不发事件（产出型宝莲与九叶同属一个形态，冷却只属九叶的
 *       主动）。被动的启动条件 {@code canStartPassive} 由被动引擎先问。</li>
 *   <li>系统级输入保护 {@link #INPUT_GUARD_TICKS}（0.25 秒 = 5 刻）只防按住右键时原版每 4 刻的重发误用，不算冷却：
 *       一次性蛊（{@code use/consumable}）按玩家共享，用掉任意一只，全部一次性蛊（{@code GuRows.getConsumableItems}）都
 *       挂 5 刻原版物品冷却（{@link #guardConsumables}）；炼化完成的那一份由 {@code ChannelFlow} 挂在刚炼成的蛊上。⚠ 两
 *       者都按真实时间计，不经 {@code TimeFlow.shortenWait}，两更蛊、三更蛊在身也是 5 刻。</li>
 *   <li>就绪 {@link #isReady}：已炼化，或一次性养蛊（免炼化）。蓄力 {@link #getChargeTicks} 按持有者与蛊的转数差取 0.25 /
 *       0.5 / 1 秒（{@link #getChargeBase}），交形态 {@code getChargeTicks} 改写后再经时间流速缩短。</li>
 * </ul>
 */

public final class CastFlow {

    public static final String FAILED_COOLDOWN = "guzhenren.item.failed.gu_cooldown";
    public static final List<Gate> GATES = List.of(Gate.ESSENCE, Gate.COOLDOWN, Gate.SATIETY, Gate.FORM);
    public static final int INPUT_GUARD_TICKS = Ticks.SECOND / 4;
    private static final int CHARGE_FAST_TICKS = Ticks.SECOND / 4;
    private static final int CHARGE_SAME_TICKS = Ticks.HALF_SECOND;
    private static final int CHARGE_SLOW_TICKS = Ticks.SECOND;

    /** 催动门槛，先后见 {@link #GATES}。 */
    public enum Gate { ESSENCE, COOLDOWN, SATIETY, FORM }

    private CastFlow() {}

    //region readiness and pacing [就绪与节奏]
    public static boolean isReady(ItemStack stack) {
        GuRow row = GuRow.of(stack);
        return row != null && isReady(row.getRaise(), RefinedGuState.isRefined(stack));
    }

    public static boolean isReady(GuRaise raise, boolean refined) { return refined || !needsRefining(raise); }

    public static boolean needsRefining(GuRaise raise) { return raise != GuRaise.SINGLE_USE; }

    public static boolean accepts(@Nullable GuRow row, GuType type, boolean refined) {
        return row != null && row.getType() == type && isReady(row.getRaise(), refined);
    }

    public static long getUseEssence(GuRow row) { return row.getForm().getUseEssence(row.getRank(), row.getRaise()); }

    public static long getPassiveEssence(GuRow row) {
        return row.getForm().getPassiveEssence(row.getRank(), row.getRaise());
    }

    public static int getChargeBase(int rankGap) {
        if (rankGap > 0) return CHARGE_FAST_TICKS;
        return rankGap == 0 ? CHARGE_SAME_TICKS : CHARGE_SLOW_TICKS;
    }

    public static int getChargeTicks(Player player, GuRow row) {
        int gap = ApertureService.getRank(player).ordinal() - row.getRank().ordinal();
        return TimeFlow.shortenWait(player, row.getForm().getChargeTicks(getChargeBase(gap)));
    }

    public static CastContext createContext(ServerPlayer player, ItemStack stack, GuRow row) {
        return createContext(player, stack, row, CastContext.NO_ARGUMENT);
    }

    public static CastContext createContext(ServerPlayer player, ItemStack stack, GuRow row, int argument) {
        return new CastContext(player, stack, row.getRank(), row.getTags(), argument);
    }
    //endregion

    //region the gates [门槛]
    public static @Nullable Refusal check(Player player, ItemStack stack) {
        GuRow row = GuRow.of(stack);
        return row == null ? null : checkGates(player, stack, row, getUseEssence(row), false, true,
                CastContext.NO_ARGUMENT, SubForm::check);
    }

    public static @Nullable Refusal checkPassiveOnlyClick(Player player, ItemStack stack) {
        GuRow row = GuRow.of(stack);
        if (row == null) return null;

        Refusal refusal = checkGates(player, stack, row, getPassiveEssence(row), false, row.recordsCooldown(),
                CastContext.NO_ARGUMENT, null);
        return refusal != null ? refusal : new Refusal(Refusal.AUTO_EFFECT);
    }

    public static @Nullable Refusal checkTap(Player player, ItemStack stack) {
        GuRow row = GuRow.of(stack);
        return row == null ? null : checkGates(player, stack, row, 0L, false, true, CastContext.NO_ARGUMENT,
                SubForm::checkTap);
    }

    public static @Nullable Refusal checkPassive(Player player, ItemStack stack, boolean timed) {
        GuRow row = GuRow.of(stack);
        if (row == null || !isReady(stack)) return new Refusal(Refusal.CANNOT_USE);
        return checkGates(player, stack, row, getPassiveEssence(row), true, timed, CastContext.NO_ARGUMENT, null);
    }

    static @Nullable Refusal checkGates(Player player, ItemStack stack, GuRow row, long essence, boolean freeInCreative,
                                        boolean cooled, int argument,
                                        @Nullable BiFunction<SubForm, CastContext, Refusal> form) {
        for (Gate gate : GATES) {
            Refusal refusal = switch (gate) {
                case ESSENCE -> checkEssence(player, essence, freeInCreative);
                case COOLDOWN -> cooled ? checkCooldown(player, row.getType()) : null;
                case SATIETY -> UpkeepEngine.checkSatiety(player, stack);
                case FORM -> form != null && player instanceof ServerPlayer server
                        ? form.apply(row.getForm(), createContext(server, stack, row, argument)) : null;
            };
            if (refusal != null) return refusal;
        }
        return null;
    }

    private static @Nullable Refusal checkEssence(Player player, long essence, boolean freeInCreative) {
        if (essence <= 0L || freeInCreative && player.getAbilities().instabuild) return null;
        return PrimevalStoneSupply.canAfford(player, essence) ? null : new Refusal(Refusal.ESSENCE);
    }

    private static @Nullable Refusal checkCooldown(Player player, GuType type) {
        int left = GuCooldowns.getLeft(player, type);
        if (left <= 0) return null;

        if (player instanceof ServerPlayer server) GuCooldowns.mirror(server, type, left);
        String seconds = String.valueOf(ModDisplayText.getCountdownSeconds(left));
        return new Refusal(FAILED_COOLDOWN, Component.literal(seconds));
    }
    //endregion

    //region in-place intents [原地意图]
    public static boolean castInPlace(ServerPlayer player, ItemStack stack, GuType type, int argument) {
        GuRow row = getIntended(player, stack, type);
        if (row == null || refuse(player, checkGates(player, stack, row, getUseEssence(row), true, true, argument,
                SubForm::check))) {
            return false;
        }
        run(player, stack, false, argument);
        return true;
    }

    public static boolean withdrawInPlace(ServerPlayer player, ItemStack stack, GuType type, int argument) {
        GuRow row = getIntended(player, stack, type);
        if (row == null || refuse(player, checkGates(player, stack, row, 0L, true, true, argument,
                SubForm::checkWithdraw))) {
            return false;
        }
        row.getForm().applyWithdraw(createContext(player, stack, row, argument));
        GuCooldowns.start(player, row.getType(), row.getRank());
        ModEvents.post(new GuUsedEvent(player, stack.copy(), row.getType(), false));
        return true;
    }

    private static @Nullable GuRow getIntended(ServerPlayer player, ItemStack stack, GuType type) {
        GuRow row = GuRow.of(stack);
        boolean open = accepts(row, type, RefinedGuState.isRefined(stack))
                && !player.getCooldowns().isOnCooldown(stack.getItem());
        return open ? row : null;
    }

    private static boolean refuse(ServerPlayer player, @Nullable Refusal refusal) {
        if (refusal == null) return false;

        ActionBar.refuse(player, refusal.key(), refusal.args());
        return true;
    }
    //endregion

    //region casting [催动]
    public static void cast(ServerPlayer player, ItemStack stack) {
        run(player, stack, false, CastContext.NO_ARGUMENT);
    }

    public static void tap(ServerPlayer player, ItemStack stack) { run(player, stack, true, CastContext.NO_ARGUMENT); }

    private static void run(ServerPlayer player, ItemStack stack, boolean tap, int argument) {
        GuRow row = GuRow.of(stack);
        if (row == null) return;

        CastContext context = createContext(player, stack, row, argument);
        if (!pay(player, tap ? 0L : getUseEssence(row))) return;
        GuSatiety before = UpkeepEngine.recordUse(player, stack);
        if (tap) {
            row.getForm().applyTap(context);
        } else {
            row.getForm().apply(context);
        }
        settle(player, stack, row, before, false, true);
    }

    public static boolean firePassive(ServerPlayer player, ItemStack stack, PassiveContext.Where where, boolean timed) {
        GuRow row = GuRow.of(stack);
        if (row == null || checkPassive(player, stack, timed) != null || !pay(player, getPassiveEssence(row))) {
            return false;
        }
        GuSatiety before = UpkeepEngine.recordUse(player, stack);
        row.getForm().tickPassive(new PassiveContext(player, stack, row.getRank(), row.getTags(), where));
        settle(player, stack, row, before, true, timed);
        return true;
    }

    private static boolean pay(ServerPlayer player, long essence) {
        return PrimevalStoneSupply.pay(player, essence) || player.getAbilities().instabuild;
    }

    private static void settle(ServerPlayer player, ItemStack stack, GuRow row, @Nullable GuSatiety before,
                               boolean passive, boolean cooled) {
        if (row.getAmplify().isMarked()) AmplifyEngine.consume(stack);
        ItemStack used = stack.copy();
        boolean starved = before != null && UpkeepEngine.settleUse(player, stack, before);
        if (!cooled) return;

        boolean consumed = !passive && !starved && row.has(GuUse.CONSUMABLE);
        if (consumed) guardConsumables(player);
        GuCooldowns.start(player, row.getType(), row.getRank());
        if (consumed && !player.getAbilities().instabuild) stack.shrink(1);
        ModEvents.post(new GuUsedEvent(player, used, row.getType(), passive));
    }

    public static void guardConsumables(ServerPlayer player) {
        for (Item item : GuRows.getConsumableItems()) player.getCooldowns().addCooldown(item, INPUT_GUARD_TICKS);
    }
    //endregion
}
