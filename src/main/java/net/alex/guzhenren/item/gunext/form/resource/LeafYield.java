package net.alex.guzhenren.item.gunext.form.resource;

import java.util.EnumSet;
import java.util.List;
import java.util.function.Supplier;
import net.alex.guzhenren.Guzhenren;
import net.alex.guzhenren.core.Ticks;
import net.alex.guzhenren.display.ModDisplayText;
import net.alex.guzhenren.gameplay.aperture.Rank;
import net.alex.guzhenren.item.GuItem.Refusal;
import net.alex.guzhenren.item.gunext.form.CastContext;
import net.alex.guzhenren.item.gunext.form.EffectNumbers;
import net.alex.guzhenren.item.gunext.form.InputProfile;
import net.alex.guzhenren.item.gunext.form.PassiveContext;
import net.alex.guzhenren.item.gunext.form.PassiveStacking;
import net.alex.guzhenren.item.gunext.form.SubForm;
import net.alex.guzhenren.item.gunext.row.GuRow;
import net.alex.guzhenren.item.gunext.stack.RefinedGuState;
import net.alex.guzhenren.item.gunext.tag.GuRaise;
import net.alex.guzhenren.item.gunext.tag.GuTagSet;
import net.alex.guzhenren.item.gunext.tag.GuType;
import net.alex.guzhenren.item.gunext.tag.GuUse;
import net.minecraft.ChatFormatting;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.Nullable;

/**
 * 产出型之九叶生机草[Nine Leaf Vitality Grass]：按游戏时间每 {@code regrowTicks} 长一片叶（至多 9 片），轻点免费摘一只
 * 生机叶蛊[Vitality Leaf Gu]，按住蓄力 2 秒付 80 真元[Essence]催生一片；实例带再生刻数、所摘物品与叶片组件。
 * <ul>
 *   <li>操作方式 {@link InputProfile#TAP_AND_HOLD}：轻点 {@link #checkTap} 无叶拒绝、{@link #applyTap} 摘叶入背包；按住
 *       {@link #check} 满叶拒绝、{@link #apply} 长一片。催生一片的真元按设计表「一转低频单次」计（{@link #getUseEssence}
 *       恒为 80，不随本蛊转数与养蛊），蓄力恒 2 秒（{@link #getChargeTicks}，宿主再按时间流速缩短）。冷却 1 秒按「玩家 ×
 *       产出型」由催动流程记，轻点与按住共用。</li>
 *   <li>叶片生长（被动）按世界时钟惰性结算（{@link LeafGrowth}），读叶数时现算，不受持有者时间流速影响，也不需要每秒
 *       结算，所以 {@link #canStartPassive} 恒为假、被动引擎从不替它记次或发事件；各株各长各的叶
 *       （{@link PassiveStacking#EACH}）。被动计价取基类默认（无需喂养为 0），与催生一片的 80 真元无关。</li>
 *   <li>⚠ 没有叶片组件的物品栈视为满 9 片（{@link LeafGrowth#FULL}），保证花朵掉落、野生捕获与创造模式复制的都是满叶。
 *       叶片组件经构造注入（{@code growth}）：过渡期框架还没有新类型的组件，整合时把 {@code leaf_growth} 的类型换成
 *       {@link LeafGrowth} 再传进来。</li>
 *   <li>物品模型属性 {@link #PICKED} 由 {@link #getPickedStage} 给出满叶、半叶、光杆三档；只许主动加被动、无需喂养
 *       （{@link #getMismatch}）。</li>
 * </ul>
 */

public final class LeafYield extends SubForm implements Produce {

    public static final ResourceLocation PICKED = ResourceLocation.fromNamespaceAndPath(Guzhenren.MOD_ID, "picked");
    public static final int GROW_CHARGE_TICKS = 2 * Ticks.SECOND;
    public static final String FAILED_NO_LEAVES = "guzhenren.item.failed.no_leaves";
    private static final String TOOLTIP_LEAVES = "guzhenren.item.gu.leaves";
    private static final String TOOLTIP_NEXT_LEAF = "guzhenren.item.gu.next_leaf";
    private final int regrowTicks;
    private final Supplier<? extends Item> leaf;
    private final Supplier<DataComponentType<LeafGrowth>> growth;

    public LeafYield(int regrowTicks, Supplier<? extends Item> leaf, Supplier<DataComponentType<LeafGrowth>> growth) {
        super(GuType.PRODUCE);
        this.regrowTicks = regrowTicks;
        this.leaf = leaf;
        this.growth = growth;
    }

    /** {@code stack} 的九叶生机草形态；不是九叶生机草为 {@code null}。 */
    public static @Nullable LeafYield of(ItemStack stack) {
        GuRow row = GuRow.of(stack);
        return row != null && row.getForm() instanceof LeafYield yield ? yield : null;
    }

    public static long getGrowEssence() { return GuRaise.DAILY_LOW.getUseEssence(Rank.ONE); }

    //region declaration [声明]
    @Override
    public @Nullable String getMismatch(Rank rank, GuTagSet tags) {
        if (regrowTicks <= 0) return "is a grass that regrows a leaf every " + regrowTicks + " ticks";
        String shared = Produce.getRowMismatch(tags);
        if (shared != null) return shared;
        return tags.uses().equals(EnumSet.of(GuUse.ACTIVE, GuUse.PASSIVE)) ? null
                : "is a leaf grass used " + tags.uses() + ", not actively and passively";
    }

    @Override
    public EffectNumbers getNumbers(Rank rank) {
        return EffectNumbers.EMPTY.with("max_leaves", LeafGrowth.MAX_LEAVES).with("regrow_ticks", regrowTicks)
                .with("grow_essence", getGrowEssence()).with("grow_charge_ticks", GROW_CHARGE_TICKS);
    }

    @Override
    public InputProfile getInput() { return InputProfile.TAP_AND_HOLD; }

    @Override
    public PassiveStacking getStacking() { return PassiveStacking.EACH; }

    @Override
    public long getUseEssence(Rank rank, GuRaise raise) { return getGrowEssence(); }

    @Override
    public int getChargeTicks(int pacedTicks) { return GROW_CHARGE_TICKS; }
    //endregion

    //region the leaves [叶片]
    private LeafGrowth getGrowth(ItemStack stack) { return stack.getOrDefault(growth.get(), LeafGrowth.FULL); }

    public int getLeaves(ItemStack stack, long now) { return getGrowth(stack).settle(now, regrowTicks).leaves(); }

    public float getPickedStage(ItemStack stack, long now) { return LeafGrowth.getPickedStage(getLeaves(stack, now)); }

    private static long getNow(ServerPlayer player) { return player.level().getGameTime(); }
    //endregion

    //region picking [摘叶]
    @Override
    public @Nullable Refusal checkTap(CastContext context) {
        return getLeaves(context.stack(), getNow(context.player())) > 0 ? null : new Refusal(FAILED_NO_LEAVES);
    }

    @Override
    public void applyTap(CastContext context) {
        ItemStack stack = context.stack();
        long now = getNow(context.player());
        if (getLeaves(stack, now) <= 0) return;

        stack.set(growth.get(), getGrowth(stack).pick(now, regrowTicks));
        context.player().getInventory().placeItemBackInInventory(new ItemStack(leaf.get()));
    }
    //endregion

    //region growing [催生]
    @Override
    public @Nullable Refusal check(CastContext context) {
        boolean full = getLeaves(context.stack(), getNow(context.player())) >= LeafGrowth.MAX_LEAVES;
        return full ? new Refusal(Refusal.CANNOT_USE) : null;
    }

    @Override
    public void apply(CastContext context) {
        ItemStack stack = context.stack();
        stack.set(growth.get(), getGrowth(stack).grow(getNow(context.player()), regrowTicks));
    }

    @Override
    public boolean canStartPassive(PassiveContext context) { return false; }
    //endregion

    @Override
    public void appendTooltip(ItemStack stack, Item.TooltipContext context, List<Component> lines) {
        if (!RefinedGuState.isRefined(stack)) return;

        Level level = context.level();
        long now = level != null ? level.getGameTime() : getGrowth(stack).settledAt();
        int leaves = getLeaves(stack, now);
        lines.add(Component.translatable(TOOLTIP_LEAVES, leaves, LeafGrowth.MAX_LEAVES).withStyle(ChatFormatting.GRAY));
        if (leaves >= LeafGrowth.MAX_LEAVES) return;

        int ticks = getGrowth(stack).getTicksToNextLeaf(now, regrowTicks);
        lines.add(Component.translatable(TOOLTIP_NEXT_LEAF, ModDisplayText.getCountdownSeconds(ticks))
                .withStyle(ChatFormatting.GRAY));
    }
}
