package net.alex.guzhenren.item.gu.killingmove;

import java.util.ArrayList;
import java.util.List;
import net.alex.guzhenren.core.ActionBar;
import net.alex.guzhenren.gameplay.aperture.ApertureData;
import net.alex.guzhenren.gameplay.aperture.storage.ApertureStorageService;
import net.alex.guzhenren.gameplay.data.PlayerData;
import net.alex.guzhenren.gameplay.mind.KillingMoveData;
import net.alex.guzhenren.item.gu.MortalGuItem;
import net.alex.guzhenren.item.gu.tending.TendedGuItem;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/**
 * 杀招[Killing Move]的服务端领域服务：习得、检索、开关与倍数查询，辅助蛊虫查找逻辑共用，故集中在本类；月刃蛊的原地催动与
 * 瞄准归 {@code MoonBladeDrive}，本类不依赖月刃包。
 * <ul>
 *   <li>{@link #learn} 把杀招 ID 写入 {@code KillingMoveData}（已学会时返回 {@code false}）；当前开启但已遗忘的杀招在
 *       {@link #getActive} 中视为 {@code null}。</li>
 *   <li>网络包只传杀招 ID 而不传槽位，辅助蛊虫由服务端检索；空窍存储中的辅助蛊虫经 {@code ApertureStorageService.editSlot}
 *       在副本上扣饱食度后写回；客户端读不到服务端空窍存储，存储辅助蛊虫的可用性由 {@link KillingMoveEvents} 调
 *       {@link #refreshStoreBacked} 同步至 {@code KillingMoveData}，{@link #listUsable} 据此连同随身辅助蛊虫一并列出。</li>
 *   <li>{@link #toggle} 切换开关：开启经 {@code TendedGuItem.takeUse} 让辅助蛊虫记 1 次饱食度（不耗真元，每日刷新类力竭则开启
 *       失败并提示力竭，可能随后饿死但杀招照常开启），关闭只清开关；{@code KillingMoveData.active} 仅同步、不存档，重登与死亡
 *       时关闭，且双端同读，客户端真元门槛因此与服务端一致。</li>
 *   <li>开启期间没有独立的催动或扣费流程：核心蛊虫（{@link KillingMove#isCore}，主手蛊的标签位与；副手催动不吃倍数）照常催动，
 *       {@code GuCast} 向本类取 {@link #getValueFactor} 与 {@link #getEssenceFactor}，再与功倍的倍数连乘；被拒的催动
 *       不扣真元也不记饱食度，非核心蛊虫恒得 1。</li>
 * </ul>
 */

public final class KillingMoveService {

    private static final String MISSING_SUPPORT = "guzhenren.killing_move.missing_support";
    private static final String STARTED = "guzhenren.killing_move.started";
    private static final String STOPPED = "guzhenren.killing_move.stopped";
    private static final int NO_SLOT = -1;

    private record Support(TendedGuItem gu, ItemStack stack, @Nullable StoreSlot stored) {}

    private record StoreSlot(int aperture, int index) {}

    private KillingMoveService() {}

    //region learned [习得]
    public static boolean knows(@NotNull Player player, @NotNull KillingMove move) {
        return PlayerData.get(player).getKillingMoves().knows(move.getId());
    }

    public static boolean knowsAnyCore(@NotNull Player player, @NotNull MortalGuItem gu) {
        for (KillingMove move : KillingMove.values()) {
            if (move.isCore(gu) && knows(player, move)) return true;
        }
        return false;
    }

    public static boolean learn(@NotNull ServerPlayer player, @NotNull KillingMove move) {
        PlayerData data = PlayerData.get(player);
        return data.setKillingMoves(data.getKillingMoves().withLearned(move.getId()));
    }

    public static @NotNull List<KillingMove> listUsable(@NotNull Player player, @NotNull MortalGuItem gu) {
        KillingMoveData data = PlayerData.get(player).getKillingMoves();
        List<KillingMove> usable = new ArrayList<>();
        for (KillingMove move : KillingMove.values()) {
            if (!move.isCore(gu) || !data.knows(move.getId())) continue;
            if (findCarried(player, move) != NO_SLOT || data.isStoreBacked(move.getId())) usable.add(move);
        }
        return usable;
    }

    public static void refreshStoreBacked(@NotNull ServerPlayer player) {
        PlayerData data = PlayerData.get(player);
        KillingMoveData moves = data.getKillingMoves();
        List<String> backed = new ArrayList<>();
        for (KillingMove move : KillingMove.values()) {
            if (moves.knows(move.getId()) && findStored(player, move) != null) backed.add(move.getId());
        }
        if (!backed.equals(moves.storeBacked())) data.setKillingMoves(moves.withStoreBacked(backed));
    }
    //endregion

    //region the switch [开关]
    public static @Nullable KillingMove getActive(@NotNull Player player) {
        KillingMoveData data = PlayerData.get(player).getKillingMoves();
        if (data.active().equals(KillingMoveData.NONE)) return null;

        KillingMove move = KillingMove.byId(data.active());
        return move != null && data.knows(move.getId()) ? move : null;
    }

    public static boolean isActive(@NotNull Player player, @NotNull KillingMove move) {
        return PlayerData.get(player).getKillingMoves().isActive(move.getId());
    }

    public static void toggle(@NotNull ServerPlayer player, @NotNull KillingMove move) {
        if (isActive(player, move)) {
            setActive(player, KillingMoveData.NONE);
            ActionBar.inform(player, STOPPED, Component.translatable(move.getTranslationKey()));
            return;
        }
        Support support = findSupport(player, move);
        if (support == null) {
            ActionBar.refuse(player, MISSING_SUPPORT, move.getSupport().asItem().getDescription());
            return;
        }
        StoreSlot stored = support.stored();
        boolean taken = stored == null
                ? support.gu().takeUse(player, support.stack())
                : Boolean.TRUE.equals(ApertureStorageService.editSlot(player, stored.aperture(), stored.index(),
                        stack -> support.gu().takeUse(player, stack)));
        if (!taken) {
            ActionBar.refuse(player, TendedGuItem.FAILED_EXHAUSTED, support.stack().getHoverName());
            return;
        }
        setActive(player, move.getId());
        ActionBar.inform(player, STARTED, Component.translatable(move.getTranslationKey()));
    }

    private static void setActive(ServerPlayer player, String id) {
        PlayerData data = PlayerData.get(player);
        data.setKillingMoves(data.getKillingMoves().withActive(id));
    }
    //endregion

    //region the factors [倍数]
    /** 杀招开启且主手持的 {@code gu} 是其核心蛊虫时核心蛊虫主数值的倍数，否则 1；客户端与服务端同读已同步的开关。 */
    public static int getValueFactor(@NotNull Player player, @NotNull MortalGuItem gu) {
        KillingMove move = getActiveFor(player, gu);
        return move != null ? move.getValueFactor() : 1;
    }

    /** 同条件下核心蛊虫每次催动的真元倍数，否则 1。 */
    public static int getEssenceFactor(@NotNull Player player, @NotNull MortalGuItem gu) {
        KillingMove move = getActiveFor(player, gu);
        return move != null ? move.getEssenceFactor() : 1;
    }

    private static @Nullable KillingMove getActiveFor(Player player, MortalGuItem gu) {
        KillingMove move = getActive(player);
        return move != null && move.isCore(gu) && player.getMainHandItem().is(gu) ? move : null;
    }
    //endregion

    //region the support [辅助蛊虫]
    private static @Nullable Support findSupport(ServerPlayer player, KillingMove move) {
        int slot = findCarried(player, move);
        if (slot != NO_SLOT) {
            ItemStack stack = player.getInventory().getItem(slot);
            return new Support((TendedGuItem) stack.getItem(), stack, null);
        }
        StoreSlot stored = findStored(player, move);
        if (stored == null) return null;

        ItemStack copy = ApertureStorageService.getView(player, stored.aperture()).get(stored.index()).copy();
        return new Support((TendedGuItem) copy.getItem(), copy, stored);
    }

    private static int findCarried(Player player, KillingMove move) {
        Inventory inventory = player.getInventory();
        for (int slot = 0; slot < inventory.items.size(); slot++) {
            if (slot != inventory.selected && move.isSupport(inventory.items.get(slot))) return slot;
        }
        return move.isSupport(inventory.offhand.getFirst()) ? Inventory.SLOT_OFFHAND : NO_SLOT;
    }

    private static @Nullable StoreSlot findStored(ServerPlayer player, KillingMove move) {
        for (int aperture = 0; aperture < ApertureData.MAX_APERTURES; aperture++) {
            List<ItemStack> view = ApertureStorageService.getView(player, aperture);
            for (int index = 0; index < view.size(); index++) {
                if (move.isSupport(view.get(index))) return new StoreSlot(aperture, index);
            }
        }
        return null;
    }
    //endregion
}
