package net.alex.guzhenren.item.gu.engine.passive;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Predicate;
import net.alex.guzhenren.gameplay.aperture.ApertureData;
import net.alex.guzhenren.gameplay.aperture.storage.ApertureStorageService;
import net.alex.guzhenren.item.gu.engine.cast.CastFlow;
import net.alex.guzhenren.item.gu.form.PassiveContext;
import net.alex.guzhenren.item.gu.form.PassiveContext.Where;
import net.alex.guzhenren.item.gu.row.GuRow;
import net.alex.guzhenren.item.gu.tag.GuUse;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;

/**
 * 被动蛊扫描：找出持有者身上全部就绪（已炼化）且含 {@code use/passive} 的蛊，供被动引擎分组与启动；
 * {@link #find(ServerPlayer, Predicate)} 按行另挑，是「身上有没有某种蛊」的唯一扫描（人如故的快照采样看时间回溯形态）。
 * <ul>
 *   <li>扫描面依次为每个空窍的本命槽、背包（{@code inventory.items}）与副手、每个空窍的存储格（设计表「背包 / 空窍存储
 *       / 本命槽均生效」）。同转多只时先扫到的先试。</li>
 *   <li>⚠ 本命槽与存储格给的是视图（{@code ApertureStorageService.getView}、{@code getVital}），只供判断；要改它们一律经
 *       {@link Held#where}、{@link Held#aperture}、{@link Held#index} 找回原位，由被动引擎包进 {@code editVital} /
 *       {@code editSlot} 在副本上改并写回。随身的蛊是原物品栈。</li>
 * </ul>
 */

public final class PassiveScan {

    public static final int CARRIED = -1;

    private PassiveScan() {}

    /** 一只被扫到的被动蛊与它的位置：随身时 {@code aperture} 为 {@link #CARRIED}、{@code index} 为 0。 */
    public record Held(ItemStack stack, GuRow row, Where where, int aperture, int index) {

        public PassiveContext createContext(ServerPlayer player) {
            return new PassiveContext(player, stack, row.getRank(), row.getTags(), where);
        }
    }

    public static List<Held> find(ServerPlayer player) { return find(player, row -> row.has(GuUse.PASSIVE)); }

    public static List<Held> find(ServerPlayer player, Predicate<GuRow> wanted) {
        List<Held> held = new ArrayList<>();
        for (int aperture = 0; aperture < ApertureData.MAX_APERTURES; aperture++) {
            addIfWanted(held, wanted, ApertureStorageService.getVital(player, aperture), Where.VITAL, aperture, 0);
        }
        Inventory inventory = player.getInventory();
        for (ItemStack stack : inventory.items) addIfWanted(held, wanted, stack, Where.CARRIED, CARRIED, 0);
        for (ItemStack stack : inventory.offhand) addIfWanted(held, wanted, stack, Where.CARRIED, CARRIED, 0);
        for (int aperture = 0; aperture < ApertureData.MAX_APERTURES; aperture++) {
            List<ItemStack> view = ApertureStorageService.getView(player, aperture);
            for (int index = 0; index < view.size(); index++) {
                addIfWanted(held, wanted, view.get(index), Where.STORED, aperture, index);
            }
        }
        return held;
    }

    private static void addIfWanted(List<Held> held, Predicate<GuRow> wanted, ItemStack stack, Where where,
            int aperture, int index) {
        GuRow row = GuRow.of(stack);
        if (row != null && wanted.test(row) && CastFlow.isReady(stack)) {
            held.add(new Held(stack, row, where, aperture, index));
        }
    }
}
