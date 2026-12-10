package net.alex.guzhenren.particle;

import net.alex.guzhenren.registry.particle.ModParticles;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;

/**
 * 服务端激波环与范围伤害环的发射器（对应客户端粒子渲染见 {@link net.alex.guzhenren.client.particle.RingParticle}），
 * 所有环均在无伤害、无碰撞箱的前提下提供纯视觉反馈。
 * <ul>
 *   <li>本包所有视觉环统一通过 {@link #sendRing} 以数量 0、速度倍率 1.0 发送，使粒子系统直接将速度向量解读为朝向法线
 *       （{@code FACING_MOTION}）；速度仅承载长度为 {@link #RING_NORMAL_DRIFT} 格/刻的法线方向（避免零向量触发
 *       {@code RingGeometry} 平放回退）。</li>
 *   <li>冲撞（{@link #dashCone}，Alex 定）每次只在起冲点、起冲那一刻放一枚 {@code shockwave_ring}，环面朝冲撞方向，
 *       沿途与停点不再铺环。</li>
 *   <li>范围伤害环（{@link #areaDamageRing}）沿攻击轴线在 {@link #AREA_DAMAGE_TRAVEL_TICKS} 刻抵达锥底并停下扩散淡出，
 *       该刻数恰好等于五帧绽开动画的末帧年龄。</li>
 * </ul>
 */

public final class RingConeEmitter {

    private static final double MIN_DIRECTION_LENGTH_SQR = 1.0E-6D;
    private static final double DASH_RING_HEIGHT = 1.0D;
    private static final double RING_NORMAL_DRIFT = 0.03D;
    public static final int AREA_DAMAGE_TRAVEL_TICKS = 4;
    private static final double AREA_DAMAGE_RING_START = 1.0D;

    private RingConeEmitter() {}

    public static void dashCone(ServerPlayer player, Vec3 motionDirection) {
        if (motionDirection.lengthSqr() < MIN_DIRECTION_LENGTH_SQR) return;
        sendRing(player.serverLevel(), ModParticles.SHOCKWAVE_RING.get(), player.getX(),
                player.getY() + DASH_RING_HEIGHT, player.getZ(), motionDirection.normalize());
    }

    public static void areaDamageRing(ServerPlayer player, Vec3 axis, double reach) {
        areaDamageRing(player.serverLevel(), player.getEyePosition(), axis, reach);
    }

    public static void areaDamageRing(ServerLevel level, Vec3 origin, Vec3 axis, double reach) {
        if (axis.lengthSqr() < MIN_DIRECTION_LENGTH_SQR) return;
        Vec3 direction = axis.normalize();
        Vec3 ring = origin.add(direction.scale(AREA_DAMAGE_RING_START));
        Vec3 velocity = direction.scale(getAreaDamageRingSpeed(reach));
        level.sendParticles(ModParticles.AREA_DAMAGE_RING.get(), ring.x, ring.y, ring.z, 0,
                velocity.x, velocity.y, velocity.z, 1.0D);
    }

    /** 范围伤害环从出生处到距原点 {@code reach} 格所需的速度，格/tick。 */
    public static double getAreaDamageRingSpeed(double reach) {
        return (reach - AREA_DAMAGE_RING_START) / AREA_DAMAGE_TRAVEL_TICKS;
    }

    /** 在给定点发一个环，面朝 {@code facing}，朝向由漂移速度承载。 */
    static void sendRing(ServerLevel level, ParticleOptions ring, double x, double y, double z, Vec3 facing) {
        Vec3 velocity = facing.scale(RING_NORMAL_DRIFT);
        level.sendParticles(ring, x, y, z, 0, velocity.x, velocity.y, velocity.z, 1.0D);
    }
}
