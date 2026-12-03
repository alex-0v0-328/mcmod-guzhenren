package net.alex.guzhenren.gameplay.path.strength;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.List;
import java.util.function.Consumer;
import net.alex.guzhenren.registry.damage.ModDamageTypes;
import net.alex.guzhenren.registry.entity.ModEntityTypeTags;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.OwnableEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.NotNull;

/**
 * 范围伤害[Area Damage]服务：人力钧力流[Human Jun Strength]暴击[Crit]时空手收尾招追加的身前锥形伤害，以及各类力道出手共
 * 用的溢出结算。
 * <ul>
 *   <li>{@code EpicFightCombo} 在近战收尾招最后一段判定结束、{@link ComboRound#rollsArea} 为真时调
 *       {@link #release}（{@code spared} 为本拳已判定目标）：剩余伤害读 {@link ComboRound#getSpill}，命中后经
 *       {@link ComboRound#settleOverload} 结算过载反噬（这一招近战已结算过则不重复）。收尾招化作远程攻击时不放锥形，由
 *       {@code QiWaveService} 把爆开半径扩到本半径。</li>
 *   <li>{@link #spill} 按调用方给定顺序结算，蓄力一拳[Charged Punch]扇形、远程攻击爆开与终点破坏打击[Crash Strike]
 *       共用。</li>
 *   <li>{@code guzhenren:area_damage} 带 {@code NO_KNOCKBACK} 标签以免叠加原版击退，击退由本类沿锥轴另施。</li>
 *   <li>{@link #canHit} 与二段飞行[Second-Stage Flight]冲撞共用。</li>
 * </ul>
 */

public final class AreaDamage {

    private AreaDamage() {}

    public static final double BASE_RANGE = 3.0D;
    public static final double RANGE_PER_ROOT_POINT = 0.4D;
    public static final double MAX_RANGE = 12.0D;
    public static final double HALF_ANGLE_DEGREES = 45.0D;
    public static final double KNOCKBACK = 0.5D;
    public static final int MAX_TARGETS = 8;
    public static final double RANGE_PER_TIER = 0.4D;
    public static final double HALF_ANGLE_PER_TIER = 5.5D;
    private static final double MIN_LENGTH_SQR = 1.0E-6D;

    public static int getWidenTier(@NotNull Player player) {
        return PathStrengthService.getHeldBranch(player) == StrengthPathBranch.HUMAN_JUN_STRENGTH
                ? HardshipStrength.getTier(player) : 0;
    }

    public static int getPoints(@NotNull Player player) {
        return AttackDamageService.isFistHand(player) ? StrengthService.getSettledPoints(player) : 0;
    }

    public static double getRange(int points) {
        return Math.min(MAX_RANGE, BASE_RANGE + RANGE_PER_ROOT_POINT * Math.sqrt(Math.max(0, points)));
    }

    public static double getRangeFactor(int widenTier) { return 1.0D + RANGE_PER_TIER * Math.max(0, widenTier); }

    public static double getRange(int points, int widenTier) {
        return Math.min(MAX_RANGE, getRange(points) * getRangeFactor(widenTier));
    }

    public static double getHalfAngle(int widenTier) {
        return HALF_ANGLE_DEGREES + HALF_ANGLE_PER_TIER * Math.max(0, widenTier);
    }

    public static boolean isInCone(Vec3 origin, Vec3 axis, double range, double halfAngleDegrees, Vec3 point) {
        Vec3 offset = point.subtract(origin);
        double distanceSqr = offset.lengthSqr();
        if (distanceSqr > range * range) return false;
        if (distanceSqr < MIN_LENGTH_SQR) return true;

        return offset.dot(axis) >= Math.cos(Math.toRadians(halfAngleDegrees)) * Math.sqrt(distanceSqr) - 1.0E-9D;
    }

    public static float getSpill(float damage, float health) { return damage - Math.max(0.0F, health); }

    public static @NotNull List<LivingEntity> spill(@NotNull List<? extends LivingEntity> ordered, float damage,
                                                    int maxTargets, @NotNull DamageSource source,
                                                    @NotNull Consumer<LivingEntity> onLanded) {
        List<LivingEntity> landed = new ArrayList<>();
        float left = damage;
        for (LivingEntity target : ordered) {
            if (landed.size() >= maxTargets || left <= 0.0F) break;

            float health = target.getHealth();
            if (!target.hurt(source, left)) continue;
            onLanded.accept(target);
            landed.add(target);
            left = getSpill(left, health);
        }
        return landed;
    }

    public static List<LivingEntity> release(@NotNull ServerPlayer player, @NotNull Vec3 look,
                                             @NotNull Collection<? extends Entity> spared) {
        if (look.lengthSqr() < MIN_LENGTH_SQR) return List.of();

        Vec3 origin = player.getEyePosition();
        Vec3 axis = look.normalize();
        int points = getPoints(player);
        int widenTier = getWidenTier(player);
        double range = getRange(points, widenTier);
        double halfAngle = getHalfAngle(widenTier);
        List<LivingEntity> targets = player.level().getEntitiesOfClass(LivingEntity.class,
                new AABB(origin, origin).inflate(range),
                target -> !spared.contains(target) && canHit(player, target)
                        && isInCone(origin, axis, range, halfAngle, target.getBoundingBox().getCenter())
                        && isInSight(player, origin, target));
        targets.sort(Comparator.comparingDouble(target -> target.getBoundingBox().getCenter().distanceToSqr(origin)));

        float damage = ComboRound.getSpill(player, (float) player.getAttributeValue(Attributes.ATTACK_DAMAGE));
        List<LivingEntity> landed = spill(targets, damage, MAX_TARGETS,
                ModDamageTypes.source(player, player, ModDamageTypes.AREA_DAMAGE), target -> {
                    target.knockback(KNOCKBACK, -axis.x, -axis.z);
                    target.hurtMarked = true;
                });
        if (!landed.isEmpty()) ComboRound.settleOverload(player);
        if (AreaDamageShatter.canShatter(points)) {
            AreaDamageShatter.shatter(player, origin,
                    AreaDamageShatter.getConeCells(origin, axis, getRange(points) / 2.0D), points,
                    AreaDamageShatter.CONE_MAX_BLOCKS);
        }
        return landed;
    }

    public static boolean canHit(@NotNull ServerPlayer player, @NotNull LivingEntity target) {
        return target != player && target.isAlive() && !target.isSpectator() && target.isPickable()
                && !player.isAlliedTo(target) && !target.isAlliedTo(player)
                && !player.isPassengerOfSameVehicle(target)
                && !(target instanceof OwnableEntity owned && player.equals(owned.getOwner()))
                && !target.getType().is(ModEntityTypeTags.WILD_GU) && !(target instanceof ArmorStand);
    }

    public static boolean isInSight(@NotNull Entity viewer, @NotNull Vec3 origin, @NotNull LivingEntity target) {
        Vec3 eyes = new Vec3(target.getX(), target.getEyeY(), target.getZ());
        return viewer.level().clip(new ClipContext(origin, eyes, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE,
                viewer)).getType() == HitResult.Type.MISS;
    }
}
