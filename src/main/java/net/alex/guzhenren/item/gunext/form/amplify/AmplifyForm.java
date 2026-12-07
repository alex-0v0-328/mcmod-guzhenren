package net.alex.guzhenren.item.gunext.form.amplify;

import java.util.List;
import java.util.Set;
import net.alex.guzhenren.gameplay.aperture.Rank;
import net.alex.guzhenren.gameplay.path.EffectCarrier;
import net.alex.guzhenren.gameplay.path.PathMarks;
import net.alex.guzhenren.item.GuItem.Refusal;
import net.alex.guzhenren.item.gunext.engine.amplify.AmplifyEngine;
import net.alex.guzhenren.item.gunext.engine.cast.CastFlow;
import net.alex.guzhenren.item.gunext.form.CastContext;
import net.alex.guzhenren.item.gunext.form.EffectNumbers;
import net.alex.guzhenren.item.gunext.form.InputProfile;
import net.alex.guzhenren.item.gunext.form.SubForm;
import net.alex.guzhenren.item.gunext.form.shared.EffectStamp;
import net.alex.guzhenren.item.gunext.form.shared.PathEffectForm;
import net.alex.guzhenren.item.gunext.row.GuRow;
import net.alex.guzhenren.item.gunext.stack.AmplifyCharge;
import net.alex.guzhenren.item.gunext.tag.GuAmplify;
import net.alex.guzhenren.item.gunext.tag.GuRaise;
import net.alex.guzhenren.item.gunext.tag.GuTagSet;
import net.alex.guzhenren.item.gunext.tag.GuTarget;
import net.alex.guzhenren.item.gunext.tag.GuType;
import net.alex.guzhenren.item.gunext.tag.GuUse;
import net.alex.guzhenren.item.gunext.tag.MortalRank;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;

/**
 * 功倍蛊[Amplify Effect Gu]的下属形态（{@code type/amplify}）：主手按住经客户端轮盘选定快捷栏里的一只目标蛊，催动后把
 * 增幅（{@link AmplifyCharge}，组件 {@code amplify_charge}）挂在目标蛊上，直到目标用完次数；功倍蛊自身不带功倍标记。
 * <ul>
 *   <li>规则（设计表功倍蛊一节）：倍数 = 功倍蛊转数（2–5）；目标转数不高于功倍蛊、须有功倍标记、已炼化或为一次性蛊、
 *       身上没有未用完的增幅；攻击按目标养蛊高 / 中 / 低频给 20 / 5 / 1 次，护盾与时长 1 次。资格只经
 *       {@link AmplifyEngine#canAttach}，挂只经 {@link AmplifyEngine#attach}；本类不算倍数、不存留存秒数、不顶替旧
 *       增幅。</li>
 *   <li>入口是催动流程的原地意图（{@code CastFlow.castInPlace(玩家, 主手, GuType.AMPLIFY, 格号)}，由
 *       {@code ClientIntents.amplifyPick} 转来）：流程先静默放过主手不是已就绪功倍蛊的点击，门槛、扣费、记次、冷却都归
 *       流程；客户端轮盘认蛊用 {@link #isReadyAmplifier}。</li>
 *   <li>目标是上下文参数指的快捷栏格（{@link #isPickable}：须在快捷栏、且不是选中格即主手的功倍蛊自身），在 {@link #check}
 *       复验、{@link #apply} 取同一格；没有参数（直接右键、按住）一律以「需要长按选择增幅目标」拒绝，格号不合或目标不合
 *       资格回 {@link Refusal#WRONG_TARGET}。</li>
 *   <li>实现 {@link PathEffectForm}（载体肉体、默认道痕）：被增幅的效果经 {@code TimedEffects.markAmplified} 按它补律道
 *       道痕（主会话裁定 Q7）。{@link #getNumbers} 给倍数与各类目标的增幅次数；提示框另起一行写倍数。</li>
 * </ul>
 */

public final class AmplifyForm extends SubForm implements PathEffectForm {

    public static final String FAILED_NEEDS_HOLD = "guzhenren.item.failed.amplify_needs_hold";
    private static final String TOOLTIP_FACTOR = "guzhenren.item.gu.amplify_factor";
    private static final int LOWEST_FACTOR = 2;

    public AmplifyForm() { super(GuType.AMPLIFY); }

    //region declaration [声明]
    @Override
    public InputProfile getInput() { return InputProfile.WHEEL; }

    @Override
    public @Nullable String getMismatch(Rank rank, GuTagSet tags) {
        if (MortalRank.getNumber(rank) < LOWEST_FACTOR) return "amplifies by its rank, so it needs rank two or higher";
        if (tags.target() != GuTarget.GU) return "is an amplifier but targets " + tags.target() + ", not a Gu";
        if (tags.amplify().isMarked()) return "is an amplifier but is itself marked " + tags.amplify();
        if (!tags.uses().equals(Set.of(GuUse.ACTIVE))) return "is an amplifier but is used " + tags.uses();
        return null;
    }

    @Override
    public EffectNumbers getNumbers(Rank rank) {
        return EffectNumbers.EMPTY
                .with("factor", AmplifyCharge.getFactor(rank))
                .with("attack_uses_daily_high", AmplifyCharge.getUses(GuAmplify.ATTACK, GuRaise.DAILY_HIGH))
                .with("attack_uses_daily_mid", AmplifyCharge.getUses(GuAmplify.ATTACK, GuRaise.DAILY_MID))
                .with("attack_uses_daily_low", AmplifyCharge.getUses(GuAmplify.ATTACK, GuRaise.DAILY_LOW))
                .with("shield_uses", AmplifyCharge.getUses(GuAmplify.SHIELD, GuRaise.DAILY_MID))
                .with("duration_uses", AmplifyCharge.getUses(GuAmplify.DURATION, GuRaise.DAILY_MID));
    }

    @Override
    public EffectCarrier getCarrier() { return EffectCarrier.BODY; }

    @Override
    public PathMarks getEffectMarks(Rank rank) { return EffectStamp.getDefaultMarks(rank); }
    //endregion

    //region the wheel pick [轮盘选取]
    public static boolean isReadyAmplifier(ItemStack stack) {
        GuRow row = GuRow.of(stack);
        return row != null && row.getType() == GuType.AMPLIFY && CastFlow.isReady(stack);
    }

    public static boolean isPickable(int slot, int selected) {
        return Inventory.isHotbarSlot(slot) && slot != selected;
    }

    private static @Nullable ItemStack getTarget(CastContext context) {
        Inventory inventory = context.player().getInventory();
        int slot = context.argument();
        return isPickable(slot, inventory.selected) ? inventory.getItem(slot) : null;
    }
    //endregion

    //region active use [主动催动]
    @Override
    public @Nullable Refusal check(CastContext context) {
        if (!context.hasArgument()) return new Refusal(FAILED_NEEDS_HOLD);
        ItemStack target = getTarget(context);
        return target != null && AmplifyEngine.canAttach(context.rank(), target) ? null
                : new Refusal(Refusal.WRONG_TARGET);
    }

    @Override
    public void apply(CastContext context) {
        ItemStack target = getTarget(context);
        if (target != null) AmplifyEngine.attach(context.stack(), target);
    }
    //endregion

    @Override
    public void appendTooltip(ItemStack stack, Item.TooltipContext context, List<Component> lines) {
        GuRow row = GuRow.of(stack);
        if (row == null) return;
        lines.add(Component.translatable(TOOLTIP_FACTOR, AmplifyCharge.getFactor(row.getRank()))
                .withStyle(ChatFormatting.GRAY));
    }
}
