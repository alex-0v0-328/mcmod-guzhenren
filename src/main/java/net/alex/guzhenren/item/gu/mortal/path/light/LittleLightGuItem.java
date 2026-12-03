package net.alex.guzhenren.item.gu.mortal.path.light;

import java.util.List;
import net.alex.guzhenren.item.gu.GuProperties;
import net.alex.guzhenren.item.gu.tending.TendedGuItem;
import net.alex.guzhenren.registry.item.ModDataComponents;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.NotNull;

/**
 * 小光蛊[Little Light Gu]物品：一转持续照顾型蛊[Tended Gu]，催动作为手持强光开关而非单次法术效果。
 * <ul>
 *   <li>动态光源由 {@code assets/guzhenren/dynamiclights/item/} 下两份 LambDynamicLights 配置声明；点亮组件
 *       {@link ModDataComponents#LITTLE_LIGHT_BRIGHT} 同步至客户端且仅在开启期间存在，熄灭时直接移除而非写入
 *       {@code false}，以便匹配器区分开关状态并保证熄灭后的物品栈与新物品栈完全一致。</li>
 *   <li>⚠ 开关点亮不消耗真元：覆写 {@link #performOwnUse} 接管催动，{@link #useThreshold} 恒返回 {@code 0L}。</li>
 *   <li>⚠ 截止时刻 {@link ModDataComponents#LITTLE_LIGHT_BRIGHT_UNTIL} 按世界时钟、仅在开关切换时写入一次，绝不每 tick
 *       递减写回（每次修改组件都会触发该背包槽位全量网络同步）；仅随身物品栈执行 {@link #inventoryTick}，故箱中或地
 *       上的已点亮小光蛊超时后要等拾回身上才熄灭。</li>
 *   <li>{@link ModDataComponents#LITTLE_LIGHT_FORCED} 标记强行催动[Forced Use]点亮的一轮，与点亮组件同写同删，灯灭时
 *       据此力竭；{@link #canBeVital} 据此令本命槽拒收。</li>
 * </ul>
 */

public final class LittleLightGuItem extends TendedGuItem {

    public static final int BRIGHT_TICKS = 2_400;
    private static final String TOOLTIP_BRIGHT = "guzhenren.item.gu.little_light_bright";

    public LittleLightGuItem(GuProperties guProperties) {
        super(guProperties);
    }

    public static boolean isBright(ItemStack stack) {
        return stack.getOrDefault(ModDataComponents.LITTLE_LIGHT_BRIGHT, false);
    }

    @Override
    public boolean canBeVital(ItemStack stack) { return !stack.has(ModDataComponents.LITTLE_LIGHT_FORCED); }

    //region the switch [开关]
    @Override
    protected int performOwnUse(ServerPlayer player, ItemStack stack) {
        feed(player, stack);
        if (isBright(stack)) {
            turnOff(player, stack);
            return 0;
        }
        if (stopsShortUse(player, stack)) return REFUSED;

        boolean forced = isShortOfUse(player, stack);
        payRound(player, stack);
        stack.set(ModDataComponents.LITTLE_LIGHT_BRIGHT, true);
        stack.set(ModDataComponents.LITTLE_LIGHT_BRIGHT_UNTIL, player.level().getGameTime() + BRIGHT_TICKS);
        if (forced) stack.set(ModDataComponents.LITTLE_LIGHT_FORCED, true);
        return 0;
    }

    private void payRound(ServerPlayer player, ItemStack stack) {
        int owedBefore = hunger.getOverdraft(stack);
        hunger.spendUse(player, stack, 1);
        feedAndWarn(player, stack, owedBefore);
    }

    @Override
    protected long useThreshold(ItemStack stack) { return 0L; }

    private void turnOff(ServerPlayer player, ItemStack stack) {
        boolean forced = stack.has(ModDataComponents.LITTLE_LIGHT_FORCED);
        stack.remove(ModDataComponents.LITTLE_LIGHT_BRIGHT);
        stack.remove(ModDataComponents.LITTLE_LIGHT_BRIGHT_UNTIL);
        stack.remove(ModDataComponents.LITTLE_LIGHT_FORCED);
        endUse(player, stack, forced);
    }
    //endregion

    //region the round [一轮]
    @Override
    public void inventoryTick(@NotNull ItemStack stack, @NotNull Level level, @NotNull Entity entity, int slot,
                              boolean selected) {
        if (level.isClientSide || !(entity instanceof ServerPlayer player) || !isBright(stack)) return;

        Long until = stack.get(ModDataComponents.LITTLE_LIGHT_BRIGHT_UNTIL);
        if (until != null && level.getGameTime() < until) return;

        turnOff(player, stack);
    }
    //endregion

    @Override
    public void appendHoverText(@NotNull ItemStack stack, @NotNull TooltipContext context,
                                @NotNull List<Component> tooltip, @NotNull TooltipFlag flag) {
        super.appendHoverText(stack, context, tooltip, flag);
        if (isBright(stack)) tooltip.add(Component.translatable(TOOLTIP_BRIGHT).withStyle(ChatFormatting.YELLOW));
    }
}
