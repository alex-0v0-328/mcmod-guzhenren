package net.alex.guzhenren.core;

import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.NotNull;

/**
 * 拦截丢弃事件并安全收回物品的工具类，保证剩余物品绝不触发二次掉落循环。
 * <ul>
 *   <li>{@link #putBack} 尝试将丢出实体的物品塞回玩家背包并返回未能放入的剩余堆叠（不修改原掉落物实体），供会将剩余物品
 *       另行存储的调用方无条件取消丢弃事件。</li>
 *   <li>⚠ 严禁在 {@code ItemTossEvent} 中调用原版 {@code Inventory#placeItemBackInInventory}：该方法在背包已满时会将放
 *       不下的部分重新丢出并再次触发 {@code ItemTossEvent}，导致关闭界面归还光标物品或合成格物品时陷入无限递归直至服务
 *       端崩溃。</li>
 * </ul>
 */

public final class TossedItems {

    private TossedItems() {}

    public static @NotNull ItemStack putBack(@NotNull Player player, @NotNull ItemEntity tossed) {
        ItemStack rest = tossed.getItem().copy();
        player.getInventory().add(rest);
        return rest;
    }
}
