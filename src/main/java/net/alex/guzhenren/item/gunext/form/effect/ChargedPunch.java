package net.alex.guzhenren.item.gunext.form.effect;

import net.alex.guzhenren.gameplay.aperture.Rank;
import net.alex.guzhenren.gameplay.path.EffectCarrier;
import net.alex.guzhenren.gameplay.path.PathMarks;
import net.alex.guzhenren.gameplay.path.strength.PathStrengthService;
import net.alex.guzhenren.gameplay.path.strength.StrengthPathBranch;
import net.alex.guzhenren.item.GuItem.Refusal;
import net.alex.guzhenren.item.gunext.form.CastContext;
import net.alex.guzhenren.item.gunext.form.EffectNumbers;
import net.alex.guzhenren.item.gunext.form.SubForm;
import net.alex.guzhenren.item.gunext.form.effect.punch.ChargedPunchStrike;
import net.alex.guzhenren.item.gunext.form.shared.EffectStamp;
import net.alex.guzhenren.item.gunext.form.shared.PathEffectForm;
import net.alex.guzhenren.item.gunext.form.shared.TimedEffects;
import net.alex.guzhenren.item.gunext.tag.GuAmplify;
import net.alex.guzhenren.item.gunext.tag.GuTagSet;
import net.alex.guzhenren.item.gunext.tag.GuType;
import net.alex.guzhenren.item.gunext.tag.GuUse;
import net.alex.guzhenren.item.gunext.tag.MortalRank;
import net.alex.guzhenren.registry.effect.ModEffects;
import net.minecraft.core.Holder;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffect;
import org.jetbrains.annotations.Nullable;

/**
 * 蓄力一拳形态（{@link GuType#CHARGED_PUNCH}）：蓄力蛊[Store Strength Gu]限时允许空手蓄力、惯力蛊[Habitual Strength Gu]
 * 限时允许可移动蓄力，从旧框架 {@code StoreStrengthBehavior} 迁入；松手出拳的结算在 {@link ChargedPunchStrike}。
 * <ul>
 *   <li>本蛊参数经构造传入：可否移动蓄力（{@link #isMobile}，定挂 {@code STORE_STRENGTH_GU} 还是
 *       {@code HABITUAL_STRENGTH_GU}）与持续刻数（三转 60 秒、四转 75 秒）。增益等级为档位（转数 − 1）。</li>
 *   <li>时长只经 {@code CastContext.scaleDuration}，不加永久兽力的时长加成（照旧）；律道道痕由
 *       {@code TimedEffects.grantBuff} 补。蓄力进度、起蓄与松手规则在 {@code StoreStrength}。</li>
 *   <li>拒绝：同种增益在身（{@link Refusal#EFFECT_ACTIVE}）；未入任何力道分支（{@code all_out_needs_branch}，与全力以赴蛊
 *       共用提示键）。</li>
 *   <li>{@link #getMismatch}：行须主动用蛊、功倍标记只许无或 {@code duration}、持续刻数须为正。</li>
 * </ul>
 */

public final class ChargedPunch extends SubForm implements PathEffectForm {

    public static final String DURATION_TICKS = "duration_ticks";
    private static final String FAILED_NO_BRANCH = "guzhenren.item.failed.all_out_needs_branch";
    private final boolean mobile;
    private final int durationTicks;

    public ChargedPunch(boolean mobile, int durationTicks) {
        super(GuType.CHARGED_PUNCH);
        this.mobile = mobile;
        this.durationTicks = durationTicks;
    }

    public boolean isMobile() { return mobile; }

    public Holder<MobEffect> getBuff() { return mobile ? ModEffects.HABITUAL_STRENGTH_GU : ModEffects.STORE_STRENGTH_GU; }

    //region declaration [声明]
    @Override
    public @Nullable String getMismatch(Rank rank, GuTagSet tags) {
        if (!tags.has(GuUse.ACTIVE)) return "opens a charged punch on an active use but is not active";
        if (tags.amplify() != GuAmplify.NONE && tags.amplify() != GuAmplify.DURATION) {
            return "opens a charged punch for a time but is amplified on " + tags.amplify();
        }
        return durationTicks > 0 ? null : "opens a charged punch for no time";
    }

    @Override
    public EffectNumbers getNumbers(Rank rank) { return EffectNumbers.EMPTY.with(DURATION_TICKS, durationTicks); }

    @Override
    public EffectCarrier getCarrier() { return EffectCarrier.BODY; }

    @Override
    public PathMarks getEffectMarks(Rank rank) { return EffectStamp.getDefaultMarks(rank); }
    //endregion

    //region active use [主动催动]
    @Override
    public @Nullable Refusal check(CastContext context) {
        ServerPlayer player = context.player();
        if (TimedEffects.hasBuff(player, getBuff())) return new Refusal(Refusal.EFFECT_ACTIVE);

        return PathStrengthService.getHeldBranch(player) != StrengthPathBranch.NORMAL
                ? null : new Refusal(FAILED_NO_BRANCH);
    }

    @Override
    public void apply(CastContext context) {
        TimedEffects.grantBuff(context, getBuff(), MortalRank.getNumber(context.rank()) - 1,
                context.scaleDuration(durationTicks));
    }
    //endregion
}
