package net.alex.guzhenren.item.gunext.form.restore;

import net.alex.guzhenren.gameplay.aperture.Rank;
import net.alex.guzhenren.gameplay.path.EffectCarrier;
import net.alex.guzhenren.gameplay.path.PathEffect;
import net.alex.guzhenren.gameplay.path.PathEffectService;
import net.alex.guzhenren.gameplay.path.PathMarks;
import net.alex.guzhenren.gameplay.path.strength.HardshipStrength;
import net.alex.guzhenren.gameplay.path.strength.PathStrengthService;
import net.alex.guzhenren.gameplay.path.strength.SelfRelianceHeal;
import net.alex.guzhenren.gameplay.path.strength.StrengthService;
import net.alex.guzhenren.item.gunext.form.EffectNumbers;
import net.alex.guzhenren.item.gunext.form.PassiveContext;
import net.alex.guzhenren.item.gunext.form.PassiveStacking;
import net.alex.guzhenren.item.gunext.form.SubForm;
import net.alex.guzhenren.item.gunext.form.shared.EffectStamp;
import net.alex.guzhenren.item.gunext.form.shared.PathEffectForm;
import net.alex.guzhenren.item.gunext.row.GuRow;
import net.alex.guzhenren.item.gunext.tag.GuAmplify;
import net.alex.guzhenren.item.gunext.tag.GuTagSet;
import net.alex.guzhenren.item.gunext.tag.GuType;
import net.alex.guzhenren.item.gunext.tag.GuUse;
import net.alex.guzhenren.registry.effect.ModPathEffectTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/**
 * 自力更生形态（{@link GuType#SELF_RELIANCE}）：自力更生蛊[Self Reliance Gu]只有被动，受伤低于 75% 时自动开启一段
 * 持续自愈窗口（流派效果 {@code SELF_RELIANCE}，载荷记档位），从旧框架 {@code SelfRelianceBehavior} 与
 * {@code AutoUse} 迁入。
 * <ul>
 *   <li>本蛊参数经构造传入：档位（二至四转 1 / 2 / 3）、每跳回血占最大生命的比例（0.03 / 0.04 / 0.05）、窗口
 *       刻数（15 / 20 / 25 秒，另加永久兽力时长加成 {@code PathStrengthService.getDurationBonus}）；冷却 60 秒在
 *       {@link GuType} 上。</li>
 *   <li>被动：{@link #getStacking} 取基类默认 {@link PassiveStacking#HIGHEST_ONLY}；{@link #canStartPassive} 要求活着、
 *       生命低于 75%（{@code HardshipStrength.isHurt}）且身上没有在走的自力更生窗口；扫描、扣费、记次、冷却都归被动
 *       引擎。</li>
 *   <li>窗口内由 {@link #tick} 每 {@link #PULSE_TICKS} 刻回一次血：{@code 每跳比例 × 曲线 × 力量系数 × 最大生命}，
 *       截到 75% 为止。曲线 {@link #getCurve}：生命不高于 40% 为 1，40% 到 75% 线性降到 {@link #FLOOR}（0.25）；
 *       力量系数 {@link #getStrengthFactor} = {@code clamp(0.5 + 总力量点 ÷ 200, 0.5, 1.5)}，每跳现取。生命回到
 *       75% 以上只空转，窗口照常计时；单次治疗被外部取消不终止窗口。</li>
 *   <li>⚠ {@link #tick} 是逐刻入口（整合时由 {@code lifecycle.PlayerTickEvents} 每刻调，取代旧
 *       {@code AutoUse.tick} 的自力更生部分）：玩家死亡或濒死时当即移除窗口；写窗口的蛊已不是自力更生形态时也移除。
 *       窗口一经开启即与蛊脱钩，蛊被拿走或饿死照常走完。</li>
 *   <li>{@link #getMismatch}：行须只有 {@code use/passive}（不含主动与灌注），且无功倍标记（被动不读增幅，挂了也会被
 *       白扣）。</li>
 * </ul>
 */

public final class SelfReliance extends SubForm implements PathEffectForm {

    public static final int PULSE_TICKS = 5;
    public static final float FULL_PULSE_BELOW = 0.40F;
    public static final float FLOOR = 0.25F;
    public static final float MIN_STRENGTH_FACTOR = 0.5F;
    public static final float MAX_STRENGTH_FACTOR = 1.5F;
    public static final float POINTS_PER_FACTOR = 200.0F;
    private final int grade;
    private final float pulseHeal;
    private final int durationTicks;

    public SelfReliance(int grade, float pulseHeal, int durationTicks) {
        super(GuType.SELF_RELIANCE);
        this.grade = grade;
        this.pulseHeal = pulseHeal;
        this.durationTicks = durationTicks;
    }

    //region declaration [声明]
    @Override
    public @Nullable String getMismatch(Rank rank, GuTagSet tags) {
        if (!tags.has(GuUse.PASSIVE) || tags.has(GuUse.ACTIVE) || tags.has(GuUse.INFUSE)) {
            return "heals on its own but is not passive only";
        }
        return tags.amplify() == GuAmplify.NONE ? null : "starts on its own but is amplified on " + tags.amplify();
    }

    @Override
    public EffectNumbers getNumbers(Rank rank) {
        return EffectNumbers.EMPTY.with("grade", grade).with("pulse_heal", pulseHeal)
                .with("duration_ticks", durationTicks).with("pulse_ticks", PULSE_TICKS);
    }

    @Override
    public EffectCarrier getCarrier() { return EffectCarrier.BODY; }

    @Override
    public PathMarks getEffectMarks(Rank rank) { return EffectStamp.getDefaultMarks(rank); }
    //endregion

    //region passive use [被动]
    @Override
    public boolean canStartPassive(PassiveContext context) {
        ServerPlayer player = context.player();
        return isHurt(player) && PathEffectService.find(player, ModPathEffectTypes.SELF_RELIANCE) == null;
    }

    @Override
    public void tickPassive(PassiveContext context) {
        ServerPlayer player = context.player();
        EffectStamp stamp = EffectStamp.of(context);

        long endTick = player.level().getGameTime() + durationTicks + PathStrengthService.getDurationBonus(player);
        PathEffectService.apply(player, stamp.create(ModPathEffectTypes.SELF_RELIANCE, endTick,
                new SelfRelianceHeal(grade)));
    }
    //endregion

    //region the heal window [自愈窗口]
    public static void tick(@NotNull ServerPlayer player) {
        PathEffect<SelfRelianceHeal> heal = PathEffectService.find(player, ModPathEffectTypes.SELF_RELIANCE);
        if (heal == null) return;

        if (player.isDeadOrDying()) {
            PathEffectService.removeType(player, ModPathEffectTypes.SELF_RELIANCE);
            return;
        }
        if (player.tickCount % PULSE_TICKS != 0) return;

        SelfReliance form = find(heal.source());
        if (form == null) {
            PathEffectService.removeType(player, ModPathEffectTypes.SELF_RELIANCE);
        } else if (isHurt(player)) {
            form.mend(player);
        }
    }

    public static float getCurve(float health, float maxHealth) {
        float full = maxHealth * FULL_PULSE_BELOW;
        if (health <= full) return 1.0F;

        float fall = Math.min(1.0F, (health - full) / (maxHealth * HardshipStrength.START_BELOW - full));
        return 1.0F - fall * (1.0F - FLOOR);
    }

    public static float getStrengthFactor(int totalPoints) {
        return Mth.clamp(MIN_STRENGTH_FACTOR + totalPoints / POINTS_PER_FACTOR, MIN_STRENGTH_FACTOR,
                MAX_STRENGTH_FACTOR);
    }

    private static boolean isHurt(Player player) {
        return !player.isDeadOrDying() && HardshipStrength.isHurt(player.getHealth(), player.getMaxHealth());
    }

    private static @Nullable SelfReliance find(ResourceLocation source) {
        GuRow row = GuRow.of(BuiltInRegistries.ITEM.get(source).getDefaultInstance());
        return row != null && row.getForm() instanceof SelfReliance form ? form : null;
    }

    private void mend(ServerPlayer player) {
        float max = player.getMaxHealth();
        float health = player.getHealth();
        float strength = getStrengthFactor(StrengthService.getStrengthPoints(player));
        player.heal(Math.min(pulseHeal * getCurve(health, max) * strength * max,
                max * HardshipStrength.START_BELOW - health));
    }
    //endregion
}
