package net.alex.guzhenren.item.gunext.form.special;

import net.alex.guzhenren.gameplay.aperture.ApertureData;
import net.alex.guzhenren.gameplay.aperture.ApertureService;
import net.alex.guzhenren.gameplay.aperture.Rank;
import net.alex.guzhenren.item.GuItem.Refusal;
import net.alex.guzhenren.item.gunext.form.CastContext;
import net.alex.guzhenren.item.gunext.form.InputProfile;
import net.alex.guzhenren.item.gunext.form.SubForm;
import net.alex.guzhenren.item.gunext.tag.GuTagSet;
import net.alex.guzhenren.item.gunext.tag.GuTarget;
import net.alex.guzhenren.item.gunext.tag.GuType;
import org.jetbrains.annotations.Nullable;

/**
 * 第二空窍蛊[Second Aperture Gu]的形态（{@code type/second_aperture}，开第二空窍）：按本蛊转数开启或升级第二空窍，唯一
 * 途径是 {@link ApertureService#openSecond}（初阶、甲等 8/10 资质、温养进度归零，保留已绑定流派）。
 * <ul>
 *   <li>{@link #check} 只拒绝已有转数不低于本蛊的第二空窍（「境界不符」）；高转可覆盖升级低转。其余一律放行：有无主
 *       空窍、主空窍转数高低、是否僵尸化都可用。</li>
 * </ul>
 */

public final class SecondAperture extends SubForm {

    public SecondAperture() { super(GuType.SECOND_APERTURE); }

    @Override
    public InputProfile getInput() { return InputProfile.INSTANT; }

    @Override
    public @Nullable String getMismatch(Rank rank, GuTagSet tags) {
        return SpecialRows.getMismatch(tags, GuTarget.SELF_APERTURE);
    }

    @Override
    public @Nullable Refusal check(CastContext context) {
        ApertureData data = ApertureService.get(context.player());
        int index = data.getSecondIndex();
        return index >= 0 && data.get(index).rank().ordinal() >= context.rank().ordinal()
                ? new Refusal(Refusal.RANK_MISMATCH) : null;
    }

    @Override
    public void apply(CastContext context) { ApertureService.openSecond(context.player(), context.rank()); }
}
