package net.alex.guzhenren.item.gu.mortal.behavior;

import net.alex.guzhenren.item.gu.MortalGuItem;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;

/**
 * 增幅方[Amplifier]：能倍增另一只凡蛊效果的蛊虫（功倍蛊[Amplify Effect Gu]）向增幅框架暴露的最小接口，
 * {@link Amplification#bill} 经它识别驱动中或副手握持的增幅方并扣费，框架因此不必认得具体的律道物品类。
 */

public interface Amplifier {

    int getMultiplier();

    boolean tryBill(ServerPlayer player, ItemStack stack, MortalGuItem driven);
}
