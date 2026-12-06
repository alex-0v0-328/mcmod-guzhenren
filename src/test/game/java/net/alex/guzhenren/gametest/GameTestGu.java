package net.alex.guzhenren.gametest;

import net.alex.guzhenren.core.Ticks;
import net.alex.guzhenren.gameplay.aperture.ApertureEssenceService;
import net.alex.guzhenren.gameplay.aperture.ApertureService;
import net.alex.guzhenren.gameplay.aperture.Rank;
import net.alex.guzhenren.item.gu.MortalGuItem;
import net.alex.guzhenren.item.gu.mortal.path.space.PrimevalElderGuItem;
import net.alex.guzhenren.item.gu.stack.GuSatiety;
import net.alex.guzhenren.item.gu.stack.RefinedGuState;
import net.alex.guzhenren.item.gu.stack.SatietySpec;
import net.alex.guzhenren.item.gu.tending.TendedGuItem;
import net.alex.guzhenren.lifecycle.Heartbeat;
import net.alex.guzhenren.registry.item.ModDataComponents;
import net.alex.guzhenren.registry.item.ModItems;
import net.alex.guzhenren.vault.ApertureStorageView;
import net.minecraft.gametest.framework.GameTestAssertException;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.server.ServerLifecycleHooks;
import static net.alex.guzhenren.gametest.UnitAsserts.assertNotNull;
import static net.alex.guzhenren.gametest.UnitAsserts.assertTrue;

/**
 * GameTest 共用的蛊夹具：真元[Essence]满的已开窍空窍[Aperture]、写好蛊虫饱食度（{@code GU_SATIETY}）的已炼化蛊、仿按住
 * 右键跑完整次催动的主手点击与逐刻灌注，以及冷却与日切的手动推进。
 * <ul>
 *   <li>{@link #refined} 只写炼化状态与饱食度，不写冷却：单参版饱食写满（存粮满、透支满、今日未开份）；带 {@code stock}
 *       版存粮截到上限、透支满。存粮在天数类即天数、道痕蚀刻类即份数，每日刷新类上限 1 份；不记饱食度的蛊（元老蛊、天元
 *       宝莲、九叶生机草）只有炼化状态。{@link #hold}、{@link #inSlot} 同此，省掉 {@code stock} 即写满。</li>
 *   <li>{@link #setSatiety} 按存粮、今日已用次数（大于 0 即今天已开份）与剩余透支改写；{@link #satiety} 读回完整记录，
 *       {@link #hunger}、{@link #used}、{@link #owed} 分别读存粮、今日已用次数与已用透支次数。</li>
 *   <li>{@link #spent} 造出再催一次就出事的蛊：天数类只剩最后 1 次透支（当次生效后饿死），每日刷新类今日次数与透支都
 *       用尽（被拒「力竭今日需要恢复」），道痕蚀刻类存粮落在停灌线（身上无粮即拒）。</li>
 *   <li>{@link #click} 容忍被拒，也能驱动瞬发与被拒的蛊；{@link #clickAgain} 先补满真元、清掉冷却再点，按次推进饱食度
 *       记账；{@link #charge} 为严格版，用于须开始蓄力的蛊，被拒即失败；{@link #channel} 起手后逐刻驱动灌注或炼化。</li>
 *   <li>{@link #turnDay} 直调生产的 {@code Heartbeat.tickGu}，按心跳顺序（本命槽、随身、空窍存储格）结算一次日切，不动
 *       世界时间；{@link #clearCooldown} 同时清掉冷却到期刻 {@code COOLDOWN_UNTIL} 与原版冷却镜像。</li>
 *   <li>⚠ {@link #today} 取主世界实时日序号（{@code dayTime / Ticks.DAY}），生产记账用的是持有者日钟已结算到的那一
 *       天（{@code BodyService.getSettledDay}）；两者只在日钟锚定后又改了 {@code dayTime} 时分叉，那样的用例自己写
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

    //region refined Gu [已炼化蛊]
    /** 饱食写满的已炼化物品；{@code item} 非需照顾蛊[Tended Gu]则测试失败。 */
    static ItemStack refined(Item item) { return refined(item, FULL); }

    /** 存粮 {@code stock}（截到上限）、透支满、今日未开份的已炼化物品；{@code item} 非需照顾蛊则测试失败。 */
    static ItemStack refined(Item item, int stock) {
        assertTrue(item instanceof TendedGuItem, item + " is no tended Gu");
        TendedGuItem gu = (TendedGuItem) item;
        ItemStack stack = new ItemStack(item);
        stack.set(ModDataComponents.REFINED_GU_STATE, new RefinedGuState(true, gu.getRefineCost(), 0));
        SatietySpec spec = gu.getGuProperties().getSatiety();
        if (spec.isTracked()) {
            stack.set(ModDataComponents.GU_SATIETY,
                    new GuSatiety(Math.min(stock, spec.cap()), GuSatiety.NO_DAY, 0, spec.overdraft(), 0));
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

    /** 存有 {@code stones} 块元石[Primeval Stone]的已炼化元老蛊[Primeval Elder Gu]。 */
    static ItemStack elder(int stones) {
        ItemStack stack = refined(ModItems.PRIMEVAL_ELDER_GU_1.get());
        ((PrimevalElderGuItem) stack.getItem()).storeStones(stack, stones);
        return stack;
    }
    //endregion

    //region satiety [饱食度]
    /** {@code stack} 的饱食度规格；非凡蛊[Mortal Gu]则测试失败。 */
    static SatietySpec spec(ItemStack stack) {
        assertTrue(stack.getItem() instanceof MortalGuItem, () -> stack + " is no mortal Gu");
        return ((MortalGuItem) stack.getItem()).getGuProperties().getSatiety();
    }

    /** 已炼化蛊的饱食度（缺组件按满值读）；未炼化或不记饱食度则测试失败。 */
    static GuSatiety satiety(ItemStack stack) {
        return assertNotNull(TendedGuItem.getSatiety(stack), () -> stack + " keeps no satiety");
    }

    /** 原样写入饱食度记录（如要设 {@code hungryDays}）；不记饱食度的蛊则测试失败。返回 {@code stack}。 */
    static ItemStack setSatiety(ItemStack stack, GuSatiety satiety) {
        assertTrue(spec(stack).isTracked(), () -> stack + " keeps no satiety");
        stack.set(ModDataComponents.GU_SATIETY, satiety);
        return stack;
    }

    /** 改成存粮 {@code stock}、今日已用 {@code usedToday} 次（大于 0 即今天已开份）、透支剩 {@code overdraftLeft}。 */
    static ItemStack setSatiety(ItemStack stack, int stock, int usedToday, int overdraftLeft) {
        long day = usedToday > 0 ? today() : GuSatiety.NO_DAY;
        return setSatiety(stack, new GuSatiety(stock, day, usedToday, overdraftLeft, 0));
    }

    /** 存粮：天数类为天数，道痕蚀刻类为份数，每日刷新类为今天还没开的份；不记饱食度的蛊为 0。 */
    static int hunger(ItemStack stack) {
        GuSatiety satiety = TendedGuItem.getSatiety(stack);
        return satiety == null ? 0 : satiety.stock();
    }

    /** 今天开着份时已记的催动次数，没开份（含日切之后）为 0。 */
    static int used(ItemStack stack) {
        GuSatiety satiety = TendedGuItem.getSatiety(stack);
        return satiety == null || satiety.day() == GuSatiety.NO_DAY ? 0 : satiety.usedToday();
    }

    /** 已用掉的透支次数：透支上限减剩余透支。 */
    static int owed(ItemStack stack) {
        GuSatiety satiety = TendedGuItem.getSatiety(stack);
        return satiety == null ? 0 : spec(stack).overdraft() - satiety.overdraftLeft();
    }

    /**
     * 改成再催一次就出事：天数类存粮 0、只剩最后 1 次透支（下一次催动照常生效，随后饿死）；每日刷新类今天已开份且次数
     * 与透支都用尽（下一次被拒）；道痕蚀刻类存粮落在停灌线（身上无粮即拒）。不记饱食度的蛊则测试失败。返回
     * {@code stack}。
     */
    static ItemStack spent(ItemStack stack) {
        SatietySpec spec = spec(stack);
        return switch (spec.kind()) {
            case DAYS -> setSatiety(stack, new GuSatiety(0, GuSatiety.NO_DAY, 0, 1, 0));
            case DAILY -> setSatiety(stack, new GuSatiety(0, today(), spec.usesPerShare(), 0, 0));
            case CARVING -> setSatiety(stack, new GuSatiety(spec.stopAt(), GuSatiety.NO_DAY, 0, 0, 0));
            case NONE -> throw new GameTestAssertException(stack + " keeps no satiety");
        };
    }

    /** 主世界实时的日序号；日钟没被拨动时与持有者的已结算日相同。 */
    static long today() {
        return ServerLifecycleHooks.getCurrentServer().overworld().getDayTime() / Ticks.DAY;
    }
    //endregion

    //region the cooldown and the day turn [冷却与日切]
    /** 物品冷却还剩的刻数：按 {@code COOLDOWN_UNTIL} 比主世界游戏刻，没写为 0。 */
    static int cooldownLeft(ServerPlayer player, ItemStack stack) {
        Long until = stack.get(ModDataComponents.COOLDOWN_UNTIL);
        return until == null ? 0 : (int) Math.max(0L, until - player.server.overworld().getGameTime());
    }

    /** 清掉冷却到期刻与原版冷却镜像，下一次催动不再被冷却挡住。返回 {@code stack}。 */
    static ItemStack clearCooldown(ServerPlayer player, ItemStack stack) {
        stack.remove(ModDataComponents.COOLDOWN_UNTIL);
        player.getCooldowns().removeCooldown(stack.getItem());
        return stack;
    }

    /** 结算一次在线日切，同 {@link #turnDay(ServerPlayer, boolean)} 取 {@code away} 为假。 */
    static void turnDay(ServerPlayer player) { turnDay(player, false); }

    /**
     * 经 {@code Heartbeat.tickGu} 结算一次日切：本命槽、随身背包、空窍存储格里的已炼化蛊各自先扣、再喂、后判死（同拍也
     * 付一次每秒维持），开着存储界面就刷新视图；{@code away} 为真即上线首拍的离线结算，死讯用「离开期间」文案。不动世界
     * 时间。
     */
    static void turnDay(ServerPlayer player, boolean away) {
        Heartbeat.tickGu(player, 1L, away);
        if (player.containerMenu instanceof ApertureStorageView view) view.refresh();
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
