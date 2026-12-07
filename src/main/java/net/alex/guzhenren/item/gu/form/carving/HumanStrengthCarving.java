package net.alex.guzhenren.item.gu.form.carving;

import java.util.List;
import net.alex.guzhenren.gameplay.aperture.Rank;
import net.alex.guzhenren.gameplay.path.EffectCarrier;
import net.alex.guzhenren.gameplay.path.GuPath;
import net.alex.guzhenren.gameplay.path.PathMarks;
import net.alex.guzhenren.gameplay.path.strength.HumanStrength;
import net.alex.guzhenren.gameplay.path.strength.PathStrengthData;
import net.alex.guzhenren.gameplay.path.strength.PathStrengthService;
import net.alex.guzhenren.gameplay.path.strength.StrengthPathBranch;
import net.alex.guzhenren.gameplay.path.strength.StrengthService;
import net.alex.guzhenren.item.GuItem.Refusal;
import net.alex.guzhenren.item.gu.form.CastContext;
import net.alex.guzhenren.item.gu.form.EffectNumbers;
import net.alex.guzhenren.item.gu.form.SubForm;
import net.alex.guzhenren.item.gu.form.shared.MarkInterference;
import net.alex.guzhenren.item.gu.form.shared.PathEffectForm;
import net.alex.guzhenren.item.gu.tag.GuTagSet;
import net.alex.guzhenren.item.gu.tag.GuType;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/**
 * 人力[Human Strength]形态：斤力蛊、十斤力蛊、钧力蛊、十钧力蛊、百钧之力蛊每灌满一轮为玩家叠一层构造时给的人力（枚举
 * {@link HumanStrength}）；形态键为该档人力。
 * <ul>
 *   <li>{@link #check} 依次拦截：持有兽力虚影流或限时兽力增益（{@link MarkInterference}，互斥规则不在本类重复）；该档已叠满
 *       层（提示附层数上限）；已有永久点数加这一层超过承受力（{@link StrengthService#canAdmit}）。百钧之力一层 3,000 点，
 *       凡人装不下，一层也灌不进。</li>
 *   <li>{@link #apply} 经 {@link PathStrengthService#addHumanStrength} 加 {@link #LAYERS_PER_ROUND} 层；层数与道痕记在玩家
 *       身上（该服务自写效果，来源 {@code strength/<人力>}），满层的蛊可转交他人。本类按每层同一数值交出载体与道痕
 *       （{@link PathEffectForm}），供测试与提示核对；行的流派因此须为力道。</li>
 *   <li>具名数值：每层斤数、层数上限与每层道痕点（{@link #JIN_PER_LAYER} 等），数值全在人力枚举上。</li>
 * </ul>
 */

public final class HumanStrengthCarving extends SubForm implements PathEffectForm {

    public static final String JIN_PER_LAYER = "jin_per_layer";
    public static final String MAX_LAYERS = "max_layers";
    public static final String MARK_POINTS_PER_LAYER = "mark_points_per_layer";
    public static final int LAYERS_PER_ROUND = 1;
    private static final String FAILED_LAYERS_FULL = "guzhenren.item.failed.human_strength_full";
    private static final String FAILED_CAPACITY = "guzhenren.item.failed.human_strength_capacity";
    private final HumanStrength kind;

    public HumanStrengthCarving(HumanStrength kind) {
        super(GuType.HUMAN_STRENGTH);
        this.kind = kind;
    }

    public @NotNull HumanStrength getKind() { return kind; }

    //region declaration [声明]
    @Override
    public @Nullable String getMismatch(Rank rank, GuTagSet tags) {
        String path = CarvingRows.getPathMismatch(tags, GuPath.STRENGTH);
        return path != null ? path : CarvingRows.getMismatch(tags);
    }

    @Override
    public EffectNumbers getNumbers(Rank rank) {
        return EffectNumbers.EMPTY.with(JIN_PER_LAYER, kind.getJin())
                .with(MAX_LAYERS, kind.getMaxLayers())
                .with(MARK_POINTS_PER_LAYER, PathStrengthData.getMarkPoints(kind.getJin()));
    }

    @Override
    public Object getEffectKey() { return kind; }

    @Override
    public EffectCarrier getCarrier() { return EffectCarrier.BODY; }

    @Override
    public PathMarks getEffectMarks(Rank rank) {
        return PathMarks.ofPoints(PathStrengthData.getMarkPoints(kind.getJin()));
    }
    //endregion

    //region channeled round [灌注一轮]
    @Override
    public @Nullable Refusal check(CastContext context) {
        ServerPlayer player = context.player();
        Refusal interference = MarkInterference.check(player, StrengthPathBranch.HUMAN_JUN_STRENGTH);
        if (interference != null) return interference;

        if (PathStrengthService.getHumanStrength(player, kind) >= kind.getMaxLayers()) {
            return new Refusal(FAILED_LAYERS_FULL, Component.literal(String.valueOf(kind.getMaxLayers())));
        }
        return StrengthService.canAdmit(player, kind) ? null : new Refusal(FAILED_CAPACITY);
    }

    @Override
    public void apply(CastContext context) {
        PathStrengthService.addHumanStrength(context.player(), kind, LAYERS_PER_ROUND);
    }
    //endregion

    @Override
    public void appendTooltip(ItemStack stack, Item.TooltipContext context, List<Component> lines) {
        MarkInterference.appendBranch(lines, StrengthPathBranch.HUMAN_JUN_STRENGTH);
    }
}
