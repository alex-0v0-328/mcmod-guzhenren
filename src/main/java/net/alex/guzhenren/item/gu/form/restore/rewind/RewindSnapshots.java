package net.alex.guzhenren.item.gu.form.restore.rewind;

import net.alex.guzhenren.core.Ticks;
import net.alex.guzhenren.gameplay.rewind.PlayerRewindService;
import net.alex.guzhenren.gameplay.rewind.RewindClock;
import net.alex.guzhenren.item.gu.engine.passive.PassiveScan;
import net.alex.guzhenren.item.gu.tag.GuType;
import net.minecraft.server.level.ServerPlayer;
import org.jetbrains.annotations.NotNull;

/**
 * 时间回溯（人如故[Man As Before Gu]）的身体快照采样：携带就绪的时间回溯形态蛊时，每 {@code RewindClock.INTERVAL_TICKS}
 * （半个游戏日）记一份快照，环形保留最近 3 份。
 * <ul>
 *   <li>携带面与就绪判定同被动扫描（{@code PassiveScan.find}：每个空窍的本命槽、背包与副手、每个空窍的存储格，已炼化）；
 *       认蛊只看 {@code GuType.TIME_REWIND}。地形恢复不需快照（世界种子即初始地形）。</li>
 *   <li>⚠ {@link #remember} 是每秒入口，由 {@code lifecycle.Heartbeat.beat} 调（临时僵尸、寿元、念头与魂魄结算之后、致
 *       死判定之前，以原样保留濒死瞬间）；只在每个采样整点后的头 1 秒内采样，间隔与「未来快照」的处理归
 *       {@code PlayerRewindService.record} 与 {@code RewindClock}。</li>
 * </ul>
 */

public final class RewindSnapshots {

    private RewindSnapshots() {}

    public static void remember(@NotNull ServerPlayer player) {
        long now = player.level().getGameTime();
        if (now % RewindClock.INTERVAL_TICKS >= Ticks.SECOND) return;

        if (!PassiveScan.find(player, row -> row.getType() == GuType.TIME_REWIND).isEmpty()) {
            PlayerRewindService.record(player, now);
        }
    }
}
