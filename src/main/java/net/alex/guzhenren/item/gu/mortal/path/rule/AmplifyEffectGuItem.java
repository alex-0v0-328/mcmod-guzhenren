package net.alex.guzhenren.item.gu.mortal.path.rule;

import java.util.List;
import net.alex.guzhenren.core.ActionBar;
import net.alex.guzhenren.item.gu.GuProperties;
import net.alex.guzhenren.item.gu.MortalGuItem;
import net.alex.guzhenren.item.gu.PrimevalStoneSupply;
import net.alex.guzhenren.item.gu.mortal.behavior.Amplification;
import net.alex.guzhenren.item.gu.mortal.behavior.Amplifier;
import net.alex.guzhenren.item.gu.tending.TendedGuItem;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import org.jetbrains.annotations.NotNull;

/**
 * 功倍蛊[Amplify Effect Gu]物品：二至五转持续照顾型蛊[Tended Gu]，不可单独催动生效，专用于倍增另一只凡蛊的效果。
 * <ul>
 *   <li>两条结算路径：握于副手时随主手蛊催动结算；握于主手时经客户端扇形轮盘选快捷栏目标，由 {@link #driveFromHotbar}
 *       原地驱动；{@link #canAmplify} 是客户端轮盘与服务端两条路径共用的唯一资格判定。</li>
 *   <li>本类实现框架接口 {@link Amplifier}：{@link Amplification#bill} 在目标蛊生效时对驱动中或副手握持的功倍蛊经
 *       {@link #tryBill} 当场扣费并返回 {@link Amplification}（未增幅为 {@link Amplification#NONE}）；行为须声明
 *       {@code canBeAmplified} 并在结算时调用 {@link Amplification#bill} 才按倍率延长持续时长。</li>
 *   <li>炼化后客户端把主手右键拦截为扇形轮盘，服务端收到直接催动包一律以「需长按选择增幅目标」拒绝
 *       （{@link #useThreshold} 设为 0 以免被真元门槛抢先拦截）；{@link #hasOffhandUse} 返回 {@code false}，保证主手蛊
 *       被拒时保留其自身的拒绝提示。</li>
 *   <li>⚠ 副手路径下主手蛊不支持增幅、功倍蛊未炼化、或主手蛊扣费后剩余真元与随身元石[Primeval Stone]付不起功倍蛊时，
 *       功倍蛊静默不扣费，主手蛊照常按原倍率生效；主手轮盘路径则先用 {@code PrimevalStoneSupply.canAffordOrCreative}
 *       校验两只蛊的真元总和，不足直接拒绝。</li>
 *   <li>{@link #driveFromHotbar} 经 {@link Amplification#drive} 设置服务端单次调用栈内的线程上下文，不跨调用或跨玩家
 *       留存。</li>
 * </ul>
 */

public final class AmplifyEffectGuItem extends TendedGuItem implements Amplifier {

    private static final String FAILED_NEEDS_HOLD = "guzhenren.item.failed.amplify_needs_hold";
    private static final String TOOLTIP_AMPLIFIES = "guzhenren.item.gu.amplifies";

    public AmplifyEffectGuItem(GuProperties guProperties) {
        super(guProperties);
    }

    @Override
    public int getMultiplier() { return getRank().ordinal(); }

    public boolean canAmplify(ItemStack amplifier, ItemStack target) {
        return isRefined(amplifier) && target.getItem() instanceof MortalGuItem driven && driven.canBeAmplified()
                && driven.getRank().ordinal() <= getRank().ordinal()
                && (!(driven instanceof TendedGuItem tended) || tended.isRefined(target));
    }

    public static void driveFromHotbar(ServerPlayer player, int slot) {
        if (!Inventory.isHotbarSlot(slot) || slot == player.getInventory().selected) return;

        ItemStack stack = player.getMainHandItem();
        ItemStack target = player.getInventory().getItem(slot);
        if (!(stack.getItem() instanceof AmplifyEffectGuItem amplifier) || !amplifier.canAmplify(stack, target)) return;

        MortalGuItem driven = (MortalGuItem) target.getItem();
        if (!PrimevalStoneSupply.canAffordOrCreative(player, amplifier.getUseEssence() + driven.getUseEssence())) {
            ActionBar.refuse(player, Refusal.ESSENCE);
            return;
        }
        Amplification.drive(player, stack, () -> driven.tryUseInPlace(player, target));
    }

    @Override
    public boolean tryBill(ServerPlayer player, ItemStack stack, MortalGuItem driven) {
        if (!isRefined(stack) || driven.getRank().ordinal() > getRank().ordinal()) return false;
        return billAsPartner(player, stack);
    }

    @Override
    protected Refusal checkEffect(Player player, ItemStack stack) { return new Refusal(FAILED_NEEDS_HOLD); }

    @Override
    protected void applyEffect(ServerPlayer player, ItemStack stack) {}

    @Override
    protected long useThreshold(ItemStack stack) { return 0L; }

    @Override
    protected boolean hasOffhandUse() { return false; }

    @Override
    public void appendHoverText(@NotNull ItemStack stack, @NotNull TooltipContext context,
                                @NotNull List<Component> tooltip, @NotNull TooltipFlag flag) {
        super.appendHoverText(stack, context, tooltip, flag);
        tooltip.add(Component.translatable(TOOLTIP_AMPLIFIES, getMultiplier()).withStyle(ChatFormatting.GRAY));
    }
}
