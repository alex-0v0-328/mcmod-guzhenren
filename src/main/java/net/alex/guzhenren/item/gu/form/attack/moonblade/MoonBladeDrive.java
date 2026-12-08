package net.alex.guzhenren.item.gu.form.attack.moonblade;

import net.alex.guzhenren.entity.projectile.MoonBladeArc;
import net.alex.guzhenren.entity.projectile.MoonBladeEntity;
import net.alex.guzhenren.item.gu.engine.cast.CastFlow;
import net.alex.guzhenren.item.gu.form.CastContext;
import net.alex.guzhenren.item.gu.row.GuRow;
import net.alex.guzhenren.item.gu.tag.GuType;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/**
 * 月刃蛊（月光蛊[Moonlight Gu]、月芒蛊[Moonglow Gu]、血月蛊[Blood Moon Gu]）右键轻点链的认蛊与锁定目标复验；轻点经
 * {@code MoonBladePayload} 到意图处理，再由 {@code CastFlow.castInPlace(玩家, 主手, GuType.MOON_BLADE, 目标实体 ID)}
 * 原地催动主手蛊，门槛、扣费、记次、功倍扣次与冷却全归催动流程，本类不催动、不存状态。
 * <ul>
 *   <li>{@link #isBladeGu}：行的下属形态为 {@link GuType#MOON_BLADE} 且 {@code CastFlow.isReady}，客户端据此接管右键；主手
 *       不是已就绪的月刃蛊（含野生）时催动流程静默不动、不提示。认蛊按 {@link GuType} 而不按形态类，免得与形态包互相
 *       引用。</li>
 *   <li>客户端随包上报准星锁定目标的实体 ID（无目标传 {@link #NO_TARGET}，即 {@code CastContext.NO_ARGUMENT}；客户端寻标
 *       距离为该变体直线月刃全程 {@link #aimRange}，即最长飞行距离 24 / 36 / 48 格）；月刃形态生效时经 {@link #resolveTarget}
 *       复验（存活、非射手本人、位于视野前方且在放宽了一两 tick 移动余量的 {@link #aimCheckRange} 内），通过才沿 {@link MoonBladeArc} 锁定飞行，
 *       否则直飞；副手按住催动不带参数，恒为直飞。</li>
 * </ul>
 */

public final class MoonBladeDrive {

    public static final int NO_TARGET = CastContext.NO_ARGUMENT;
    public static final double AIM_CHECK_SLACK = 2.0D;

    private MoonBladeDrive() {}

    public static boolean isBladeGu(@NotNull ItemStack stack) {
        GuRow row = GuRow.of(stack);
        return row != null && row.getType() == GuType.MOON_BLADE && CastFlow.isReady(stack);
    }

    public static double aimRange(MoonBladeEntity.@NotNull Variant variant) { return variant.maxDistance(); }

    public static double aimCheckRange(MoonBladeEntity.@NotNull Variant variant) {
        return aimRange(variant) + AIM_CHECK_SLACK;
    }

    public static @Nullable LivingEntity resolveTarget(@NotNull ServerPlayer player,
                                                       MoonBladeEntity.@NotNull Variant variant, int targetId) {
        if (targetId == NO_TARGET) return null;
        if (!(player.serverLevel().getEntity(targetId) instanceof LivingEntity target)) return null;
        if (!target.isAlive() || target == player) return null;
        Vec3 eye = player.getEyePosition();
        Vec3 center = target.getBoundingBox().getCenter();
        return MoonBladeArc.isAimable(eye, player.getLookAngle(), center, aimCheckRange(variant)) ? target : null;
    }
}
