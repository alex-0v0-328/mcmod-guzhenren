package net.alex.guzhenren.item.gu;

import java.util.List;
import net.alex.guzhenren.display.ModDisplayText;
import net.alex.guzhenren.gameplay.path.strength.StrengthPathBranch;
import net.alex.guzhenren.item.GuItem;
import net.alex.guzhenren.item.gu.engine.cast.CastFlow;
import net.alex.guzhenren.item.gu.engine.cast.ChannelFlow;
import net.alex.guzhenren.item.gu.engine.upkeep.UpkeepEngine;
import net.alex.guzhenren.item.gu.form.InputProfile;
import net.alex.guzhenren.item.gu.form.PassiveStacking;
import net.alex.guzhenren.item.gu.row.GuRow;
import net.alex.guzhenren.item.gu.stack.AmplifyCharge;
import net.alex.guzhenren.item.gu.stack.GuSatiety;
import net.alex.guzhenren.item.gu.stack.RefinedGuState;
import net.alex.guzhenren.item.gu.stack.VitalGuState;
import net.alex.guzhenren.item.gu.tag.GuTagLine;
import net.alex.guzhenren.item.gu.tag.GuTagSet;
import net.alex.guzhenren.item.gu.tag.GuUse;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/**
 * 凡蛊的唯一宿主：一只蛊 = 一条行声明（{@link GuRow}），本类不含任何规则分支，只按行的用蛊方式与形态的操作方式
 * （{@link InputProfile}）把 {@link GuItem} 的点击钩子分派给催动流程 {@link CastFlow} 与注入流程 {@link ChannelFlow}，
 * 并给出提示框与物品条。
 * <ul>
 *   <li>⚠ 构造即调 {@code GuRow.validate}（注册期点名抛异常阻止启动）；{@code stacksTo(1)}：炼化、饱食、增幅与本命状态都挂在
 *       物品栈组件上，可堆叠会让整组蛊共用一份。</li>
 *   <li>分派：未就绪（野生、非一次性）按住炼化；含 {@code use/infuse} 按住灌注；只被动的行
 *       （{@code GuRow.isPassiveOnly}）手动右键先过真元、冷却、养蛊门槛（{@code CastFlow.checkPassiveOnlyClick}），都过
 *       才回「该蛊自动生效」；其余按操作方式：一按与原地轻点不蓄力，按住类按转数差蓄力，{@link InputProfile#TAP_AND_HOLD}
 *       另有轻点。原地意图（轮盘、月刃、元老蛊）不经本类，由意图处理直接调 {@link CastFlow}。</li>
 *   <li>⚠ 冷却与一次性扣除都在 {@link CastFlow} 里做，{@link #getCooldownTicks} 恒为 0，钩子返回的扣栈数恒为 0，免得
 *       {@link GuItem} 再挂一遍原版冷却或多扣。功倍轮盘与元老蛊不认副手。拒绝的点击默认吞下（副手物品不被使用或放置）；
 *       一次性消耗的行、以及只被动且叠加或各算各（{@code PassiveStacking.STACKS}、{@code EACH}，天元宝莲族）的行不吞；
 *       只被动但只启动最高一只的（自力更生蛊、苦力蛊）照吞。</li>
 *   <li>提示框常显：蛊名 → 「一转 力道 凡蛊」→ 有力道分支的「力道 • 分支名」→ 挂着增幅时「「功倍蛊」 N 倍增幅余下 K 次」
 *       → 野生时「炼化进度 x/y」、已炼化时饱食行（存粮天数或份数、今日次数、透支，Alex 定 2026-12-08 常显）→ 形态状态行；
 *       按住 Shift（{@code TooltipFlag.hasShiftDown}）再加标签行（{@link GuTagLine}）→ 形态说明行（Alex 定，2026-12-07）。
 *       物品条只有一条：野生画炼化进度，其余画 {@code UpkeepEngine.getBarFraction}（按天计与每日限次为今日剩余次数），
 *       只剩透支时转红画透支余量；还有余量就至少 1 像素（高频蛊剩 1 次为 1/40，取整会画成空条）。</li>
 * </ul>
 */

public final class MortalGuItem extends GuItem implements GuRow.Holder {

    private static final String KIND_KEY = "guzhenren.display.gu";
    private static final String TOOLTIP_REFINE = "guzhenren.item.gu.refine_progress";
    private static final String TOOLTIP_DAYS = "guzhenren.item.gu.satiety.days";
    private static final String TOOLTIP_SHARES = "guzhenren.item.gu.satiety.shares";
    private static final String TOOLTIP_DAILY = "guzhenren.item.gu.satiety.daily";
    private static final String TOOLTIP_AMPLIFY = "guzhenren.item.gu.amplify_charge";
    private static final String CAPTION_REFINING = "guzhenren.hud.refining";
    private static final String CAPTION_REFINING_PLAIN = "guzhenren.hud.refining_plain";
    private static final String CAPTION_CHANNELING = "guzhenren.hud.using";
    private static final String CAPTION_USING_PLAIN = "guzhenren.hud.using_plain";
    private static final float BAR_STEPS = 13.0F;
    private static final float BAR_HUE_FULL = 1.0F / 3.0F;
    private static final float BAR_HUE_EMPTY = 1.0F / 6.0F;
    private static final float BAR_HUE_OVERDRAFT = 0.0F;
    private final GuRow row;

    public MortalGuItem(GuRow row) {
        super(new Properties().stacksTo(1), row.getRank(), row.getPath());
        row.validate(row.getRank() + " " + row.getPath().getSerializedName() + " Gu");
        this.row = row;
    }

    @Override
    public GuRow getRow() { return row; }

    public GuTagSet getTags() { return row.getTags(); }

    @Override
    protected String getKindKey() { return KIND_KEY; }

    private InputProfile getInput() { return row.getForm().getInput(); }

    //region the clicks [点击]
    @Override
    protected boolean hasUse() { return true; }

    @Override
    protected @Nullable Refusal checkUse(Player player, ItemStack stack) {
        if (!CastFlow.isReady(stack)) return ChannelFlow.checkRefine(player, stack);
        if (row.isPassiveOnly()) return CastFlow.checkPassiveOnlyClick(player, stack);
        return row.has(GuUse.INFUSE) ? ChannelFlow.checkPour(player, stack) : CastFlow.check(player, stack);
    }

    @Override
    protected int performUse(ServerPlayer player, ItemStack stack) {
        if (CastFlow.isReady(stack) && !row.has(GuUse.INFUSE) && !row.isPassiveOnly()) CastFlow.cast(player, stack);
        return 0;
    }

    @Override
    protected int useDurationTicks(Player player, ItemStack stack) {
        if (!CastFlow.isReady(stack) || row.has(GuUse.INFUSE)) return ChannelFlow.CHANNEL_MAX_TICKS;
        return switch (getInput()) {
            case INSTANT, TAP_IN_PLACE -> 0;
            case HOLD, TAP_AND_HOLD, WHEEL, OWN_CHAIN -> CastFlow.getChargeTicks(player, row);
        };
    }

    @Override
    protected boolean hasTapUse(Player player, ItemStack stack) {
        return getInput() == InputProfile.TAP_AND_HOLD && CastFlow.isReady(stack);
    }

    @Override
    protected @Nullable Refusal checkTapUse(Player player, ItemStack stack) { return CastFlow.checkTap(player, stack); }

    @Override
    protected int performTapUse(ServerPlayer player, ItemStack stack) {
        CastFlow.tap(player, stack);
        return 0;
    }

    @Override
    protected boolean hasOffhandUse() {
        return getInput() != InputProfile.WHEEL && getInput() != InputProfile.TAP_IN_PLACE;
    }

    @Override
    protected boolean keepsRefusedClick() {
        if (row.has(GuUse.CONSUMABLE)) return false;
        return !row.isPassiveOnly() || row.getForm().getStacking() == PassiveStacking.HIGHEST_ONLY;
    }

    @Override
    protected int getCooldownTicks(ItemStack stack) { return 0; }

    @Override
    public void onUseTick(@NotNull Level level, @NotNull LivingEntity entity, @NotNull ItemStack stack,
                          int remaining) {
        if (entity instanceof ServerPlayer player) ChannelFlow.tick(player, stack, remaining);
    }
    //endregion

    //region the form's item hooks [形态的物品钩子]
    @Override
    public boolean canFitInsideContainerItems(@NotNull ItemStack stack) { return row.getForm().fitsInContainerItems(); }

    @Override
    public boolean onEntityItemUpdate(@NotNull ItemStack stack, @NotNull ItemEntity entity) {
        row.getForm().tickDropped(entity);
        return entity.isRemoved();
    }
    //endregion

    //region display [显示]
    @Override
    public void appendHoverText(@NotNull ItemStack stack, @NotNull TooltipContext context,
                                @NotNull List<Component> tooltip, @NotNull TooltipFlag flag) {
        super.appendHoverText(stack, context, tooltip, flag);
        StrengthPathBranch branch = row.getForm().getStrengthBranch();
        if (branch != null) {
            tooltip.add(ModDisplayText.formatGuBranchLine(getPath(), branch).withStyle(ChatFormatting.GRAY));
        }
        AmplifyCharge charge = AmplifyCharge.get(stack);
        if (charge != null) {
            tooltip.add(Component.translatable(TOOLTIP_AMPLIFY, charge.factor(), charge.usesLeft())
                    .withStyle(ChatFormatting.GRAY));
        }
        if (!CastFlow.isReady(stack)) {
            tooltip.add(Component.translatable(TOOLTIP_REFINE, RefinedGuState.get(stack).refineProgress(),
                    row.getRefineEssence()).withStyle(ChatFormatting.GRAY));
        }
        MutableComponent satiety = formatSatietyLine(stack);
        if (satiety != null) tooltip.add(satiety.withStyle(ChatFormatting.GRAY));
        row.getForm().appendTooltip(stack, context, tooltip);
        if (!flag.hasShiftDown() && !flag.shouldDisplayAllInformation()) return;

        tooltip.add(GuTagLine.format(row.getTags()).withStyle(ChatFormatting.GRAY));
        row.getForm().appendDetail(stack, context, tooltip);
    }

    private @Nullable MutableComponent formatSatietyLine(ItemStack stack) {
        if (!CastFlow.isReady(stack)) return null;
        GuSatiety satiety = UpkeepEngine.getShown(stack);
        if (satiety == null) return null;

        int usesLeft = UpkeepEngine.getShownUsesLeft(stack);
        return switch (row.getRaise()) {
            case DAILY_HIGH, DAILY_MID, DAILY_LOW ->
                    Component.translatable(TOOLTIP_DAYS, satiety.stock(), usesLeft, satiety.overdraftLeft());
            case BY_USAGE -> Component.translatable(TOOLTIP_SHARES, satiety.stock());
            case NO_NEED_DAILY -> Component.translatable(TOOLTIP_DAILY, usesLeft, satiety.overdraftLeft());
            case NO_NEED, SINGLE_USE -> null;
        };
    }

    @Override
    public @NotNull Component chargeCaption(ItemStack stack, int remainingTicks) {
        RefinedGuState state = RefinedGuState.get(stack);
        if (!CastFlow.isReady(stack)) {
            return row.getRefineEssence() > 0L
                    ? Component.translatable(CAPTION_REFINING, state.refineProgress(), row.getRefineEssence())
                    : Component.translatable(CAPTION_REFINING_PLAIN);
        }
        return row.has(GuUse.INFUSE)
                ? Component.translatable(CAPTION_CHANNELING, state.investedEssence(), row.getRoundEssence())
                : Component.translatable(CAPTION_USING_PLAIN);
    }

    @Override
    public @Nullable Float chargeFraction(ItemStack stack, int remainingTicks) {
        if (!CastFlow.isReady(stack)) return getRefineFraction(stack);
        if (!row.has(GuUse.INFUSE) || row.getRoundEssence() <= 0L) return null;
        return RefinedGuState.get(stack).investedEssence() / (float) row.getRoundEssence();
    }

    @Override
    public boolean isBarVisible(@NotNull ItemStack stack) {
        if (!CastFlow.isReady(stack)) return RefinedGuState.get(stack).refineProgress() > 0;
        return UpkeepEngine.getShown(stack) != null
                && (UpkeepEngine.isOverdraftOnly(stack) || UpkeepEngine.getBarFraction(stack) < 1.0F);
    }

    @Override
    public int getBarWidth(@NotNull ItemStack stack) {
        float fraction = getBarFraction(stack);
        return fraction > 0.0F ? Math.max(1, Math.round(fraction * BAR_STEPS)) : 0;
    }

    @Override
    public int getBarColor(@NotNull ItemStack stack) {
        if (CastFlow.isReady(stack) && UpkeepEngine.isOverdraftOnly(stack)) {
            return Mth.hsvToRgb(BAR_HUE_OVERDRAFT, 1.0F, 1.0F);
        }
        return Mth.hsvToRgb(Mth.lerp(getBarFraction(stack), BAR_HUE_EMPTY, BAR_HUE_FULL), 1.0F, 1.0F);
    }

    private float getBarFraction(ItemStack stack) {
        return CastFlow.isReady(stack) ? UpkeepEngine.getBarFraction(stack) : getRefineFraction(stack);
    }

    private float getRefineFraction(ItemStack stack) {
        long cost = row.getRefineEssence();
        return cost <= 0L ? 0.0F : RefinedGuState.get(stack).refineProgress() / (float) cost;
    }

    @Override
    public @NotNull Component getName(@NotNull ItemStack stack) {
        Component name = super.getName(stack);
        if (VitalGuState.isVital(stack)) name = ModDisplayText.formatVital(name);
        return CastFlow.isReady(stack) ? name : ModDisplayText.formatWild(name);
    }

    @Override
    public boolean isFoil(@NotNull ItemStack stack) { return VitalGuState.isVital(stack) || super.isFoil(stack); }
    //endregion
}
