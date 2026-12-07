package net.alex.guzhenren.item.gunext.form.effect;

import java.util.Objects;
import net.alex.guzhenren.gameplay.aperture.Rank;
import net.alex.guzhenren.gameplay.body.BodyService;
import net.alex.guzhenren.gameplay.path.EffectCarrier;
import net.alex.guzhenren.gameplay.path.PathEffect;
import net.alex.guzhenren.gameplay.path.PathEffectService;
import net.alex.guzhenren.gameplay.path.PathMarks;
import net.alex.guzhenren.item.GuItem.Refusal;
import net.alex.guzhenren.item.gunext.form.CastContext;
import net.alex.guzhenren.item.gunext.form.EffectNumbers;
import net.alex.guzhenren.item.gunext.form.SubForm;
import net.alex.guzhenren.item.gunext.form.shared.EffectStamp;
import net.alex.guzhenren.item.gunext.form.shared.PathEffectForm;
import net.alex.guzhenren.item.gunext.form.shared.StateEffects;
import net.alex.guzhenren.item.gunext.form.shared.TimedEffects;
import net.alex.guzhenren.item.gunext.tag.GuAmplify;
import net.alex.guzhenren.item.gunext.tag.GuTagSet;
import net.alex.guzhenren.item.gunext.tag.GuType;
import net.alex.guzhenren.item.gunext.tag.GuUse;
import net.alex.guzhenren.registry.effect.ModPathEffectTypes;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Unit;
import org.jetbrains.annotations.Nullable;

/**
 * 临时僵尸化形态（{@link GuType#TEMPORARY_ZOMBIE}）：二至五转九只僵尸蛊（游僵、毛僵、跳僵与六只五转尸蛊）按住催动，限时
 * 化为僵尸，从旧框架 {@code ZombieBehavior} 迁入。
 * <ul>
 *   <li>本蛊参数经构造传入：尸种名（{@link #getEffectKey}，九只各不相同）与持续刻数（二至五转 2 / 4 / 6 / 8 分钟）；僵尸
 *       档位 = 转数减二（{@link #getZombieTier}），僵尸攻击加成 {@code 5 × 2^档位} 归 {@code AttackDamageService}。</li>
 *   <li>{@link #check} 只拒已是永久僵尸的玩家（{@link Refusal#CANNOT_USE}）；{@link #apply} 委托 {@link BodyService}：
 *       临时僵尸结束后 5 分钟复发窗口内再用任一僵尸蛊即转为永久僵尸（寿元设为 1 年）并提前返回，否则进入临时僵尸化。</li>
 *   <li>⚠ 复发窗口内的催动不被门槛拦下而是直接惩罚，两条分支共用的前置逻辑须写在分支判断之前。</li>
 *   <li>⚠ 形态键是尸种名而非档位：六只五转尸蛊同档，按档位反查只能取到先注册的那只（主会话裁定不许）。{@link #apply}
 *       把尸种名连同档位写进 {@code BodyData}（{@code zombieStrain}），{@code StateEffects.syncZombie} 按它找回本蛊挂流派
 *       效果；档位以具名数值 {@code StateEffects.ZOMBIE_TIER} 公开，供无来源时按档位回退。</li>
 *   <li>功倍：表上僵尸蛊无增幅标记（旧码为 {@code DURATION}，规则落差），时长仍经 {@code CastContext.scaleDuration} 读、
 *       律道道痕仍经 {@code TimedEffects.markAmplified} 补，无标记即原值、不补；{@link #getMismatch}：行须含
 *       {@code use/active}、不低于二转，功倍标记只许无或 {@code duration}。</li>
 * </ul>
 */

public final class TemporaryZombie extends SubForm implements PathEffectForm {

    private final String strain;
    private final int durationTicks;

    public TemporaryZombie(String strain, int durationTicks) {
        super(GuType.TEMPORARY_ZOMBIE);
        this.strain = Objects.requireNonNull(strain, "strain");
        this.durationTicks = durationTicks;
    }

    public static int getZombieTier(Rank rank) { return rank.ordinal() - Rank.TWO.ordinal(); }

    //region declaration [声明]
    @Override
    public @Nullable String getMismatch(Rank rank, GuTagSet tags) {
        if (!tags.has(GuUse.ACTIVE)) return "turns its holder on an active use but is not active";
        if (getZombieTier(rank) < 0) return "turns its holder only from " + Rank.TWO + " up";
        if (tags.amplify() != GuAmplify.NONE && tags.amplify() != GuAmplify.DURATION) {
            return "turns its holder for a while but is amplified on " + tags.amplify();
        }
        return null;
    }

    @Override
    public EffectNumbers getNumbers(Rank rank) {
        return EffectNumbers.EMPTY.with("duration_ticks", durationTicks)
                .with(StateEffects.ZOMBIE_TIER, getZombieTier(rank));
    }

    @Override
    public String getEffectKey() { return strain; }

    @Override
    public EffectCarrier getCarrier() { return EffectCarrier.BODY; }

    @Override
    public PathMarks getEffectMarks(Rank rank) { return EffectStamp.getDefaultMarks(rank); }
    //endregion

    //region active use [主动催动]
    @Override
    public @Nullable Refusal check(CastContext context) {
        return BodyService.isZombie(context.player()) ? new Refusal(Refusal.CANNOT_USE) : null;
    }

    @Override
    public void apply(CastContext context) {
        ServerPlayer player = context.player();
        int tier = getZombieTier(context.rank());
        if (BodyService.isWithinRelapseWindow(player)) {
            BodyService.turnZombie(player, tier, strain);
            return;
        }
        BodyService.enterTemporaryZombie(player, tier, strain, context.scaleDuration(durationTicks));
        PathEffect<Unit> worn = PathEffectService.find(player, ModPathEffectTypes.ZOMBIE);
        if (worn != null) TimedEffects.markAmplified(context, ModPathEffectTypes.ZOMBIE, worn.source());
    }
    //endregion
}
