package net.alex.guzhenren.item.gunext.form.resource;

import com.google.common.math.LongMath;
import java.util.EnumSet;
import net.alex.guzhenren.gameplay.aperture.ApertureData;
import net.alex.guzhenren.gameplay.aperture.ApertureEssenceService;
import net.alex.guzhenren.gameplay.aperture.Rank;
import net.alex.guzhenren.gameplay.aperture.storage.ApertureStorageService;
import net.alex.guzhenren.item.gunext.form.EffectNumbers;
import net.alex.guzhenren.item.gunext.form.PassiveContext;
import net.alex.guzhenren.item.gunext.form.PassiveStacking;
import net.alex.guzhenren.item.gunext.form.SubForm;
import net.alex.guzhenren.item.gunext.tag.GuTagSet;
import net.alex.guzhenren.item.gunext.tag.GuType;
import net.alex.guzhenren.item.gunext.tag.GuUse;
import net.alex.guzhenren.registry.item.ModItems;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;

/**
 * 产出型之天元宝莲[Heavenly Essence Treasure Lotus Gu]一族：只有被动，每秒给持有者回复最大真元的 5% 并产出固定块数的
 * 元石[Primeval Stone]，实例带每秒元石数（三转宝莲 1、四转宝君莲 10、五转宝王莲 100）。
 * <ul>
 *   <li>被动按 {@link PassiveStacking#STACKS} 叠加：背包、本命槽与空窍存储里每只已炼化的宝莲各自结算（扫描、门槛与写回
 *       归被动引擎）；不读、不记冷却。只许被动、无需喂养（{@link #getMismatch}），手动右键由宿主回「该蛊自动生效」。</li>
 *   <li>元石先存入随身（背包全部格子）、再存入各空窍存储格里已炼化的元老蛊（{@link Storage}），余下依次放主背包、快捷栏、
 *       副手，都满就在脚下掉落。</li>
 *   <li>⚠ 存储格里的元老蛊只经 {@code ApertureStorageService.editSlot} 在副本上改并写回（逐格现读，同旧框架的补给线）；
 *       宝莲自己放在存储格时被动引擎也包着它那一格的 {@code editSlot}，两次写的是不同格，提交时各读最新存储，互不覆盖。
 *       </li>
 * </ul>
 */

public final class LotusYield extends SubForm implements Produce {

    public static final int ESSENCE_REGEN_PERCENT = 5;
    private static final int HOTBAR_SLOTS = 9;
    private final int stonesPerSecond;

    public LotusYield(int stonesPerSecond) {
        super(GuType.PRODUCE);
        this.stonesPerSecond = stonesPerSecond;
    }

    public static long getEssenceRegen(long maxEssence) {
        return LongMath.saturatedMultiply(Math.max(maxEssence, 0L), ESSENCE_REGEN_PERCENT) / 100L;
    }

    //region declaration [声明]
    @Override
    public @Nullable String getMismatch(Rank rank, GuTagSet tags) {
        if (stonesPerSecond <= 0) return "is a lotus that yields " + stonesPerSecond + " stones a second";
        String shared = Produce.getRowMismatch(tags);
        if (shared != null) return shared;
        return tags.uses().equals(EnumSet.of(GuUse.PASSIVE)) ? null
                : "is a lotus used " + tags.uses() + ", not only passively";
    }

    @Override
    public EffectNumbers getNumbers(Rank rank) {
        return EffectNumbers.EMPTY.with("stones_per_second", stonesPerSecond)
                .with("essence_regen_percent", ESSENCE_REGEN_PERCENT);
    }

    @Override
    public PassiveStacking getStacking() { return PassiveStacking.STACKS; }
    //endregion

    //region the passive yield [被动产出]
    @Override
    public void tickPassive(PassiveContext context) {
        ServerPlayer player = context.player();
        ApertureEssenceService.add(player, getEssenceRegen(ApertureEssenceService.getMaxEssence(player)));
        int left = storeInCarriedVaults(player, stonesPerSecond);
        for (int aperture = 0; aperture < ApertureData.MAX_APERTURES && left > 0; aperture++) {
            left = storeInStoredVaults(player, aperture, left);
        }
        if (left > 0) giveLooseStones(player, left);
    }

    private static int storeInCarriedVaults(ServerPlayer player, int amount) {
        int left = amount;
        Inventory inventory = player.getInventory();
        for (int slot = 0; slot < inventory.getContainerSize() && left > 0; slot++) {
            left -= storeIn(inventory.getItem(slot), left);
        }
        return left;
    }

    private static int storeInStoredVaults(ServerPlayer player, int aperture, int amount) {
        int left = amount;
        for (int index = 0; index < ApertureStorageService.count(player, aperture) && left > 0; index++) {
            if (!isReadyVault(ApertureStorageService.getView(player, aperture).get(index))) continue;

            int wanted = left;
            Integer stored = ApertureStorageService.editSlot(player, aperture, index, copy -> storeIn(copy, wanted));
            if (stored != null) left -= stored;
        }
        return left;
    }

    private static boolean isReadyVault(ItemStack stack) {
        Storage vault = Storage.of(stack);
        return vault != null && vault.isVaultReady(stack);
    }

    private static int storeIn(ItemStack stack, int amount) {
        Storage vault = Storage.of(stack);
        return vault != null && vault.isVaultReady(stack) ? vault.storeStones(stack, amount) : 0;
    }

    private static void giveLooseStones(ServerPlayer player, int amount) {
        ItemStack produced = new ItemStack(ModItems.PRIMEVAL_STONE.get());
        Inventory inventory = player.getInventory();
        int left = placeInto(inventory, HOTBAR_SLOTS, Inventory.INVENTORY_SIZE, produced, amount);
        left = placeInto(inventory, 0, HOTBAR_SLOTS, produced, left);
        ItemStack offhand = player.getOffhandItem();
        if (left > 0 && ItemStack.isSameItemSameComponents(offhand, produced)
                && offhand.getCount() < offhand.getMaxStackSize()) {
            int moved = Math.min(left, offhand.getMaxStackSize() - offhand.getCount());
            offhand.grow(moved);
            left -= moved;
        } else if (left > 0 && offhand.isEmpty()) {
            int moved = Math.min(left, produced.getMaxStackSize());
            player.setItemInHand(InteractionHand.OFF_HAND, produced.copyWithCount(moved));
            left -= moved;
        }
        while (left > 0) {
            int moved = Math.min(left, produced.getMaxStackSize());
            player.drop(produced.copyWithCount(moved), false);
            left -= moved;
        }
    }

    private static int placeInto(Inventory inventory, int from, int to, ItemStack produced, int amount) {
        int left = amount;
        for (int slot = from; slot < to && left > 0; slot++) {
            ItemStack existing = inventory.getItem(slot);
            if (ItemStack.isSameItemSameComponents(existing, produced)
                    && existing.getCount() < existing.getMaxStackSize()) {
                int moved = Math.min(left, existing.getMaxStackSize() - existing.getCount());
                existing.grow(moved);
                left -= moved;
            }
        }
        for (int slot = from; slot < to && left > 0; slot++) {
            if (inventory.getItem(slot).isEmpty()) {
                int moved = Math.min(left, produced.getMaxStackSize());
                inventory.setItem(slot, produced.copyWithCount(moved));
                left -= moved;
            }
        }
        return left;
    }
    //endregion
}
