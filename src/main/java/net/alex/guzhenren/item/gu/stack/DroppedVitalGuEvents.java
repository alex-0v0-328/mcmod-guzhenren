package net.alex.guzhenren.item.gu.stack;

import net.alex.guzhenren.Guzhenren;
import net.minecraft.world.entity.item.ItemEntity;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;

/**
 * 落地本命蛊的事件订阅类：本命蛊可照常丢弃（Q 键、容器界面外拖出），落地后保留本命绑定，掉落物永不自然消失（Alex 定）。
 * <ul>
 *   <li>在掉落物进入世界时（{@link EntityJoinLevelEvent}）统一设 {@link ItemEntity#setUnlimitedLifetime}，丢弃、离开
 *       宝黄天[Treasure Yellow Heaven]吐出暂存、容器破坏等来源一并覆盖。</li>
 *   <li>宝黄天内的丢弃仍由 {@code TreasureYellowHeavenGuardEvents} 收回背包或暂存，界内不生成掉落物。</li>
 * </ul>
 */

@EventBusSubscriber(modid = Guzhenren.MOD_ID)
public final class DroppedVitalGuEvents {

    private DroppedVitalGuEvents() {}

    @SubscribeEvent
    public static void onEntityJoin(EntityJoinLevelEvent event) {
        if (event.getEntity() instanceof ItemEntity drop && VitalGuState.isVital(drop.getItem())) {
            drop.setUnlimitedLifetime();
        }
    }
}
