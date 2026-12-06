package net.alex.guzhenren.item.gu.mortal.path.rule;

import java.util.List;
import net.alex.guzhenren.gameplay.aperture.Rank;
import net.alex.guzhenren.item.gu.GuProperties;
import net.alex.guzhenren.item.gu.MortalGuItem;
import net.alex.guzhenren.item.gu.tag.GuAmplify;
import net.alex.guzhenren.item.gu.tag.GuFrequency;
import net.alex.guzhenren.item.gu.tending.TendedGuItem;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/**
 * 功倍蛊[Amplify Effect Gu]物品：二至五转需照顾蛊[Tended Gu]，主手按住经客户端扇形轮盘选定快捷栏里的一只目标蛊，催动后
 * 给玩家挂「功倍 ×N 余 K 次」修饰（{@link AmplifyBoost}），只对该目标蛊生效。
 * <ul>
 *   <li>{@link #canAmplify} 是客户端轮盘与服务端共用的唯一资格判定：目标须已炼化或为一次性蛊、可被功倍、转数不高于本
 *       蛊；带 {@code amplify_radius} 的目标只有五转功倍蛊可覆盖。服务端不合格即以「作用目标错误」拒绝，不扣费。</li>
 *   <li>{@link #castOn} 走正常宿主流程（{@code tryUseInPlace}）付费一次（真元与 1 次饱食度），生效时经
 *       {@link AmplifyBoosts#grant} 挂修饰；倍数 {@link #getFactor} 为本蛊转数序号，留存
 *       {@link #getRetentionSeconds}（任何目标都是 {@code 10 + 5 × 转数差} 秒），次数 {@link #getUses}（目标为高频时
 *       与留存秒数同值，其余为 1）。冷却由注册链声明。</li>
 *   <li>⚠ 目标只经 {@link #castOn} 设的服务端单次调用栈上下文 {@code picked} 传进 {@link #checkEffect} 与
 *       {@link #applyEffect}，由 {@code try/finally} 严格包裹，不跨调用或跨玩家留存；没有上下文的直接右键一律以「需长按
 *       选择增幅目标」拒绝。</li>
 *   <li>{@link #hasOffhandUse} 为 {@code false}：副手不催动，点击静默交还原版，不顶替主手蛊的拒绝提示。</li>
 * </ul>
 */

public final class AmplifyEffectGuItem extends TendedGuItem {

    private static final String FAILED_NEEDS_HOLD = "guzhenren.item.failed.amplify_needs_hold";
    private static final String TOOLTIP_FACTOR = "guzhenren.item.gu.amplify_factor";
    private static final int BASE_RETENTION_SECONDS = 10;
    private static final int RETENTION_SECONDS_PER_RANK = 5;
    private static final int OTHER_USES = 1;
    private static @Nullable Picked picked;

    private record Picked(ServerPlayer player, ItemStack target) {}

    public AmplifyEffectGuItem(GuProperties guProperties) {
        super(guProperties);
    }

    public int getFactor() { return getRank().ordinal(); }

    /** 修饰留存秒数：任何目标都是 {@code 10 + 5 × (本蛊转数 − 目标转数)}。 */
    public int getRetentionSeconds(MortalGuItem target) {
        return BASE_RETENTION_SECONDS
                + RETENTION_SECONDS_PER_RANK * (getRank().ordinal() - target.getRank().ordinal());
    }

    /** 修饰次数：目标为高频时与留存秒数同值，其余（含一次性蛊）为 1。 */
    public int getUses(MortalGuItem target) {
        return target.getTags().getFrequency() == GuFrequency.HIGH ? getRetentionSeconds(target) : OTHER_USES;
    }

    //region the target [目标]
    public boolean canAmplify(ItemStack target) {
        if (!(target.getItem() instanceof MortalGuItem driven) || !driven.canBeAmplified()) return false;
        if (driven instanceof TendedGuItem tended && !tended.isRefined(target)) return false;
        if (driven.getRank().ordinal() > getRank().ordinal()) return false;
        return driven.getTags().getAmplify() != GuAmplify.RADIUS || getRank() == Rank.FIVE;
    }

    private @Nullable Refusal checkTarget(ItemStack target) {
        return canAmplify(target) ? null : new Refusal(Refusal.WRONG_TARGET);
    }

    public static void castOn(ServerPlayer player, int slot) {
        if (!Inventory.isHotbarSlot(slot) || slot == player.getInventory().selected) return;

        ItemStack stack = player.getMainHandItem();
        if (!(stack.getItem() instanceof AmplifyEffectGuItem amplifier) || !amplifier.isRefined(stack)) return;

        picked = new Picked(player, player.getInventory().getItem(slot));
        try {
            amplifier.tryUseInPlace(player, stack);
        } finally {
            picked = null;
        }
    }
    //endregion

    //region what the behaviors answer [行为应答]
    @Override
    protected @Nullable Refusal checkEffect(Player player, ItemStack stack) {
        Picked current = picked;
        if (current == null || current.player() != player) return new Refusal(FAILED_NEEDS_HOLD);
        return checkTarget(current.target());
    }

    @Override
    protected void applyEffect(ServerPlayer player, ItemStack stack) {
        Picked current = picked;
        if (current == null || current.player() != player) return;
        if (current.target().getItem() instanceof MortalGuItem target) AmplifyBoosts.grant(player, this, target);
    }

    @Override
    protected boolean hasOffhandUse() { return false; }
    //endregion

    @Override
    public void appendHoverText(@NotNull ItemStack stack, @NotNull TooltipContext context,
                                @NotNull List<Component> tooltip, @NotNull TooltipFlag flag) {
        super.appendHoverText(stack, context, tooltip, flag);
        tooltip.add(Component.translatable(TOOLTIP_FACTOR, getFactor()).withStyle(ChatFormatting.GRAY));
    }
}
