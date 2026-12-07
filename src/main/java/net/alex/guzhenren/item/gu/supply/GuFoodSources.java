package net.alex.guzhenren.item.gu.supply;

import java.util.List;
import java.util.function.Function;
import java.util.function.Predicate;
import net.alex.guzhenren.gameplay.immortalaperture.BlissfulLands;
import net.alex.guzhenren.gameplay.immortalaperture.storage.BlissfulStorage;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

/**
 * 凡蛊[Mortal Gu]蛊粮来源的唯一顺序声明：{@link #ORDER} 先随身背包、再福地库藏，「有没有」（{@link #has}）与
 * 「取 N 件」（{@link #take}）都按它走，前一个来源取够就不再看后面的。
 * <ul>
 *   <li>加来源只加一个 {@link Source} 实现并排进 {@link #inOrder}；认粮由调用方传入（蛊的行声明，
 *       {@code GuRow#eats}）。</li>
 *   <li>福地库藏只在人在自己当主人的福地里时可取（{@link BlissfulLands#storageHere}），只在服务端算；吃多少取多少
 *       （每次至多一组）、照背包规则吃，吃不动即停。⚠ 不整组取出再放回：条目取空会被删，放回即换流水号，库藏页那一行
 *       会跳到末尾、按旧流水号的取物落空。</li>
 *   <li>⚠ 创造模式照常算吃下的件数但不消耗蛊粮（库藏有粮即算吃够，不动库藏）；带容器的蛊粮（如瓶装）吃下后把空容器还进
 *       背包，背包满则掉在脚下。</li>
 *   <li>{@link #inOrder} 可换掉库藏查找（返回 {@code null} 即此处不取），供 GameTest 在主世界验证顺序（GameTest 进不了
 *       福地维度）。</li>
 * </ul>
 */

public final class GuFoodSources {

    private GuFoodSources() {}

    public static final List<Source> ORDER = inOrder(BlissfulLands::storageHere);

    /** 一处蛊粮来源：有没有认得的粮，取至多若干件吃下并返回件数。 */
    public interface Source {

        boolean has(Player player, Predicate<ItemStack> isFood);

        int take(ServerPlayer player, Predicate<ItemStack> isFood, int most);
    }

    public static List<Source> inOrder(Function<ServerPlayer, BlissfulStorage> storageHere) {
        return List.of(new Bag(), new LandStorage(storageHere));
    }

    public static boolean has(List<Source> sources, Player player, Predicate<ItemStack> isFood) {
        for (Source source : sources) {
            if (source.has(player, isFood)) return true;
        }
        return false;
    }

    public static int take(List<Source> sources, ServerPlayer player, Predicate<ItemStack> isFood, int most) {
        int eaten = 0;
        for (Source source : sources) {
            if (eaten >= most) break;
            eaten += source.take(player, isFood, most - eaten);
        }
        return eaten;
    }

    private record Bag() implements Source {

        @Override
        public boolean has(Player player, Predicate<ItemStack> isFood) {
            Inventory inventory = player.getInventory();
            for (int slot = 0; slot < inventory.getContainerSize(); slot++) {
                if (isFood.test(inventory.getItem(slot))) return true;
            }
            return false;
        }

        @Override
        public int take(ServerPlayer player, Predicate<ItemStack> isFood, int most) {
            int eaten = 0;
            Inventory inventory = player.getInventory();
            for (int slot = 0; slot < inventory.getContainerSize() && eaten < most; slot++) {
                eaten += bite(player, inventory.getItem(slot), isFood, most - eaten);
            }
            return eaten;
        }
    }

    private record LandStorage(Function<ServerPlayer, BlissfulStorage> storageHere) implements Source {

        @Override
        public boolean has(Player player, Predicate<ItemStack> isFood) {
            BlissfulStorage storage = player instanceof ServerPlayer server ? storageHere.apply(server) : null;
            return storage != null && !storage.first(isFood).isEmpty();
        }

        @Override
        public int take(ServerPlayer player, Predicate<ItemStack> isFood, int most) {
            BlissfulStorage storage = storageHere.apply(player);
            if (storage == null) return 0;
            if (player.getAbilities().instabuild) return foodIndex(storage, isFood) < 0 ? 0 : most;

            int eaten = 0;
            while (eaten < most) {
                int index = foodIndex(storage, isFood);
                if (index < 0) return eaten;

                ItemStack food = storage.extract(index, most - eaten);
                int ate = bite(player, food, isFood, most - eaten);
                if (!food.isEmpty()) storage.insert(food);
                if (ate <= 0) return eaten;
                eaten += ate;
            }
            return eaten;
        }

        private static int foodIndex(BlissfulStorage storage, Predicate<ItemStack> isFood) {
            List<BlissfulStorage.Entry> entries = storage.entries();
            for (int i = 0; i < entries.size(); i++) {
                if (isFood.test(entries.get(i).key())) return i;
            }
            return -1;
        }
    }

    private static int bite(ServerPlayer player, ItemStack food, Predicate<ItemStack> isFood, int most) {
        int eaten = Math.min(food.getCount(), most);
        if (eaten <= 0 || !isFood.test(food)) return 0;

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
}
