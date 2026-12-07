package net.alex.guzhenren.item.gunext.engine.passive;

import java.util.ArrayList;
import java.util.List;
import net.alex.guzhenren.gameplay.aperture.ApertureData;
import net.alex.guzhenren.gameplay.aperture.storage.ApertureStorageService;
import net.alex.guzhenren.item.gunext.engine.cast.CastFlow;
import net.alex.guzhenren.item.gunext.engine.passive.PassiveScan.Held;
import net.alex.guzhenren.item.gunext.engine.upkeep.UpkeepEngine;
import net.alex.guzhenren.item.gunext.form.PassiveStacking;
import net.alex.guzhenren.item.gunext.row.GuRow;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;

/**
 * 凡蛊每秒心跳的唯一入口，分两步挂在玩家心跳里（草案 R3，接线归整合）：{@link #tickUpkeep} 养蛊与日切，{@link #tickPassive}
 * 被动生效。
 * <ul>
 *   <li>{@link #tickUpkeep}：须在 {@code BodyService.tickAging} 之后（用它返回的天数）、在原 {@code Heartbeat.tickGu} 的
 *       位置；依次结算各本命槽、随身（背包全部格子，含副手）、各空窍存储格，顺序即日切进食的先后。每只蛊只调
 *       {@code UpkeepEngine.tickDay}；存储格与本命槽一律经 {@code ApertureStorageService.editSlot} / {@code editVital}
 *       在副本上调并写回，存储格逐格现读（别的蛊可能刚写过同一存储）。⚠ 日切可能饿死蛊并移除物品栈；{@code away} 为真
 *       （上线后第一拍）时死讯用「离开期间」文案。</li>
 *   <li>{@link #tickPassive}：须在真元回复（{@code ApertureEssenceService.regenStep}）之后、空窍存储界面第二次刷新之前，
 *       在原 {@code AutoUse.tryStart} 的位置。经 {@link PassiveScan#find} 扫描，按 {@link PassiveGroups} 分组：每组从前往后
 *       先问形态 {@code canStartPassive}（不满足即放弃本组），再经 {@code CastFlow.firePassive} 过门槛、记次并生效，一只生效
 *       即结束本组。只启动最高转的一组记冷却并发催动事件；叠加与各算各的每秒结算。</li>
 *   <li>⚠ 形态在 {@code tickPassive} 里只改传进来的物品栈，不得自己写回存储格或本命槽；写回由这里包住。</li>
 * </ul>
 */

public final class GuHeartbeat {

    private GuHeartbeat() {}

    //region upkeep [养蛊]
    public static void tickUpkeep(ServerPlayer player, long days, boolean away) {
        for (int aperture = 0; aperture < ApertureData.MAX_APERTURES; aperture++) {
            if (!isTracked(ApertureStorageService.getVital(player, aperture))) continue;

            ApertureStorageService.editVital(player, aperture, stack -> tickDay(player, stack, days, away));
        }
        Inventory inventory = player.getInventory();
        for (int slot = 0; slot < inventory.getContainerSize(); slot++) {
            ItemStack stack = inventory.getItem(slot);
            if (isTracked(stack)) tickDay(player, stack, days, away);
        }
        for (int aperture = 0; aperture < ApertureData.MAX_APERTURES; aperture++) {
            tickStore(player, aperture, days, away);
        }
    }

    private static void tickStore(ServerPlayer player, int aperture, long days, boolean away) {
        for (int i = 0; ; i++) {
            List<ItemStack> stored = ApertureStorageService.getView(player, aperture);
            if (i >= stored.size()) return;
            if (!isTracked(stored.get(i))) continue;

            ApertureStorageService.editSlot(player, aperture, i, stack -> tickDay(player, stack, days, away));
        }
    }

    private static boolean isTracked(ItemStack stack) { return UpkeepEngine.get(stack) != null; }

    private static boolean tickDay(ServerPlayer player, ItemStack stack, long days, boolean away) {
        UpkeepEngine.tickDay(player, stack, days, away);
        return true;
    }
    //endregion

    //region passives [被动]
    public static void tickPassive(ServerPlayer player) {
        List<Held> held = PassiveScan.find(player);
        if (held.isEmpty()) return;

        List<PassiveGroups.Entry<Held>> entries = new ArrayList<>(held.size());
        for (Held copy : held) {
            GuRow row = copy.row();
            entries.add(new PassiveGroups.Entry<>(copy, row.getType(), row.getRank(), row.getForm().getStacking()));
        }
        for (List<Held> attempt : PassiveGroups.getAttempts(entries)) {
            for (Held copy : attempt) {
                if (!copy.row().getForm().canStartPassive(copy.createContext(player))) break;
                if (fire(player, copy)) break;
            }
        }
    }

    private static boolean fire(ServerPlayer player, Held held) {
        boolean timed = held.row().getForm().getStacking() == PassiveStacking.HIGHEST_ONLY;
        return switch (held.where()) {
            case CARRIED -> CastFlow.firePassive(player, held.stack(), held.where(), timed);
            case VITAL -> Boolean.TRUE.equals(ApertureStorageService.editVital(player, held.aperture(),
                    stack -> fireOnCopy(player, held, stack, timed)));
            case STORED -> Boolean.TRUE.equals(ApertureStorageService.editSlot(player, held.aperture(), held.index(),
                    stack -> fireOnCopy(player, held, stack, timed)));
        };
    }

    private static boolean fireOnCopy(ServerPlayer player, Held held, ItemStack copy, boolean timed) {
        return GuRow.of(copy) == held.row() && CastFlow.firePassive(player, copy, held.where(), timed);
    }
    //endregion
}
