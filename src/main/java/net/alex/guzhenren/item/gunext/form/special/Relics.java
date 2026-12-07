package net.alex.guzhenren.item.gunext.form.special;

import net.alex.guzhenren.gameplay.aperture.ApertureService;
import net.alex.guzhenren.gameplay.aperture.Rank;
import net.alex.guzhenren.item.GuItem.Refusal;
import net.alex.guzhenren.item.gunext.form.CastContext;
import net.alex.guzhenren.item.gunext.form.EffectNumbers;
import net.alex.guzhenren.item.gunext.form.InputProfile;
import net.alex.guzhenren.item.gunext.form.SubForm;
import net.alex.guzhenren.item.gunext.tag.GuTagSet;
import net.alex.guzhenren.item.gunext.tag.GuTarget;
import net.alex.guzhenren.item.gunext.tag.GuType;
import net.alex.guzhenren.registry.advancement.ModCriteriaTriggers;
import net.minecraft.server.level.ServerPlayer;
import org.jetbrains.annotations.Nullable;

/**
 * 舍利蛊[Relics Gu]一族的形态（{@code type/relics}，小境界提升）：一按把主空窍提升一个小境界
 * （{@code ApertureService.shiftStage} +1），并触发境界进度准则 {@code REACHED_RANK}。
 * <ul>
 *   <li>{@link #check} 经 {@link SpecialRows#checkStage}：主空窍转数须等于本蛊转数、且未到巅峰。</li>
 * </ul>
 */

public final class Relics extends SubForm {

    private static final int STAGE_STEPS = 1;

    public Relics() { super(GuType.RELICS); }

    @Override
    public InputProfile getInput() { return InputProfile.INSTANT; }

    @Override
    public @Nullable String getMismatch(Rank rank, GuTagSet tags) {
        return SpecialRows.getMismatch(tags, GuTarget.SELF_APERTURE);
    }

    @Override
    public EffectNumbers getNumbers(Rank rank) { return EffectNumbers.EMPTY.with("stage_steps", STAGE_STEPS); }

    @Override
    public @Nullable Refusal check(CastContext context) {
        return SpecialRows.checkStage(ApertureService.getAperture(context.player()), context.rank());
    }

    @Override
    public void apply(CastContext context) {
        ServerPlayer player = context.player();
        ApertureService.shiftStage(player, STAGE_STEPS);
        ModCriteriaTriggers.REACHED_RANK.get().trigger(player, ApertureService.getAperture(player));
    }
}
