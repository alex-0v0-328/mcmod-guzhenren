package net.alex.guzhenren.item.gu.tending;

import net.minecraft.world.item.ItemStack;

/**
 * 测试用的需照顾蛊[Tended Gu]包内成员入口，供 {@code item.gu.tending} 包外的测试调用宿主的受保护钩子：只转发真元门槛
 * 基数 {@link #useThreshold}，其余成员测试直调公开入口。
 */
public final class TendedGuAccess {

    private TendedGuAccess() {}

    public static long useThreshold(TendedGuItem gu, ItemStack stack) { return gu.useThreshold(stack); }
}
