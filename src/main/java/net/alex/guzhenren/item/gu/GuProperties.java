package net.alex.guzhenren.item.gu;

import com.google.common.math.LongMath;
import java.util.Map;
import net.alex.guzhenren.core.Ticks;
import net.alex.guzhenren.gameplay.aperture.Rank;
import net.alex.guzhenren.gameplay.path.PathMarks;
import net.alex.guzhenren.gameplay.path.EffectCarrier;
import net.alex.guzhenren.gameplay.path.GuPath;
import net.alex.guzhenren.gameplay.path.PathEffect;
import net.alex.guzhenren.gameplay.path.PathEffectType;
import net.alex.guzhenren.gameplay.path.strength.StrengthPathBranch;
import net.alex.guzhenren.item.gu.stack.SatietySpec;
import net.alex.guzhenren.item.gu.tag.GuAmplify;
import net.alex.guzhenren.item.gu.tag.GuFrequency;
import net.alex.guzhenren.item.gu.tag.GuFunction;
import net.alex.guzhenren.item.gu.tag.GuTarget;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;

/**
 * 单只凡蛊的静态规格：注册时经流式构建链声明，是该蛊数值与标签身份的唯一权威来源。
 * <ul>
 *   <li>手写三列标签 {@link #function}、{@link #target}、{@link #amplify}（功能可不标，即纯增益蛊）；流派、形态、用法、
 *       频率由 {@link MortalGuItem} 构造时推导成 {@code GuTags}。</li>
 *   <li>蛊虫饱食度只存一份不可变的 {@link SatietySpec}：{@link #satiety} 声明天数类并定下频率（可撑天数按转数
 *       {@link #getDays}），{@link #carving} 声明道痕蚀刻类（上限 {@code 2r+2} 份、一轮 {@code 4r+4} 份、剩
 *       {@link #CARVING_STOP_SHARES} 份即停），{@link #dailyRefresh} 声明每日刷新类；都不声明即不记饱食度。</li>
 *   <li>{@link #duration} 声明限时效果的基础时长（阶梯时长见 {@link #getLadderTicks}），行为一律从这里读；
 *       {@link #getCooldownTicks} 只有一个物品冷却，没声明 {@link #cooldown} 时取基础时长。</li>
 *   <li>{@link #getEssenceCost} 对道痕蚀刻类取每轮真元、其余取单次价；未调用 {@link #effect} 者不施加持续流派效果、不带
 *       道痕[Path Marks]。</li>
 *   <li>⚠ 构建链再声明第二种饱食度、或给道痕蚀刻类声明单次价，当场抛异常；{@link #validate} 是注册期启动校验的底线护栏
 *       （绝不可绕过）：缺对象或功倍标签、功倍标签与功能或时长不搭、天数类不吃食、每日刷新类吃食、声明效果载体却无
 *       道痕、凡蛊效果带整条道痕时，点名该蛊抛异常阻止启动。</li>
 * </ul>
 */

public final class GuProperties {

    public static final int CARVING_STOP_SHARES = 2;
    private static final int DAILY_USES = 5;
    private static final int DAILY_OVERDRAFT = 2;
    private static final int LADDER_SECONDS_PER_STEP = 15;
    private static final int NO_COOLDOWN = -1;
    private static final long DEFAULT_POINTS = 12L;
    private static final long POINTS_PER_RANK = 4L;
    private final Rank rank;
    private final GuPath path;
    private StrengthPathBranch strengthPathBranch = StrengthPathBranch.NORMAL;
    private @Nullable GuFunction function;
    private @Nullable GuTarget target;
    private @Nullable GuAmplify amplify;
    private int refineCost;
    private int useCost;
    private SatietySpec satiety = SatietySpec.NONE;
    private @Nullable GuFrequency frequency;
    private @Nullable TagKey<Item> feedTag;
    private int durationTicks;
    private int cooldownTicks = NO_COOLDOWN;
    private @Nullable EffectCarrier effectCarrier;
    private PathMarks effectMarks = PathMarks.NONE;

    private GuProperties(Rank rank, GuPath path) {
        this.rank = rank;
        this.path = path;
    }

    public static GuProperties of(Rank rank, GuPath path) { return new GuProperties(rank, path); }

    //region the chain [链]
    public GuProperties function(GuFunction function) {
        this.function = function;
        return this;
    }

    public GuProperties target(GuTarget target) {
        this.target = target;
        return this;
    }

    public GuProperties amplify(GuAmplify amplify) {
        this.amplify = amplify;
        return this;
    }

    public GuProperties refine(int cost) {
        this.refineCost = cost;
        return this;
    }

    public GuProperties costPerUse(int essence) {
        if (isChanneled()) throw new IllegalStateException("a carving Gu pays by the round");
        this.useCost = essence;
        return this;
    }

    public GuProperties satiety(GuFrequency frequency) {
        this.frequency = frequency;
        return satiety(SatietySpec.days(getDays(rank), frequency.getUsesPerDay(), frequency.getOverdraft(),
                frequency.getHungryDaysPerOverdraft()));
    }

    public GuProperties carving(int essencePerShare) {
        if (useCost != 0) throw new IllegalStateException("a carving Gu pays by the round");
        int r = rank.ordinal();
        return satiety(SatietySpec.carving(2 * r + 2, 4 * r + 4, essencePerShare, CARVING_STOP_SHARES));
    }

    public GuProperties dailyRefresh() { return satiety(SatietySpec.daily(DAILY_USES, DAILY_OVERDRAFT)); }

    private GuProperties satiety(SatietySpec spec) {
        if (satiety.isTracked()) throw new IllegalStateException("a second satiety after " + satiety);
        this.satiety = spec;
        return this;
    }

    public GuProperties feed(TagKey<Item> tag) {
        this.feedTag = tag;
        return this;
    }

    public GuProperties duration(int ticks) {
        this.durationTicks = ticks;
        return this;
    }

    public GuProperties cooldown(int ticks) {
        this.cooldownTicks = ticks;
        return this;
    }

    public GuProperties strengthPathBranch(StrengthPathBranch branch) {
        this.strengthPathBranch = branch;
        return this;
    }

    public GuProperties effect(EffectCarrier carrier) { return effect(carrier, getDefaultPoints(rank)); }

    public GuProperties effect(EffectCarrier carrier, long points) { return effect(carrier, PathMarks.ofPoints(points)); }

    public GuProperties effect(EffectCarrier carrier, PathMarks marks) {
        this.effectCarrier = carrier;
        this.effectMarks = marks;
        return this;
    }
    //endregion

    //region rank ladders [转数阶梯]
    /** 天数类不喂可撑的天数：{@code r(r+3)/2}，一至五转 2 / 5 / 9 / 14 / 20。 */
    public static int getDays(Rank rank) {
        int r = rank.ordinal();
        return r * (r + 3) / 2;
    }

    /** 限时增益的阶梯时长：{@code 15 × (r+1)} 秒，一至五转 30 / 45 / 60 / 75 / 90 秒。 */
    public static int getLadderTicks(Rank rank) { return LADDER_SECONDS_PER_STEP * (rank.ordinal() + 1) * Ticks.SECOND; }

    public static long getDefaultPoints(Rank rank) {
        int steps = Math.max(0, rank.ordinal() - Rank.LOWEST.ordinal());
        return LongMath.saturatedMultiply(DEFAULT_POINTS, LongMath.saturatedPow(POINTS_PER_RANK, steps));
    }
    //endregion

    //region what the base classes read [基类读取]
    public Rank getRank() { return rank; }

    public GuPath getPath() { return path; }

    public StrengthPathBranch getStrengthPathBranch() { return strengthPathBranch; }

    public @Nullable GuFunction getFunction() { return function; }

    public GuTarget getTarget() {
        if (target == null) throw new IllegalStateException("Gu properties declare no target tag");
        return target;
    }

    public GuAmplify getAmplify() {
        if (amplify == null) throw new IllegalStateException("Gu properties declare no amplify tag");
        return amplify;
    }

    public @Nullable GuFrequency getFrequency() { return frequency; }

    public int getRefineCost() { return refineCost; }

    public int getEssenceCost() { return isChanneled() ? satiety.getRoundEssence() : useCost; }

    public boolean isChanneled() { return satiety.kind() == SatietySpec.Kind.CARVING; }

    public SatietySpec getSatiety() { return satiety; }

    public int getDurationTicks() { return durationTicks; }

    public int getCooldownTicks() { return cooldownTicks == NO_COOLDOWN ? durationTicks : cooldownTicks; }

    public @Nullable EffectCarrier getEffectCarrier() { return effectCarrier; }

    public PathMarks getEffectMarks() { return effectMarks; }

    public Map<GuPath, PathMarks> getEffectPaths() {
        return effectCarrier == null ? Map.of() : Map.of(path, effectMarks);
    }

    public <P> PathEffect<P> createEffect(PathEffectType<P> effectType, ResourceLocation source, long endTick,
                                          P payload) {
        if (effectCarrier == null) throw new IllegalStateException("Gu properties declare no effect for " + source);
        return PathEffect.of(effectType, effectCarrier, source, getEffectPaths(), endTick, payload);
    }

    public boolean eats(ItemStack food) { return feedTag != null && food.is(feedTag); }
    //endregion

    //region the startup check [启动校验]
    public void validate(String id) {
        if (refineCost < 0) throw fault(id, "refine cost is negative");
        if (useCost < 0) throw fault(id, "use cost is negative");
        if (durationTicks < 0) throw fault(id, "duration is negative");
        validateTags(id);
        validateSatiety(id);
        if (effectCarrier != null) validateEffect(id);
    }

    private void validateTags(String id) {
        if (target == null) throw fault(id, "declares no target tag");
        if (amplify == null) throw fault(id, "declares no amplify tag");
        switch (amplify) {
            case REFUSE -> {}
            case DURATION -> {
                if (durationTicks <= 0) throw fault(id, "amplifies a duration it does not declare");
            }
            case VALUE -> {
                if (function == null || !function.hasMainValue()) {
                    throw fault(id, "amplifies a main value but its function has none");
                }
            }
            case RADIUS -> {
                if (function != GuFunction.WORLD_CHANGE) throw fault(id, "amplifies a radius but changes no terrain");
            }
        }
    }

    private void validateSatiety(String id) {
        switch (satiety.kind()) {
            case NONE -> {
                if (feedTag != null) throw fault(id, "feeds but tracks no satiety");
            }
            case DAYS -> {
                if (feedTag == null) throw fault(id, "counts days but eats nothing");
            }
            case CARVING -> {
                if (feedTag == null) throw fault(id, "carves but eats nothing");
                if (satiety.essencePerShare() <= 0) throw fault(id, "carves but pours nothing a share");
            }
            case DAILY -> {
                if (feedTag != null) throw fault(id, "refreshes daily but feeds");
            }
        }
    }

    private void validateEffect(String id) {
        if (effectMarks.isEmpty()) throw fault(id, "lays down an effect with no marks");
        if (rank.ordinal() <= Rank.HIGHEST.ordinal() && effectMarks.marks() > 0L) {
            throw fault(id, "is mortal but declares %d whole marks; a mortal Gu carries points only"
                    .formatted(effectMarks.marks()));
        }
    }

    private static IllegalStateException fault(String id, String what) {
        return new IllegalStateException("Gu properties for '%s' %s".formatted(id, what));
    }
    //endregion
}
