package net.alex.guzhenren.item.gu.form.attack;

import net.alex.guzhenren.entity.projectile.MoonBladeEntity;
import net.alex.guzhenren.gameplay.aperture.Rank;
import net.alex.guzhenren.item.gu.form.CastContext;
import net.alex.guzhenren.item.gu.form.EffectNumbers;
import net.alex.guzhenren.item.gu.form.InputProfile;
import net.alex.guzhenren.item.gu.form.SubForm;
import net.alex.guzhenren.item.gu.form.attack.moonblade.MoonBladeDrive;
import net.alex.guzhenren.item.gu.tag.GuAmplify;
import net.alex.guzhenren.item.gu.tag.GuTagSet;
import net.alex.guzhenren.item.gu.tag.GuType;
import net.alex.guzhenren.item.gu.tag.GuUse;
import org.jetbrains.annotations.Nullable;

/**
 * 月刃形态：月光蛊[Moonlight Gu]、月芒蛊[Moonglow Gu]与血月蛊[Blood Moon Gu]共用，各行在构造时带弹射物变体与基础伤害；最长飞行距离
 * （月光 24、月芒 36、血月 48 格）随变体走，见 {@link MoonBladeEntity.Variant#maxDistance}。
 * <ul>
 *   <li>生效时沿视线射出一枚对应变体的 {@link MoonBladeEntity}；上下文参数是客户端上报的锁定目标实体 ID，经
 *       {@link MoonBladeDrive#resolveTarget} 复验通过即改沿弧线追踪该目标，没有参数（副手按住、宿主右键）或复验不过一律
 *       直飞。</li>
 *   <li>直接伤害经 {@code CastContext.scaleAttack} 计入功倍倍数（血月蛊的流血不在其内）；每催动一次扣 1 次增幅、落空也算，
 *       由催动流程扣。月刃不挂流派效果，不实现 {@code PathEffectForm}。</li>
 *   <li>操作方式为 {@link InputProfile#OWN_CHAIN}：主手右键轻点由客户端月刃输入发包，意图处理调
 *       {@code CastFlow.castInPlace(玩家, 主手, GuType.MOON_BLADE, 目标实体 ID)} 原地催动；冷却 0.5 秒在
 *       {@link GuType#MOON_BLADE} 上，形态不自带冷却。</li>
 *   <li>具名数值（{@link #getNumbers}）：{@link #DAMAGE}；会流血的变体另有 {@link #BLEEDING_TICKS}。启动校验
 *       （{@link #getMismatch}）：须主动用蛊，功倍标记只许攻击或无，伤害须为正。</li>
 * </ul>
 */

public final class MoonBlade extends SubForm {

    public static final String DAMAGE = "damage";
    public static final String BLEEDING_TICKS = "bleeding_ticks";
    private final MoonBladeEntity.Variant variant;
    private final float damage;

    public MoonBlade(MoonBladeEntity.Variant variant, float damage) {
        super(GuType.MOON_BLADE);
        this.variant = variant;
        this.damage = damage;
    }

    public MoonBladeEntity.Variant getVariant() { return variant; }

    public float getDamage() { return damage; }

    //region declaration [声明]
    @Override
    public InputProfile getInput() { return InputProfile.OWN_CHAIN; }

    @Override
    public EffectNumbers getNumbers(Rank rank) {
        EffectNumbers numbers = EffectNumbers.EMPTY.with(DAMAGE, damage);
        return variant.bleeds() ? numbers.with(BLEEDING_TICKS, MoonBladeEntity.BLEEDING_TICKS) : numbers;
    }

    @Override
    public @Nullable String getMismatch(Rank rank, GuTagSet tags) {
        if (!tags.has(GuUse.ACTIVE)) return "casts a moon blade but is not used actively";
        if (tags.amplify() != GuAmplify.NONE && tags.amplify() != GuAmplify.ATTACK) {
            return "casts a moon blade but is amplified on " + tags.amplify() + ", not on attacks";
        }
        return damage > 0.0F ? null : "casts a moon blade of no damage";
    }
    //endregion

    @Override
    public void apply(CastContext context) {
        MoonBladeEntity.shoot(context.player(), variant, context.scaleAttack(damage),
                MoonBladeDrive.resolveTarget(context.player(), variant, context.argument()));
    }
}
