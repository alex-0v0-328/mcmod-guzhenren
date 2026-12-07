package net.alex.guzhenren.item.gunext.form.effect;

import net.alex.guzhenren.gameplay.aperture.Rank;
import net.alex.guzhenren.gameplay.mind.MindService;
import net.alex.guzhenren.gameplay.mind.ThoughtTag;
import net.alex.guzhenren.gameplay.path.EffectCarrier;
import net.alex.guzhenren.gameplay.path.PathEffectType;
import net.alex.guzhenren.gameplay.path.PathMarks;
import net.alex.guzhenren.gameplay.path.timed.TimedBuff;
import net.alex.guzhenren.item.gunext.form.CastContext;
import net.alex.guzhenren.item.gunext.form.EffectNumbers;
import net.alex.guzhenren.item.gunext.form.InputProfile;
import net.alex.guzhenren.item.gunext.form.SubForm;
import net.alex.guzhenren.item.gunext.form.shared.EffectStamp;
import net.alex.guzhenren.item.gunext.form.shared.PathEffectForm;
import net.alex.guzhenren.item.gunext.form.shared.StateEffects;
import net.alex.guzhenren.item.gunext.tag.GuAmplify;
import net.alex.guzhenren.item.gunext.tag.GuTagSet;
import net.alex.guzhenren.item.gunext.tag.GuType;
import net.alex.guzhenren.item.gunext.tag.GuUse;
import net.alex.guzhenren.registry.effect.ModEffects;
import net.alex.guzhenren.registry.effect.ModPathEffectTypes;
import net.minecraft.core.Holder;
import net.minecraft.world.effect.MobEffect;
import org.jetbrains.annotations.Nullable;

/**
 * 脑海念头增加形态（{@link GuType#THOUGHT_GENERATION}）：随意蛊[Casual Gu]与恶念蛊[Malicious Thought Gu]一按即用，限时
 * 往自身脑海加念头，只有这一个作用（Alex 定）；从旧框架 {@code ThoughtBehavior} 与 {@code ThoughtBurstBehavior} 合并迁入。
 * <ul>
 *   <li>两种念头（{@link Kind}）各有流派效果与原版效果：随意 {@code CASUAL_THOUGHT}，每秒 +1–100（一转）/ +100–200（二转）
 *       自然念；恶念 {@code MALICIOUS_THOUGHT}，每秒 2 / 20 / 200 / 2,000 恶念（二至五转），每秒量在效果类里。效果等级 =
 *       转数减该种最低转（{@link #getLevel}）。</li>
 *   <li>本蛊参数经工厂传入：持续刻数（10 秒）；恶念另有催动瞬间的恶念量（二至五转 64 / 640 / 6,400 / 64,000，五转可当场
 *       爆脑致死），先灌瞬间量再挂效果。操作方式 {@link InputProfile#INSTANT}，0.5 秒防连点与扣 1 个归催动流程。</li>
 *   <li>功倍按表两者都是 {@code #amplify/duration}（旧码恶念拒绝功倍，规则落差）：只经 {@code CastContext.scaleDuration}
 *       延长时长，瞬间量与每秒量不增幅。再催动由 {@link StateEffects#grantThought} 处理：同种念头只留一个来源，同来源取
 *       较晚的结束时刻，不叠加。</li>
 *   <li>{@link #getMismatch}：行须含 {@code use/active}，转数不低于该种最低转，功倍标记只许无或 {@code duration}。</li>
 * </ul>
 */

public final class ThoughtGeneration extends SubForm implements PathEffectForm {

    private final Kind kind;
    private final long burstThoughts;
    private final int durationTicks;

    /** 念头的种类：最低转与瞬间灌入时用的念头标签；流派效果与原版效果在方法里取，免得类加载就碰注册对象。 */
    public enum Kind {

        CASUAL(Rank.ONE),
        MALICIOUS(Rank.TWO);

        private final Rank lowestRank;

        Kind(Rank lowestRank) { this.lowestRank = lowestRank; }

        public Rank getLowestRank() { return lowestRank; }

        public ThoughtTag getBurstTag() { return this == CASUAL ? ThoughtTag.NATURAL : ThoughtTag.EVIL; }

        public PathEffectType<TimedBuff> getPathEffect() {
            return this == CASUAL ? ModPathEffectTypes.CASUAL_THOUGHT : ModPathEffectTypes.MALICIOUS_THOUGHT;
        }

        public Holder<MobEffect> getEffect() {
            return this == CASUAL ? ModEffects.CASUAL_GU : ModEffects.MALICIOUS_THOUGHT_GU;
        }
    }

    private ThoughtGeneration(Kind kind, long burstThoughts, int durationTicks) {
        super(GuType.THOUGHT_GENERATION);
        this.kind = kind;
        this.burstThoughts = burstThoughts;
        this.durationTicks = durationTicks;
    }

    public static ThoughtGeneration casual(int durationTicks) {
        return new ThoughtGeneration(Kind.CASUAL, 0L, durationTicks);
    }

    public static ThoughtGeneration malicious(long burstThoughts, int durationTicks) {
        return new ThoughtGeneration(Kind.MALICIOUS, burstThoughts, durationTicks);
    }

    public int getLevel(Rank rank) { return rank.ordinal() - kind.getLowestRank().ordinal(); }

    //region declaration [声明]
    @Override
    public @Nullable String getMismatch(Rank rank, GuTagSet tags) {
        if (!tags.has(GuUse.ACTIVE)) return "adds thoughts on an active use but is not active";
        if (getLevel(rank) < 0) return "adds " + kind + " thoughts only from " + kind.getLowestRank() + " up";
        if (tags.amplify() != GuAmplify.NONE && tags.amplify() != GuAmplify.DURATION) {
            return "adds thoughts for a while but is amplified on " + tags.amplify();
        }
        return null;
    }

    @Override
    public EffectNumbers getNumbers(Rank rank) {
        EffectNumbers numbers = EffectNumbers.EMPTY.with("duration_ticks", durationTicks)
                .with("effect_level", getLevel(rank));
        return burstThoughts > 0L ? numbers.with("burst_thoughts", burstThoughts) : numbers;
    }

    @Override
    public InputProfile getInput() { return InputProfile.INSTANT; }

    @Override
    public EffectCarrier getCarrier() { return EffectCarrier.MIND; }

    @Override
    public PathMarks getEffectMarks(Rank rank) { return EffectStamp.getDefaultMarks(rank); }
    //endregion

    //region active use [主动催动]
    @Override
    public void apply(CastContext context) {
        if (burstThoughts > 0L) MindService.addThoughts(context.player(), burstThoughts, kind.getBurstTag());
        StateEffects.grantThought(context, kind.getPathEffect(), kind.getEffect(), getLevel(context.rank()),
                context.scaleDuration(durationTicks));
    }
    //endregion
}
