package net.alex.guzhenren.item.gu.row;

import java.util.Collections;
import java.util.EnumSet;
import java.util.Set;
import net.alex.guzhenren.gameplay.aperture.Rank;
import net.alex.guzhenren.gameplay.path.GuPath;
import net.alex.guzhenren.item.gu.form.EffectNumbers;
import net.alex.guzhenren.item.gu.form.PassiveStacking;
import net.alex.guzhenren.item.gu.form.SubForm;
import net.alex.guzhenren.item.gu.tag.GuAmplify;
import net.alex.guzhenren.item.gu.tag.GuRaise;
import net.alex.guzhenren.item.gu.tag.GuTagSet;
import net.alex.guzhenren.item.gu.tag.GuTarget;
import net.alex.guzhenren.item.gu.tag.GuType;
import net.alex.guzhenren.item.gu.tag.GuUse;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;

/**
 * 蛊虫行声明：设计表的一行在某一转的实例，注册时经链声明，是该蛊身份、标签与费用的唯一来源；宿主经 {@link Holder} 交出。
 * <ul>
 *   <li>链：{@link #of(Rank, GuPath)} 起，{@link #type} 下属形态模块、{@link #use}（可多次、可多选）、
 *       {@link #raise}、{@link #food}、{@link #target}、{@link #amplify}、{@link #bonusDuration}；没调 {@link #amplify}
 *       即无功倍标记，没调 {@link #target} 即无作用对象，没调 {@link #bonusDuration} 即不接收时长加成。下属形态与养蛊各
 *       只能声明一次，再声明当场抛异常。</li>
 *   <li>派生：{@link #getTags} 为整行标签（缓存，链再改即作废），真元费用与冷却刻数都按 {@link GuRaise}、{@link GuType}
 *       与本行转数算，不在行上另存；{@link #isPassiveOnly} 为只被动（含被动、无主动与灌注），宿主据此回「该蛊自动生效」；
 *       {@link #recordsCooldown} 为实际记冷却的行：非只被动的，加上只被动但只启动最高一只（{@code HIGHEST_ONLY}，自力更生蛊、
 *       苦力蛊）的；只被动且叠加或各自结算（{@code STACKS}、{@code EACH}，天元宝莲、九叶的被动）的不读不记冷却。</li>
 *   <li>⚠ {@link #validate} 是注册期启动校验的底线护栏（绝不可绕过），点名该蛊抛异常阻止启动：转数须为一至五转；下属
 *       形态、用蛊、养蛊须声明；吃食物的养蛊必有食物、其余不得有；灌注当且仅当按用计；一次性消耗当且仅当一次性养蛊；
 *       攻击增幅只许按天计三档；灌注的行、只被动且叠加或各自结算（{@code STACKS}、{@code EACH}）的行不得带功倍标记；
 *       时长加成只许有限时效果或被动触发窗口的形态（具名数值里有 {@code EffectNumbers.DURATION_TICKS}）；最后由形态模块
 *       {@link SubForm#getMismatch} 查形态与行是否相配。</li>
 *   <li>{@link #of(ItemStack)} 从任意物品栈取行，非蛊为 {@code null}；跨形态反查已注册蛊经 {@link GuRows}。</li>
 * </ul>
 */

public final class GuRow {

    private final Rank rank;
    private final GuPath path;
    private final EnumSet<GuUse> uses = EnumSet.noneOf(GuUse.class);
    private @Nullable SubForm form;
    private @Nullable GuRaise raise;
    private @Nullable TagKey<Item> food;
    private @Nullable GuTarget target;
    private GuAmplify amplify = GuAmplify.NONE;
    private boolean bonusDuration;
    private @Nullable GuTagSet tags;

    /** 交出行声明的蛊物品（凡蛊宿主）。 */
    public interface Holder {

        GuRow getRow();
    }

    private GuRow(Rank rank, GuPath path) {
        this.rank = rank;
        this.path = path;
    }

    public static GuRow of(Rank rank, GuPath path) { return new GuRow(rank, path); }

    public static @Nullable GuRow of(ItemStack stack) {
        return stack.getItem() instanceof Holder holder ? holder.getRow() : null;
    }

    //region the chain [链]
    public GuRow type(SubForm form) {
        if (this.form != null) throw new IllegalStateException("a second sub-form after " + this.form.getType());
        this.form = form;
        return changed();
    }

    public GuRow use(GuUse... uses) {
        Collections.addAll(this.uses, uses);
        return changed();
    }

    public GuRow raise(GuRaise raise) {
        if (this.raise != null) throw new IllegalStateException("a second raise after " + this.raise);
        this.raise = raise;
        return changed();
    }

    public GuRow food(TagKey<Item> food) {
        this.food = food;
        return changed();
    }

    public GuRow target(GuTarget target) {
        this.target = target;
        return changed();
    }

    public GuRow amplify(GuAmplify amplify) {
        this.amplify = amplify;
        return changed();
    }

    public GuRow bonusDuration() {
        this.bonusDuration = true;
        return changed();
    }

    private GuRow changed() {
        tags = null;
        return this;
    }
    //endregion

    //region what the row declares [行声明]
    public Rank getRank() { return rank; }

    public GuPath getPath() { return path; }

    public SubForm getForm() {
        if (form == null) throw new IllegalStateException("the Gu row declares no sub-form");
        return form;
    }

    public GuType getType() { return getForm().getType(); }

    public boolean has(GuUse use) { return uses.contains(use); }

    public boolean isPassiveOnly() {
        return uses.contains(GuUse.PASSIVE) && !uses.contains(GuUse.ACTIVE) && !uses.contains(GuUse.INFUSE);
    }

    public boolean recordsCooldown() {
        return !isPassiveOnly() || getForm().getStacking() == PassiveStacking.HIGHEST_ONLY;
    }

    public GuRaise getRaise() {
        if (raise == null) throw new IllegalStateException("the Gu row declares no raise");
        return raise;
    }

    public @Nullable TagKey<Item> getFood() { return food; }

    public boolean eats(ItemStack stack) { return food != null && stack.is(food); }

    public GuAmplify getAmplify() { return amplify; }

    public GuTagSet getTags() {
        if (tags == null) tags = new GuTagSet(path, getType(), uses, getRaise(), target, amplify, bonusDuration);
        return tags;
    }
    //endregion

    //region derived costs [派生费用]
    public long getRefineEssence() { return getRaise().getRefineEssence(rank); }

    public long getUseEssence() { return getRaise().getUseEssence(rank); }

    public long getRoundEssence() { return getRaise().getRoundEssence(rank); }

    public int getCooldownTicks() { return getType().getCooldown().getTicks(rank); }
    //endregion

    //region the startup check [启动校验]
    public void validate(String id) {
        if (rank.ordinal() < Rank.LOWEST.ordinal() || rank.ordinal() > Rank.HIGHEST.ordinal()) {
            throw fault(id, "is not of a mortal rank but " + rank);
        }
        if (form == null) throw fault(id, "declares no sub-form");
        if (uses.isEmpty()) throw fault(id, "declares no use");
        if (raise == null) throw fault(id, "declares no raise");
        validateFood(id, raise);
        validateUses(id, raise);
        if (amplify == GuAmplify.ATTACK && !raise.isDaily()) {
            throw fault(id, "amplifies attacks but is raised " + raise + ", not by the day");
        }
        validateAmplifiable(id, form);
        if (bonusDuration && !form.getNumbers(rank).has(EffectNumbers.DURATION_TICKS)) {
            throw fault(id, "takes the duration bonus but its sub-form runs for no set time");
        }
        String mismatch = form.getMismatch(rank, getTags());
        if (mismatch != null) throw fault(id, mismatch);
    }

    private void validateFood(String id, GuRaise declared) {
        if (declared.eats() && food == null) throw fault(id, "is raised " + declared + " but declares no food");
        if (!declared.eats() && food != null) throw fault(id, "declares a food but is raised " + declared);
    }

    private void validateUses(String id, GuRaise declared) {
        boolean byUsage = declared == GuRaise.BY_USAGE;
        if (uses.contains(GuUse.INFUSE) != byUsage) {
            throw fault(id, byUsage ? "is raised by usage but does not infuse" : "infuses but is raised " + declared);
        }
        boolean singleUse = declared == GuRaise.SINGLE_USE;
        if (uses.contains(GuUse.CONSUMABLE) != singleUse) {
            throw fault(id, singleUse ? "is raised for a single use but is not consumable"
                    : "is consumable but is raised " + declared);
        }
    }

    private void validateAmplifiable(String id, SubForm declared) {
        if (!amplify.isMarked()) return;
        if (uses.contains(GuUse.INFUSE)) throw fault(id, "infuses but takes the amplify mark " + amplify);
        if (isPassiveOnly() && declared.getStacking() != PassiveStacking.HIGHEST_ONLY) {
            throw fault(id, "is passive only and " + declared.getStacking() + " but takes the amplify mark " + amplify);
        }
    }

    private static IllegalStateException fault(String id, String what) {
        return new IllegalStateException("Gu row for '%s' %s".formatted(id, what));
    }
    //endregion
}
