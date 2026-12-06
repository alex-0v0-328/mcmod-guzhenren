package net.alex.guzhenren.item.gu.tending;

import java.util.List;
import net.alex.guzhenren.gameplay.immortalaperture.BlissfulLands;
import net.alex.guzhenren.gameplay.immortalaperture.storage.BlissfulStorage;
import net.alex.guzhenren.item.gu.GuProperties;
import net.alex.guzhenren.item.gu.stack.GuSatiety;
import net.alex.guzhenren.item.gu.stack.SatietySpec;
import net.alex.guzhenren.registry.item.ModDataComponents;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

/**
 * 需照顾蛊[Tended Gu]从身上进食的唯一通道：1 件蛊粮（{@link GuProperties#eats}）即 1 份，吃下的份数经
 * {@link GuSatiety#feed} 记入饱食度。
 * <ul>
 *   <li>调用时机只有三个，由 {@link TendedGuItem} 决定：催动或灌注后饱食度想吃（{@link GuSatiety#wantsMeal}）时吃 1 份；
 *       道痕蚀刻类每步灌注前存粮不够灌时先吃到够灌 1 份；日切时补满。其余催动前不进食。</li>
 *   <li>先吃随身背包，仍有空缺且人在自己当主人的福地里时，再从该福地库藏（{@code BlissfulLands#storageHere}）取食；
 *       {@link #carriesFood} 只在服务端算上库藏。⚠ 库藏分支无自动化测试（GameTest 进不了福地维度），需实机验收。</li>
 *   <li>⚠ 创造模式照常记份但不消耗蛊粮；带容器的蛊粮（如瓶装）吃下后把空容器还进背包，背包满则掉在脚下。</li>
 * </ul>
 */

final class GuMeals {

    private GuMeals() {}

    /** 从身上吃至多 {@code wanted} 份（不超过此刻还吃得下的份数），返回吃下的份数；不吃食或未炼化的蛊为 0。 */
    static int eat(TendedGuItem gu, ServerPlayer player, ItemStack stack, int wanted) {
        GuSatiety satiety = TendedGuItem.getSatiety(stack);
        SatietySpec spec = gu.getGuProperties().getSatiety();
        if (satiety == null || !spec.eats()) return 0;

        int goal = Math.min(wanted, satiety.getRoom(spec));
        if (goal <= 0) return 0;

        int eaten = eatFromBag(gu, player, goal);
        BlissfulStorage storage = eaten < goal ? BlissfulLands.storageHere(player) : null;
        if (storage != null) eaten += eatFromStorage(gu, player, storage, goal - eaten);
        if (eaten > 0) stack.set(ModDataComponents.GU_SATIETY, satiety.feed(spec, eaten));
        return eaten;
    }

    static boolean carriesFood(TendedGuItem gu, Player player) {
        Inventory inventory = player.getInventory();
        for (int slot = 0; slot < inventory.getContainerSize(); slot++) {
            if (gu.getGuProperties().eats(inventory.getItem(slot))) return true;
        }
        BlissfulStorage storage = player instanceof ServerPlayer server ? BlissfulLands.storageHere(server) : null;
        return storage != null && !storage.first(food -> gu.getGuProperties().eats(food)).isEmpty();
    }

    private static int eatFromBag(TendedGuItem gu, ServerPlayer player, int goal) {
        int eaten = 0;
        Inventory inventory = player.getInventory();
        for (int slot = 0; slot < inventory.getContainerSize() && eaten < goal; slot++) {
            eaten += consume(gu, player, inventory.getItem(slot), goal - eaten);
        }
        return eaten;
    }

    private static int eatFromStorage(TendedGuItem gu, ServerPlayer player, BlissfulStorage storage, int goal) {
        int eaten = 0;
        while (eaten < goal) {
            int index = foodIndex(gu, storage);
            if (index < 0) return eaten;

            ItemStack food = storage.extract(index, Integer.MAX_VALUE);
            int ate = consume(gu, player, food, goal - eaten);
            if (!food.isEmpty()) storage.insert(food);
            if (ate <= 0) return eaten;
            eaten += ate;
        }
        return eaten;
    }

    private static int consume(TendedGuItem gu, ServerPlayer player, ItemStack food, int most) {
        int eaten = Math.min(food.getCount(), most);
        if (eaten <= 0 || !gu.getGuProperties().eats(food)) return 0;

        if (!player.getAbilities().instabuild) {
            giveBackContainers(player, food, eaten);
            food.shrink(eaten);
        }
        return eaten;
    }

    private static void giveBackContainers(ServerPlayer player, ItemStack food, int eaten) {
        if (!food.hasCraftingRemainingItem()) return;

        ItemStack empties = food.getCraftingRemainingItem().copyWithCount(eaten);
        if (!player.getInventory().add(empties)) player.drop(empties, false);
    }

    private static int foodIndex(TendedGuItem gu, BlissfulStorage storage) {
        List<BlissfulStorage.Entry> entries = storage.entries();
        for (int i = 0; i < entries.size(); i++) {
            if (gu.getGuProperties().eats(entries.get(i).key())) return i;
        }
        return -1;
    }
}
