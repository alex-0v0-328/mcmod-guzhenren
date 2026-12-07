package net.alex.guzhenren.item.gunext.form.effect;

import net.alex.guzhenren.gameplay.aperture.Rank;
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
 * 发光形态（{@link GuType#LIGHT}）：小光蛊[Little Light Gu]按住催动，限时让自身发光（流派效果 {@code LITTLE_LIGHT}），从旧
 * 框架子类宿主 {@code LittleLightGuItem} 迁入，不再单开宿主。
 * <ul>
 *   <li>本蛊参数经构造传入：持续刻数（120 秒）；功倍按表为 {@code #amplify/duration}，只经
 *       {@code CastContext.scaleDuration} 延长，律道道痕由 {@link TimedEffects#grantLight} 补。</li>
 *   <li>发光源是玩家自身：流派效果投影原版效果 {@code little_light_gu}，LambDynamicLights 的实体光源配置
 *       （{@code assets/guzhenren/dynamiclights/entity/little_light_gu_player.json}）按该效果匹配玩家，亮度 15；
 *       {@code TrackedEffectEvents} 把它补发给追踪者，别的玩家也看得到。未点亮时拿在手上不发光。</li>
 *   <li>效果仍在时再催动取较晚的到期时刻，不累加；物品栈不记任何点亮状态，到期由流派效果自然结束。</li>
 *   <li>{@link #getMismatch}：行须含 {@code use/active}，功倍标记只许无或 {@code duration}。</li>
 * </ul>
 */

public final class Light extends SubForm implements PathEffectForm {

    private final int durationTicks;

    public Light(int durationTicks) {
        super(GuType.LIGHT);
        this.durationTicks = durationTicks;
    }

    //region declaration [声明]
    @Override
    public @Nullable String getMismatch(Rank rank, GuTagSet tags) {
        if (!tags.has(GuUse.ACTIVE)) return "lights its holder on an active use but is not active";
        if (tags.amplify() != GuAmplify.NONE && tags.amplify() != GuAmplify.DURATION) {
            return "lights its holder for a while but is amplified on " + tags.amplify();
        }
        return null;
    }

    @Override
    public EffectNumbers getNumbers(Rank rank) { return EffectNumbers.EMPTY.with("duration_ticks", durationTicks); }

    @Override
    public EffectCarrier getCarrier() { return EffectCarrier.BODY; }

    @Override
    public PathMarks getEffectMarks(Rank rank) { return EffectStamp.getDefaultMarks(rank); }
    //endregion

    //region active use [主动催动]
    @Override
    public void apply(CastContext context) { TimedEffects.grantLight(context, context.scaleDuration(durationTicks)); }
    //endregion
}
