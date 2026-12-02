package net.alex.guzhenren.item.gu.tending;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;

/**
 * 每秒心跳对已炼化持续照顾型蛊[Tended Gu]的维持遍历工具。
 * <ul>
 *   <li>遍历覆盖三类存储位置（随身背包经 {@link #tickCarried} 由 {@code Heartbeat.beat} 直调，各空窍存储格与本命槽经
 *       {@link #tickInContainer} 由 {@code ApertureStorageTick} 调用）：每只蛊先支付维持开销，跨日心跳（
 *       {@code days > 0}）再结算日切（天数条清过期当天次数，每日次数条清过罚期的透支并开新一天）并从背包补食。</li>
 *   <li>饱食[Hunger]条闲置不掉，没有哪只蛊会在养护中饿死（Alex 定），所以本类不移除物品栈。</li>
 * </ul>
 */

public final class GuUpkeep {

    private GuUpkeep() {}

    public static void tickCarried(ServerPlayer player, long days) {
        Inventory inventory = player.getInventory();
        for (int slot = 0; slot < inventory.getContainerSize(); slot++) {
            tickInContainer(player, inventory.getItem(slot), days);
        }
    }

    public static void tickInContainer(ServerPlayer player, ItemStack stack, long days) {
        if (!(stack.getItem() instanceof TendedGuItem gu) || !gu.isRefined(stack)) return;

        gu.payOwnUpkeep(player, stack);
        if (days <= 0L) return;

        gu.hunger.tickDay(player, stack, days);
        gu.feed(player, stack);
    }
}
