package net.alex.guzhenren.item.gunext.form.shared;

import net.alex.guzhenren.gameplay.body.BodyGrade;
import net.alex.guzhenren.item.GuItem.Refusal;
import net.minecraft.network.chat.Component;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/**
 * 换部位档位的共用门槛：限时换皮（{@code SkinHardening}）与道痕蚀刻的炼体（{@code Tempering} 及其皮、筋、骨子类）都在
 * 催动前问新档能否盖住身上的档位，被拒用同一个键 {@link #FAILED_TAKEN} 并附当前档位译名。
 * <ul>
 *   <li>能否覆盖全由部位枚举的 {@link BodyGrade#canReplace} 决定（如铁皮盖同转或更低转的铜皮、永久皮不盖玉皮），本类不比
 *       高低，只把结果转成拒绝。</li>
 * </ul>
 */

public final class GradeGate {

    public static final String FAILED_TAKEN = "guzhenren.item.failed.tempering_taken";

    private GradeGate() {}

    public static <G extends BodyGrade<G>> @Nullable Refusal check(@NotNull G grade, @NotNull G worn) {
        return grade.canReplace(worn) ? null
                : new Refusal(FAILED_TAKEN, Component.translatable(worn.getTranslationKey()));
    }
}
