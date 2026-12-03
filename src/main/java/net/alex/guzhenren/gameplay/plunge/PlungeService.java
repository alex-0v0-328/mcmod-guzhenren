package net.alex.guzhenren.gameplay.plunge;

import net.alex.guzhenren.Guzhenren;
import net.alex.guzhenren.core.ModEvents;
import net.alex.guzhenren.gameplay.attribute.TransientModifiers;
import net.alex.guzhenren.gameplay.data.PlayerData;
import net.alex.guzhenren.gameplay.dimension.DimensionTravelService;
import net.alex.guzhenren.gameplay.flight.SecondStageService;
import net.alex.guzhenren.gameplay.impact.ImpactCrater;
import net.alex.guzhenren.registry.world.ModDimensions;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.NotNull;

/**
 * 坠击服务：起砸、每 tick 维持急坠、落地炸坑并结算摔落自伤。
 * <ul>
 *   <li>{@link #canStart} 双端共用；{@link #start} 经 {@link TransientModifiers#setGravityFactor} 挂同步的重力修饰符，
 *       双端同速下坠。</li>
 *   <li>⚠ 服务端每 tick 先模拟一步移动再拉回客户端上报坐标：模拟步比客户端早一 tick 触地并清零垂直速度后，客户端
 *       最后一 tick 位移超过 10 格会被原版「移动过快」检查拉回，故双端都把每 tick 下落速度封顶为
 *       {@link #MAX_FALL_SPEED}。</li>
 *   <li>⚠ 落地须 {@code onGround() && fallDistance == 0.0F}：原版只在客户端移动包里重置 {@code fallDistance}，等客户端
 *       确认落地再 {@code land}，炸坑位置才与客户端落点一致（坠击期间原版摔落事件由 {@link PlungeEvents} 取消）。</li>
 *   <li>{@code land} 依次发 {@link PlungeLandedEvent}（脚下地面尚未炸毁）、{@link ImpactCrater#blast} 炸坑，最后按
 *       {@link PlungeImpact#getDamage} 结算普通摔落伤害。</li>
 *   <li>{@link #tick}（服务端）与 {@link #tickLocal}（本机）每 tick 都锁飞行与鞘翅，本机另在触地瞬间刹停速度（防被
 *       黏液块弹起）；坠击顶点附件同步给所有追踪客户端驱动下坠动作，不落盘，重登或死亡即清。</li>
 * </ul>
 */

public final class PlungeService {

    private PlungeService() {}

    public static final double GRAVITY_MULTIPLIER = 8.0D;
    public static final double MAX_FALL_SPEED = 8.0D;
    private static final ResourceLocation GRAVITY_MODIFIER_ID = Guzhenren.id("plunge_gravity");

    public static boolean isActive(@NotNull Player player) { return PlayerData.get(player).getPlungeTopY() != null; }

    public static boolean canStart(@NotNull Player player) {
        return !isActive(player) && !player.onGround() && canContinue(player);
    }

    public static boolean start(@NotNull ServerPlayer player) {
        if (!canStart(player)) return false;
        PlayerData.get(player).setPlungeTopY(player.getY() + player.fallDistance);
        SecondStageService.stop(player);
        clearFloating(player);
        holdDown(player);
        player.setDeltaMovement(0.0D, Math.min(player.getDeltaMovement().y, 0.0D), 0.0D);
        player.hurtMarked = true;
        TransientModifiers.setGravityFactor(player, GRAVITY_MODIFIER_ID, GRAVITY_MULTIPLIER);
        return true;
    }

    public static void stop(@NotNull ServerPlayer player) {
        PlayerData.get(player).setPlungeTopY(null);
        TransientModifiers.setGravityFactor(player, GRAVITY_MODIFIER_ID, 1.0D);
    }

    public static void tick(@NotNull ServerPlayer player) {
        Double topY = PlayerData.get(player).getPlungeTopY();
        if (topY == null) {
            TransientModifiers.setGravityFactor(player, GRAVITY_MODIFIER_ID, 1.0D);
        } else if (!canContinue(player)) {
            stop(player);
        } else if (player.onGround() && player.fallDistance == 0.0F) {
            land(player, topY);
        } else {
            clearFloating(player);
            holdDown(player);
        }
    }

    public static void tickLocal(@NotNull Player player) {
        if (!isActive(player)) return;
        holdDown(player);
        if (player.onGround()) player.setDeltaMovement(Vec3.ZERO);
    }

    private static boolean canContinue(Player player) {
        return player.isAlive() && !player.isSpectator() && !player.isPassenger() && !player.isSleeping()
                && !player.isInFluidType() && !player.onClimbable()
                && !DimensionTravelService.isInside(player, ModDimensions.TREASURE_YELLOW_HEAVEN);
    }

    private static void clearFloating(ServerPlayer player) {
        player.removeEffect(MobEffects.LEVITATION);
        player.removeEffect(MobEffects.SLOW_FALLING);
    }

    private static void holdDown(Player player) {
        if (player.isFallFlying()) player.stopFallFlying();
        Vec3 motion = player.getDeltaMovement();
        if (motion.y < -MAX_FALL_SPEED) player.setDeltaMovement(motion.x, -MAX_FALL_SPEED, motion.z);
        if (!player.getAbilities().flying) return;
        player.getAbilities().flying = false;
        player.onUpdateAbilities();
    }

    private static void land(ServerPlayer player, double topY) {
        double height = PlungeImpact.getHeight(topY, player.getY());
        stop(player);
        player.setDeltaMovement(Vec3.ZERO);
        float impact = PlungeImpact.getImpactPower(height);
        if (impact > 0.0F) ModEvents.post(new PlungeLandedEvent(player, player.position(), impact));
        float power = PlungeImpact.getCraterPower(height);
        if (power > 0.0F) ImpactCrater.blast(player, player.position(), power);
        int damage = PlungeImpact.getDamage(height, player.getAttributeValue(Attributes.SAFE_FALL_DISTANCE),
                player.getAttributeValue(Attributes.FALL_DAMAGE_MULTIPLIER));
        if (damage > 0) player.hurt(player.damageSources().fall(), damage);
    }
}
