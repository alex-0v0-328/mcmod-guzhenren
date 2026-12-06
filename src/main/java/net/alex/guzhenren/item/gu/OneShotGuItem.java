package net.alex.guzhenren.item.gu;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;

/**
 * 一次性蛊宿主：继承 {@link MortalGuItem}，右键单击即催动并消耗物品栈，不炼化、不耗真元[Essence]，自身不维护任
 * 何物品栈状态。
 * <ul>
 *   <li>{@link #useDurationTicks} 恒为 0，催动后施加 {@link #ONE_SHOT_COOLDOWN_TICKS}（0.5 秒）冷却；{@link #checkUse}
 *       只依次校验行为列表；{@link #performUse} 执行全部行为并消耗 1 只蛊虫（希望蛊[Hope Gu]因需启动持续开窍
 *       [Awakening]仪式而直接继承 {@link MortalGuItem}，不走本类）。</li>
 * </ul>
 */

public class OneShotGuItem extends MortalGuItem {

    public OneShotGuItem(GuProperties guProperties, GuBehavior... behaviors) {
        super(new Properties(), guProperties, behaviors);
    }

    @Override
    protected final boolean isOneShot() { return true; }

    //region the one press [一按]
    @Override
    protected final @Nullable Refusal checkUse(Player player, ItemStack stack) { return checkModules(player, stack); }

    @Override
    protected final int performUse(ServerPlayer player, ItemStack stack) {
        applyModules(player, stack);
        return 1;
    }

    @Override
    protected final int useDurationTicks(Player player, ItemStack stack) { return 0; }

    @Override
    protected int getCooldownTicks(ItemStack stack) { return ONE_SHOT_COOLDOWN_TICKS; }
    //endregion
}
