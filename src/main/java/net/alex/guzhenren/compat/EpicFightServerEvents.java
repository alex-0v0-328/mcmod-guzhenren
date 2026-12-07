package net.alex.guzhenren.compat;

import net.alex.guzhenren.Guzhenren;
import net.alex.guzhenren.entity.projectile.ProjectileThrownEvent;
import net.alex.guzhenren.gameplay.body.ShieldRaisedEvent;
import net.alex.guzhenren.gameplay.flight.SecondStageCrashEvent;
import net.alex.guzhenren.gameplay.path.strength.BeastPhantomEvents;
import net.alex.guzhenren.gameplay.path.strength.ComboRound;
import net.alex.guzhenren.gameplay.path.strength.StoreStrength;
import net.alex.guzhenren.gameplay.path.strength.StoreStrengthChargeEvent;
import net.alex.guzhenren.gameplay.plunge.PlungeLandedEvent;
import net.alex.guzhenren.item.gu.engine.cast.GuUsedEvent;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ChunkPos;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingDropsEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.server.ServerStartedEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import yesman.epicfight.network.EpicFightNetworkManager;
import yesman.epicfight.network.server.SPCreateTerrainFracture;
import yesman.epicfight.registry.entries.EpicFightItems;
import yesman.epicfight.world.damagesource.EpicFightDamageSource;

/**
 * Epic Fight 联动的服务端事件监听入口。
 * <ul>
 *   <li>{@link #onSecondStageCrash} 只认服务端玩家，忽略客户端侧触发的二段飞行[Second-Stage Flight]撞墙事件。</li>
 *   <li>{@link #onPlungeLanded} 向追踪该区块的客户端只发 {@link SPCreateTerrainFracture} 渲染环形地裂纹，不调用会造成额
 *       外冲击波伤害的 {@code circleSlamFracture}；必须在弹坑挖掘前发送，以免落点地面方块被挖空。</li>
 *   <li>{@link #onStrikeDamage} 在最高优先级把 Epic Fight 出招伤害标为出拳（{@link ComboRound#markPunch}），供
 *       {@link BeastPhantomEvents} 的暴击与过载门槛识别：出招伤害类型是原版 {@code minecraft:player_attack}，与二段飞行
 *       冲撞同类型，只能靠 {@link EpicFightDamageSource} 上挂着的出招动画区分。</li>
 *   <li>{@link #onLivingDrops} 兜底清除非玩家生物掉落中的 Epic Fight 技能书：箱子战利品已由全局战利品修改器
 *       {@code guzhenren:no_skill_books} 过滤，但生物掉落由 Epic Fight 自身的全局修改器按哈希顺序注入。</li>
 * </ul>
 */

@EventBusSubscriber(modid = Guzhenren.MOD_ID)
public final class EpicFightServerEvents {

    private EpicFightServerEvents() {}

    @SubscribeEvent
    public static void onServerStarted(ServerStartedEvent event) { EpicFightRuleSeed.seed(event.getServer()); }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void onStrikeDamage(LivingIncomingDamageEvent event) {
        if (event.getSource() instanceof EpicFightDamageSource source && source.getAnimation() != null
                && source.getDirectEntity() instanceof ServerPlayer player) {
            ComboRound.markPunch(player);
        }
    }

    @SubscribeEvent
    public static void onLivingDrops(LivingDropsEvent event) {
        if (event.getEntity() instanceof Player) return;
        event.getDrops().removeIf(drop -> drop.getItem().is(EpicFightItems.SKILLBOOK));
    }

    @SubscribeEvent
    public static void onCharge(StoreStrengthChargeEvent event) {
        if (event.getChange() == StoreStrengthChargeEvent.Change.DROPPED
                && !StoreStrength.isMobile(event.getPlayer())) {
            EpicFightIntegration.cancelCharge(event.getPlayer());
        }
    }

    @SubscribeEvent
    public static void onSecondStageCrash(SecondStageCrashEvent event) {
        if (event.getPlayer() instanceof ServerPlayer player) EpicFightIntegration.crashFlight(player);
    }

    @SubscribeEvent
    public static void onShieldRaised(ShieldRaisedEvent event) {
        EpicFightIntegration.raiseShield(event.getPlayer());
    }

    @SubscribeEvent
    public static void onProjectileThrown(ProjectileThrownEvent event) {
        EpicFightIntegration.throwProjectile(event.getPlayer());
    }

    @SubscribeEvent
    public static void onGuUsed(GuUsedEvent event) {
        EpicFightIntegration.useGu(event.getPlayer(), event.isPassive());
    }

    @SubscribeEvent
    public static void onPlayerTick(PlayerTickEvent.Post event) {
        if (event.getEntity() instanceof ServerPlayer player) EpicFightIntegration.tickMeditation(player);
    }

    @SubscribeEvent
    public static void onPlungeLanded(PlungeLandedEvent event) {
        ServerPlayer player = event.getPlayer();
        EpicFightNetworkManager.sendToAllPlayerTrackingThisChunkWithSelf(
                new SPCreateTerrainFracture(event.getPosition(), event.getImpactPower(), true, false),
                player.serverLevel(), new ChunkPos(BlockPos.containing(event.getPosition())));
        EpicFightIntegration.landPlunge(player);
    }
}
