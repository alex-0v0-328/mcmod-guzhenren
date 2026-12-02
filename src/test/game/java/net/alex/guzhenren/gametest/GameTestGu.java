package net.alex.guzhenren.gametest;

import java.util.Collections;
import net.alex.guzhenren.core.Ticks;
import net.alex.guzhenren.gameplay.aperture.ApertureEssenceService;
import net.alex.guzhenren.gameplay.aperture.ApertureService;
import net.alex.guzhenren.gameplay.aperture.Rank;
import net.alex.guzhenren.item.gu.mortal.path.space.PrimevalElderGuItem;
import net.alex.guzhenren.item.gu.stack.GuDailyUses;
import net.alex.guzhenren.item.gu.stack.GuRation;
import net.alex.guzhenren.item.gu.stack.RefinedGuState;
import net.alex.guzhenren.item.gu.tending.GuHunger;
import net.alex.guzhenren.item.gu.tending.TendedGuItem;
import net.alex.guzhenren.registry.item.ModDataComponents;
import net.alex.guzhenren.registry.item.ModItems;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.server.ServerLifecycleHooks;
import static net.alex.guzhenren.gametest.UnitAsserts.assertTrue;

/**
 * GameTest 共用的蛊夹具：真元[Essence]满的已开窍空窍[Aperture]、设定饱食[Hunger]的已炼化蛊、仿按住右键跑完整次催动的主
 * 手点击。{@link #click} 容忍被拒，也能驱动瞬发与被拒的蛊；{@link #charge} 为严格版，用于须开始蓄力的蛊，被拒即失败。
 * 天数条蛊（{@code GuHunger.DayBar}）的饱食即天数，存 {@code GU_RATION}，{@link #refined} 截到天数上限；道痕蚀刻类的饱食
 * 同样截到满条；每日次数条蛊（{@code GuHunger.DailyBar}）的饱食即今日剩余次数，存
 * {@code GU_DAILY_USES}。
 * {@link #used} 读今天已记次数，{@link #spent} 造出今日次数或天数与透支都用尽、再催即力竭的蛊。
 */

final class GameTestGu {

    private GameTestGu() {}

    /** 以资质[Aptitude] 80 开窍[Awakening]到 {@code rank}，并充满真元[Essence]。 */
    static ServerPlayer awakened(ServerPlayer player, Rank rank) {
        ApertureService.awaken(player, 80);
        ApertureService.setRank(player, rank);
        ApertureEssenceService.refill(player);
        return player;
    }

    /** 饱食[Hunger]为 {@code hunger} 的已炼化物品；{@code item} 非持续照顾型蛊[Tended Gu]则测试失败。 */
    static ItemStack refined(Item item, int hunger) {
        assertTrue(item instanceof TendedGuItem, item + " is no tended Gu");
        TendedGuItem gu = (TendedGuItem) item;
        ItemStack stack = new ItemStack(item);
        if (gu.getHunger() instanceof GuHunger.DailyBar bar) {
            stack.set(ModDataComponents.REFINED_GU_STATE, new RefinedGuState(true, gu.getRefineCost(), 0, 0));
            long today = today();
            stack.set(ModDataComponents.GU_DAILY_USES,
                    GuDailyUses.NONE.opened(today, bar.perDay()).withLeft(Math.min(hunger, bar.perDay())));
            return stack;
        }
        if (gu.getHunger() instanceof GuHunger.DayBar bar) {
            stack.set(ModDataComponents.REFINED_GU_STATE, new RefinedGuState(true, gu.getRefineCost(), 0, 0));
            if (hunger > 0) stack.set(ModDataComponents.GU_RATION, GuRation.NONE.withDays(Math.min(hunger, bar.max())));
            return stack;
        }
        int points = gu.getHunger() instanceof GuHunger.HungerBar bar ? Math.min(hunger, bar.max()) : hunger;
        stack.set(ModDataComponents.REFINED_GU_STATE, new RefinedGuState(true, gu.getRefineCost(), 0, points));
        return stack;
    }

    /** 天数条蛊今天已记的催动次数。 */
    static int used(ItemStack stack) {
        GuRation ration = stack.getOrDefault(ModDataComponents.GU_RATION, GuRation.NONE);
        int perDay = ((TendedGuItem) stack.getItem()).getGuProperties().getUsesPerDay();
        return ration.openDay() == GuRation.NO_DAY ? 0 : perDay - ration.usesLeft();
    }

    static int owed(ItemStack stack) {
        return stack.getOrDefault(ModDataComponents.GU_RATION, GuRation.NONE).overdraft();
    }

    /** 把天数条蛊改成天数 0、透支已满，每日次数条蛊改成今日用尽、透支已满：再催即力竭。 */
    static ItemStack spent(ItemStack stack) {
        TendedGuItem gu = (TendedGuItem) stack.getItem();
        int maxOverdraft = gu.getGuProperties().getMaxOverdraft();
        if (gu.getHunger() instanceof GuHunger.DailyBar bar) {
            long today = today();
            stack.set(ModDataComponents.GU_DAILY_USES,
                    new GuDailyUses(today, bar.perDay(), 0, Collections.nCopies(maxOverdraft, today)));
            return stack;
        }
        stack.set(ModDataComponents.GU_RATION, GuRation.NONE.withOverdraft(maxOverdraft));
        return stack;
    }

    /** 主世界今天的日序号，同饱食日钟。 */
    static long today() {
        return ServerLifecycleHooks.getCurrentServer().overworld().getDayTime() / Ticks.DAY;
    }

    static ItemStack hold(ServerPlayer player, Item item, int hunger) {
        return hold(player, InteractionHand.MAIN_HAND, item, hunger);
    }

    static ItemStack hold(ServerPlayer player, InteractionHand hand, Item item, int hunger) {
        ItemStack stack = refined(item, hunger);
        player.setItemInHand(hand, stack);
        return stack;
    }

    static ItemStack inSlot(ServerPlayer player, int slot, Item item, int hunger) {
        ItemStack stack = refined(item, hunger);
        player.getInventory().setItem(slot, stack);
        return stack;
    }

    /** 存有 {@code stones} 块元石[Primeval Stone]的已炼化元老蛊[Primeval Elder Gu]。 */
    static ItemStack elder(int stones) {
        ItemStack stack = refined(ModItems.PRIMEVAL_ELDER_GU_1.get(), 0);
        ((PrimevalElderGuItem) stack.getItem()).storeStones(stack, stones);
        return stack;
    }

    /** 饱食[Hunger]存值：天数条为天数，其余为点数。 */
    static int hunger(ItemStack stack) {
        if (stack.getItem() instanceof TendedGuItem gu && gu.getHunger() instanceof GuHunger.DayBar bar) {
            return bar.getDays(stack);
        }
        return TendedGuItem.getState(stack).hunger();
    }

    static void click(GameTestHelper helper, ServerPlayer player, ItemStack stack) {
        stack.use(helper.getLevel(), player, InteractionHand.MAIN_HAND);
        if (player.isUsingItem()) stack.finishUsingItem(helper.getLevel(), player);
        player.stopUsingItem();
    }

    static void charge(GameTestHelper helper, ServerPlayer player, ItemStack gu) {
        gu.use(helper.getLevel(), player, InteractionHand.MAIN_HAND);
        assertTrue(player.isUsingItem(), "the click was refused");
        gu.finishUsingItem(helper.getLevel(), player);
        player.stopUsingItem();
    }
}
