package net.alex.guzhenren.entity.ai;

import java.util.function.BooleanSupplier;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;

/**
 * 动作状态机生物的随机游荡 AI 目标：仅在待机且无攻击目标时避水游荡，走完路径（而非被打断）后回调实体；待机状态与完成
 * 回调由实体传入，本包不反向依赖 {@code entity} 包。
 */

public final class ActionWanderGoal extends WaterAvoidingRandomStrollGoal {

    private final BooleanSupplier idle;
    private final Runnable onComplete;

    public ActionWanderGoal(PathfinderMob mob, BooleanSupplier idle, Runnable onComplete) {
        super(mob, 1.0D);
        this.idle = idle;
        this.onComplete = onComplete;
    }

    @Override
    public boolean canUse() {
        return this.idle.getAsBoolean() && this.mob.getTarget() == null && super.canUse();
    }

    @Override
    public boolean canContinueToUse() {
        return this.idle.getAsBoolean() && this.mob.getTarget() == null && super.canContinueToUse();
    }

    @Override
    public void stop() {
        boolean completed = !this.mob.getNavigation().isInProgress();
        super.stop();
        if (completed) this.onComplete.run();
    }
}
