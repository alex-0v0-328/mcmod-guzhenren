package net.alex.guzhenren.gameplay.immortalaperture.storage;

import java.util.List;
import java.util.Objects;
import net.alex.guzhenren.core.StoneVault;
import net.alex.guzhenren.registry.item.ModItems;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.NotNull;

/**
 * 库藏页的存取：取一组到光标或进背包、取满背包、存光标物品、把背包里库藏已有的同类一键存入。
 * <ul>
 *   <li>⚠ 取物按条目流水号找（{@link BlissfulStorage#indexOf(long)}），快照过时、下标挪动都拿不错；条目已取空删掉就
 *       不取。取进背包前先算背包还放得下多少（{@code room}），只取这么多：创造模式背包满时 {@code Inventory#add} 会把数
 *       量吞成 0 并报成功。</li>
 *   <li>{@link #depositMatching} 只动背包主格（不含快捷栏），免得把手上的工具存进去；只存库藏里已有的「物品 + 组件」。
 *   </li>
 *   <li>元石栏（Alex 定）：{@link #vault} 在背包（含快捷栏、副手）里挑一只已炼化的元老蛊（{@link StoneVault}）：没装满
 *       的里容量最大的，都满了就挑容量最大的；{@link #fillVault} 从库藏取元石装满它（库藏不够就全装），{@link #emptyVault}
 *       把它的元石全倒回库藏。元石不进背包，不受背包空位限制。</li>
 * </ul>
 */

public final class StorageWork {

    private StorageWork() {}

    public static @NotNull String idOf(@NotNull ItemStack stack) {
        return BuiltInRegistries.ITEM.getKey(stack.getItem()).toString();
    }

    public static void take(@NotNull ServerPlayer player, @NotNull AbstractContainerMenu menu,
                            @NotNull BlissfulStorage storage, long serial, boolean all) {
        int at = storage.indexOf(serial);
        if (at < 0) return;

        ItemStack key = storage.entries().get(at).key().copy();
        if (!all && menu.getCarried().isEmpty()) {
            menu.setCarried(storage.extract(at, key.getMaxStackSize()));
            return;
        }
        int room = room(player.getInventory(), key);
        int wanted = all ? room : Math.min(room, key.getMaxStackSize());
        while (wanted > 0) {
            int next = indexOf(storage, key);
            if (next < 0) break;
            ItemStack stack = storage.extract(next, Math.min(wanted, key.getMaxStackSize()));
            wanted -= stack.getCount();
            player.getInventory().add(stack);
            if (!stack.isEmpty()) {
                storage.insert(stack);
                break;
            }
        }
    }

    public static void depositCarried(@NotNull AbstractContainerMenu menu, @NotNull BlissfulStorage storage) {
        if (storage.insert(menu.getCarried())) menu.setCarried(ItemStack.EMPTY);
    }

    public static int depositMatching(@NotNull ServerPlayer player, @NotNull BlissfulStorage storage) {
        Inventory inventory = player.getInventory();
        int moved = 0;
        for (int slot = Inventory.getSelectionSize(); slot < inventory.items.size(); slot++) {
            ItemStack stack = inventory.items.get(slot);
            if (stack.isEmpty() || indexOf(storage, stack) < 0) continue;
            int count = stack.getCount();
            if (storage.insert(stack)) {
                inventory.setItem(slot, ItemStack.EMPTY);
                moved += count;
            }
        }
        return moved;
    }

    private static int room(Inventory inventory, ItemStack key) {
        int room = 0;
        for (ItemStack slot : inventory.items) {
            if (slot.isEmpty()) {
                room += key.getMaxStackSize();
            } else if (ItemStack.isSameItemSameComponents(slot, key)) {
                room += Math.max(0, slot.getMaxStackSize() - slot.getCount());
            }
        }
        return room;
    }

    private static int indexOf(BlissfulStorage storage, ItemStack key) {
        List<BlissfulStorage.Entry> entries = storage.entries();
        for (int i = 0; i < entries.size(); i++) {
            if (ItemStack.isSameItemSameComponents(entries.get(i).key(), key)) return i;
        }
        return -1;
    }

    //region Stone vault [元老蛊]
    public static @NotNull ItemStack vault(@NotNull Player player) {
        ItemStack best = ItemStack.EMPTY;
        for (ItemStack stack : player.getInventory().items) best = better(best, stack);
        for (ItemStack stack : player.getInventory().offhand) best = better(best, stack);
        return best;
    }

    private static ItemStack better(ItemStack best, ItemStack stack) {
        StoneVault kind = stack.getCapability(StoneVault.CAPABILITY);
        if (kind == null || !kind.isVaultReady(stack)) return best;
        if (best.isEmpty()) return stack;
        StoneVault held = Objects.requireNonNull(best.getCapability(StoneVault.CAPABILITY));
        boolean heldFull = held.stored(best) >= held.capacity();
        boolean full = kind.stored(stack) >= kind.capacity();
        if (heldFull != full) return full ? best : stack;
        return kind.capacity() > held.capacity() ? stack : best;
    }

    public static int fillVault(@NotNull Player player, @NotNull BlissfulStorage storage) {
        ItemStack stack = vault(player);
        StoneVault kind = stack.getCapability(StoneVault.CAPABILITY);
        if (kind == null) return 0;
        long room = kind.capacity() - kind.stored(stack);
        int taken = storage.consume(StorageWork::isStone, (int) Math.min(room, Integer.MAX_VALUE));
        int kept = kind.storeStones(stack, taken);
        if (kept < taken) storage.insert(new ItemStack(ModItems.PRIMEVAL_STONE.get(), taken - kept));
        return kept;
    }

    public static int emptyVault(@NotNull Player player, @NotNull BlissfulStorage storage) {
        ItemStack stack = vault(player);
        StoneVault kind = stack.getCapability(StoneVault.CAPABILITY);
        if (kind == null) return 0;
        int drawn = kind.drawStones(stack, (int) Math.min(kind.stored(stack), Integer.MAX_VALUE));
        if (drawn > 0) storage.insert(new ItemStack(ModItems.PRIMEVAL_STONE.get(), drawn));
        return drawn;
    }

    public static boolean isStone(@NotNull ItemStack stack) { return stack.is(ModItems.PRIMEVAL_STONE.get()); }
    //endregion
}
