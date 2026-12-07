package net.alex.guzhenren.item.gunext.form.special;

import net.alex.guzhenren.gameplay.aperture.ApertureData;
import net.alex.guzhenren.gameplay.aperture.ApertureNourishService;
import net.alex.guzhenren.gameplay.aperture.ApertureService;
import net.alex.guzhenren.gameplay.aperture.ApertureStatus;
import net.alex.guzhenren.gameplay.aperture.Rank;
import net.alex.guzhenren.gameplay.path.EffectCarrier;
import net.alex.guzhenren.gameplay.path.PathMarks;
import net.alex.guzhenren.item.GuItem.Refusal;
import net.alex.guzhenren.item.gunext.form.CastContext;
import net.alex.guzhenren.item.gunext.form.InputProfile;
import net.alex.guzhenren.item.gunext.form.SubForm;
import net.alex.guzhenren.item.gunext.form.shared.EffectStamp;
import net.alex.guzhenren.item.gunext.form.shared.PathEffectForm;
import net.alex.guzhenren.item.gunext.tag.GuTagSet;
import net.alex.guzhenren.item.gunext.tag.GuTarget;
import net.alex.guzhenren.item.gunext.tag.GuType;
import net.minecraft.world.entity.player.Player;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/**
 * 石窍蛊[Stone Aperture Gu]的形态（{@code type/stone_aperture}，空窍提升至小境界巅峰但无法精进）：一按把目标空窍直接
 * 推到本转巅峰并永久石化（{@link ApertureNourishService#petrify}：温养清零、压力 0、不再回复）。
 * <ul>
 *   <li>目标 {@link #getStoneTarget}（纯函数，供单测）：主空窍为 {@link ApertureStatus#NORMAL} 就选主空窍，否则才顺延
 *       到 {@code NORMAL} 的第二空窍，都不可用为 {@link #NO_TARGET}；主空窍正常但转数不符时直接拒绝，不顺延。</li>
 *   <li>{@link #check} 拒绝无可用空窍（「无法使用」）、目标空窍转数不等于本蛊或已到巅峰
 *       （{@link SpecialRows#checkStage}）。</li>
 *   <li>形态键 {@link #getEffectKey} 为本蛊转数（{@link Rank}，构造参数，须等于行的转数）：
 *       {@code StateEffects.syncStone} 按石化空窍的转数反查写效果的石窍蛊；实现 {@link PathEffectForm}（载体空窍、默认
 *       道痕），石窍流派效果永久。</li>
 * </ul>
 */

public final class StoneAperture extends SubForm implements PathEffectForm {

    public static final int NO_TARGET = -1;
    private final Rank keyRank;

    public StoneAperture(Rank rank) {
        super(GuType.STONE_APERTURE);
        keyRank = rank;
    }

    @Override
    public InputProfile getInput() { return InputProfile.INSTANT; }

    @Override
    public Object getEffectKey() { return keyRank; }

    @Override
    public @Nullable String getMismatch(Rank rank, GuTagSet tags) {
        if (rank != keyRank) return "keys its stone effect by " + keyRank + " but is of " + rank;
        return SpecialRows.getMismatch(tags, GuTarget.SELF_APERTURE);
    }

    @Override
    public EffectCarrier getCarrier() { return EffectCarrier.APERTURE; }

    @Override
    public PathMarks getEffectMarks(Rank rank) { return EffectStamp.getDefaultMarks(rank); }

    //region the target [目标]
    public static int getStoneTarget(@NotNull ApertureStatus primary, @NotNull ApertureStatus second) {
        if (primary == ApertureStatus.NORMAL) return ApertureData.PRIMARY;
        if (second == ApertureStatus.NORMAL) return ApertureData.SECOND;
        return NO_TARGET;
    }

    private static int getTargetOf(Player player) {
        ApertureData data = ApertureService.get(player);
        int primary = data.getFirstIndex();
        int second = data.getSecondIndex();
        int target = getStoneTarget(
                primary < 0 ? ApertureStatus.DEAD : ApertureService.getStatus(player, primary),
                second < 0 ? ApertureStatus.DEAD : ApertureService.getStatus(player, second));
        if (target == NO_TARGET) return NO_TARGET;
        return target == ApertureData.SECOND ? Math.max(second, 0) : Math.max(primary, 0);
    }
    //endregion

    @Override
    public @Nullable Refusal check(CastContext context) {
        int target = getTargetOf(context.player());
        if (target == NO_TARGET) return new Refusal(Refusal.CANNOT_USE);
        return SpecialRows.checkStage(ApertureService.getAperture(context.player(), target), context.rank());
    }

    @Override
    public void apply(CastContext context) {
        int target = getTargetOf(context.player());
        if (target != NO_TARGET) ApertureNourishService.petrify(context.player(), target);
    }
}
