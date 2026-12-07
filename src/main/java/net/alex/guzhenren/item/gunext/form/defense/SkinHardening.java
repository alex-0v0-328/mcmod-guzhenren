package net.alex.guzhenren.item.gunext.form.defense;

import net.alex.guzhenren.gameplay.aperture.Rank;
import net.alex.guzhenren.gameplay.body.BodyService;
import net.alex.guzhenren.gameplay.body.Skin;
import net.alex.guzhenren.gameplay.body.SkinService;
import net.alex.guzhenren.gameplay.path.EffectCarrier;
import net.alex.guzhenren.gameplay.path.PathMarks;
import net.alex.guzhenren.item.GuItem.Refusal;
import net.alex.guzhenren.item.gunext.form.CastContext;
import net.alex.guzhenren.item.gunext.form.EffectNumbers;
import net.alex.guzhenren.item.gunext.form.SubForm;
import net.alex.guzhenren.item.gunext.form.shared.EffectStamp;
import net.alex.guzhenren.item.gunext.form.shared.GradeGate;
import net.alex.guzhenren.item.gunext.form.shared.PathEffectForm;
import net.alex.guzhenren.item.gunext.form.shared.TimedEffects;
import net.alex.guzhenren.item.gunext.tag.GuAmplify;
import net.alex.guzhenren.item.gunext.tag.GuTagSet;
import net.alex.guzhenren.item.gunext.tag.GuType;
import net.alex.guzhenren.item.gunext.tag.GuUse;
import net.minecraft.server.level.ServerPlayer;
import org.jetbrains.annotations.Nullable;

/**
 * 临时换皮形态：限时把催动者的皮肤换成玉系皮，每次受击减固定伤害，现有玉皮蛊[Jade Skin Gu]与白玉蛊[White Jade Gu]；各行
 * 在构造时带皮肤与持续刻数。永久换皮是道痕蚀刻类的皮肤强化，不在此形态。
 * <ul>
 *   <li>门槛（{@link #check}）委托 {@link Skin#canReplace}：限时皮只能替换原生皮，所以玉皮与白玉皮互不替换、不续期，与
 *       蚀刻的永久皮互相阻挡（表：与皮肤强化互斥）；经 {@link GradeGate} 被拒，与炼体蚀刻同一个键。</li>
 *   <li>生效经 {@link BodyService#wearSkin} 写皮肤，时长经 {@code CastContext.scaleDuration} 读功倍；随后经
 *       {@link TimedEffects#markSkinAmplified} 补功倍蛊的律道道痕，再立即 {@link SkinService#tickSkin} 投影状态，HUD 不必
 *       等下一轮心跳。皮肤与流派效果的同步归 {@link TimedEffects}（穿脱事件），形态键为皮肤（{@link #getEffectKey}），
 *       同形态内须唯一。</li>
 *   <li>载体为肉体（{@link EffectCarrier#BODY}），道痕取默认 {@code EffectStamp.getDefaultMarks}；冷却 {@code 30 × (R + 1)}
 *       秒在 {@link GuType#SKIN_HARDENING} 上。</li>
 *   <li>具名数值：{@link #DAMAGE_REDUCTION}、{@link #DURATION}。启动校验（{@link #getMismatch}）：须主动用蛊，功倍标记只许
 *       时长或无，皮肤须为限时皮，时长须为正。</li>
 * </ul>
 */

public final class SkinHardening extends SubForm implements PathEffectForm {

    public static final String DAMAGE_REDUCTION = "damage_reduction";
    public static final String DURATION = "duration_ticks";
    private final Skin skin;
    private final int durationTicks;

    public SkinHardening(Skin skin, int durationTicks) {
        super(GuType.SKIN_HARDENING);
        this.skin = skin;
        this.durationTicks = durationTicks;
    }

    public Skin getSkin() { return skin; }

    public int getDurationTicks() { return durationTicks; }

    //region declaration [声明]
    @Override
    public Object getEffectKey() { return skin; }

    @Override
    public EffectNumbers getNumbers(Rank rank) {
        return EffectNumbers.EMPTY.with(DAMAGE_REDUCTION, skin.getDamageReduction()).with(DURATION, durationTicks);
    }

    @Override
    public @Nullable String getMismatch(Rank rank, GuTagSet tags) {
        if (!tags.has(GuUse.ACTIVE)) return "hardens the skin but is not used actively";
        if (tags.amplify() != GuAmplify.NONE && tags.amplify() != GuAmplify.DURATION) {
            return "hardens the skin but is amplified on " + tags.amplify() + ", not on the duration";
        }
        if (!skin.isTimed()) return "hardens into " + skin + ", a permanent skin that skin enhancement carves";
        return durationTicks > 0 ? null : "hardens the skin for no time";
    }

    @Override
    public EffectCarrier getCarrier() { return EffectCarrier.BODY; }

    @Override
    public PathMarks getEffectMarks(Rank rank) { return EffectStamp.getDefaultMarks(rank); }
    //endregion

    //region casting [催动]
    @Override
    public @Nullable Refusal check(CastContext context) {
        return GradeGate.check(skin, BodyService.getSkin(context.player()));
    }

    @Override
    public void apply(CastContext context) {
        ServerPlayer player = context.player();
        BodyService.wearSkin(player, skin, context.scaleDuration(durationTicks));
        TimedEffects.markSkinAmplified(context);
        SkinService.tickSkin(player);
    }
    //endregion
}
