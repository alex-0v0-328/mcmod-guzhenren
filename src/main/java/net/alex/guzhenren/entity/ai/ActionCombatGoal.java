package net.alex.guzhenren.entity.ai;

import java.util.EnumSet;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;
import java.util.function.DoubleSupplier;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/**
 * 动作状态机生物的战斗 AI 目标：待机时追击目标，非待机时停止导航；有目标或正在播非循环动作时占用 {@code MOVE} 与
 * {@code LOOK} 标志位。
 * <ul>
 *   <li>追击按原版近战节奏（{@code MeleeAttackGoal}）重寻路：目标移动超过 1 格时每 4～10 tick 重算，距离超 16 格加
 *       5 tick、超 32 格加 10 tick，寻路失败加 15 tick，动作打断行走后立即重算。</li>
 *   <li>状态由实体以回调传入（待机、循环动作、追击速度、动作中转向），本包不反向依赖 {@code entity} 包。</li>
 * </ul>
 */

public final class ActionCombatGoal extends Goal {

    private final PathfinderMob mob;
    private final BooleanSupplier idle;
    private final BooleanSupplier looping;
    private final DoubleSupplier pursuitSpeed;
    private final Consumer<LivingEntity> faceInAction;
    private @Nullable Vec3 pathedTo;
    private int repathTicks;

    public ActionCombatGoal(PathfinderMob mob, BooleanSupplier idle, BooleanSupplier looping,
                            DoubleSupplier pursuitSpeed, Consumer<LivingEntity> faceInAction) {
        this.mob = mob;
        this.idle = idle;
        this.looping = looping;
        this.pursuitSpeed = pursuitSpeed;
        this.faceInAction = faceInAction;
        this.setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
    }

    @Override
    public boolean canUse() {
        return this.mob.getTarget() != null || !this.looping.getAsBoolean();
    }

    @Override
    public boolean requiresUpdateEveryTick() {
        return true;
    }

    @Override
    public void start() {
        this.pathedTo = null;
        this.repathTicks = 0;
    }

    @Override
    public void tick() {
        LivingEntity target = this.mob.getTarget();
        if (this.idle.getAsBoolean() && target != null) {
            this.mob.getLookControl().setLookAt(target, 30.0F, 30.0F);
            this.chase(target);
        } else {
            this.mob.getNavigation().stop();
            this.start();
            if (target != null) this.faceInAction.accept(target);
        }
    }

    private void chase(LivingEntity target) {
        this.repathTicks = Math.max(this.repathTicks - 1, 0);
        if (this.repathTicks > 0) return;
        if (this.pathedTo != null && target.distanceToSqr(this.pathedTo) < 1.0D
                && this.mob.getRandom().nextFloat() >= 0.05F) return;

        this.pathedTo = target.position();
        double distance = this.mob.distanceToSqr(target);
        this.repathTicks = 4 + this.mob.getRandom().nextInt(7)
                + (distance > 1024.0D ? 10 : distance > 256.0D ? 5 : 0);
        if (!this.mob.getNavigation().moveTo(target, this.pursuitSpeed.getAsDouble())) this.repathTicks += 15;
    }
}
