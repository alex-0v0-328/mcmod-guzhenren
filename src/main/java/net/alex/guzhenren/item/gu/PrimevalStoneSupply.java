package net.alex.guzhenren.item.gu;

import java.util.function.IntUnaryOperator;
import net.alex.guzhenren.core.StoneVault;
import net.alex.guzhenren.gameplay.aperture.ApertureData;
import net.alex.guzhenren.gameplay.aperture.ApertureEssenceService;
import net.alex.guzhenren.gameplay.aperture.storage.ApertureStorageService;
import net.alex.guzhenren.item.material.PrimevalStoneItem;
import net.alex.guzhenren.registry.item.ModItems;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

/**
 * 随身元石[Primeval Stone]与已炼化元老蛊[Primeval Elder Gu]存量的唯一自动抽取与真元结算通道。
 * <ul>
 *   <li>⚠ 凡蛊一切真元支出须经 {@link #pay}：先按补给线抽石补池，再由 {@link #trySpend} 先扣池、差额烧随身元石（合计
 *       仍不足返回 {@code false} 且分文不扣）；灌注[Channel]与炼化的每步定额取决于池余额，调用方须先调
 *       {@link #topUpFor}（补给线之外，池容量够而余额低于 {@code need} 时续抽到 {@code need}）再算步长。</li>
 *   <li>日常心跳补给、温养[Nourish]钱袋与炼蛊台供给槽（{@link #topUpFrom}）也走本类；{@link #takeFrom} 是从散装元石栈
 *       或元老蛊扣石的唯一底层入口，元老蛊一律经 {@link StoneVault} 认，未炼化的不算元石来源。</li>
 *   <li>⚠ 空窍存储中的元老蛊须经 {@code ApertureStorageService.editSlot} 在副本上扣减后写回，以触发存储同步。</li>
 *   <li>⚠ 客户端读不到服务端空窍存储，{@link #canAfford} 在客户端只计背包与副手（服务端终判并同步）；它仅在最大真元
 *       大于 0 时计入随身元石，借此以真元门槛自然拦截未开窍凡人。</li>
 *   <li>⚠ 创造模式 {@link #draw} 恒取 0 块；按池余额定步长的炼化与灌注改读 {@link #getPoolAfterTopUp}（模拟补给后的
 *       池），使创造模式带石时的步长节奏与生存一致。</li>
 *   <li>⚠ 只有杀招[Killing Move]与功倍[Amplify Effect]驱动的校验与后援扣费走 {@link #canAffordOrCreative} 与
 *       {@link #payOrCreative}（创造付不起不拒、不扣池）；灌注、炼化与普通催动仍用 {@link #canAfford} 与
 *       {@link #pay}。</li>
 *   <li>⚠ 勿复制补给线逻辑，超池支付也勿先把元石倒入池（池静默截断超上限部分）：{@link #trySpend} 先扣空池，再烧刚好
 *       补齐差额的整数块元石，零头退回池。</li>
 * </ul>
 */

public final class PrimevalStoneSupply {

    private PrimevalStoneSupply() {}

    public static final int REFILL_BELOW_PERCENT = 50;
    public static final int REFILL_UP_TO_PERCENT = 80;

    public static long getEssencePerStone() {
        return ModItems.PRIMEVAL_STONE.get() instanceof PrimevalStoneItem stone ? stone.getEssence() : 0L;
    }

    public static int takeFrom(ItemStack source, int wanted) {
        if (wanted <= 0) return 0;
        if (source.getItem() instanceof PrimevalStoneItem) {
            int taken = Math.min(wanted, source.getCount());
            source.shrink(taken);
            return taken;
        }
        return source.getItem() instanceof StoneVault vault && vault.isVaultReady(source)
                ? vault.drawStones(source, wanted) : 0;
    }

    private static boolean isReadyVault(ItemStack stack) {
        return stack.getItem() instanceof StoneVault vault && vault.isVaultReady(stack);
    }

    private static long storedIn(ItemStack stack) {
        return isReadyVault(stack) ? ((StoneVault) stack.getItem()).stored(stack) : 0L;
    }

    //region the stone top-up [元石补给]
    public static boolean isTopUpNeeded(Player player) {
        long max = ApertureEssenceService.getMaxEssence(player);
        return max > 0L && ApertureEssenceService.getPrimarySpendable(player) * 100L < max * REFILL_BELOW_PERCENT;
    }

    public static long topUpDeficit(Player player) {
        return ApertureEssenceService.getMaxEssence(player) * REFILL_UP_TO_PERCENT / 100L
                - ApertureEssenceService.getPrimarySpendable(player);
    }

    public static long getPoolAfterTopUp(Player player) {
        long spendable = ApertureEssenceService.getSpendable(player);
        if (!isTopUpNeeded(player)) return spendable;
        return spendable + Math.clamp(topUpDeficit(player), 0L, getWorthOnHand(player));
    }

    public static void topUp(ServerPlayer player) {
        if (isTopUpNeeded(player)) pourInto(player, topUpDeficit(player), wanted -> draw(player, wanted));
    }

    public static void topUpFrom(ServerPlayer player, ItemStack source) {
        if (isTopUpNeeded(player)) pourInto(player, topUpDeficit(player), wanted -> takeFrom(source, wanted));
    }

    public static void topUpFor(ServerPlayer player, long need) {
        topUp(player);
        long missing = need - ApertureEssenceService.getSpendable(player);
        if (missing > 0L && ApertureEssenceService.getMaxEssence(player) >= need) {
            pourInto(player, missing, wanted -> draw(player, wanted));
        }
    }

    public static boolean pay(ServerPlayer player, long cost) {
        if (cost <= 0L) return true;
        topUp(player);
        return trySpend(player, cost);
    }
    //endregion

    //region creative [创造模式免门槛]
    public static boolean canAffordOrCreative(Player player, long cost) {
        return player.getAbilities().instabuild || canAfford(player, cost);
    }

    public static boolean payOrCreative(ServerPlayer player, long cost) {
        return pay(player, cost) || player.getAbilities().instabuild;
    }
    //endregion

    //region sourcing stones [取石]
    private static void pourInto(ServerPlayer player, long wanted, IntUnaryOperator draw) {
        long each = getEssencePerStone();
        if (wanted <= 0L || each <= 0L) return;
        int taken = draw.applyAsInt((int) Math.min(Integer.MAX_VALUE, (wanted + each - 1) / each));
        if (taken > 0) ApertureEssenceService.add(player, taken * each);
    }

    private static int draw(ServerPlayer player, int wanted) {
        if (player.getAbilities().instabuild) return 0;
        int taken = drawFrom(player, wanted, true);
        taken += drawFrom(player, wanted - taken, false);
        return taken + drawFromApertures(player, wanted - taken);
    }

    private static int drawFrom(ServerPlayer player, int wanted, boolean loose) {
        int taken = 0;
        Inventory inventory = player.getInventory();
        for (int i = 0; i < inventory.getContainerSize() && taken < wanted; i++) {
            ItemStack stack = inventory.getItem(i);
            if (loose ? stack.getItem() instanceof PrimevalStoneItem : isReadyVault(stack)) {
                taken += takeFrom(stack, wanted - taken);
            }
        }
        return taken;
    }

    private static int drawFromApertures(ServerPlayer player, int wanted) {
        int taken = 0;
        for (int aperture = 0; aperture < ApertureData.MAX_APERTURES && taken < wanted; aperture++) {
            for (int index = 0; index < ApertureStorageService.count(player, aperture) && taken < wanted; index++) {
                if (!isReadyVault(ApertureStorageService.getView(player, aperture).get(index))) continue;

                int left = wanted - taken;
                Integer drawn = ApertureStorageService.editSlot(player, aperture, index, copy -> takeFrom(copy, left));
                if (drawn != null) taken += drawn;
            }
        }
        return taken;
    }
    //endregion

    //region a lump past the pool [超池支付]
    private static long getWorthOnHand(Player player) {
        long stones = 0L;
        Inventory inventory = player.getInventory();
        for (int i = 0; i < inventory.getContainerSize(); i++) {
            ItemStack stack = inventory.getItem(i);
            if (stack.getItem() instanceof PrimevalStoneItem) stones += stack.getCount();
            stones += storedIn(stack);
        }
        for (int aperture = 0; aperture < ApertureData.MAX_APERTURES; aperture++) {
            for (ItemStack stack : ApertureStorageService.getView(player, aperture)) {
                stones += storedIn(stack);
            }
        }
        return stones * getEssencePerStone();
    }

    public static boolean canAfford(Player player, long cost) {
        long spendable = ApertureEssenceService.getSpendable(player);
        if (spendable >= cost) return true;
        return ApertureEssenceService.getMaxEssence(player) > 0L && spendable + getWorthOnHand(player) >= cost;
    }

    public static boolean trySpend(ServerPlayer player, long cost) {
        if (cost <= 0L) return true;
        long each = getEssencePerStone();
        if (each <= 0L || !canAfford(player, cost)) return false;

        long fromPool = Math.min(ApertureEssenceService.getSpendable(player), cost);
        ApertureEssenceService.consume(player, fromPool);

        long owed = cost - fromPool;
        if (owed <= 0L) return true;
        long drawn = draw(player, (int) Math.min(Integer.MAX_VALUE, (owed + each - 1) / each)) * each;
        if (drawn > owed) ApertureEssenceService.add(player, drawn - owed);
        return true;
    }
    //endregion
}
