package net.alex.guzhenren.item.gu;

import com.google.common.math.LongMath;
import java.util.Map;
import net.alex.guzhenren.gameplay.aperture.Rank;
import net.alex.guzhenren.gameplay.path.PathMarks;
import net.alex.guzhenren.gameplay.path.EffectCarrier;
import net.alex.guzhenren.gameplay.path.GuPath;
import net.alex.guzhenren.gameplay.path.PathEffect;
import net.alex.guzhenren.gameplay.path.PathEffectType;
import net.alex.guzhenren.gameplay.path.strength.StrengthPathBranch;
import net.alex.guzhenren.item.gu.tending.GuHunger;
import net.alex.guzhenren.item.gu.tending.TendedGuItem;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;

/**
 * 单只凡蛊的静态数值规格：注册时经流式构建链声明，是该蛊数值身份的唯一权威来源。
 * <ul>
 *   <li>实例存于 {@link MortalGuItem}，供 {@link TendedGuItem}、物品提示框与 HUD 读取；饱食[Hunger]条只存一份不可变的
 *       {@link GuHunger}（{@link #getHunger}），{@link #getEssenceCost} 对灌注[Channel]蛊取每轮真元、其余取单次价；
 *       行为专属参数（如持续时长、效果等级）留在 {@link GuBehavior}。</li>
 *   <li>未调用 {@link #effect} 者不施加持续流派效果、不带道痕[Path Marks]（如瞬发蛊或纯数值修改蛊）；
 *       {@link #createEffect} 构建的流派效果实例交由 {@code PathEffectService.apply} 施加。</li>
 *   <li>⚠ 构建链再声明第二种饱食条、或给灌注蛊声明单次价，当场抛异常；{@link #validate} 是注册期启动校验的底线护栏
 *       （绝不可绕过）：天数条透支超过当天次数、灌注满条为空、每日次数条吃食或不设罚期、灌注真元不能被每轮饱食整除、
 *       声明效果载体却无道痕、凡蛊效果带整条道痕时，点名该蛊抛异常阻止启动。</li>
 * </ul>
 */

public final class GuProperties {

    private final Rank rank;
    private final GuPath path;
    private StrengthPathBranch strengthPathBranch = StrengthPathBranch.NORMAL;
    private @Nullable GuType type;
    private int refineCost;
    private int useCost;
    private GuHunger hunger = new GuHunger.NoClock();
    private @Nullable TagKey<Item> feedTag;
    private int effectCooldownTicks;
    private int itemCooldownTicks;
    private static final long DEFAULT_POINTS = 12L;
    private static final long POINTS_PER_RANK = 4L;
    private @Nullable EffectCarrier effectCarrier;
    private PathMarks effectMarks = PathMarks.NONE;

    private GuProperties(Rank rank, GuPath path) {
        this.rank = rank;
        this.path = path;
    }

    public static GuProperties of(Rank rank, GuPath path) { return new GuProperties(rank, path); }

    //region the chain [链]
    public GuProperties refine(int cost) {
        this.refineCost = cost;
        return this;
    }

    public GuProperties channel(int essencePerRound, int barMax, int hungerPerRound) {
        return bar(new GuHunger.HungerBar(barMax, essencePerRound, hungerPerRound));
    }

    public GuProperties costPerUse(int essence) {
        if (hunger instanceof GuHunger.HungerBar) throw new IllegalStateException("a channel pays by the round");
        this.useCost = essence;
        return this;
    }

    public GuProperties dayBar(int days, int usesPerDay, int maxOverdraft) {
        return bar(new GuHunger.DayBar(days, usesPerDay, maxOverdraft));
    }

    public GuProperties dailyBar(int usesPerDay, int maxOverdraft, int penaltyDays) {
        return bar(new GuHunger.DailyBar(usesPerDay, maxOverdraft, penaltyDays));
    }

    private GuProperties bar(GuHunger bar) {
        if (!(hunger instanceof GuHunger.NoClock)) throw new IllegalStateException("a second bar after " + hunger);
        this.hunger = bar;
        return this;
    }

    public GuProperties feed(TagKey<Item> tag) {
        this.feedTag = tag;
        return this;
    }

    public GuProperties cooldown(int ticks) {
        this.effectCooldownTicks = ticks;
        this.itemCooldownTicks = ticks;
        return this;
    }

    public GuProperties cooldown(int effectTicks, int itemTicks) {
        this.effectCooldownTicks = effectTicks;
        this.itemCooldownTicks = itemTicks;
        return this;
    }

    public GuProperties strengthPathBranch(StrengthPathBranch branch) {
        this.strengthPathBranch = branch;
        return this;
    }

    public GuProperties type(GuType type) {
        this.type = type;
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

    //region what the base classes read [基类读取]
    public Rank getRank() { return rank; }

    public GuPath getPath() { return path; }

    public StrengthPathBranch getStrengthPathBranch() { return strengthPathBranch; }

    public @Nullable GuType getType() { return type; }

    public int getRefineCost() { return refineCost; }

    public int getEssenceCost() { return hunger instanceof GuHunger.HungerBar bar ? bar.essencePerRound() : useCost; }

    public boolean isChanneled() { return hunger instanceof GuHunger.HungerBar; }

    public int getEffectCooldownTicks() { return effectCooldownTicks; }

    public int getItemCooldownTicks() { return itemCooldownTicks; }

    public GuHunger getHunger() { return hunger; }

    public @Nullable EffectCarrier getEffectCarrier() { return effectCarrier; }

    public PathMarks getEffectMarks() { return effectMarks; }

    public Map<GuPath, PathMarks> getEffectPaths() {
        return effectCarrier == null ? Map.of() : Map.of(path, effectMarks);
    }

    public static long getDefaultPoints(Rank rank) {
        int steps = Math.max(0, rank.ordinal() - Rank.LOWEST.ordinal());
        return LongMath.saturatedMultiply(DEFAULT_POINTS, LongMath.saturatedPow(POINTS_PER_RANK, steps));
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
        switch (hunger) {
            case GuHunger.HungerBar bar -> validateHungerBar(id, bar);
            case GuHunger.DayBar bar -> validateDayBar(id, bar);
            case GuHunger.DailyBar bar -> validateDailyBar(id, bar);
            case GuHunger.NoClock ignored -> {}
        }
        if (effectCarrier != null) validateEffect(id);
    }

    private static void validateHungerBar(String id, GuHunger.HungerBar bar) {
        if (bar.max() <= 0) throw fault(id, "channels but has no hunger bar");
        if (bar.essencePerRound() <= 0) throw fault(id, "channels but pours nothing");
        if (bar.perRound() <= 0) throw fault(id, "channels but costs no hunger");
        if (bar.essencePerRound() % bar.perRound() != 0) {
            throw fault(id, "round %d does not divide by %d hunger points"
                    .formatted(bar.essencePerRound(), bar.perRound()));
        }
    }

    private static void validateDayBar(String id, GuHunger.DayBar bar) {
        if (bar.max() <= 0 || bar.perDay() <= 0) throw fault(id, "counts days but stores none or has no uses a day");
        if (bar.maxOverdraft() < 0 || bar.maxOverdraft() > bar.perDay()) {
            throw fault(id, "overdraft %d is not cleared by one day of %d uses"
                    .formatted(bar.maxOverdraft(), bar.perDay()));
        }
    }

    private void validateDailyBar(String id, GuHunger.DailyBar bar) {
        if (bar.perDay() <= 0 || bar.penaltyDays() <= 0 || feedTag != null) {
            throw fault(id, "counts daily uses but has none a day, no penalty days or feeds");
        }
        if (bar.maxOverdraft() < 0) throw fault(id, "overdraft is negative");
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
