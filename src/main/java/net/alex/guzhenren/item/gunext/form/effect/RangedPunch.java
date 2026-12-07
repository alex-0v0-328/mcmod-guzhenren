package net.alex.guzhenren.item.gunext.form.effect;

import net.alex.guzhenren.gameplay.aperture.Rank;
import net.alex.guzhenren.gameplay.path.EffectCarrier;
import net.alex.guzhenren.gameplay.path.PathMarks;
import net.alex.guzhenren.item.gunext.form.CastContext;
import net.alex.guzhenren.item.gunext.form.EffectNumbers;
import net.alex.guzhenren.item.gunext.form.SubForm;
import net.alex.guzhenren.item.gunext.form.effect.punch.QiWaveService;
import net.alex.guzhenren.item.gunext.form.shared.EffectStamp;
import net.alex.guzhenren.item.gunext.form.shared.PathEffectForm;
import net.alex.guzhenren.item.gunext.form.shared.TimedEffects;
import net.alex.guzhenren.item.gunext.tag.GuAmplify;
import net.alex.guzhenren.item.gunext.tag.GuTagSet;
import net.alex.guzhenren.item.gunext.tag.GuType;
import net.alex.guzhenren.item.gunext.tag.GuUse;
import net.alex.guzhenren.registry.effect.ModEffects;
import org.jetbrains.annotations.Nullable;

/**
 * 空手远程气拳形态（{@link GuType#RANGED_PUNCH}）：力气蛊[Strength Qi Gu]限时允许空手朝触及距离外的目标打出气拳，从旧框架
 * {@code TimedBuffBehavior} 的力气部分迁入；出拳配对与发射在 {@link QiWaveService}。
 * <ul>
 *   <li>本蛊参数经构造传入：持续刻数（三转 60 秒）。气拳伤害为空手伤害 × {@code QiWaveService.RANGED_FACTOR}（0.5），列在
 *       具名数值 {@link #RANGED_FACTOR}。</li>
 *   <li>时长只经 {@code CastContext.scaleDuration}，不加永久兽力的时长加成（照旧）；仍在身时再催取较晚的到期时刻、不累加，
 *       律道道痕也由 {@code TimedEffects.grantBuff} 补。增益等级恒为 0，无形态拒绝。</li>
 *   <li>{@link #getMismatch}：行须主动用蛊、功倍标记只许无或 {@code duration}、持续刻数须为正。</li>
 * </ul>
 */

public final class RangedPunch extends SubForm implements PathEffectForm {

    public static final String DURATION_TICKS = "duration_ticks";
    public static final String RANGED_FACTOR = "ranged_factor";
    private final int durationTicks;

    public RangedPunch(int durationTicks) {
        super(GuType.RANGED_PUNCH);
        this.durationTicks = durationTicks;
    }

    //region declaration [声明]
    @Override
    public @Nullable String getMismatch(Rank rank, GuTagSet tags) {
        if (!tags.has(GuUse.ACTIVE)) return "opens a ranged punch on an active use but is not active";
        if (tags.amplify() != GuAmplify.NONE && tags.amplify() != GuAmplify.DURATION) {
            return "opens a ranged punch for a time but is amplified on " + tags.amplify();
        }
        return durationTicks > 0 ? null : "opens a ranged punch for no time";
    }

    @Override
    public EffectNumbers getNumbers(Rank rank) {
        return EffectNumbers.EMPTY.with(DURATION_TICKS, durationTicks)
                .with(RANGED_FACTOR, QiWaveService.RANGED_FACTOR);
    }

    @Override
    public EffectCarrier getCarrier() { return EffectCarrier.BODY; }

    @Override
    public PathMarks getEffectMarks(Rank rank) { return EffectStamp.getDefaultMarks(rank); }
    //endregion

    @Override
    public void apply(CastContext context) {
        TimedEffects.grantBuff(context, ModEffects.STRENGTH_QI_GU, 0, context.scaleDuration(durationTicks));
    }
}
