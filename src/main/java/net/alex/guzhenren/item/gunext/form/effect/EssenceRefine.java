package net.alex.guzhenren.item.gunext.form.effect;

import net.alex.guzhenren.gameplay.aperture.ApertureEssenceService;
import net.alex.guzhenren.gameplay.aperture.ApertureService;
import net.alex.guzhenren.gameplay.aperture.Rank;
import net.alex.guzhenren.gameplay.path.EffectCarrier;
import net.alex.guzhenren.gameplay.path.PathMarks;
import net.alex.guzhenren.item.GuItem.Refusal;
import net.alex.guzhenren.item.gunext.form.CastContext;
import net.alex.guzhenren.item.gunext.form.EffectNumbers;
import net.alex.guzhenren.item.gunext.form.SubForm;
import net.alex.guzhenren.item.gunext.form.shared.EffectStamp;
import net.alex.guzhenren.item.gunext.form.shared.PathEffectForm;
import net.alex.guzhenren.item.gunext.form.shared.StateEffects;
import net.alex.guzhenren.item.gunext.tag.GuAmplify;
import net.alex.guzhenren.item.gunext.tag.GuTagSet;
import net.alex.guzhenren.item.gunext.tag.GuType;
import net.alex.guzhenren.item.gunext.tag.GuUse;
import org.jetbrains.annotations.Nullable;

/**
 * 精炼空窍真元形态（{@link GuType#ESSENCE_REFINE}）：酒虫[Liquor Worm]一族按住催动，限时把空窍回复的普通真元精炼成高一阶的
 * 精炼真元（1 点精炼真元抵 2 点普通真元），从旧框架 {@code DistillBehavior} 迁入。
 * <ul>
 *   <li>本蛊参数经构造传入：持续刻数（一个游戏日 24,000 刻）；一至四转四只只差转数，流派效果
 *       {@code LIQUOR_DISTILLING} 的载荷档位 = 转数减一（{@link #getTier}），只用于图标。</li>
 *   <li>{@link #check}：主空窍转数须等于蛊的转数（{@link Refusal#RANK_MISMATCH}）；巅峰空窍不能精炼（照原著，Alex 定），
 *       空窍都在精炼时拒 {@link Refusal#EFFECT_ACTIVE}，余下空窍都在巅峰时拒 {@link Refusal#CANNOT_USE}。</li>
 *   <li>{@link #apply} 先调 {@code ApertureEssenceService.beginDistilling}（抽干普通真元、改道回复），再经
 *       {@link StateEffects#grantDistilling} 挂精炼状态真值；结束时剩余按 1:2 返还归服务。</li>
 *   <li>⚠ 精炼期间普通真元池按设计为空，任何以真元为门槛的逻辑须查可花费真元总量而非普通真元池。</li>
 *   <li>功倍：表上酒虫无增幅标记（旧码拒绝功倍），时长仍经 {@code CastContext.scaleDuration} 读，无标记即原值；
 *       {@link #getMismatch}：行须含 {@code use/active}，功倍标记只许无或 {@code duration}。</li>
 * </ul>
 */

public final class EssenceRefine extends SubForm implements PathEffectForm {

    private final int durationTicks;

    public EssenceRefine(int durationTicks) {
        super(GuType.ESSENCE_REFINE);
        this.durationTicks = durationTicks;
    }

    public static int getTier(Rank rank) { return rank.ordinal() - Rank.ONE.ordinal(); }

    //region declaration [声明]
    @Override
    public @Nullable String getMismatch(Rank rank, GuTagSet tags) {
        if (!tags.has(GuUse.ACTIVE)) return "refines essence on an active use but is not active";
        if (tags.amplify() != GuAmplify.NONE && tags.amplify() != GuAmplify.DURATION) {
            return "refines essence for a while but is amplified on " + tags.amplify();
        }
        return null;
    }

    @Override
    public EffectNumbers getNumbers(Rank rank) {
        return EffectNumbers.EMPTY.with("duration_ticks", durationTicks).with("tier", getTier(rank));
    }

    @Override
    public EffectCarrier getCarrier() { return EffectCarrier.BODY; }

    @Override
    public PathMarks getEffectMarks(Rank rank) { return EffectStamp.getDefaultMarks(rank); }
    //endregion

    //region active use [主动催动]
    @Override
    public @Nullable Refusal check(CastContext context) {
        if (ApertureService.getRank(context.player()) != context.rank()) return new Refusal(Refusal.RANK_MISMATCH);
        if (ApertureEssenceService.canDistill(context.player())) return null;
        return new Refusal(ApertureEssenceService.hasIdleAperture(context.player())
                ? Refusal.CANNOT_USE : Refusal.EFFECT_ACTIVE);
    }

    @Override
    public void apply(CastContext context) {
        ApertureEssenceService.beginDistilling(context.player());
        StateEffects.grantDistilling(context, getTier(context.rank()), context.scaleDuration(durationTicks));
    }
    //endregion
}
