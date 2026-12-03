package net.alex.guzhenren.item.gu.mortal.behavior;

import net.alex.guzhenren.item.gu.MortalGuItem;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/**
 * 增幅结算结果：效果倍率与付费的增幅蛊实例（未增幅时为 {@link #NONE}，倍率为 1、付费蛊为 {@code null}）。
 * <ul>
 *   <li>{@link #bill} 是可增幅行为在目标蛊生效时的唯一计费入口：对当前驱动中或副手握持的增幅方（{@link Amplifier}）当场
 *       扣费，目标蛊须声明 {@code canBeAmplified}。</li>
 *   <li>唯一可变静态字段 {@code driving} 为服务端单次 {@link #drive} 调用栈内的线程上下文，由 {@code try/finally} 严格
 *       包裹，不跨调用或跨玩家留存。</li>
 * </ul>
 */

public record Amplification(int factor, @Nullable MortalGuItem payer) {

    public static final Amplification NONE = new Amplification(1, null);

    private static @Nullable Driving driving;

    private record Driving(ServerPlayer player, ItemStack amplifier) {}

    public static @NotNull Amplification bill(ServerPlayer player, MortalGuItem driven) {
        ItemStack stack = driving != null && driving.player() == player ? driving.amplifier() : player.getOffhandItem();
        if (!(stack.getItem() instanceof MortalGuItem payer && payer instanceof Amplifier amplifier)
                || !driven.canBeAmplified()) {
            return NONE;
        }
        return amplifier.tryBill(player, stack, driven) ? new Amplification(amplifier.getMultiplier(), payer) : NONE;
    }

    public static void drive(ServerPlayer player, ItemStack amplifier, Runnable use) {
        driving = new Driving(player, amplifier);
        try {
            use.run();
        } finally {
            driving = null;
        }
    }
}
