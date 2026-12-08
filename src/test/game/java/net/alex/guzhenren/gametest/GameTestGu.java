package net.alex.guzhenren.gametest;

import net.alex.guzhenren.core.Ticks;
import net.alex.guzhenren.gameplay.aperture.ApertureEssenceService;
import net.alex.guzhenren.gameplay.aperture.ApertureService;
import net.alex.guzhenren.gameplay.aperture.Rank;
import net.alex.guzhenren.item.GuItem.Refusal;
import net.alex.guzhenren.item.gu.engine.cast.CastFlow;
import net.alex.guzhenren.item.gu.engine.cast.ChannelFlow;
import net.alex.guzhenren.item.gu.engine.cast.GuCooldowns;
import net.alex.guzhenren.item.gu.engine.passive.GuHeartbeat;
import net.alex.guzhenren.item.gu.engine.upkeep.UpkeepEngine;
import net.alex.guzhenren.item.gu.form.CastContext;
import net.alex.guzhenren.item.gu.form.PassiveContext;
import net.alex.guzhenren.item.gu.form.SubForm;
import net.alex.guzhenren.item.gu.form.resource.Storage;
import net.alex.guzhenren.item.gu.form.shared.EffectStamp;
import net.alex.guzhenren.item.gu.form.shared.TimedEffects;
import net.alex.guzhenren.item.gu.row.GuRow;
import net.alex.guzhenren.item.gu.row.GuRows;
import net.alex.guzhenren.item.gu.stack.GuSatiety;
import net.alex.guzhenren.item.gu.tag.GuRaise;
import net.alex.guzhenren.item.gu.tag.GuType;
import net.alex.guzhenren.registry.attachment.ModAttachments;
import net.alex.guzhenren.registry.item.ModDataComponents;
import net.alex.guzhenren.registry.item.ModItems;
import net.alex.guzhenren.vault.ApertureStorageView;
import net.minecraft.core.Holder;
import net.minecraft.gametest.framework.GameTestAssertException;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.server.ServerLifecycleHooks;
import org.jetbrains.annotations.Nullable;
import static net.alex.guzhenren.gametest.UnitAsserts.assertNotNull;
import static net.alex.guzhenren.gametest.UnitAsserts.assertTrue;

/**
 * GameTest 共用的蛊夹具：真元[Essence]满的已开窍空窍[Aperture]、写好蛊虫饱食度（{@code GU_SATIETY}）的已炼化蛊、仿按住
 * 右键跑完整次催动的主手点击与逐刻灌注、形态门槛与生效的直调，以及冷却与每日结算的手动推进；全部经新框架的公开入口
 * （{@link CastFlow}、{@link ChannelFlow}、{@link UpkeepEngine}、{@link GuCooldowns}、{@link GuHeartbeat}、{@link GuRow}、
 * {@link GuRows}）。
 * <ul>
 *   <li>{@link #refined} 经 {@code ChannelFlow.completeRefine} 写已炼化与满饱食度，不写冷却；带 {@code stock} 版再把存粮截到
 *       {@code stock}（只对吃食物的养蛊：按天计即天数、按用计即份数），其余字段仍是满值。每日限次不用存粮格，{@code stock}
 *       被忽略；不记饱食度的蛊（无需喂养）只有炼化状态；一次性蛊免炼化，原样返回新物品栈。{@link #hold}、{@link #inSlot}
 *       同此，省掉 {@code stock} 即写满。</li>
 *   <li>{@link #row} 取行声明（非凡蛊则测试失败），养蛊参数经 {@code row(stack).getRaise()} 读；{@link #full}、
 *       {@link #cap}、{@link #usesLeft} 是常用的派生读数。{@link #setSatiety} 按存粮、今日已用次数（大于 0 即今天已开份）
 *       与剩余透支改写；{@link #satiety} 读回完整记录，{@link #hunger}、{@link #used}、{@link #owed} 分别读存粮、今日已用
 *       次数与已用透支次数。</li>
 *   <li>{@link #spent} 造出再催一次就出事的蛊：按天计只剩最后 1 次透支（当次生效后饿死）；每日限次今日次数与透支都用尽，
 *       并带上用尽两次透支应有的罚期（明天起 2 天、每日少 2 次），下一次被拒「力竭」；按用计存粮落在停用线（身上无粮即拒
 *       「虚弱」）。</li>
 *   <li>{@link #click} 容忍被拒，也能驱动瞬发与被拒的蛊；{@link #clickAgain} 先补满真元、清掉冷却再点，按次推进饱食度
 *       记账；{@link #charge} 为严格版，用于须开始蓄力的蛊，被拒即失败；{@link #channel} 起手后逐刻驱动灌注或炼化。</li>
 *   <li>{@link #checkForm}、{@link #applyForm} 绕过真元、冷却与养蛊门槛，只问形态自己的门槛或让效果生效（不付费、不记次、
 *       不扣增幅、不记冷却）；{@link #grantBuff} 以某只蛊的名义直接挂限时增益真值，不经功倍。</li>
 *   <li>冷却按「玩家 × {@link GuType}」记：{@link #cooldownLeft} 读玩家附件的剩余刻数；{@link #clearCooldown} 写回去掉该
 *       形态的附件并清掉该形态记冷却物品的原版冷却镜像，收物品栈的重载另清这只物品自己的原版冷却（一次性蛊与
 *       按住炼化的 0.25 秒输入保护）。{@link #turnDay} 直调生产的 {@code GuHeartbeat.tickUpkeep}，按心跳顺序（本命槽、
 *       随身、空窍存储格）做一次每日结算，不动世界时间。</li>
 *   <li>⚠ {@link #today} 取主世界实时日序号（{@code dayTime / Ticks.DAY}），生产记账用的是持有者日钟已结算到的那一
 *       天（{@code UpkeepEngine.getToday}）；两者只在日钟锚定后又改了 {@code dayTime} 时分叉，那样的用例自己写
 *       {@code GuSatiety}。{@link #used} 只认存值（开着份就算），不比对今天，免得测试跨过游戏日边界时抖动。</li>
 * </ul>
 */

final class GameTestGu {

    private static final int FULL = Integer.MAX_VALUE;

    private GameTestGu() {}

    /** 以资质[Aptitude] 80 开窍[Awakening]到 {@code rank}，并充满真元[Essence]。 */
    static ServerPlayer awakened(ServerPlayer player, Rank rank) {
        ApertureService.awaken(player, 80);
        ApertureService.setRank(player, rank);
        ApertureEssenceService.refill(player);
        return player;
    }

    //region the row [行声明]
    /** {@code item} 的行声明；非凡蛊则测试失败。 */
    static GuRow row(Item item) {
        assertTrue(item instanceof GuRow.Holder, () -> item + " is no mortal Gu");
        return ((GuRow.Holder) item).getRow();
    }

    /** {@code stack} 的行声明；非凡蛊则测试失败。 */
    static GuRow row(ItemStack stack) { return row(stack.getItem()); }

    /** {@code item} 的下属形态，并断言它是 {@code type}。 */
    static <F extends SubForm> F formOf(Item item, Class<F> type) {
        SubForm form = row(item).getForm();
        assertTrue(type.isInstance(form), () -> item + " has the sub-form " + form + ", not a " + type.getSimpleName());
        return type.cast(form);
    }
    //endregion

    //region refined Gu [已炼化蛊]
    /** 饱食写满的已炼化物品；{@code item} 非凡蛊则测试失败，一次性蛊原样返回。 */
    static ItemStack refined(Item item) { return refined(item, FULL); }

    /** 存粮截到 {@code stock}、其余饱食字段写满的已炼化物品；{@code item} 非凡蛊则测试失败，一次性蛊原样返回。 */
    static ItemStack refined(Item item, int stock) {
        GuRow row = row(item);
        ItemStack stack = new ItemStack(item);
        ChannelFlow.completeRefine(stack);
        GuSatiety full = UpkeepEngine.get(stack);
        if (full != null && row.getRaise().eats() && stock < full.stock()) {
            stack.set(ModDataComponents.GU_SATIETY, new GuSatiety(stock, full.day(), full.usedToday(),
                    full.overdraftLeft(), full.hungryDays(), full.penaltyDay(), full.penaltyCut()));
        }
        return stack;
    }

    static ItemStack hold(ServerPlayer player, Item item) { return hold(player, item, FULL); }

    static ItemStack hold(ServerPlayer player, Item item, int stock) {
        return hold(player, InteractionHand.MAIN_HAND, item, stock);
    }

    static ItemStack hold(ServerPlayer player, InteractionHand hand, Item item) {
        return hold(player, hand, item, FULL);
    }

    static ItemStack hold(ServerPlayer player, InteractionHand hand, Item item, int stock) {
        ItemStack stack = refined(item, stock);
        player.setItemInHand(hand, stack);
        return stack;
    }

    static ItemStack inSlot(ServerPlayer player, int slot, Item item) { return inSlot(player, slot, item, FULL); }

    static ItemStack inSlot(ServerPlayer player, int slot, Item item, int stock) {
        ItemStack stack = refined(item, stock);
        player.getInventory().setItem(slot, stack);
        return stack;
    }

    /** 存有 {@code stones} 块元石[Primeval Stone]的已炼化一转元老蛊[Primeval Elder Gu]。 */
    static ItemStack elder(int stones) {
        ItemStack stack = refined(ModItems.PRIMEVAL_ELDER_GU_1.get());
        assertNotNull(Storage.of(stack), () -> stack + " is no stone vault").storeStones(stack, stones);
        return stack;
    }
    //endregion

    //region satiety [饱食度]
    /** 已炼化蛊的饱食度（缺组件按满值读）；未炼化或不记饱食度则测试失败。 */
    static GuSatiety satiety(ItemStack stack) {
        return assertNotNull(UpkeepEngine.get(stack), () -> stack + " keeps no satiety");
    }

    /** 该蛊养蛊方式的满饱食度（炼化完成时写入的值）。 */
    static GuSatiety full(ItemStack stack) {
        GuRow row = row(stack);
        return UpkeepEngine.ruleOf(row.getRaise()).full(row.getRank());
    }

    /** 饱食度条格数：按天计为天数，按用计为份数，每日限次为每日次数，不记饱食度为 0。 */
    static int cap(ItemStack stack) {
        GuRow row = row(stack);
        return row.getRaise().getSatietyCap(row.getRank());
    }

    /** 按 {@link #today} 算今天还能用的次数（不计透支）。 */
    static int usesLeft(ItemStack stack) {
        return UpkeepEngine.ruleOf(row(stack).getRaise()).getUsesLeftOn(satiety(stack), today());
    }

    /** 原样写入饱食度记录（如要设 {@code hungryDays} 或罚期）；不记饱食度的蛊则测试失败。返回 {@code stack}。 */
    static ItemStack setSatiety(ItemStack stack, GuSatiety satiety) {
        assertTrue(row(stack).getRaise().isTracked(), () -> stack + " keeps no satiety");
        stack.set(ModDataComponents.GU_SATIETY, satiety);
        return stack;
    }

    /** 改成存粮 {@code stock}、今日已用 {@code usedToday} 次（大于 0 即今天已开份）、透支剩 {@code overdraftLeft}，不在罚期。 */
    static ItemStack setSatiety(ItemStack stack, int stock, int usedToday, int overdraftLeft) {
        long day = usedToday > 0 ? today() : GuSatiety.NO_DAY;
        return setSatiety(stack, new GuSatiety(stock, day, usedToday, overdraftLeft, 0, GuSatiety.NO_DAY, 0));
    }

    /** 存粮：按天计为天数，按用计为份数；每日限次与不记饱食度的蛊为 0。 */
    static int hunger(ItemStack stack) {
        GuSatiety satiety = UpkeepEngine.get(stack);
        return satiety == null ? 0 : satiety.stock();
    }

    /** 今天开着份时已记的催动次数，没开份（含每日结算之后）为 0。 */
    static int used(ItemStack stack) {
        GuSatiety satiety = UpkeepEngine.get(stack);
        return satiety == null || satiety.day() == GuSatiety.NO_DAY ? 0 : satiety.usedToday();
    }

    /** 已用掉的透支次数：透支上限减剩余透支。 */
    static int owed(ItemStack stack) {
        GuSatiety satiety = UpkeepEngine.get(stack);
        return satiety == null ? 0 : row(stack).getRaise().getOverdraft() - satiety.overdraftLeft();
    }

    /**
     * 改成再催一次就出事：按天计存粮 0、只剩最后 1 次透支（下一次催动照常生效，随后饿死）；每日限次今天已开份、次数与透支
     * 都用尽，罚期从明天起、罚减等于透支上限（下一次被拒）；按用计存粮落在停用线（身上无粮即拒）。不记饱食度的蛊则测试
     * 失败。返回 {@code stack}。
     */
    static ItemStack spent(ItemStack stack) {
        GuRaise raise = row(stack).getRaise();
        long today = today();
        return switch (raise) {
            case DAILY_HIGH, DAILY_MID, DAILY_LOW ->
                    setSatiety(stack, new GuSatiety(0, GuSatiety.NO_DAY, 0, 1, 0, GuSatiety.NO_DAY, 0));
            case NO_NEED_DAILY -> setSatiety(stack, new GuSatiety(0, today, raise.getUsesPerDay(), 0, 0, today + 1L,
                    raise.getOverdraft()));
            case BY_USAGE -> setSatiety(stack,
                    new GuSatiety(raise.getStopShares(), GuSatiety.NO_DAY, 0, 0, 0, GuSatiety.NO_DAY, 0));
            case NO_NEED, SINGLE_USE -> throw new GameTestAssertException(stack + " keeps no satiety");
        };
    }

    /** 主世界实时的日序号；日钟没被拨动时与持有者的已结算日相同。 */
    static long today() {
        return ServerLifecycleHooks.getCurrentServer().overworld().getDayTime() / Ticks.DAY;
    }
    //endregion

    //region the cooldown and the day turn [冷却与每日结算]
    /** {@code type} 形态的冷却还剩的刻数（玩家附件），没记为 0。 */
    static int cooldownLeft(ServerPlayer player, GuType type) { return GuCooldowns.getLeft(player, type); }

    /** 同 {@link #cooldownLeft(ServerPlayer, GuType)}，取 {@code stack} 行的形态；非凡蛊则测试失败。 */
    static int cooldownLeft(ServerPlayer player, ItemStack stack) {
        return cooldownLeft(player, row(stack).getType());
    }

    /** 去掉 {@code type} 形态的冷却到期刻，并清掉该形态记冷却物品的原版冷却镜像。 */
    static void clearCooldown(ServerPlayer player, GuType type) {
        player.setData(ModAttachments.GU_COOLDOWN, GuCooldowns.get(player).without(type));
        for (Item item : GuRows.getCooldownItems(type)) player.getCooldowns().removeCooldown(item);
    }

    /**
     * 同 {@link #clearCooldown(ServerPlayer, GuType)}，取 {@code stack} 行的形态，另清这只物品自己的原版冷却（输入保
     * 护），下一次催动不再被冷却挡住；非凡蛊则测试失败。返回 {@code stack}。
     */
    static ItemStack clearCooldown(ServerPlayer player, ItemStack stack) {
        clearCooldown(player, row(stack).getType());
        player.getCooldowns().removeCooldown(stack.getItem());
        return stack;
    }

    /** 做一次在线每日结算，同 {@link #turnDay(ServerPlayer, boolean)} 取 {@code away} 为假。 */
    static void turnDay(ServerPlayer player) { turnDay(player, false); }

    /**
     * 经 {@code GuHeartbeat.tickUpkeep} 做一次每日结算：本命槽、随身背包、空窍存储格里记饱食度的蛊各自先扣、再喂、后判
     * 死，开着存储界面就刷新视图；{@code away} 为真即上线首拍的离线结算，死讯用「离开期间」文案。不动世界时间。
     */
    static void turnDay(ServerPlayer player, boolean away) {
        GuHeartbeat.tickUpkeep(player, 1L, away);
        if (player.containerMenu instanceof ApertureStorageView view) view.refresh();
    }
    //endregion

    //region the form and buffs [形态与增益]
    /** {@code stack} 的主动催动上下文（无参数）；非凡蛊则测试失败。 */
    static CastContext context(ServerPlayer player, ItemStack stack) {
        return CastFlow.createContext(player, stack, row(stack));
    }

    /** {@code gu} 声明的道痕效果戳；没声明则测试失败。 */
    static EffectStamp stamp(Item gu) {
        return assertNotNull(EffectStamp.of(gu), () -> gu + " declares no path effect");
    }

    /** {@code stack} 随身时的被动上下文；非凡蛊则测试失败。 */
    static PassiveContext passiveContext(ServerPlayer player, ItemStack stack) {
        GuRow row = row(stack);
        return new PassiveContext(player, stack, row.getRank(), row.getTags(), PassiveContext.Where.CARRIED);
    }

    /** 只问形态自己的门槛（不看真元、冷却与养蛊），放行为 {@code null}。 */
    static @Nullable Refusal checkForm(ServerPlayer player, ItemStack stack) {
        return row(stack).getForm().check(context(player, stack));
    }

    /** 同上，问一只新造的 {@code gu}。 */
    static @Nullable Refusal checkForm(ServerPlayer player, Item gu) { return checkForm(player, new ItemStack(gu)); }

    /** 只让形态生效：不付真元、不记次、不扣增幅、不记冷却。 */
    static void applyForm(ServerPlayer player, ItemStack stack) {
        row(stack).getForm().apply(context(player, stack));
    }

    /** 以 {@code gu} 的名义挂上档位 {@code amplifier}、时长 {@code ticks} 刻的限时增益真值（不经功倍）。 */
    static void grantBuff(ServerPlayer player, Item gu, Holder<MobEffect> effect, int amplifier, long ticks) {
        TimedEffects.grantBuff(context(player, new ItemStack(gu)), effect, amplifier, ticks);
    }
    //endregion

    //region the clicks [点击]
    static void click(GameTestHelper helper, ServerPlayer player, ItemStack stack) {
        stack.use(helper.getLevel(), player, InteractionHand.MAIN_HAND);
        if (player.isUsingItem()) stack.finishUsingItem(helper.getLevel(), player);
        player.stopUsingItem();
    }

    /** 补满真元、清掉冷却后同 {@link #click} 再点一次：连点只被饱食度挡下，不被真元或冷却挡下。 */
    static void clickAgain(GameTestHelper helper, ServerPlayer player, ItemStack stack) {
        ApertureEssenceService.refill(player);
        click(helper, player, clearCooldown(player, stack));
    }

    static void charge(GameTestHelper helper, ServerPlayer player, ItemStack gu) {
        gu.use(helper.getLevel(), player, InteractionHand.MAIN_HAND);
        assertTrue(player.isUsingItem(), "the click was refused");
        gu.finishUsingItem(helper.getLevel(), player);
        player.stopUsingItem();
    }

    /**
     * 主手按住 {@code stack} 起手（被拒即失败），再逐刻驱动 {@code onUseTick} 至多 {@code ticks} 刻或到停手为止，返回
     * 驱动的刻数；灌注与炼化每 2 刻推进一步，到点仍按着就不松手。
     */
    static int channel(GameTestHelper helper, ServerPlayer player, ItemStack stack, int ticks) {
        stack.use(helper.getLevel(), player, InteractionHand.MAIN_HAND);
        assertTrue(player.isUsingItem(), "the hold was refused");
        int start = player.getUseItemRemainingTicks();
        int elapsed = 0;
        while (elapsed < ticks && player.isUsingItem()) {
            stack.onUseTick(helper.getLevel(), player, start - elapsed);
            elapsed++;
        }
        return elapsed;
    }
    //endregion
}
