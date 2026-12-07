package net.alex.guzhenren.item.gunext.form.restore.rewind;

import net.alex.guzhenren.core.Ticks;
import net.alex.guzhenren.gameplay.aperture.ApertureData;
import net.alex.guzhenren.gameplay.aperture.storage.ApertureStorageService;
import net.alex.guzhenren.gameplay.rewind.PlayerRewindService;
import net.alex.guzhenren.gameplay.rewind.RewindClock;
import net.alex.guzhenren.item.gunext.engine.cast.CastFlow;
import net.alex.guzhenren.item.gunext.row.GuRow;
import net.alex.guzhenren.item.gunext.tag.GuType;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.NotNull;

/**
 * 时间回溯（人如故[Man As Before Gu]）的身体快照采样，从旧框架 {@code AsBeforeGuItem.remember} 迁入：携带就绪的时间回溯
 * 形态蛊时，每 {@code RewindClock.INTERVAL_TICKS}（半个游戏日）记一份快照，环形保留最近 3 份。
 * <ul>
 *   <li>携带面为背包全部格子（含副手与盔甲格）、每个空窍的本命槽与存储格；认蛊只经 {@code GuRow.of} 与
 *       {@code GuType.TIME_REWIND}，就绪按 {@code CastFlow.isReady}（已炼化）。地形恢复不需快照（世界种子即初始地形）。
 *       </li>
 *   <li>⚠ {@link #remember} 是每秒入口：整合时在 {@code lifecycle.Heartbeat.beat} 原 {@code AsBeforeGuItem.remember} 的
 *       位置调（临时僵尸、寿元、念头与魂魄结算之后、致死判定之前，以原样保留濒死瞬间）；只在每个采样整点后的头 1 秒内
 *       采样，间隔与「未来快照」的处理归 {@code PlayerRewindService.record} 与 {@code RewindClock}。</li>
 * </ul>
 */

public final class RewindSnapshots {

    private RewindSnapshots() {}

    public static void remember(@NotNull ServerPlayer player) {
        long now = player.level().getGameTime();
        if (now % RewindClock.INTERVAL_TICKS >= Ticks.SECOND) return;

        if (isCarried(player)) PlayerRewindService.record(player, now);
    }

    private static boolean isCarried(ServerPlayer player) {
        Inventory inventory = player.getInventory();
        for (int slot = 0; slot < inventory.getContainerSize(); slot++) {
            if (isRewindGu(inventory.getItem(slot))) return true;
        }
        for (int aperture = 0; aperture < ApertureData.MAX_APERTURES; aperture++) {
            if (isRewindGu(ApertureStorageService.getVital(player, aperture))) return true;
            for (ItemStack stack : ApertureStorageService.getView(player, aperture)) {
                if (isRewindGu(stack)) return true;
            }
        }
        return false;
    }

    private static boolean isRewindGu(ItemStack stack) {
        GuRow row = GuRow.of(stack);
        return row != null && row.getType() == GuType.TIME_REWIND && CastFlow.isReady(stack);
    }
}
