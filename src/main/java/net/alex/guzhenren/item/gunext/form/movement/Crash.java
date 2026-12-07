package net.alex.guzhenren.item.gunext.form.movement;

import net.alex.guzhenren.gameplay.aperture.Rank;
import net.alex.guzhenren.gameplay.path.EffectCarrier;
import net.alex.guzhenren.gameplay.path.PathEffect;
import net.alex.guzhenren.gameplay.path.PathMarks;
import net.alex.guzhenren.gameplay.path.strength.PathStrengthService;
import net.alex.guzhenren.gameplay.path.timed.TimedBuff;
import net.alex.guzhenren.item.GuItem.Refusal;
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
import net.alex.guzhenren.registry.effect.ModEffects;
import net.minecraft.core.Holder;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffect;
import org.jetbrains.annotations.Nullable;

/**
 * 冲撞形态（{@link GuType#CRASH}）：横冲蛊[Horizontal Crash Gu]、直撞蛊[Vertical Crash Gu]与横冲直撞蛊[Charging Crash
 * Gu]限时放开 Alt + 移动键冲撞，从旧框架 {@code TimedBuffBehavior} 的冲撞部分迁入。
 * <ul>
 *   <li>本蛊参数经构造传入：冲撞方向 {@link Axis}（横冲 = 左右、直撞 = 前后、横冲直撞 = 全向，按表）决定挂哪个限时增益；
 *       增益等级（横冲、直撞 0，横冲直撞四 / 五转 3 / 4，只定再催的优先级与图标）；持续刻数（三至五转 60 / 75 / 90 秒）。
 *       冲撞本身（距离、破块、终点打击）与按方向放行在 {@code CrashDash} 与 {@code ClientIntents.canDash}，不归本类。</li>
 *   <li>时长 = {@code CastContext.scaleDuration}（功倍只乘蛊自身时长）+ 永久兽力的时长加成
 *       （{@code PathStrengthService.getDurationBonus}，如青牛 10 秒），律道道痕由 {@code TimedEffects.grantBuff} 补。</li>
 *   <li>再催：身上已有更高等级的同种增益时拒绝（{@link #isOutranked(int, int)}，{@link Refusal#EFFECT_ACTIVE}），免得
 *       低转蛊白扣费；同等级取剩余与新时长中较晚的到期、不累加，更高等级顶替，两者都由 {@code TimedEffects.grantBuff}
 *       按同来源同载荷判定。冷却 {@code 15 × (R + 1)} 秒在 {@link GuType#CRASH} 上，三只蛊共享。</li>
 *   <li>{@link #getMismatch}：行须主动用蛊、功倍标记只许无或 {@code duration}、持续刻数须为正。</li>
 * </ul>
 */

public final class Crash extends SubForm implements PathEffectForm {

    public static final String DURATION_TICKS = "duration_ticks";
    public static final String AMPLIFIER = "amplifier";
    private final Axis axis;
    private final int amplifier;
    private final int durationTicks;

    /** 冲撞放开的方向：左右（横冲）、前后（直撞）、全向（横冲直撞）。 */
    public enum Axis {

        LEFT_RIGHT,
        FORWARD_BACK,
        EVERY_WAY;

        public Holder<MobEffect> getEffect() {
            return switch (this) {
                case LEFT_RIGHT -> ModEffects.HORIZONTAL_CRASH_GU;
                case FORWARD_BACK -> ModEffects.VERTICAL_CRASH_GU;
                case EVERY_WAY -> ModEffects.CHARGING_CRASH_GU;
            };
        }
    }

    public Crash(Axis axis, int amplifier, int durationTicks) {
        super(GuType.CRASH);
        this.axis = axis;
        this.amplifier = amplifier;
        this.durationTicks = durationTicks;
    }

    public Axis getAxis() { return axis; }

    public static boolean isOutranked(int currentAmplifier, int amplifier) { return currentAmplifier > amplifier; }

    //region declaration [声明]
    @Override
    public @Nullable String getMismatch(Rank rank, GuTagSet tags) {
        if (!tags.has(GuUse.ACTIVE)) return "opens a crash on an active use but is not active";
        if (tags.amplify() != GuAmplify.NONE && tags.amplify() != GuAmplify.DURATION) {
            return "opens a crash for a time but is amplified on " + tags.amplify();
        }
        return durationTicks > 0 ? null : "opens a crash for no time";
    }

    @Override
    public EffectNumbers getNumbers(Rank rank) {
        return EffectNumbers.EMPTY.with(DURATION_TICKS, durationTicks).with(AMPLIFIER, amplifier);
    }

    @Override
    public EffectCarrier getCarrier() { return EffectCarrier.BODY; }

    @Override
    public PathMarks getEffectMarks(Rank rank) { return EffectStamp.getDefaultMarks(rank); }
    //endregion

    //region active use [主动催动]
    @Override
    public @Nullable Refusal check(CastContext context) {
        return isOutranked(context.player()) ? new Refusal(Refusal.EFFECT_ACTIVE) : null;
    }

    @Override
    public void apply(CastContext context) {
        ServerPlayer player = context.player();
        if (isOutranked(player)) return;

        int added = context.scaleDuration(durationTicks) + PathStrengthService.getDurationBonus(player);
        TimedEffects.grantBuff(context, axis.getEffect(), amplifier, added);
    }

    private boolean isOutranked(ServerPlayer player) {
        PathEffect<TimedBuff> current = TimedEffects.findBuff(player, axis.getEffect());
        return current != null && isOutranked(current.payload().amplifier(), amplifier);
    }
    //endregion
}
