package net.alex.guzhenren.item.gunext.form.resource;

import java.util.EnumSet;
import java.util.List;
import net.alex.guzhenren.core.StoneVault;
import net.alex.guzhenren.gameplay.aperture.Rank;
import net.alex.guzhenren.item.GuItem.Refusal;
import net.alex.guzhenren.item.gunext.form.CastContext;
import net.alex.guzhenren.item.gunext.form.EffectNumbers;
import net.alex.guzhenren.item.gunext.form.InputProfile;
import net.alex.guzhenren.item.gunext.form.SubForm;
import net.alex.guzhenren.item.gunext.row.GuRow;
import net.alex.guzhenren.item.gunext.stack.RefinedGuState;
import net.alex.guzhenren.item.gunext.tag.GuRaise;
import net.alex.guzhenren.item.gunext.tag.GuTagSet;
import net.alex.guzhenren.item.gunext.tag.GuType;
import net.alex.guzhenren.item.gunext.tag.GuUse;
import net.alex.guzhenren.registry.item.ModDataComponents;
import net.alex.guzhenren.registry.item.ModItems;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.capabilities.ICapabilityProvider;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/**
 * 存储型[Storage]下属形态：元老蛊[Primeval Elder Gu]随身存放元石[Primeval Stone]，实例带本转容量；存量记在物品栈组件
 * {@code STORED_STONES} 上，实例无状态。
 * <ul>
 *   <li>存入走催动流程的原地轻点（{@link InputProfile#TAP_IN_PLACE}；存入意图调
 *       {@code CastFlow.castInPlace(玩家, 主手, GuType.STORAGE, CastContext.NO_ARGUMENT)}）：{@link #check} 满库或身上无
 *       元石拒绝，{@link #apply} 免费存入身上全部元石；创造模式不看元石直接填满、不动背包（满库照常拒绝）。</li>
 *   <li>取出走催动流程的取出入口（{@code CastFlow.withdrawInPlace(玩家, 主手, GuType.STORAGE, 组数)}，由
 *       {@code ClientIntents.primevalElder} 转来）：门槛与冷却都在流程里，取出不付真元、不记次、不发催动事件，只记冷却；
 *       {@link #checkWithdraw(CastContext)} 拒组数不为正、库空或背包满，{@link #applyWithdraw} 按组数取。取出只填主背包
 *       36 格，先补未满的普通元石堆（跳过改名等带额外组件的元石），绝不超出 {@link #getBagRoom}、不进副手、不掉落；客户端
 *       滑条上限 {@link #getWithdrawableStacks} 读同一剩余空间，客户端提示用 {@link #checkWithdraw(Player, ItemStack)}。
 *       </li>
 *   <li>实现 {@link StoneVault}：真元补给线、福地库藏页的元石栏与天元宝莲的产出都经它存取；整合后经 NeoForge 物品能力交出
 *       （提供者 {@link #VAULT_PROVIDER}），玩法层不再按物品类认元老蛊。未炼化的不算元石库（{@link #isVaultReady}）。</li>
 *   <li>⚠ 只许主动、无需喂养（{@link #getMismatch}）：元老蛊绝不能饿死，否则库存连蛊一起没了；禁本命由标签按
 *       {@code GuType.STORAGE} 推导（主会话裁定 Q9），不在这里判。</li>
 * </ul>
 */

public final class Storage extends SubForm implements StoneVault {

    public static final int STONES_PER_STACK = 64;
    public static final String FAILED_EMPTY = "guzhenren.item.failed.primeval_elder_gu_empty";
    public static final String FAILED_FULL = "guzhenren.item.failed.primeval_elder_gu_full";
    public static final String FAILED_NO_STONES = "guzhenren.item.failed.primeval_elder_gu_no_stones";
    public static final ICapabilityProvider<ItemStack, Void, StoneVault> VAULT_PROVIDER = (stack, context) -> of(stack);
    private static final String TOOLTIP_STORED = "guzhenren.item.gu.stored_stones";
    private final long capacity;

    public Storage(long capacity) {
        super(GuType.STORAGE);
        this.capacity = capacity;
    }

    /** {@code stack} 的存储型形态；不是元老蛊为 {@code null}（不看是否炼化）。 */
    public static @Nullable Storage of(ItemStack stack) {
        GuRow row = GuRow.of(stack);
        return row != null && row.getForm() instanceof Storage storage ? storage : null;
    }

    //region declaration [声明]
    @Override
    public @Nullable String getMismatch(Rank rank, GuTagSet tags) {
        if (capacity <= 0L) return "is a stone vault that holds " + capacity + " stones";
        if (tags.raise() != GuRaise.NO_NEED) return "is a stone vault raised " + tags.raise() + "; it must never starve";
        if (!tags.uses().equals(EnumSet.of(GuUse.ACTIVE))) {
            return "is a stone vault used " + tags.uses() + ", not only actively";
        }
        return null;
    }

    @Override
    public EffectNumbers getNumbers(Rank rank) {
        return EffectNumbers.EMPTY.with("capacity", capacity).with("stones_per_stack", STONES_PER_STACK);
    }

    @Override
    public InputProfile getInput() { return InputProfile.TAP_IN_PLACE; }
    //endregion

    //region the vault [元石库]
    @Override
    public long capacity() { return capacity; }

    @Override
    public boolean isVaultReady(@NotNull ItemStack stack) { return RefinedGuState.isRefined(stack); }

    @Override
    public long stored(@NotNull ItemStack stack) { return getStored(stack); }

    public static long getStored(ItemStack stack) { return stack.getOrDefault(ModDataComponents.STORED_STONES, 0L); }

    private void setStored(ItemStack stack, long value) {
        stack.set(ModDataComponents.STORED_STONES, Math.clamp(value, 0L, capacity));
    }

    @Override
    public int storeStones(@NotNull ItemStack stack, int amount) {
        int room = (int) Math.min(capacity - getStored(stack), Math.max(amount, 0L));
        if (room > 0) setStored(stack, getStored(stack) + room);
        return Math.max(room, 0);
    }

    @Override
    public int drawStones(@NotNull ItemStack stack, int wanted) {
        int taken = (int) Math.min(getStored(stack), Math.max(wanted, 0L));
        if (taken > 0) setStored(stack, getStored(stack) - taken);
        return taken;
    }

    private static boolean isStone(ItemStack stack) { return stack.is(ModItems.PRIMEVAL_STONE.get()); }

    private static boolean isPlainStone(ItemStack stack) {
        return ItemStack.isSameItemSameComponents(stack, new ItemStack(ModItems.PRIMEVAL_STONE.get()));
    }
    //endregion

    //region depositing [存入]
    @Override
    public @Nullable Refusal check(CastContext context) {
        ItemStack stack = context.stack();
        if (getStored(stack) >= capacity) return new Refusal(FAILED_FULL);
        if (context.player().getAbilities().instabuild) return null;
        return getDepositable(context.player(), stack) <= 0 ? new Refusal(FAILED_NO_STONES) : null;
    }

    @Override
    public void apply(CastContext context) {
        ServerPlayer player = context.player();
        if (player.getAbilities().instabuild) {
            setStored(context.stack(), capacity);
        } else {
            deposit(player, context.stack());
        }
        playPickup(player);
    }

    private int getDepositable(Player player, ItemStack stack) {
        long room = capacity - getStored(stack);
        if (room <= 0L) return 0;

        long carried = 0L;
        Inventory inventory = player.getInventory();
        for (int slot = 0; slot < inventory.getContainerSize(); slot++) {
            if (isStone(inventory.getItem(slot))) carried += inventory.getItem(slot).getCount();
        }
        return (int) Math.min(carried, room);
    }

    private void deposit(ServerPlayer player, ItemStack stack) {
        int wanted = getDepositable(player, stack);
        Inventory inventory = player.getInventory();
        for (int slot = 0, taken = 0; slot < inventory.getContainerSize() && taken < wanted; slot++) {
            ItemStack stones = inventory.getItem(slot);
            if (!isStone(stones)) continue;

            int move = Math.min(stones.getCount(), wanted - taken);
            stones.shrink(move);
            taken += move;
        }
        setStored(stack, getStored(stack) + wanted);
    }
    //endregion

    //region withdrawing [取出]
    public static int getBagRoom(Player player) {
        int room = 0;
        for (ItemStack slot : player.getInventory().items) {
            if (slot.isEmpty()) {
                room += STONES_PER_STACK;
            } else if (isPlainStone(slot)) {
                room += Math.max(STONES_PER_STACK - slot.getCount(), 0);
            }
        }
        return room;
    }

    public static int getWithdrawableStacks(Player player, ItemStack stack) {
        return countStacks(Math.min(getStored(stack), getBagRoom(player)));
    }

    public static int countStacks(long stones) {
        return (int) ((Math.max(stones, 0L) + STONES_PER_STACK - 1) / STONES_PER_STACK);
    }

    public static int getTaken(int stacks, long stored, int room) {
        return (int) Math.max(0L, Math.min(Math.min((long) stacks * STONES_PER_STACK, stored), room));
    }

    public static @Nullable Refusal checkWithdraw(Player player, ItemStack stack) {
        if (getStored(stack) <= 0L) return new Refusal(FAILED_EMPTY);
        return getBagRoom(player) <= 0 ? new Refusal(Refusal.BAG_FULL) : null;
    }

    @Override
    public @Nullable Refusal checkWithdraw(CastContext context) {
        if (context.argument() <= 0) return new Refusal(Refusal.CANNOT_USE);
        return checkWithdraw(context.player(), context.stack());
    }

    @Override
    public void applyWithdraw(CastContext context) { withdraw(context.player(), context.stack(), context.argument()); }

    public int withdraw(ServerPlayer player, ItemStack stack, int stacks) {
        int taken = getTaken(stacks, getStored(stack), getBagRoom(player));
        if (taken <= 0) return 0;

        setStored(stack, getStored(stack) - taken);
        fillBag(player, taken);
        playPickup(player);
        return taken;
    }

    private static void fillBag(Player player, int stones) {
        List<ItemStack> items = player.getInventory().items;
        int left = stones;
        for (int slot = 0; slot < items.size() && left > 0; slot++) {
            ItemStack held = items.get(slot);
            if (!isPlainStone(held)) continue;

            int move = Math.min(STONES_PER_STACK - held.getCount(), left);
            if (move <= 0) continue;
            held.grow(move);
            left -= move;
        }
        for (int slot = 0; slot < items.size() && left > 0; slot++) {
            if (!items.get(slot).isEmpty()) continue;

            int move = Math.min(STONES_PER_STACK, left);
            items.set(slot, new ItemStack(ModItems.PRIMEVAL_STONE.get(), move));
            left -= move;
        }
    }

    private static void playPickup(ServerPlayer player) {
        RandomSource random = player.getRandom();
        float pitch = ((random.nextFloat() - random.nextFloat()) * 0.7F + 1.0F) * 2.0F;
        player.playNotifySound(SoundEvents.ITEM_PICKUP, SoundSource.PLAYERS, 0.2F, pitch);
    }
    //endregion

    @Override
    public void appendTooltip(ItemStack stack, Item.TooltipContext context, List<Component> lines) {
        if (!RefinedGuState.isRefined(stack)) return;

        lines.add(Component.translatable(TOOLTIP_STORED, getStored(stack), capacity).withStyle(ChatFormatting.GRAY));
    }
}
