package net.alex.guzhenren.item.gunext.form.effect;

import net.alex.guzhenren.gameplay.aperture.Rank;
import net.alex.guzhenren.gameplay.path.EffectCarrier;
import net.alex.guzhenren.gameplay.path.PathEffectService;
import net.alex.guzhenren.gameplay.path.PathMarks;
import net.alex.guzhenren.gameplay.path.strength.HardshipStrength;
import net.alex.guzhenren.gameplay.path.strength.PathStrengthService;
import net.alex.guzhenren.gameplay.path.strength.StrengthPathBranch;
import net.alex.guzhenren.item.gunext.form.EffectNumbers;
import net.alex.guzhenren.item.gunext.form.PassiveContext;
import net.alex.guzhenren.item.gunext.form.PassiveStacking;
import net.alex.guzhenren.item.gunext.form.SubForm;
import net.alex.guzhenren.item.gunext.form.shared.EffectStamp;
import net.alex.guzhenren.item.gunext.form.shared.PathEffectForm;
import net.alex.guzhenren.item.gunext.tag.GuAmplify;
import net.alex.guzhenren.item.gunext.tag.GuTagSet;
import net.alex.guzhenren.item.gunext.tag.GuType;
import net.alex.guzhenren.item.gunext.tag.GuUse;
import net.alex.guzhenren.registry.effect.ModPathEffectTypes;
import net.minecraft.server.level.ServerPlayer;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/**
 * 血量越低伤害越高形态（{@link GuType#HARDSHIP_STRENGTH}）：苦力蛊[Hardship Strength Gu]只有被动，受伤低于 75% 且已入
 * 力道分支时自动开启一段苦力窗口（流派效果 {@code HARDSHIP_STRENGTH}），从旧框架 {@code HardshipBehavior} 与
 * {@code AutoUse} 迁入；伤势档位与伤害倍率的结算仍在玩法层的规则类 {@link HardshipStrength}。
 * <ul>
 *   <li>本蛊参数经构造传入：窗口刻数（四转 25 秒，另加永久兽力时长加成 {@code PathStrengthService.getDurationBonus}）；
 *       冷却 60 秒在 {@link GuType} 上。</li>
 *   <li>被动：{@link #getStacking} 取基类默认 {@link PassiveStacking#HIGHEST_ONLY}；{@link #canStartPassive} 要求活着、
 *       生命低于 75%、身上没有在走的苦力窗口，且持有力道分支（人力钧力流或兽力虚影流，含生效中的限时兽力，
 *       {@code PathStrengthService.getHeldBranch} 不为 {@code NORMAL}）。扫描、扣费、记次、冷却都归被动引擎。</li>
 *   <li>窗口不随生命回升提前结束，回到 75% 以上只暂停加成；窗口一经开启即与蛊脱钩，蛊被拿走或饿死照常走完。</li>
 *   <li>⚠ {@link #tick} 是逐刻入口（整合时由 {@code lifecycle.PlayerTickEvents} 每刻调，取代旧 {@code AutoUse.tick} 的
 *       苦力部分）：玩家死亡或濒死时当即移除窗口与它的伤害加成。</li>
 *   <li>{@link #getMismatch}：行须只有 {@code use/passive}（不含主动与灌注），且无功倍标记（被动不读增幅，挂了也会被
 *       白扣）。</li>
 * </ul>
 */

public final class HardshipStrengthForm extends SubForm implements PathEffectForm {

    private final int durationTicks;

    public HardshipStrengthForm(int durationTicks) {
        super(GuType.HARDSHIP_STRENGTH);
        this.durationTicks = durationTicks;
    }

    //region declaration [声明]
    @Override
    public @Nullable String getMismatch(Rank rank, GuTagSet tags) {
        if (!tags.has(GuUse.PASSIVE) || tags.has(GuUse.ACTIVE) || tags.has(GuUse.INFUSE)) {
            return "starts on its own but is not passive only";
        }
        return tags.amplify() == GuAmplify.NONE ? null : "starts on its own but is amplified on " + tags.amplify();
    }

    @Override
    public EffectNumbers getNumbers(Rank rank) {
        return EffectNumbers.EMPTY.with("duration_ticks", durationTicks)
                .with("start_below", HardshipStrength.START_BELOW);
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
        return !player.isDeadOrDying()
                && HardshipStrength.isHurt(player.getHealth(), player.getMaxHealth())
                && PathEffectService.find(player, ModPathEffectTypes.HARDSHIP_STRENGTH) == null
                && PathStrengthService.getHeldBranch(player) != StrengthPathBranch.NORMAL;
    }

    @Override
    public void tickPassive(PassiveContext context) {
        ServerPlayer player = context.player();
        EffectStamp stamp = EffectStamp.of(context);

        long endTick = player.level().getGameTime() + durationTicks + PathStrengthService.getDurationBonus(player);
        PathEffectService.apply(player, stamp.create(ModPathEffectTypes.HARDSHIP_STRENGTH, endTick,
                HardshipStrength.State.INSTANCE));
    }
    //endregion

    public static void tick(@NotNull ServerPlayer player) {
        if (player.isDeadOrDying() && PathEffectService.find(player, ModPathEffectTypes.HARDSHIP_STRENGTH) != null) {
            PathEffectService.removeType(player, ModPathEffectTypes.HARDSHIP_STRENGTH);
        }
    }
}
