package net.alex.guzhenren.item.gunext.form.effect;

import net.alex.guzhenren.gameplay.aperture.Rank;
import net.alex.guzhenren.gameplay.path.EffectCarrier;
import net.alex.guzhenren.gameplay.path.GuPath;
import net.alex.guzhenren.gameplay.path.PathEffectService;
import net.alex.guzhenren.gameplay.path.PathMarks;
import net.alex.guzhenren.gameplay.path.strength.AttackDamageService;
import net.alex.guzhenren.gameplay.path.strength.BigStrength;
import net.alex.guzhenren.gameplay.path.strength.PathStrengthData;
import net.alex.guzhenren.gameplay.path.strength.PathStrengthService;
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
import net.alex.guzhenren.registry.effect.ModPathEffectTypes;
import net.minecraft.server.level.ServerPlayer;
import org.jetbrains.annotations.Nullable;

/**
 * 限时力量点增幅形态（{@link GuType#TEMPORARY_STRENGTH}）：大力蛊[Big Strength Gu]限时给一份不分力道分支的力量点（大力
 * 状态 {@link BigStrength}），从旧框架 {@code BigStrengthBehavior} 迁入。
 * <ul>
 *   <li>只是临时力量点提升（Alex 定）：任何力道分支都可用，不计入兽力或人力分支、不与之互斥。</li>
 *   <li>本蛊参数经构造传入：力量点数（二转 32，即 {@code BigStrength.POINTS}）与持续刻数（二转 45 秒）。点数按 1 点 = 2
 *       道痕点写进流派效果 {@code BIG_STRENGTH} 的力道道痕（{@link #getEffectMarks}），结算从道痕反推，所以行的流派必须是
 *       力道。</li>
 *   <li>大力状态未结束时拒绝再催（{@link Refusal#EFFECT_ACTIVE}）；时长 = {@code CastContext.scaleDuration} + 永久兽力的
 *       时长加成（{@code PathStrengthService.getDurationBonus}）；写入后经 {@code TimedEffects.markAmplified} 补律道道痕，
 *       再调 {@code AttackDamageService.refresh} 重算攻击力。</li>
 *   <li>{@link #getMismatch}：行须主动用蛊、流派为力道、功倍标记只许无或 {@code duration}、点数与持续刻数须为正。</li>
 * </ul>
 */

public final class TemporaryStrength extends SubForm implements PathEffectForm {

    public static final String POINTS = "points";
    public static final String DURATION_TICKS = "duration_ticks";
    private final int points;
    private final int durationTicks;

    public TemporaryStrength(int points, int durationTicks) {
        super(GuType.TEMPORARY_STRENGTH);
        this.points = points;
        this.durationTicks = durationTicks;
    }

    //region declaration [声明]
    @Override
    public @Nullable String getMismatch(Rank rank, GuTagSet tags) {
        if (!tags.has(GuUse.ACTIVE)) return "lends strength points on an active use but is not active";
        if (tags.path() != GuPath.STRENGTH) return "lends strength points but is on the " + tags.path() + " path";
        if (tags.amplify() != GuAmplify.NONE && tags.amplify() != GuAmplify.DURATION) {
            return "lends strength points for a time but is amplified on " + tags.amplify();
        }
        if (points <= 0) return "lends no strength points";
        return durationTicks > 0 ? null : "lends strength points for no time";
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
        return BigStrength.isActive(context.player()) ? new Refusal(Refusal.EFFECT_ACTIVE) : null;
    }

    @Override
    public void apply(CastContext context) {
        ServerPlayer player = context.player();
        long endTick = player.level().getGameTime() + context.scaleDuration(durationTicks)
                + PathStrengthService.getDurationBonus(player);
        PathEffectService.apply(player,
                EffectStamp.of(context).create(ModPathEffectTypes.BIG_STRENGTH, endTick, BigStrength.State.INSTANCE));
        TimedEffects.markAmplified(context, ModPathEffectTypes.BIG_STRENGTH);
        AttackDamageService.refresh(player);
    }
    //endregion
}
