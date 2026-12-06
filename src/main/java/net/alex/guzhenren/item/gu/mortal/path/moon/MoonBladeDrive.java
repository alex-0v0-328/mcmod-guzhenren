package net.alex.guzhenren.item.gu.mortal.path.moon;

import net.alex.guzhenren.entity.projectile.MoonBladeArc;
import net.alex.guzhenren.entity.projectile.MoonBladeEntity;
import net.alex.guzhenren.item.gu.killingmove.KillingMove;
import net.alex.guzhenren.item.gu.killingmove.KillingMoveService;
import net.alex.guzhenren.item.gu.tending.TendedGuItem;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/**
 * 月刃蛊（月光蛊[Moonlight Gu]、月芒蛊[Moonglow Gu]、血月蛊[Blood Moon Gu]）的唯一原地催动入口：把客户端意图分流
 * 给杀招开关或普通催动，并复验锁定目标。
 * <ul>
 *   <li>主手握持已炼化月刃蛊（{@link #asBladeGu}）时由 {@link #drive(ServerPlayer, String, int)} 统一接管：客户端轮盘
 *       发送杀招 ID 以切换开关（经 {@link KillingMoveService#toggle}，仅限主手蛊是该杀招的核心蛊虫且玩家已习得），右键
 *       轻点发送 {@link #PLAIN}（空串）：主手蛊经 {@code tryUseInPlace} 照常催动，杀招开启时的伤害与真元倍数由
 *       {@code GuCast} 向 {@link KillingMoveService} 取得，本类不另行计费。</li>
 *   <li>客户端可随包上报准星锁定目标的实体 ID（无目标传 {@link #NO_TARGET}；客户端寻标距离为直线月刃全程
 *       {@link #AIM_RANGE}）；{@link #drive} 先经 {@link #resolveTarget} 复验目标（存活、非射手本人、位于视野前方且在放
 *       宽了一两 tick 移动余量的 {@link #AIM_CHECK_RANGE} 内），复验通过才写入瞄准上下文 {@code aiming}，供月刃发射时通
 *       过 {@link #getAimedTarget} 读取并沿 {@link MoonBladeArc} 锁定飞行（未通过复验则为 {@code null}，退回直线飞
 *       行）。</li>
 *   <li>可变静态字段 {@code aiming} 仅作为服务端主线程单次 {@link #drive} 调用栈内的临时上下文，在 {@code try/finally}
 *       中当场清空，绝不跨 tick 留存。</li>
 * </ul>
 */

public final class MoonBladeDrive {

    public static final String PLAIN = "";
    public static final int NO_TARGET = -1;
    public static final double AIM_RANGE = MoonBladeEntity.SPEED * MoonBladeEntity.LIFETIME_TICKS;
    public static final double AIM_CHECK_RANGE = AIM_RANGE + 2.0D;
    private static @Nullable Aiming aiming;

    private record Aiming(ServerPlayer player, LivingEntity target) {}

    private MoonBladeDrive() {}

    public static @Nullable TendedGuItem asBladeGu(@NotNull ItemStack stack) {
        return stack.getItem() instanceof TendedGuItem gu && gu.isRefined(stack)
                && gu.getBehavior(MoonBladeBehavior.class) != null ? gu : null;
    }

    public static void drive(@NotNull ServerPlayer player, @NotNull String id) { drive(player, id, NO_TARGET); }

    public static void drive(@NotNull ServerPlayer player, @NotNull String id, int targetId) {
        ItemStack stack = player.getMainHandItem();
        TendedGuItem main = asBladeGu(stack);
        if (main == null) return;

        LivingEntity target = resolveTarget(player, targetId);
        aiming = target == null ? null : new Aiming(player, target);
        try {
            driveAimed(player, stack, main, id);
        } finally {
            aiming = null;
        }
    }

    public static @Nullable LivingEntity getAimedTarget(@NotNull ServerPlayer player) {
        Aiming current = aiming;
        return current != null && current.player() == player ? current.target() : null;
    }

    public static @Nullable LivingEntity resolveTarget(@NotNull ServerPlayer player, int targetId) {
        if (targetId == NO_TARGET) return null;
        if (!(player.serverLevel().getEntity(targetId) instanceof LivingEntity target)) return null;
        if (!target.isAlive() || target == player) return null;
        Vec3 eye = player.getEyePosition();
        Vec3 center = target.getBoundingBox().getCenter();
        return MoonBladeArc.isAimable(eye, player.getLookAngle(), center, AIM_CHECK_RANGE) ? target : null;
    }

    private static void driveAimed(ServerPlayer player, ItemStack stack, TendedGuItem main, String id) {
        if (id.equals(PLAIN)) {
            main.tryUseInPlace(player, stack);
            return;
        }
        KillingMove move = KillingMove.byId(id);
        if (move != null && move.isCore(main) && KillingMoveService.knows(player, move)) {
            KillingMoveService.toggle(player, move);
        }
    }
}
