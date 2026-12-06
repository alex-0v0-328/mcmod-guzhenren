package net.alex.guzhenren.vault;

import java.util.List;
import net.alex.guzhenren.gameplay.aperture.ApertureData;
import net.alex.guzhenren.gameplay.aperture.storage.ApertureStorageService;
import net.alex.guzhenren.item.gu.tending.GuUpkeep;
import net.alex.guzhenren.item.gu.tending.TendedGuItem;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.NotNull;

/**
 * 各窍本命蛊与空窍内存储蛊虫的每秒养护结算入口（由心跳传入距上次结算经过的天数，经 {@link ApertureStorageService} 读写
 * 并转交 {@link GuUpkeep#tickInContainer} 处理）。
 * <ul>
 *   <li>心跳先调 {@link #tickVitals}（本命槽，日切时优先进食）、再结算随身背包、最后调 {@link #tickStores}；绝大多数秒数
 *       传入的天数为 0，已炼化蛊虫仍会执行自身养护逻辑，跨日那一拍可能饿死蛊并把该格写回为空。</li>
 *   <li>存储列表遍历采用逐只实时读取并在发生变更后立即写回单个槽位的策略：部分蛊虫养护会直接读写同一存储（如
 *       天元宝莲[Heavenly Essence Treasure Lotus Gu]向存储中的元老蛊[Primeval Elder Gu]注入元石），若在遍历结束后整体写
 *       回会覆盖这些即时改动；本命槽仅在状态实际变化时写回。</li>
 *   <li>遍历存储蛊时只养护已炼化的蛊（{@code isRefinedTended}），野生蛊不吃食、不结算日切。</li>
 * </ul>
 */

public final class ApertureStorageTick {

    private ApertureStorageTick() {}

    public static void tickVitals(@NotNull ServerPlayer player, long days, boolean away) {
        for (int aperture = 0; aperture < ApertureData.MAX_APERTURES; aperture++) {
            if (!isRefinedTended(ApertureStorageService.getVital(player, aperture))) continue;

            ApertureStorageService.editVital(player, aperture, stack -> upkeep(player, stack, days, away));
        }
    }

    public static void tickStores(@NotNull ServerPlayer player, long days, boolean away) {
        for (int aperture = 0; aperture < ApertureData.MAX_APERTURES; aperture++) {
            tickStore(player, aperture, days, away);
        }
    }

    private static void tickStore(ServerPlayer player, int aperture, long days, boolean away) {
        for (int i = 0; ; i++) {
            List<ItemStack> stored = ApertureStorageService.getView(player, aperture);
            if (i >= stored.size()) return;

            if (!isRefinedTended(stored.get(i))) continue;

            ApertureStorageService.editSlot(player, aperture, i, stack -> upkeep(player, stack, days, away));
        }
    }

    private static boolean upkeep(ServerPlayer player, ItemStack stack, long days, boolean away) {
        GuUpkeep.tickInContainer(player, stack, days, away);
        return true;
    }

    private static boolean isRefinedTended(ItemStack stack) {
        return stack.getItem() instanceof TendedGuItem gu && gu.isRefined(stack);
    }
}
