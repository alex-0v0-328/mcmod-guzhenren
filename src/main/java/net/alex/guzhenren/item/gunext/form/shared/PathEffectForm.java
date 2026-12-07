package net.alex.guzhenren.item.gunext.form.shared;

import net.alex.guzhenren.gameplay.aperture.Rank;
import net.alex.guzhenren.gameplay.path.EffectCarrier;
import net.alex.guzhenren.gameplay.path.PathMarks;

/**
 * 写流派效果的下属形态交出载体与道痕的接口：形态模块实现它，跨形态效果管线据此给效果盖 {@link EffectStamp}。
 * <ul>
 *   <li>载体与道痕是形态私有数值，经形态构造参数传入（不再挂在行上）；没有特别数值时道痕取
 *       {@link EffectStamp#getDefaultMarks}（{@code 12 × 4^(R-1)} 点）。</li>
 *   <li>功倍蛊的形态也实现它：被增幅的效果按它补律道道痕（{@code TimedEffects.markAmplified}）。</li>
 * </ul>
 */

public interface PathEffectForm {

    EffectCarrier getCarrier();

    PathMarks getEffectMarks(Rank rank);
}
