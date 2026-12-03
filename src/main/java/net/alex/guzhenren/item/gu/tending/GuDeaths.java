package net.alex.guzhenren.item.gu.tending;

import java.util.UUID;
import net.alex.guzhenren.core.ModEvents;
import net.alex.guzhenren.item.gu.stack.VitalGuState;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;

/**
 * 持续照顾型蛊[Tended Gu]的三种死因：力竭 {@link #exhaust}、炼废 {@link #ruin}、伤重 {@link #dieOfWounds}；蛊不会饿死。
 * <ul>
 *   <li>本类是全部死因的唯一汇流点，也是 {@link VitalGuLostEvent} 的唯一发布方；新增死因必须经由此处统一收口。</li>
 *   <li>死因豁免只在此判定：创造模式全免；现任本命蛊[Vital Gu]（{@code VitalGuState.isLiveVital}，旧标记不算）免炼废与
 *       伤重；力竭不看本命，本命蛊付不起饱食在扣费前就被拒。豁免时返回 false，什么也不做。</li>
 *   <li>⚠ 未豁免时依次公告、为本命蛊发布事件（监听方要读完整物品栈）、最后扣减物品栈，返回 true；调用方不再移除。</li>
 * </ul>
 */

public final class GuDeaths {

    private static final String MSG_FORCED_DEAD = "guzhenren.item.gu.forced_dead";
    private static final String MSG_REFINE_DEAD = "guzhenren.item.gu.refine_dead";
    private static final String MSG_WOUND_DEAD = "guzhenren.item.gu.wound_dead";

    private GuDeaths() {}

    public static boolean exhaust(ServerPlayer holder, ItemStack stack) {
        return die(holder, stack, MSG_FORCED_DEAD, false);
    }

    public static boolean ruin(ServerPlayer holder, ItemStack stack) {
        return die(holder, stack, MSG_REFINE_DEAD, true);
    }

    public static boolean dieOfWounds(ServerPlayer holder, ItemStack stack) {
        return die(holder, stack, MSG_WOUND_DEAD, true);
    }

    private static boolean spares(ServerPlayer holder, ItemStack stack, boolean sparesVital) {
        return holder.getAbilities().instabuild || (sparesVital && VitalGuState.isLiveVital(stack, holder.server));
    }

    private static boolean die(ServerPlayer holder, ItemStack stack, String key, boolean sparesVital) {
        if (spares(holder, stack, sparesVital)) return false;

        TendedGuItem.announce(holder, stack, key);
        UUID uuid = VitalGuState.getOwner(stack);
        if (uuid != null) ModEvents.post(new VitalGuLostEvent(holder.server, uuid, stack));
        stack.shrink(1);
        return true;
    }
}
