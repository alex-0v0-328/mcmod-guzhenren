package net.alex.guzhenren.item.gunext.form.special;

import net.alex.guzhenren.gameplay.aperture.ApertureNourishService;
import net.alex.guzhenren.gameplay.aperture.ApertureService;
import net.alex.guzhenren.gameplay.aperture.Rank;
import net.alex.guzhenren.gameplay.aperture.Talent;
import net.alex.guzhenren.gameplay.aperture.awakening.AwakeningRitualService;
import net.alex.guzhenren.item.GuItem.Refusal;
import net.alex.guzhenren.item.gunext.form.CastContext;
import net.alex.guzhenren.item.gunext.form.InputProfile;
import net.alex.guzhenren.item.gunext.form.SubForm;
import net.alex.guzhenren.item.gunext.tag.GuTagSet;
import net.alex.guzhenren.item.gunext.tag.GuTarget;
import net.alex.guzhenren.item.gunext.tag.GuType;
import net.minecraft.server.level.ServerPlayer;
import org.jetbrains.annotations.Nullable;

/**
 * 希望蛊[Hope Gu]的形态（{@code type/hope}，开窍）：唯一能为玩家开窍[Awakening]的蛊，一按即当场掷出资质[Aptitude]并
 * 启动开窍仪式，后续流程（锁定移动、闪光达峰时开窍）归 {@link AwakeningRitualService}。
 * <ul>
 *   <li>{@link #check} 依次拒绝：已开窍、仪式中、温养空窍中、周围危险
 *       （{@link AwakeningRitualService#isInDanger}）。</li>
 *   <li>资质每次催动当场掷出（{@link Talent#randomTalent} 再 {@link Talent#randomPercent}），不存在物品栈上；扣 1 只与
 *       0.5 秒输入防抖归催动流程。</li>
 * </ul>
 */

public final class Hope extends SubForm {

    private static final String FAILED_AWAKENED = "guzhenren.item.failed.awakened";
    private static final String FAILED_AWAKENING = "guzhenren.item.failed.awakening";
    private static final String FAILED_NOURISHING = "guzhenren.item.failed.nourishing";
    private static final String FAILED_DANGER = "guzhenren.item.failed.awakening_danger";

    public Hope() { super(GuType.HOPE); }

    @Override
    public InputProfile getInput() { return InputProfile.INSTANT; }

    @Override
    public @Nullable String getMismatch(Rank rank, GuTagSet tags) {
        return SpecialRows.getMismatch(tags, GuTarget.SELF_APERTURE);
    }

    @Override
    public @Nullable Refusal check(CastContext context) {
        ServerPlayer player = context.player();
        if (ApertureService.isAwakened(player)) return new Refusal(FAILED_AWAKENED);
        if (AwakeningRitualService.isInRitual(player)) return new Refusal(FAILED_AWAKENING);
        if (ApertureNourishService.isCultivating(player)) return new Refusal(FAILED_NOURISHING);
        return AwakeningRitualService.isInDanger(player) ? new Refusal(FAILED_DANGER) : null;
    }

    @Override
    public void apply(CastContext context) {
        AwakeningRitualService.start(context.player(), Talent.randomPercent(Talent.randomTalent()));
    }
}
