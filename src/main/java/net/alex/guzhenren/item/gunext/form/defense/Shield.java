package net.alex.guzhenren.item.gunext.form.defense;

import net.alex.guzhenren.gameplay.aperture.Rank;
import net.alex.guzhenren.gameplay.body.ShieldService;
import net.alex.guzhenren.gameplay.body.ShieldType;
import net.alex.guzhenren.gameplay.path.EffectCarrier;
import net.alex.guzhenren.gameplay.path.PathMarks;
import net.alex.guzhenren.item.gunext.form.CastContext;
import net.alex.guzhenren.item.gunext.form.EffectNumbers;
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
 * 护盾形态：给催动者自身升起一层限时护盾吸收伤害，现只有天蓬蛊[Heavenly Mugwort Gu]；各行在构造时带护盾种类、护盾点数
 * 与持续刻数。
 * <ul>
 *   <li>生效经 {@link ShieldService#raise} 升起该种护盾：同种再升整层换成满值新层、重置时长，不叠加；护盾点数经
 *       {@code CastContext.scaleShield}、时长经 {@code scaleDuration} 读功倍（只有行的功倍标记对上那一项才乘，天蓬蛊标
 *       护盾，故只乘点数）；持有石龟负力兽力的 ×1.5 由护盾升起事件在此之后再乘。</li>
 *   <li>护盾与流派效果的同步归 {@link TimedEffects}（升落事件），本类只在升起后经
 *       {@link TimedEffects#markShieldAmplified} 把功倍蛊的律道道痕补进效果；形态键为护盾种类（{@link #getEffectKey}），
 *       管线据此反查写它的蛊，同形态内须唯一。</li>
 *   <li>载体为肉体（{@link EffectCarrier#BODY}），道痕取默认 {@code EffectStamp.getDefaultMarks}；冷却 {@code 30 × (R + 1)}
 *       秒在 {@link GuType#SHIELD} 上。</li>
 *   <li>具名数值：{@link #POINTS}、{@link #DURATION}。启动校验（{@link #getMismatch}）：须主动用蛊，功倍标记只许无或
 *       {@code shield}，点数与时长须为正。</li>
 * </ul>
 */

public final class Shield extends SubForm implements PathEffectForm {

    public static final String POINTS = "shield_points";
    public static final String DURATION = "duration_ticks";
    private final ShieldType shield;
    private final float points;
    private final int durationTicks;

    public Shield(ShieldType shield, float points, int durationTicks) {
        super(GuType.SHIELD);
        this.shield = shield;
        this.points = points;
        this.durationTicks = durationTicks;
    }

    public ShieldType getShield() { return shield; }

    //region declaration [声明]
    @Override
    public Object getEffectKey() { return shield; }

    @Override
    public EffectNumbers getNumbers(Rank rank) {
        return EffectNumbers.EMPTY.with(POINTS, points).with(DURATION, durationTicks);
    }

    @Override
    public @Nullable String getMismatch(Rank rank, GuTagSet tags) {
        if (!tags.has(GuUse.ACTIVE)) return "raises a shield but is not used actively";
        if (tags.amplify() != GuAmplify.NONE && tags.amplify() != GuAmplify.SHIELD) {
            return "raises a shield but is amplified on " + tags.amplify();
        }
        if (points <= 0.0F) return "raises a shield of no points";
        return durationTicks > 0 ? null : "raises a shield that lasts no time";
    }

    @Override
    public EffectCarrier getCarrier() { return EffectCarrier.BODY; }

    @Override
    public PathMarks getEffectMarks(Rank rank) { return EffectStamp.getDefaultMarks(rank); }
    //endregion

    @Override
    public void apply(CastContext context) {
        ShieldService.raise(context.player(), shield, context.scaleShield(points),
                context.scaleDuration(durationTicks));
        TimedEffects.markShieldAmplified(context, shield);
    }
}
