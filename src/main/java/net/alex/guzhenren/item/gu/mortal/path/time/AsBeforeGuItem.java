package net.alex.guzhenren.item.gu.mortal.path.time;

import net.alex.guzhenren.core.Ticks;
import net.alex.guzhenren.gameplay.aperture.ApertureData;
import net.alex.guzhenren.gameplay.aperture.storage.ApertureStorageService;
import net.alex.guzhenren.gameplay.rewind.PlayerRewindService;
import net.alex.guzhenren.gameplay.rewind.RewindClock;
import net.alex.guzhenren.item.gu.tending.GuHunger;
import net.alex.guzhenren.item.gu.GuProperties;
import net.alex.guzhenren.item.gu.tending.TendedGuItem;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;

/**
 * 如故系五转持续照顾型蛊[Tended Gu]的抽象基类：涵盖将玩家身体回溯一天的 {@link ManAsBeforeGuItem} 与将周围陆地/水域恢复
 * 为初始裸地形的 {@link TerrainAsBeforeGuItem}，封装共用的身体快照采样与拒绝提示。
 * <ul>
 *   <li>饱食[Hunger]固定为不吃食的 {@link GuHunger.DailyBar}（规格见 {@code ModItems}）：每天刷新次数，用完可透支，透支
 *       用满再催即强行催动[Forced Use]，不警告，生效后力竭死亡（Alex 定）。</li>
 *   <li>当玩家随身背包、空窍存储或本命槽中携带有已炼化的人如故[Man As Before Gu]时，{@link #remember} 随服务端心跳每隔
 *       {@link RewindClock#INTERVAL_TICKS} 记录一次玩家身体快照；山如故与江如故无需记录快照（世界种子本身即初始地形记
 *       忆）。</li>
 *   <li>⚠ 客户端不同步玩家身体回溯缓冲，因此子类与历史记录相关的催动门槛仅对 {@link ServerPlayer} 校验，客户端直接放
 *       行。</li>
 * </ul>
 */

public abstract class AsBeforeGuItem extends TendedGuItem {

    protected static final String FAILED_NO_RECORD = "guzhenren.item.failed.as_before_no_record";

    protected AsBeforeGuItem(GuProperties guProperties) {
        super(guProperties);
        if (!(hunger instanceof GuHunger.DailyBar)) {
            throw new IllegalArgumentException("as before gu needs a daily bar");
        }
    }

    //region the memory [记忆]
    public static void remember(ServerPlayer player) {
        long now = player.level().getGameTime();
        if (now % RewindClock.INTERVAL_TICKS >= Ticks.SECOND) return;

        if (isCarriedRefined(player, ManAsBeforeGuItem.class)) PlayerRewindService.record(player, now);
    }

    private static boolean isCarriedRefined(ServerPlayer player, Class<? extends AsBeforeGuItem> kind) {
        Inventory inventory = player.getInventory();
        for (int slot = 0; slot < inventory.getContainerSize(); slot++) {
            if (isRefinedOf(inventory.getItem(slot), kind)) return true;
        }
        for (int aperture = 0; aperture < ApertureData.MAX_APERTURES; aperture++) {
            if (isRefinedOf(ApertureStorageService.getVital(player, aperture), kind)) return true;
            for (ItemStack stack : ApertureStorageService.getView(player, aperture)) {
                if (isRefinedOf(stack, kind)) return true;
            }
        }
        return false;
    }

    private static boolean isRefinedOf(ItemStack stack, Class<? extends AsBeforeGuItem> kind) {
        return kind.isInstance(stack.getItem()) && ((AsBeforeGuItem) stack.getItem()).isRefined(stack);
    }
    //endregion
}
