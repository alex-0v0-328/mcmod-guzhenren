package net.alex.guzhenren.item.gu.form.effect;

import java.util.List;
import java.util.Objects;
import net.alex.guzhenren.gameplay.aperture.Rank;
import net.alex.guzhenren.gameplay.path.EffectCarrier;
import net.alex.guzhenren.gameplay.path.GuPath;
import net.alex.guzhenren.gameplay.path.PathMarks;
import net.alex.guzhenren.gameplay.path.strength.PathStrengthData;
import net.alex.guzhenren.gameplay.path.strength.PathStrengthService;
import net.alex.guzhenren.gameplay.path.strength.StrengthPathBranch;
import net.alex.guzhenren.item.GuItem.Refusal;
import net.alex.guzhenren.item.gu.form.CastContext;
import net.alex.guzhenren.item.gu.form.EffectNumbers;
import net.alex.guzhenren.item.gu.form.SubForm;
import net.alex.guzhenren.item.gu.form.shared.MarkInterference;
import net.alex.guzhenren.item.gu.form.shared.PathEffectForm;
import net.alex.guzhenren.item.gu.form.shared.TimedEffects;
import net.alex.guzhenren.item.gu.tag.GuAmplify;
import net.alex.guzhenren.item.gu.tag.GuTagSet;
import net.alex.guzhenren.item.gu.tag.GuType;
import net.alex.guzhenren.item.gu.tag.GuUse;
import net.minecraft.core.Holder;
import net.minecraft.network.chat.Component;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;

/**
 * 临时兽力增幅形态（{@link GuType#TEMPORARY_BEAST_STRENGTH}）：花豕蛊[Flower Boar Gu]、蛮力天牛蛊[Brute Force Longhorn
 * Beetle Gu]限时给一份兽力。
 * <ul>
 *   <li>本蛊参数经构造传入：限时增益（须为 {@code BeastStrengthBuff}，定兽族与图标）、兽力点数（花豕 24、蛮力天牛 40）、
 *       持续刻数（一转 30 秒）。点数按 1 点 = 2 道痕点写进效果的力道道痕（{@link #getEffectMarks}），力量结算从道痕反推，
 *       所以行的流派必须是力道。</li>
 *   <li>与人力钧力流互斥（表）：催动前先过 {@link MarkInterference#check}，持有人力分支即拒绝；兽力虚影流道痕自己的互斥
 *       在写入端 {@code PathStrengthService} 强校验。</li>
 *   <li>时长 = {@code CastContext.scaleDuration} + 永久兽力的时长加成（{@code PathStrengthService.getDurationBonus}）；
 *       仍在身时再催取较晚的到期时刻、不累加，律道道痕也由 {@code TimedEffects.grantBuff} 补。增益等级恒为 0。</li>
 *   <li>{@link #getMismatch}：行须主动用蛊、流派为力道、功倍标记只许无或 {@code duration}、点数与持续刻数须为正。</li>
 * </ul>
 */

public final class TemporaryBeastStrength extends SubForm implements PathEffectForm {

    public static final String POINTS = "points";
    public static final String DURATION_TICKS = "duration_ticks";
    private final Holder<MobEffect> buff;
    private final int points;
    private final int durationTicks;

    public TemporaryBeastStrength(Holder<MobEffect> buff, int points, int durationTicks) {
        super(GuType.TEMPORARY_BEAST_STRENGTH);
        this.buff = Objects.requireNonNull(buff, "buff");
        this.points = points;
        this.durationTicks = durationTicks;
    }

    public Holder<MobEffect> getBuff() { return buff; }

    //region declaration [声明]
    @Override
    public @Nullable String getMismatch(Rank rank, GuTagSet tags) {
        if (!tags.has(GuUse.ACTIVE)) return "lends beast strength on an active use but is not active";
        if (tags.path() != GuPath.STRENGTH) return "lends beast strength but is on the " + tags.path() + " path";
        if (tags.amplify() != GuAmplify.NONE && tags.amplify() != GuAmplify.DURATION) {
            return "lends beast strength for a time but is amplified on " + tags.amplify();
        }
        if (points <= 0) return "lends no beast strength points";
        return durationTicks > 0 ? null : "lends beast strength for no time";
    }

    @Override
    public EffectNumbers getNumbers(Rank rank) {
        return EffectNumbers.EMPTY.with(POINTS, points).with(DURATION_TICKS, durationTicks);
    }

    @Override
    public EffectCarrier getCarrier() { return EffectCarrier.BODY; }

    @Override
    public PathMarks getEffectMarks(Rank rank) { return PathMarks.ofPoints(PathStrengthData.getMarkPoints(points)); }
    //endregion

    //region active use [主动催动]
    @Override
    public @Nullable Refusal check(CastContext context) {
        return MarkInterference.check(context.player(), StrengthPathBranch.BEAST_STRENGTH_PHANTOM);
    }

    @Override
    public void apply(CastContext context) {
        int added = context.scaleDuration(durationTicks) + PathStrengthService.getDurationBonus(context.player());
        TimedEffects.grantBuff(context, buff, 0, added);
    }
    //endregion

    @Override
    public void appendTooltip(ItemStack stack, Item.TooltipContext context, List<Component> lines) {
        MarkInterference.appendBranch(lines, StrengthPathBranch.BEAST_STRENGTH_PHANTOM);
    }
}
