package net.alex.guzhenren.item.gunext.engine.vital;

import net.alex.guzhenren.item.gunext.row.GuRow;
import net.alex.guzhenren.item.gunext.stack.RefinedGuState;
import net.alex.guzhenren.item.gunext.tag.GuTagSet;
import net.minecraft.world.item.ItemStack;

/**
 * 本命规则：能否把一只蛊放进本命槽的唯一判定，本命槽菜单与一切绑定入口都调 {@link #canBeVital}。
 * <ul>
 *   <li>可作本命 = 交出行声明的凡蛊（{@link GuRow#of(ItemStack)}）、已炼化、整行标签不禁本命
 *       （{@link GuTagSet#deniesVital}：道痕蚀刻类、一次性消耗、存储型元老蛊）；只看标签，不按物品类或宿主类型
 *       排除。</li>
 *   <li>纯参数重载 {@link #canBeVital(GuTagSet, boolean)} 供单测与已取到行的调用方。</li>
 * </ul>
 */

public final class VitalRule {

    private VitalRule() {}

    public static boolean canBeVital(ItemStack stack) {
        GuRow row = GuRow.of(stack);
        return row != null && canBeVital(row.getTags(), RefinedGuState.isRefined(stack));
    }

    public static boolean canBeVital(GuTagSet tags, boolean refined) { return refined && !tags.deniesVital(); }
}
