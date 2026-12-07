package net.alex.guzhenren.item.gunext.form.effect;

import net.alex.guzhenren.gameplay.aperture.Rank;
import net.alex.guzhenren.gameplay.path.EffectCarrier;
import net.alex.guzhenren.gameplay.path.PathMarks;
import net.alex.guzhenren.gameplay.path.strength.AttackDamageService;
import net.alex.guzhenren.gameplay.path.strength.PathStrengthService;
import net.alex.guzhenren.gameplay.path.strength.StrengthCrit;
import net.alex.guzhenren.gameplay.path.strength.StrengthPathBranch;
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
import net.alex.guzhenren.item.gunext.tag.MortalRank;
import net.alex.guzhenren.registry.effect.ModEffects;
import net.minecraft.server.level.ServerPlayer;
import org.jetbrains.annotations.Nullable;

/**
 * 限时暴击率提升形态（{@link GuType#CRIT_BOOST}）：全力以赴蛊[All-Out Effort Gu]限时把力道暴击率[Crit Chance]抬到按转数
 * 定的档，从旧框架 {@code AllOutEffortBehavior} 迁入；自身不给力量点。
 * <ul>
 *   <li>三 / 四 / 五转为 80% / 90% / 100%，直接取代平时的 5% 加兽力加成、不累加；档位即增益等级
 *       {@link #getTier}（转数 − 1），暴击率由 {@code StrengthCrit.getChance} 经 {@code StrengthService.getAllOutTier} 读，
 *       本类只写增益。对冲撞无效（冲撞不掷暴击）。</li>
 *   <li>本蛊参数经构造传入：持续刻数（三至五转 60 / 75 / 90 秒）。时长 = {@code CastContext.scaleDuration} + 永久兽力的
 *       时长加成（{@code PathStrengthService.getDurationBonus}）；生效后调 {@code AttackDamageService.refresh}。</li>
 *   <li>拒绝：增益在身（{@link Refusal#EFFECT_ACTIVE}）；未入任何力道分支（既无永久兽力或人力、也无生效中的限时兽力，
 *       {@code all_out_needs_branch}，与蓄力一拳共用提示键）。</li>
 *   <li>⚠ 增益只作状态标记，绝不直接挂原版属性修饰，攻击力始终由 {@code AttackDamageService} 单一公式派生。</li>
 *   <li>{@link #getMismatch}：行须主动用蛊、三至五转（暴击率只有三档）、功倍标记只许无或 {@code duration}、持续刻数须为
 *       正。</li>
 * </ul>
 */

public final class CritBoost extends SubForm implements PathEffectForm {

    public static final String CRIT_CHANCE = "crit_chance";
    public static final String DURATION_TICKS = "duration_ticks";
    private static final String FAILED_NO_BRANCH = "guzhenren.item.failed.all_out_needs_branch";
    private final int durationTicks;

    public CritBoost(int durationTicks) {
        super(GuType.CRIT_BOOST);
        this.durationTicks = durationTicks;
    }

    public static int getTier(Rank rank) { return MortalRank.getNumber(rank) - 1; }

    //region declaration [声明]
    @Override
    public @Nullable String getMismatch(Rank rank, GuTagSet tags) {
        if (!tags.has(GuUse.ACTIVE)) return "raises the crit chance on an active use but is not active";
        if (rank.ordinal() < Rank.THREE.ordinal()) return "raises the crit chance below rank three, which has no grade";
        if (tags.amplify() != GuAmplify.NONE && tags.amplify() != GuAmplify.DURATION) {
            return "raises the crit chance for a time but is amplified on " + tags.amplify();
        }
        return durationTicks > 0 ? null : "raises the crit chance for no time";
    }

    @Override
    public EffectNumbers getNumbers(Rank rank) {
        return EffectNumbers.EMPTY.with(CRIT_CHANCE, StrengthCrit.getChance(getTier(rank), 0.0F))
                .with(DURATION_TICKS, durationTicks);
    }

    @Override
    public EffectCarrier getCarrier() { return EffectCarrier.BODY; }

    @Override
    public PathMarks getEffectMarks(Rank rank) { return EffectStamp.getDefaultMarks(rank); }
    //endregion

    //region active use [主动催动]
    @Override
    public @Nullable Refusal check(CastContext context) {
        ServerPlayer player = context.player();
        if (TimedEffects.hasBuff(player, ModEffects.ALL_OUT_EFFORT_GU)) return new Refusal(Refusal.EFFECT_ACTIVE);

        return PathStrengthService.getHeldBranch(player) != StrengthPathBranch.NORMAL
                ? null : new Refusal(FAILED_NO_BRANCH);
    }

    @Override
    public void apply(CastContext context) {
        ServerPlayer player = context.player();
        int ticks = context.scaleDuration(durationTicks) + PathStrengthService.getDurationBonus(player);
        TimedEffects.grantBuff(context, ModEffects.ALL_OUT_EFFORT_GU, getTier(context.rank()), ticks);
        AttackDamageService.refresh(player);
    }
    //endregion
}
