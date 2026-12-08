package net.alex.guzhenren.effect.timed;

import com.google.common.math.IntMath;
import net.alex.guzhenren.gameplay.clock.TimeRateContributor;
import net.minecraft.util.Mth;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectCategory;

/**
 * 自身时间加速类蛊虫（两更蛊[Second Watch Gu]、三更蛊[Third Watch Gu]）的 {@link TimeRateContributor} 效果基类。
 * <ul>
 *   <li>倍率按层复乘：{@code ratePerLayer ^ 层数}，层数封顶 {@code maxLayers}（两更每层 ×2、至多 2 层即 ×4，三更每层
 *       ×3、至多 2 层即 ×9）；{@link #getNextAmplifier} 给再催后的等级（不过上限）。</li>
 *   <li>两更、三更各自注册（倍率与图标不同），但二者互斥、不并存，倍率从不相加：拒绝在催动门槛
 *       （{@code TimeAcceleration.check}），{@code TimeFlow.getSelfRate} 只取最大者。</li>
 *   <li>持续时间仍按世界时间流逝，五分钟倒计时不会自我加速。</li>
 * </ul>
 */

public class WatchGuEffect extends MobEffect implements TimeRateContributor {

    private final int ratePerLayer;
    private final int maxLayers;

    public WatchGuEffect(MobEffectCategory category, int color, int ratePerLayer, int maxLayers) {
        super(category, color);
        this.ratePerLayer = ratePerLayer;
        this.maxLayers = maxLayers;
    }

    public int getNextAmplifier(int amplifier) { return Mth.clamp(amplifier + 1, 0, maxLayers - 1); }

    @Override
    public int timeRate(int amplifier) {
        return IntMath.saturatedPow(ratePerLayer, Mth.clamp(amplifier + 1, 1, maxLayers));
    }
}
