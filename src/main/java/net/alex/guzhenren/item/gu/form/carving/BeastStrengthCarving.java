package net.alex.guzhenren.item.gu.form.carving;

import java.util.List;
import net.alex.guzhenren.display.ModDisplayText;
import net.alex.guzhenren.gameplay.aperture.Rank;
import net.alex.guzhenren.gameplay.path.EffectCarrier;
import net.alex.guzhenren.gameplay.path.GuPath;
import net.alex.guzhenren.gameplay.path.PathMarks;
import net.alex.guzhenren.gameplay.path.strength.BeastStrength;
import net.alex.guzhenren.gameplay.path.strength.BeastStrengthFamily;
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
 * 兽力[Beast Strength]形态：白豕蛊、黑豕蛊、熊力蛊、虎力蛊与三转四兽力蛊一轮灌满即永久赋予构造时给的兽力（枚举
 * {@link BeastStrength}）；形态键为该兽力。
 * <ul>
 *   <li>{@link #check} 依次拦截：持有人力钧力流或限时兽力增益（{@link MarkInterference}，互斥规则不在本类重复）；同兽种已
 *       有点数不低于本兽力的永久兽力（{@link PathStrengthData#getCovering}，提示附该兽种当前读数）；肉体承受力容不下
 *       （{@link StrengthService#canAdmit}，不计限时增益）。</li>
 *   <li>{@link #apply} 经 {@link PathStrengthService#grant} 写入并替换同兽种低档兽力；永久兽力的流派效果与道痕
 *       （点数 × 2）由该服务自写，来源为 {@code strength/<兽力>}，不经 {@code EffectStamp}。本类仍按同一数值交出载体与
 *       道痕（{@link PathEffectForm}），供测试与提示核对；行的流派因此须为力道。</li>
 *   <li>具名数值：力量点 {@link #POINTS}、道痕点 {@link #MARK_POINTS} 与兽力附带特性（承受力、疾跑、限时时长、暴击率、
 *       冲刺距离与速度、护盾倍率加成），数值全在兽力枚举上，新增兽力蛊不改本类。</li>
 * </ul>
 */

public final class BeastStrengthCarving extends SubForm implements PathEffectForm {

    public static final String POINTS = "points";
    public static final String MARK_POINTS = "mark_points";
    public static final String CAPACITY_BONUS = "capacity_bonus";
    public static final String SPRINT_BONUS = "sprint_bonus";
    public static final String DURATION_BONUS_TICKS = "duration_bonus_ticks";
    public static final String CRIT_CHANCE_BONUS = "crit_chance_bonus";
    public static final String DASH_BONUS = "dash_bonus";
    public static final String DASH_SPEED_BONUS = "dash_speed_bonus";
    public static final String SHIELD_BONUS = "shield_bonus";
    private static final String FAILED_STRENGTH_HELD = "guzhenren.item.failed.beast_strength_held";
    private static final String FAILED_CAPACITY = "guzhenren.item.failed.beast_strength_capacity";
    private final BeastStrength beast;

    public BeastStrengthCarving(BeastStrength beast) {
        super(GuType.BEAST_STRENGTH);
        this.beast = beast;
    }

    public @NotNull BeastStrength getBeast() { return beast; }

    //region declaration [声明]
    @Override
    public @Nullable String getMismatch(Rank rank, GuTagSet tags) {
        String path = CarvingRows.getPathMismatch(tags, GuPath.STRENGTH);
        return path != null ? path : CarvingRows.getMismatch(tags);
    }

    @Override
    public EffectNumbers getNumbers(Rank rank) {
        return EffectNumbers.EMPTY.with(POINTS, beast.getPoints())
                .with(MARK_POINTS, PathStrengthData.getMarkPoints(beast.getPoints()))
                .with(CAPACITY_BONUS, beast.getCapacityBonus())
                .with(SPRINT_BONUS, beast.getSprintBonus())
                .with(DURATION_BONUS_TICKS, beast.getDurationBonusTicks())
                .with(CRIT_CHANCE_BONUS, beast.getChanceBonus())
                .with(DASH_BONUS, beast.getDashBonus())
                .with(DASH_SPEED_BONUS, beast.getDashSpeedBonus())
                .with(SHIELD_BONUS, beast.getShieldBonus());
    }

    @Override
    public Object getEffectKey() { return beast; }

    @Override
    public EffectCarrier getCarrier() { return EffectCarrier.BODY; }

    @Override
    public PathMarks getEffectMarks(Rank rank) {
        return PathMarks.ofPoints(PathStrengthData.getMarkPoints(beast.getPoints()));
    }
    //endregion

    //region channeled round [灌注一轮]
    @Override
    public @Nullable Refusal check(CastContext context) {
        ServerPlayer player = context.player();
        Refusal interference = MarkInterference.check(player, StrengthPathBranch.BEAST_STRENGTH_PHANTOM);
        if (interference != null) return interference;

        PathStrengthData held = PathStrengthService.get(player);
        BeastStrength covering = held.getCovering(beast);
        if (covering != null) {
            BeastStrengthFamily family = covering.getFamily();
            return new Refusal(FAILED_STRENGTH_HELD, ModDisplayText.formatBeastStrength(family,
                    held.getBeastReadings().getOrDefault(family, 1), held.getInnate(family)));
        }
        return StrengthService.canAdmit(player, beast) ? null : new Refusal(FAILED_CAPACITY);
    }

    @Override
    public void apply(CastContext context) { PathStrengthService.grant(context.player(), beast); }
    //endregion

    @Override
    public void appendTooltip(ItemStack stack, Item.TooltipContext context, List<Component> lines) {
        MarkInterference.appendBranch(lines, StrengthPathBranch.BEAST_STRENGTH_PHANTOM);
    }
}
