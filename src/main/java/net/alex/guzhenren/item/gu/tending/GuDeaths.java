package net.alex.guzhenren.item.gu.tending;

import java.util.UUID;
import net.alex.guzhenren.core.ModEvents;
import net.alex.guzhenren.item.gu.stack.VitalGuState;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;

/**
 * 持续照顾型蛊[Tended Gu]的四种死因：饿死 {@link #starve}、力竭 {@link #exhaust}、炼废 {@link #ruin}、伤重
 * {@link #dieOfWounds}。
 * <ul>
 *   <li>本类是全部死因的唯一汇流点，也是 {@link VitalGuLostEvent} 的唯一发布方；新增死因必须经由此处统一收口。</li>
 *   <li>只向持有者公告并为本命蛊[Vital Gu]发布事件，不动物品栈：移除、清槽由调用方负责。</li>
 * </ul>
 */

public final class GuDeaths {

    private static final String MSG_STARVED = "guzhenren.item.gu.starved";
    private static final String MSG_FORCED_DEAD = "guzhenren.item.gu.forced_dead";
    private static final String MSG_REFINE_DEAD = "guzhenren.item.gu.refine_dead";
    private static final String MSG_WOUND_DEAD = "guzhenren.item.gu.wound_dead";

    private GuDeaths() {}

    public static void starve(ServerPlayer holder, ItemStack stack) { die(holder, stack, MSG_STARVED); }

    public static void exhaust(ServerPlayer holder, ItemStack stack) { die(holder, stack, MSG_FORCED_DEAD); }

    public static void ruin(ServerPlayer holder, ItemStack stack) { die(holder, stack, MSG_REFINE_DEAD); }

    public static void dieOfWounds(ServerPlayer holder, ItemStack stack) { die(holder, stack, MSG_WOUND_DEAD); }

    private static void die(ServerPlayer holder, ItemStack stack, String key) {
        TendedGuItem.announce(holder, stack, key);
        UUID uuid = VitalGuState.getOwner(stack);
        if (uuid == null) return;

        ModEvents.post(new VitalGuLostEvent(holder.server, uuid, stack));
    }
}
