package net.alex.guzhenren.item.gunext.engine.upkeep;

import java.util.List;
import net.alex.guzhenren.gameplay.immortalaperture.BlissfulLands;
import net.alex.guzhenren.gameplay.immortalaperture.storage.BlissfulStorage;
import net.alex.guzhenren.item.gunext.row.GuRow;
import net.alex.guzhenren.item.gunext.stack.GuSatiety;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

/**
 * 凡蛊[Mortal Gu]从身上进食的唯一通道：1 件蛊粮（行声明的食物标签，{@link GuRow#eats}）即 1 格，吃下的格数经
 * {@link UpkeepRule#feed} 记入饱食度。
 * <ul>
 *   <li>调用时机只有三个，由 {@link UpkeepEngine} 决定：催动或灌注后饱食度想吃（{@link UpkeepRule#wantsMeal}）时吃
 *       1 格；按用计每步灌注前存粮不够灌时先吃到够灌 1 格；日切时补满。其余催动前不进食。</li>
 *   <li>先吃随身背包，仍有空缺且人在自己当主人的福地里时，再从该福地库藏（{@code BlissfulLands#storageHere}）取食；
 *       {@link #carriesFood} 只在服务端算上库藏。⚠ 库藏分支无自动化测试（GameTest 进不了福地维度），需实机验收。</li>
 *   <li>⚠ 创造模式照常记格但不消耗蛊粮；带容器的蛊粮（如瓶装）吃下后把空容器还进背包，背包满则掉在脚下。</li>
 * </ul>
 */

final class GuMeals {

    private GuMeals() {}

    /** 从身上吃至多 {@code wanted} 格（不超过此刻还吃得下的格数），返回吃下的格数；不吃食或未炼化的蛊为 0。 */
    static int eat(GuRow row, ServerPlayer player, ItemStack stack, int wanted) {
        GuSatiety satiety = UpkeepEngine.get(stack);
        if (satiety == null || !row.getRaise().eats()) return 0;

        UpkeepRule rule = UpkeepEngine.ruleOf(row.getRaise());
        int goal = Math.min(wanted, rule.getRoom(satiety, row.getRank()));
        if (goal <= 0) return 0;

        int eaten = eatFromBag(row, player, goal);
        BlissfulStorage storage = eaten < goal ? BlissfulLands.storageHere(player) : null;
        if (storage != null) eaten += eatFromStorage(row, player, storage, goal - eaten);
        if (eaten > 0) UpkeepEngine.set(stack, rule.feed(satiety, row.getRank(), eaten));
        return eaten;
    }

    static boolean carriesFood(GuRow row, Player player) {
        Inventory inventory = player.getInventory();
        for (int slot = 0; slot < inventory.getContainerSize(); slot++) {
            if (row.eats(inventory.getItem(slot))) return true;
        }
        BlissfulStorage storage = player instanceof ServerPlayer server ? BlissfulLands.storageHere(server) : null;
        return storage != null && !storage.first(row::eats).isEmpty();
    }

    private static int eatFromBag(GuRow row, ServerPlayer player, int goal) {
        int eaten = 0;
        Inventory inventory = player.getInventory();
        for (int slot = 0; slot < inventory.getContainerSize() && eaten < goal; slot++) {
            eaten += consume(row, player, inventory.getItem(slot), goal - eaten);
        }
        return eaten;
    }

    private static int eatFromStorage(GuRow row, ServerPlayer player, BlissfulStorage storage, int goal) {
        int eaten = 0;
        while (eaten < goal) {
            int index = foodIndex(row, storage);
            if (index < 0) return eaten;

            ItemStack food = storage.extract(index, Integer.MAX_VALUE);
            int ate = consume(row, player, food, goal - eaten);
            if (!food.isEmpty()) storage.insert(food);
            if (ate <= 0) return eaten;
            eaten += ate;
        }
        return eaten;
    }

    private static int consume(GuRow row, ServerPlayer player, ItemStack food, int most) {
        int eaten = Math.min(food.getCount(), most);
        if (eaten <= 0 || !row.eats(food)) return 0;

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

    private static int foodIndex(GuRow row, BlissfulStorage storage) {
        List<BlissfulStorage.Entry> entries = storage.entries();
        for (int i = 0; i < entries.size(); i++) {
            if (row.eats(entries.get(i).key())) return i;
        }
        return -1;
    }
}
