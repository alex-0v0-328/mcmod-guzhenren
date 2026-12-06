package net.alex.guzhenren.network;

import net.alex.guzhenren.Guzhenren;
import net.alex.guzhenren.registry.effect.ModEffects;
import net.minecraft.core.Holder;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientboundRemoveMobEffectPacket;
import net.minecraft.network.protocol.game.ClientboundUpdateMobEffectPacket;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.LivingEntity;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.MobEffectEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;

/**
 * 把别的客户端也要看见的药水效果补发给追踪者：原版只把药水效果同步给玩家本人与骑乘者，而小光蛊[Little Light Gu]的发光
 * 源由 LambDynamicLights 在各客户端按 {@code LITTLE_LIGHT_GU} 效果匹配玩家，不补发别人就看不到这道光。
 * <ul>
 *   <li>效果加上或刷新时向全体追踪者发原版 {@link ClientboundUpdateMobEffectPacket}，被摘除或到期时发
 *       {@link ClientboundRemoveMobEffectPacket}，有玩家开始追踪时只向他补发一次；全程只用原版包，不加自定义载荷。</li>
 *   <li>追踪者只保证效果在不在，不保证时长与等级和服务端一致（加上时发的是事件里尚未合并的新实例）。</li>
 *   <li>⚠ 摘除与到期必须补发：客户端不会自己清掉倒计时归零的效果，漏发会让别人眼里的光一直亮着；停止追踪不用发，实体离开
 *       视野时客户端整个丢弃它。</li>
 *   <li>⚠ 摘除与到期事件可被取消，本类排在最低优先级且不收已取消的事件，避免效果没摘却让别人先熄了光。</li>
 * </ul>
 */

@EventBusSubscriber(modid = Guzhenren.MOD_ID)
public final class TrackedEffectEvents {

    private TrackedEffectEvents() {}

    @SubscribeEvent
    public static void onEffectAdded(MobEffectEvent.Added event) {
        MobEffectInstance added = event.getEffectInstance();
        if (added == null || !isSeenByOthers(added.getEffect())) return;

        broadcast(event.getEntity(), new ClientboundUpdateMobEffectPacket(event.getEntity().getId(), added, false));
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onEffectRemoved(MobEffectEvent.Remove event) {
        if (event.getEffectInstance() != null) hide(event.getEntity(), event.getEffect());
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onEffectExpired(MobEffectEvent.Expired event) {
        MobEffectInstance expired = event.getEffectInstance();
        if (expired != null) hide(event.getEntity(), expired.getEffect());
    }

    @SubscribeEvent
    public static void onStartTracking(PlayerEvent.StartTracking event) {
        if (!(event.getTarget() instanceof ServerPlayer seen)) return;
        if (!(event.getEntity() instanceof ServerPlayer watcher)) return;

        for (MobEffectInstance worn : seen.getActiveEffects()) {
            if (!isSeenByOthers(worn.getEffect())) continue;
            watcher.connection.send(new ClientboundUpdateMobEffectPacket(seen.getId(), worn, false));
        }
    }

    private static void hide(LivingEntity entity, Holder<MobEffect> effect) {
        if (isSeenByOthers(effect)) broadcast(entity, new ClientboundRemoveMobEffectPacket(entity.getId(), effect));
    }

    private static void broadcast(LivingEntity entity, Packet<?> packet) {
        if (entity instanceof ServerPlayer player) player.serverLevel().getChunkSource().broadcast(player, packet);
    }

    private static boolean isSeenByOthers(Holder<MobEffect> effect) {
        return effect.is(ModEffects.LITTLE_LIGHT_GU.getKey());
    }
}
