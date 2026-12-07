package net.alex.guzhenren.item.gunext.form.restore;

import net.alex.guzhenren.gameplay.aperture.Rank;
import net.alex.guzhenren.gameplay.path.EffectCarrier;
import net.alex.guzhenren.gameplay.path.PathMarks;
import net.alex.guzhenren.item.GuItem.Refusal;
import net.alex.guzhenren.item.gunext.form.CastContext;
import net.alex.guzhenren.item.gunext.form.EffectNumbers;
import net.alex.guzhenren.item.gunext.form.InputProfile;
import net.alex.guzhenren.item.gunext.form.SubForm;
import net.alex.guzhenren.item.gunext.form.shared.EffectStamp;
import net.alex.guzhenren.item.gunext.form.shared.PathEffectForm;
import net.alex.guzhenren.item.gunext.form.shared.TimedEffects;
import net.alex.guzhenren.item.gunext.tag.GuAmplify;
import net.alex.guzhenren.item.gunext.tag.GuTagSet;
import net.alex.guzhenren.item.gunext.tag.GuType;
import net.alex.guzhenren.item.gunext.tag.GuUse;
import org.jetbrains.annotations.Nullable;

/**
 * 回血形态（{@link GuType#HEAL}）：生机叶蛊[Vitality Leaf Gu]一按即用，给自身挂限时周期回血（流派效果
 * {@code VITALITY_LEAF}，载荷为每跳回血量），从旧框架 {@code VitalityLeafBehavior} 迁入。
 * <ul>
 *   <li>本蛊参数经构造传入：持续刻数（一转 32 秒）与每跳回血量（1.0 点，每 0.5 秒一跳由效果类
 *       {@code VitalityLeafGuEffect} 定）；操作方式 {@link InputProfile#INSTANT}，0.5 秒防连点与扣 1 个都归催动
 *       流程。</li>
 *   <li>功倍按表为 {@code #amplify/duration}：只经 {@code CastContext.scaleDuration} 延长持续时间，每跳回血量不再增幅
 *       （旧码增幅的是每跳回血量，规则落差）；律道道痕由 {@code TimedEffects.grantLeaf} 补。</li>
 *   <li>生机叶效果仍在身时拒绝再用（{@link Refusal#EFFECT_ACTIVE}），沿用现状，不刷新时长。</li>
 *   <li>{@link #getMismatch}：行须含 {@code use/active}，功倍标记只许无或 {@code duration}。</li>
 * </ul>
 */

public final class Heal extends SubForm implements PathEffectForm {

    private final int durationTicks;
    private final float healPerPulse;

    public Heal(int durationTicks, float healPerPulse) {
        super(GuType.HEAL);
        this.durationTicks = durationTicks;
        this.healPerPulse = healPerPulse;
    }

    //region declaration [声明]
    @Override
    public @Nullable String getMismatch(Rank rank, GuTagSet tags) {
        if (!tags.has(GuUse.ACTIVE)) return "heals on an active use but is not active";
        if (tags.amplify() != GuAmplify.NONE && tags.amplify() != GuAmplify.DURATION) {
            return "heals for a time but is amplified on " + tags.amplify();
        }
        return null;
    }

    @Override
    public EffectNumbers getNumbers(Rank rank) {
        return EffectNumbers.EMPTY.with("duration_ticks", durationTicks).with("heal_per_pulse", healPerPulse);
    }

    @Override
    public InputProfile getInput() { return InputProfile.INSTANT; }

    @Override
    public EffectCarrier getCarrier() { return EffectCarrier.BODY; }

    @Override
    public PathMarks getEffectMarks(Rank rank) { return EffectStamp.getDefaultMarks(rank); }
    //endregion

    //region active use [主动催动]
    @Override
    public @Nullable Refusal check(CastContext context) {
        return TimedEffects.hasLeaf(context.player()) ? new Refusal(Refusal.EFFECT_ACTIVE) : null;
    }

    @Override
    public void apply(CastContext context) {
        TimedEffects.grantLeaf(context, healPerPulse, context.scaleDuration(durationTicks));
    }
    //endregion
}
