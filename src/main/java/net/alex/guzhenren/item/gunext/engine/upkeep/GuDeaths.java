package net.alex.guzhenren.item.gunext.engine.upkeep;

import java.util.UUID;
import net.alex.guzhenren.core.ModEvents;
import net.alex.guzhenren.item.gunext.stack.VitalGuState;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;

/**
 * 凡蛊[Mortal Gu]的唯一死因：饿死 {@link #starve}。
 * <ul>
 *   <li>本类是蛊死亡的唯一汇流点，也是 {@link VitalGuLostEvent} 的唯一发布方；新增死因必须经由此处统一收口。</li>
 *   <li>豁免只有创造模式：持有者为创造模式时返回 false，什么也不做；本命蛊[Vital Gu]同样会饿死。</li>
 *   <li>⚠ 未豁免时依次公告（离线结算用「离开期间」文案）、为本命蛊发布事件（监听方要读完整物品栈）、最后扣减物品栈，
 *       返回 true；调用方不再移除，已生效的效果与已写道痕不受影响。</li>
 *   <li>{@link #announce} 是养蛊引擎发蛊虫系统消息的共用写法（「某蛊……」，蛊名取物品栈显示名）。</li>
 * </ul>
 */

public final class GuDeaths {

    private static final String MSG_STARVED = "guzhenren.item.gu.satiety.starved";
    private static final String MSG_STARVED_OFFLINE = "guzhenren.item.gu.satiety.starved_offline";

    private GuDeaths() {}

    public static boolean starve(ServerPlayer holder, ItemStack stack) { return starve(holder, stack, false); }

    public static boolean starve(ServerPlayer holder, ItemStack stack, boolean away) {
        if (holder.getAbilities().instabuild || stack.isEmpty()) return false;

        announce(holder, stack, away ? MSG_STARVED_OFFLINE : MSG_STARVED);
        UUID uuid = VitalGuState.getOwner(stack);
        if (uuid != null) ModEvents.post(new VitalGuLostEvent(holder.server, uuid, stack));
        stack.shrink(1);
        return true;
    }

    static void announce(ServerPlayer player, ItemStack stack, String key) {
        player.sendSystemMessage(Component.translatable(key, stack.getHoverName()));
    }
}
