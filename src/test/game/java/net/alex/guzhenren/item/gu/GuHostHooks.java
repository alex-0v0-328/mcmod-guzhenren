package net.alex.guzhenren.item.gu;

import java.lang.reflect.Method;
import net.alex.guzhenren.item.GuItem;
import net.minecraft.world.item.ItemStack;

/**
 * 测试用的凡蛊宿主受保护钩子入口：只转发物品栈上真正施加的冷却 {@code getCooldownTicks}，供数值表与设定库对照两套测试
 * 共用，免得各自再按宿主类型猜一遍冷却。
 */

final class GuHostHooks {

    private GuHostHooks() {}

    /** 物品栈上真正施加的冷却：宿主的受保护钩子，经反射取得并按虚方法分派到各宿主的覆写。 */
    static int getCooldownTicks(MortalGuItem gu) {
        try {
            Method method = GuItem.class.getDeclaredMethod("getCooldownTicks", ItemStack.class);
            method.setAccessible(true);
            return (int) method.invoke(gu, new ItemStack(gu));
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException("cooldown of " + gu, e);
        }
    }
}
