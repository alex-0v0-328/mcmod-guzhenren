package net.alex.guzhenren.gameplay.path.timed;

import net.alex.guzhenren.gameplay.path.PathEffect;
import net.alex.guzhenren.gameplay.path.PathEffectService;
import net.alex.guzhenren.registry.effect.ModPathEffectTypes;
import net.minecraft.core.Holder;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.entity.player.Player;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/**
 * 限时增益[{@link TimedBuff}]流派效果的真值查询：玩法规则（暴击档、蓄力门槛、远程拳、冲刺）一律经此类读取，不读原版药水
 * 图标（图标仅作投影，{@code /effect clear} 或不死图腾可让其暂隐至下一轮心跳）。同种增益并存时取等级最高者，已到期而心
 * 跳尚未清掉的不算；授予与续期在 {@code TimedEffects}。
 */

public final class TimedBuffs {

    private TimedBuffs() {}

    public static @Nullable PathEffect<TimedBuff> findBuff(@NotNull Player player,
                                                           @NotNull Holder<MobEffect> effect) {
        PathEffect<TimedBuff> found = null;
        long now = player.level().getGameTime();
        for (PathEffect<?> candidate : PathEffectService.getEffects(player)) {
            if (candidate.type() != ModPathEffectTypes.BUFF || candidate.hasRunOut(now)) continue;

            @SuppressWarnings("unchecked")
            PathEffect<TimedBuff> buff = (PathEffect<TimedBuff>) candidate;
            if (buff.payload().is(effect) && (found == null
                    || buff.payload().amplifier() > found.payload().amplifier())) found = buff;
        }
        return found;
    }

    public static boolean hasBuff(@NotNull Player player, @NotNull Holder<MobEffect> effect) {
        return findBuff(player, effect) != null;
    }

    public static int getBuffTicksLeft(@NotNull Player player, @NotNull Holder<MobEffect> effect) {
        PathEffect<TimedBuff> buff = findBuff(player, effect);
        return buff == null ? 0 : (int) Math.min(Integer.MAX_VALUE,
                buff.getTicksLeft(player.level().getGameTime()));
    }
}
