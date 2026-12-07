package net.alex.guzhenren.item.gunext.form.effect;

import net.alex.guzhenren.gameplay.aperture.Rank;
import net.alex.guzhenren.gameplay.path.EffectCarrier;
import net.alex.guzhenren.gameplay.path.PathMarks;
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
import net.minecraft.core.Holder;
import net.minecraft.world.effect.MobEffect;
import org.jetbrains.annotations.Nullable;

/**
 * 自身时间加速形态（{@link GuType#TIME_ACCELERATION}）：两更蛊[Second Watch Gu]、三更蛊[Third Watch Gu]一按即用，限时
 * 加快自身时间流速（流派效果 {@code WATCH_RATE}），从旧框架 {@code WatchBehavior} 迁入。
 * <ul>
 *   <li>本蛊参数经构造传入：时间流速效果（{@code WatchGuEffect}，每层倍率与层数上限在效果里：两更每层 ×2 至多 2 层，三更
 *       每层 ×3 至多 3 层）与持续刻数（5 分钟）；操作方式 {@link InputProfile#INSTANT}，0.5 秒防连点与扣 1 个归催动流程。</li>
 *   <li>⚠ 构造不解析效果持有者（{@code Holder.value}），纯单测可用未绑定的持有者；不是 {@code WatchGuEffect} 时
 *       {@code TimedEffects.grantWatch} 生效时当场类型转换失败。</li>
 *   <li>再催动由 {@link TimedEffects#grantWatch} 处理：同一只蛊加一层（不过上限）、结束时刻取较晚者，两更三更倍率相加；
 *       功倍按表为 {@code #amplify/duration}，只经 {@code CastContext.scaleDuration} 延长时长、不加层数，律道道痕由
 *       {@code grantWatch} 补。</li>
 *   <li>{@link #getMismatch}：行须含 {@code use/active}，功倍标记只许无或 {@code duration}。</li>
 * </ul>
 */

public final class TimeAcceleration extends SubForm implements PathEffectForm {

    private final Holder<MobEffect> rate;
    private final int durationTicks;

    public TimeAcceleration(Holder<MobEffect> rate, int durationTicks) {
        super(GuType.TIME_ACCELERATION);
        this.rate = rate;
        this.durationTicks = durationTicks;
    }

    //region declaration [声明]
    @Override
    public @Nullable String getMismatch(Rank rank, GuTagSet tags) {
        if (!tags.has(GuUse.ACTIVE)) return "speeds its holder's time on an active use but is not active";
        if (tags.amplify() != GuAmplify.NONE && tags.amplify() != GuAmplify.DURATION) {
            return "speeds time for a while but is amplified on " + tags.amplify();
        }
        return null;
    }

    @Override
    public EffectNumbers getNumbers(Rank rank) { return EffectNumbers.EMPTY.with("duration_ticks", durationTicks); }

    @Override
    public InputProfile getInput() { return InputProfile.INSTANT; }

    @Override
    public EffectCarrier getCarrier() { return EffectCarrier.BODY; }

    @Override
    public PathMarks getEffectMarks(Rank rank) { return EffectStamp.getDefaultMarks(rank); }
    //endregion

    //region active use [主动催动]
    @Override
    public void apply(CastContext context) {
        TimedEffects.grantWatch(context, rate, context.scaleDuration(durationTicks));
    }
    //endregion
}
