package net.alex.guzhenren.item.gu;

import net.alex.guzhenren.gameplay.clock.TimeFlow;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemCooldowns;
import org.jetbrains.annotations.Nullable;

/**
 * 需照顾蛊[Tended Gu]（{@code TendedGuItem}）唯一物品冷却的时间戳工具：物品栈上的 {@code COOLDOWN_UNTIL} 存主世界游戏刻
 * 的到期时刻，是跨重登与跨容器的冷却真值；原版物品冷却只是它的镜像，用来挡点击并绘制扇形转圈。读取剩余冷却时取玩家所在
 * 世界的游戏时间，维度与主世界共用同一计时，客户端亦然。
 * <ul>
 *   <li>⚠ {@link #createUntil} 写入时直接按玩家当前时间流速（{@link TimeFlow#shortenWait}）缩短等待，读取时不再二次缩
 *       放，避免进行中的冷却因流速变化而跳变。</li>
 *   <li>⚠ {@link #untilLeft} 只认最慢流速（{@link TimeFlow#MIN_RATE}）拉长后的窗口内的到期时刻；超前量越过该上限即判为
 *       跨存档迁移带来的异世界时间戳，直接视为无冷却。</li>
 *   <li>{@link #mirror} 只在原版冷却空着时补写镜像，原版冷却在走时一律不覆盖。</li>
 *   <li>⚠ 时间戳按物品栈存，原版冷却按物品种类挡且重登即清：同种的另一只蛊在线时一并被挡；登录时不补镜像，重登后在
 *       上一只被拒点或被自动催动复查、重新补写镜像之前，另一只不受它的冷却约束。</li>
 * </ul>
 */

public final class GuCooldowns {

    private GuCooldowns() {}

    public static long createUntil(ServerPlayer player, int ticks) {
        return player.server.overworld().getGameTime() + TimeFlow.shortenWait(player, ticks);
    }

    public static int untilLeft(long now, @Nullable Long until, int window) {
        if (until == null || window <= 0) return 0;

        long left = until - now;
        return left <= 0L || left > TimeFlow.shortenWait(TimeFlow.MIN_RATE, window) ? 0 : (int) left;
    }

    public static int getCooldownLeft(Player player, @Nullable Long until, int window) {
        return untilLeft(player.level().getGameTime(), until, window);
    }

    public static void mirror(ItemCooldowns cooldowns, Item item, int left) {
        if (left > 0 && !cooldowns.isOnCooldown(item)) cooldowns.addCooldown(item, left);
    }
}
