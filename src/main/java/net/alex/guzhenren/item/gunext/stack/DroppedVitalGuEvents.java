package net.alex.guzhenren.item.gunext.stack;

import net.minecraft.world.entity.item.ItemEntity;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;

/**
 * 落地本命蛊的事件处理类：本命蛊可照常丢弃（Q 键、容器界面外拖出），落地后保留本命绑定，掉落物永不自然消失（Alex 定）。
 * <ul>
 *   <li>在掉落物进入世界时（{@link EntityJoinLevelEvent}）统一设 {@link ItemEntity#setUnlimitedLifetime}，丢弃、离开
 *       宝黄天[Treasure Yellow Heaven]吐出暂存、容器破坏等来源一并覆盖。</li>
 *   <li>宝黄天内的丢弃仍由 {@code TreasureYellowHeavenGuardEvents} 收回背包或暂存，界内不生成掉落物。</li>
 *   <li>⚠ 蛊虫重建过渡期本类不带 {@code @EventBusSubscriber}（旧包同名类仍在订阅，重复订阅会双重结算）；整合时补上
 *       {@code @EventBusSubscriber(modid = Guzhenren.MOD_ID)}。</li>
 * </ul>
 */

public final class DroppedVitalGuEvents {

    private DroppedVitalGuEvents() {}

    @SubscribeEvent
    public static void onEntityJoin(EntityJoinLevelEvent event) {
        if (event.getEntity() instanceof ItemEntity drop && VitalGuState.isVital(drop.getItem())) {
            drop.setUnlimitedLifetime();
        }
    }
}
