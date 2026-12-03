package net.alex.guzhenren.item.gu;

import java.util.List;
import net.alex.guzhenren.core.ModEvents;
import net.alex.guzhenren.core.Ticks;
import net.alex.guzhenren.display.ModDisplayText;
import net.alex.guzhenren.gameplay.aperture.Aperture;
import net.alex.guzhenren.gameplay.aperture.ApertureService;
import net.alex.guzhenren.gameplay.aperture.Stage;
import net.alex.guzhenren.gameplay.clock.TimeFlow;
import net.alex.guzhenren.gameplay.path.GuPath;
import net.alex.guzhenren.gameplay.path.PathEffect;
import net.alex.guzhenren.gameplay.path.PathEffectType;
import net.alex.guzhenren.gameplay.path.strength.StrengthPathBranch;
import net.alex.guzhenren.item.GuItem;
import net.alex.guzhenren.item.gu.stack.RefinedGuState;
import net.alex.guzhenren.item.gu.stack.VitalGuState;
import net.alex.guzhenren.item.gu.tending.ConsumedGuItem;
import net.alex.guzhenren.item.gu.tending.TendedGuItem;
import net.alex.guzhenren.registry.item.ModDataComponents;
import net.minecraft.ChatFormatting;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/**
 * 凡蛊抽象基类：组合数值规格 {@link GuProperties}、行为列表 {@link GuBehavior} 与真元门槛，自身不维护物品栈可变状态。
 * <ul>
 *   <li>⚠ 构造器统一 {@code stacksTo(1)}，子类无需重设：物品栈数据组件整组共享，可堆叠会让整组蛊共用一份炼化、饱食或
 *       资质状态。</li>
 *   <li>三类生命周期宿主：炼化即催动的一次性消耗蛊 {@link OneShotGuItem}（无物品栈状态）、持续照顾型蛊[Tended Gu]
 *       {@link TendedGuItem}（携带 {@link RefinedGuState}）及其一次性消耗子类 {@link ConsumedGuItem}；希望蛊[Hope Gu]
 *       直接继承本类以启动开窍[Awakening]仪式。</li>
 *   <li>⚠ 构造器在注册期调 {@link GuProperties#validate}，配置错误启动即点名报错；挂了多于一个
 *       {@link GuBehavior#canBeAmplified} 行为也当场抛异常；{@link #checkModules} 按注册顺序返回首个拒绝原因，
 *       {@link #applyModules} 依次执行全部行为。</li>
 *   <li>{@link #getUseEssence} 对灌注[Channel]蛊为 0；{@link #getEffectSource} 固定为本蛊物品注册 ID，是其全部流派效果
 *       的来源。</li>
 *   <li>⚠ {@link #hasUse} 恒为 {@code true}：野生蛊至少要响应炼化，否则玩家会以为按键失灵。</li>
 *   <li>⚠ 真元门槛 {@link #checkEssenceGate} 经 {@link PrimevalStoneSupply#canAfford} 计入随身元石[Primeval Stone]
 *       （客户端只计背包与副手，服务端终判），扣费统一走 {@link PrimevalStoneSupply#pay}；原地催动（杀招[Killing Move]
 *       与功倍[Amplify Effect]驱动）改走 {@link #checkInPlaceEssenceGate}，创造模式免门槛；门槛与自身催动钩子
 *       （{@code checkOwnUse}、{@code performOwnUse}）只属持续照顾型蛊。</li>
 *   <li>⚠ 不单独校验 {@code isAwakened}，由真元门槛自然拦截（未开窍者真元上限为 0 且不计随身元石）：一次性消耗蛊不设
 *       真元门槛，按设计允许未开窍凡人直接使用（如生机叶蛊[Vitality Leaf Gu]、寿蛊[Lifespan Gu]、胆识蛊[Guts Gu]、
 *       第二空窍蛊[Second Aperture Gu]），舍利蛊[Relics Gu]由 {@link #checkStageUpGate} 拦截，唯独希望蛊显式拒绝已开窍
 *       玩家。</li>
 *   <li>所有成功催动以 {@link #spend} 收尾：设冷却、扣物品栈后发布 {@link GuUsedEvent}，是监听凡蛊催动的唯一公共
 *       接缝。</li>
 *   <li>本命绑定状态存于物品栈组件、仅经 {@link VitalGuState} 读写，本类只渲染本命前缀名称与附魔光效。</li>
 * </ul>
 */

public abstract class MortalGuItem extends GuItem {

    public static final int REFINE_DONE_COOLDOWN_TICKS = 2 * Ticks.SECOND;
    public static final int CONSUMED_COOLDOWN_TICKS = Ticks.HALF_SECOND;
    public static final int USE_FAST_TICKS = Ticks.SECOND / 4;
    public static final int USE_SAME_TICKS = Ticks.HALF_SECOND;
    public static final int USE_SLOW_TICKS = Ticks.SECOND;
    private static final String KIND_KEY = "guzhenren.display.gu";
    private static final String TYPE_KEY = "guzhenren.display.gu_type";
    private static final String TYPE_BRANCH_KEY = "guzhenren.display.gu_type_branch";
    private static final String FAILED_STAGE_PEAK = "guzhenren.item.failed.stage_peak";
    protected static final String CAPTION_USING_PLAIN = "guzhenren.hud.using_plain";
    private static final String CAPTION_REFINING_PLAIN = "guzhenren.hud.refining_plain";
    private static final String CAPTION_REFINING = "guzhenren.hud.refining";
    protected final GuProperties guProperties;
    private final List<GuBehavior> behaviors;

    protected MortalGuItem(Properties properties, GuProperties guProperties, GuBehavior... behaviors) {
        super(properties.stacksTo(1), guProperties.getRank(), guProperties.getPath());
        this.guProperties = guProperties;
        this.behaviors = List.of(behaviors);
        String id = getRank().name() + " " + getClass().getSimpleName()
                + this.behaviors.stream().map(behavior -> behavior.getClass().getSimpleName()).toList();
        guProperties.validate(id);
        long amplified = this.behaviors.stream().filter(GuBehavior::canBeAmplified).count();
        if (amplified > 1) {
            throw new IllegalStateException("Gu '%s' has %d amplified behaviors; each would bill the Amplify Effect Gu"
                    .formatted(id, amplified));
        }
    }

    @Override
    protected String getKindKey() { return KIND_KEY; }

    public GuProperties getGuProperties() { return guProperties; }

    public int getRefineCost() { return guProperties.getRefineCost(); }

    public long getUseEssence() { return guProperties.isChanneled() ? 0L : guProperties.getEssenceCost(); }

    public boolean canBeAmplified() { return behaviors.stream().anyMatch(GuBehavior::canBeAmplified); }

    public final ResourceLocation getEffectSource() { return BuiltInRegistries.ITEM.getKey(this); }

    public final <P> PathEffect<P> createEffect(PathEffectType<P> type, long endTick, P payload) {
        return guProperties.createEffect(type, getEffectSource(), endTick, payload);
    }

    public final int getEffectCooldownLeft(Player player, ItemStack stack) {
        return GuCooldowns.getCooldownLeft(player, stack.get(ModDataComponents.USED_AT),
                guProperties.getEffectCooldownTicks());
    }

    //region behaviors [行为]
    public <M extends GuBehavior> @Nullable M getBehavior(Class<M> type) {
        for (GuBehavior behavior : behaviors) {
            if (type.isInstance(behavior)) return type.cast(behavior);
        }
        return null;
    }

    protected final List<GuBehavior> getModules() { return behaviors; }

    protected final @Nullable Refusal checkModules(Player player, ItemStack stack) {
        for (GuBehavior behavior : behaviors) {
            Refusal refusal = behavior.checkEffect(this, player, stack);
            if (refusal != null) return refusal;
        }
        return null;
    }

    protected final void applyModules(ServerPlayer player, ItemStack stack) {
        for (GuBehavior behavior : behaviors) behavior.applyEffect(this, player, stack);
    }

    @Override
    public boolean canFitInsideContainerItems(@NotNull ItemStack stack) {
        for (GuBehavior behavior : behaviors) {
            if (!behavior.canFitInsideContainerItems(this)) return false;
        }
        return true;
    }

    @Override
    public boolean onEntityItemUpdate(@NotNull ItemStack stack, @NotNull ItemEntity entity) {
        for (GuBehavior behavior : behaviors) {
            behavior.tickDropped(this, entity);
            if (entity.isRemoved()) return true;
        }
        return false;
    }
    //endregion

    //region refining [炼化]
    protected final @Nullable Refusal checkEssenceGate(Player player, long required, String key) {
        if (required <= 0) return null;
        return PrimevalStoneSupply.canAfford(player, required) ? null : new Refusal(key);
    }

    protected final @Nullable Refusal checkInPlaceEssenceGate(Player player, long required) {
        return player.getAbilities().instabuild ? null : checkEssenceGate(player, required, Refusal.ESSENCE);
    }

    public final @Nullable Refusal checkStageUpGate(Aperture aperture) {
        if (aperture.rank() != getRank()) {
            return new Refusal(Refusal.RANK_MISMATCH);
        }
        return aperture.stage() == Stage.HIGHEST
                ? new Refusal(FAILED_STAGE_PEAK, Component.translatable(aperture.rank().getTranslationKey())) : null;
    }

    //endregion

    //region charge [蓄力]
    protected int getRankGap(Player player) { return ApertureService.getRank(player).ordinal() - getRank().ordinal(); }

    protected int useChargeByGap(Player player) {
        int gap = getRankGap(player);
        if (gap > 0) return TimeFlow.shortenWait(player, USE_FAST_TICKS);
        return TimeFlow.shortenWait(player, gap == 0 ? USE_SAME_TICKS : USE_SLOW_TICKS);
    }
    //endregion

    //region the click [点击]
    @Override
    protected final boolean hasUse() { return true; }

    @Override
    protected void spend(ServerPlayer player, ItemStack stack, int count) {
        super.spend(player, stack, count);
        ModEvents.post(new GuUsedEvent(player, this));
    }
    //endregion

    //region display [显示]
    protected final Component refineCaption(int invested) {
        return getRefineCost() > 0
                ? Component.translatable(CAPTION_REFINING, invested, getRefineCost())
                : Component.translatable(CAPTION_REFINING_PLAIN);
    }

    @Override
    public void appendHoverText(@NotNull ItemStack stack, @NotNull TooltipContext context,
                                @NotNull List<Component> tooltip, @NotNull TooltipFlag flag) {
        super.appendHoverText(stack, context, tooltip, flag);
        StrengthPathBranch branch = guProperties.getStrengthPathBranch();
        if (getPath() == GuPath.STRENGTH && branch != StrengthPathBranch.NORMAL) {
            tooltip.add(Component.translatable(branch.getTranslationKey()).withStyle(ChatFormatting.GRAY));
        }
        GuType type = guProperties.getType();
        if (type != null) tooltip.add(formatType(type).withStyle(ChatFormatting.GRAY));
        MutableComponent line = formatProgressLine(stack);
        if (line != null) tooltip.add(line.withStyle(ChatFormatting.GRAY));
    }

    protected @Nullable MutableComponent formatProgressLine(ItemStack stack) { return null; }

    @Override
    public @NotNull Component getName(@NotNull ItemStack stack) {
        Component name = super.getName(stack);
        return VitalGuState.isVital(stack) ? ModDisplayText.formatVital(name) : name;
    }

    @Override
    public boolean isFoil(@NotNull ItemStack stack) { return VitalGuState.isVital(stack) || super.isFoil(stack); }

    static MutableComponent formatType(GuType type) {
        Component name = Component.translatable(type.getTranslationKey());
        GuType parent = type.getParent();
        if (parent == null) return Component.translatable(TYPE_KEY, name);
        return Component.translatable(TYPE_BRANCH_KEY, Component.translatable(parent.getTranslationKey()), name);
    }
    //endregion
}
