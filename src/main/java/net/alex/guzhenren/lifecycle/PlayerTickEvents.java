package net.alex.guzhenren.lifecycle;

import net.alex.guzhenren.Guzhenren;
import net.alex.guzhenren.gameplay.path.strength.SprintSpeedService;
import net.alex.guzhenren.item.gu.form.effect.HardshipStrengthForm;
import net.alex.guzhenren.item.gu.form.restore.SelfReliance;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

/**
 * 服务端玩家每刻（{@link PlayerTickEvent.Post}）末尾的事件入口，依次驱动 {@link Heartbeat#beat}、
 * {@link SelfReliance#tick}（自力更生蛊[Self Reliance Gu]治疗脉冲与濒死清窗口）、{@link HardshipStrengthForm#tick}（苦
 * 力蛊[Hardship Strength Gu]濒死清窗口）以及 {@link SprintSpeedService#refresh}（兽类疾跑移速刷新）；仅限拳头生效的攻击
 * 加成随换手事件更新，不经由本刻循环。
 */

@EventBusSubscriber(modid = Guzhenren.MOD_ID)
public final class PlayerTickEvents {

    private PlayerTickEvents() {}

    @SubscribeEvent
    public static void onPlayerTick(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) return;

        Heartbeat.beat(player);
        SelfReliance.tick(player);
        HardshipStrengthForm.tick(player);
        SprintSpeedService.refresh(player);
    }
}
