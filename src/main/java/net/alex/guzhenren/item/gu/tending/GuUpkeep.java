package net.alex.guzhenren.item.gu.tending;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;

/**
 * 每秒心跳对已炼化需照顾蛊[Tended Gu]的维持遍历工具。
 * <ul>
 *   <li>会饥饿的作用域只有三处：随身背包经 {@link #tickCarried}，各本命槽与空窍存储格经 {@code ApertureStorageTick} 的
 *       {@link #tickInContainer}，都由 {@code Heartbeat.tickGu} 调用；箱子与福地库藏里的蛊不饿。心跳先结算本命槽，再
 *       随身，最后存储格，故日切时本命蛊优先进食。</li>
 *   <li>每只蛊每秒先付维持开销；跨日的那一拍（{@code days > 0}）再按 {@code TendedGuItem.turnDay} 结算一天：无论跨了几天
 *       （长离线、{@code /time add}）都只结算 1 天。其余各拍只把没赶上日切的每日刷新类写回满值
 *       （{@code TendedGuItem.refreshStale}）。</li>
 *   <li>⚠ 日切可能饿死蛊并移除物品栈；{@code away} 为真时（上线后的第一拍）死讯用「离开期间」文案。</li>
 * </ul>
 */

public final class GuUpkeep {

    private GuUpkeep() {}

    public static void tickCarried(ServerPlayer player, long days, boolean away) {
        Inventory inventory = player.getInventory();
        for (int slot = 0; slot < inventory.getContainerSize(); slot++) {
            tickInContainer(player, inventory.getItem(slot), days, away);
        }
    }

    public static void tickInContainer(ServerPlayer player, ItemStack stack, long days, boolean away) {
        if (!(stack.getItem() instanceof TendedGuItem gu) || !gu.isRefined(stack)) return;

        gu.payOwnUpkeep(player, stack);
        if (stack.isEmpty()) return;

        if (days > 0L) {
            gu.turnDay(player, stack, away);
        } else {
            gu.refreshStale(player, stack);
        }
    }
}
