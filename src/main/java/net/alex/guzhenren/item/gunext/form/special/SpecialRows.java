package net.alex.guzhenren.item.gunext.form.special;

import java.util.Set;
import net.alex.guzhenren.gameplay.aperture.Aperture;
import net.alex.guzhenren.gameplay.aperture.Rank;
import net.alex.guzhenren.gameplay.aperture.Stage;
import net.alex.guzhenren.item.GuItem.Refusal;
import net.alex.guzhenren.item.gunext.tag.GuTagSet;
import net.alex.guzhenren.item.gunext.tag.GuTarget;
import net.alex.guzhenren.item.gunext.tag.GuUse;
import net.minecraft.network.chat.Component;
import org.jetbrains.annotations.Nullable;

/**
 * 设计表「其他形态」六种一次性蛊共用的两道校验，只供本包形态调用。
 * <ul>
 *   <li>{@link #getMismatch}：行须为主动 + 一次性消耗、作用对象等于该形态在表里的对象、不带功倍标记（表里六种都没有）；
 *       一次性养蛊与一次性消耗成对由行声明自己把关。</li>
 *   <li>{@link #checkStage}：舍利蛊[Relics Gu]与石窍蛊[Stone Aperture Gu]升境界前的门槛，目标空窍转数须等于本蛊转数、且
 *       未到巅峰，否则依次以「境界不符」「已至 X 巅峰」拒绝（承接旧宿主的 {@code checkStageUpGate}）。</li>
 * </ul>
 */

final class SpecialRows {

    private static final String FAILED_STAGE_PEAK = "guzhenren.item.failed.stage_peak";
    private static final Set<GuUse> ONE_SHOT_USES = Set.of(GuUse.ACTIVE, GuUse.CONSUMABLE);

    private SpecialRows() {}

    static @Nullable String getMismatch(GuTagSet tags, GuTarget target) {
        if (!tags.uses().equals(ONE_SHOT_USES)) return "is a one-shot form but is used " + tags.uses();
        if (tags.target() != target) return "should target " + target + " but targets " + tags.target();
        if (tags.amplify().isMarked()) return "is a one-shot form but is marked " + tags.amplify();
        return null;
    }

    static @Nullable Refusal checkStage(Aperture aperture, Rank guRank) {
        if (aperture.rank() != guRank) return new Refusal(Refusal.RANK_MISMATCH);
        return aperture.stage() == Stage.HIGHEST
                ? new Refusal(FAILED_STAGE_PEAK, Component.translatable(aperture.rank().getTranslationKey())) : null;
    }
}
