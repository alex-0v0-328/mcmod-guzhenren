package net.alex.guzhenren.compat;

import net.alex.guzhenren.Guzhenren;
import net.alex.guzhenren.gameplay.path.strength.CrashBreach;
import net.alex.guzhenren.gameplay.path.strength.CrashDash;
import net.alex.guzhenren.gameplay.path.strength.CrashSources;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;
import yesman.epicfight.api.animation.AnimationManager.AnimationAccessor;
import yesman.epicfight.api.animation.AnimationManager.AnimationBuilder;
import yesman.epicfight.api.animation.AnimationManager.AnimationRegistryEvent;
import yesman.epicfight.api.animation.LivingMotions;
import yesman.epicfight.api.animation.TransformSheet;
import yesman.epicfight.api.animation.property.AnimationProperty.ActionAnimationProperty;
import yesman.epicfight.api.animation.property.AnimationProperty.StaticAnimationProperty;
import yesman.epicfight.api.animation.types.ActionAnimation;
import yesman.epicfight.api.animation.types.DodgeAnimation;
import yesman.epicfight.api.animation.types.DynamicAnimation;
import yesman.epicfight.api.animation.types.EntityState;
import yesman.epicfight.api.animation.types.MainFrameAnimation;
import yesman.epicfight.api.animation.types.StaticAnimation;
import yesman.epicfight.api.asset.AssetAccessor;
import yesman.epicfight.api.model.Armature;
import yesman.epicfight.gameasset.Animations;
import yesman.epicfight.gameasset.Armatures;
import yesman.epicfight.world.capabilities.entitypatch.LivingEntityPatch;

/**
 * Epic Fight 双端动画注册：本模组全部动作片段的唯一来源。
 * <ul>
 *   <li>{@link #onRegistry} 按冲刺、蓄力、飞行与坠击、上半身、打坐分组注册，最后一次性写入
 *       {@link #clips}；注册前为 {@code null}，各播放入口须先判空。本类与片段记录均为包级私有，Epic Fight 类型不出
 *       {@code compat} 包。</li>
 *   <li>坠击落地（{@code plunge_land}）在前 {@link #PLUNGE_LAND_LOCK} 秒内锁定移动、攻击与技能；打坐起身
 *       （{@code meditate_stand}）在前 {@link #MEDITATE_STAND_HOLD} 秒内冻结常态动作切换。</li>
 *   <li>{@link DashAnimation} 唯一在双端共跑的位移控制：因 Epic Fight 仅在所属客户端按动作动画移动玩家再上报坐标，故两
 *       端同时读取已同步的力量数据（{@link CrashSources#of}），将坐标位移缩放 {@link CrashSources#getScale}，并通过
 *       {@code PLAY_SPEED_MODIFIER} 将播放速度乘以 {@link CrashSources#getPlaySpeed} 后经 {@link CrashDash#limitSpeed}
 *       限制单 tick 最大位移。</li>
 *   <li>⚠ {@link DashAnimation} 必须关闭 {@code MOVE_ON_LINK}（防止过渡帧额外追加位移）、{@code AFFECT_SPEED}（防止疾
 *       跑或药水倍乘冲刺距离）并开启 {@code STOP_MOVEMENT} 与 {@code REMOVE_DELTA_MOVEMENT}（清除起跳或疾跑残留惯性），
 *       且在构建过渡链接阶段（{@code prevElapsedTime != elapsedTime}）原样返回基准速度以确保动画从第 0 秒起播，从而保证
 *       实际冲刺距离严格等于 {@link CrashSources#getTravel} 并与服务端清障通道对齐。</li>
 *   <li>跃起：位移只在所属客户端执行，仰角因此只存本机一份（{@link #setLocalLeap}，每次冲撞由
 *       {@code DashInput} 覆盖）；仰角为正时把水平位移抬成同长的斜线并逐 tick 清竖直速度，片段内不受重力，片段结束后
 *       从顶点按原版下落。</li>
 * </ul>
 */

final class EpicFightAnimations {

    static final float PLUNGE_LAND_LOCK = 0.53F;
    static final float MEDITATE_STAND_HOLD = 1.2F;

    private static @Nullable Clips clips;
    private static float localLeap;

    private EpicFightAnimations() {}

    static @Nullable Clips getClips() { return clips; }

    static void setLocalLeap(float leapDegrees) { localLeap = leapDegrees; }

    static void onRegistry(AnimationRegistryEvent event) {
        event.newBuilder(Guzhenren.MOD_ID, builder -> {
            Dash dash = registerDash(builder);
            Charge charge = registerCharge(builder);
            Flight flight = registerFlight(builder);
            Arms arms = registerArms(builder);
            Meditation meditation = registerMeditation(builder);
            clips = new Clips(dash, charge, flight, arms, meditation);
        });
    }

    //region Registration [注册]
    private static Dash registerDash(AnimationBuilder builder) {
        return new Dash(registerDashClip(builder, "forward"), registerDashClip(builder, "backward"),
                registerDashClip(builder, "left"), registerDashClip(builder, "right"));
    }

    private static AnimationAccessor<DodgeAnimation> registerDashClip(AnimationBuilder builder, String direction) {
        return builder.nextAccessor("biped/skill/dash_" + direction, accessor ->
                new DashAnimation(0.1F, accessor, (float) CrashBreach.DASH_WIDTH, 0.6F, Armatures.BIPED));
    }

    private static Charge registerCharge(AnimationBuilder builder) {
        AnimationAccessor<ActionAnimation> hold = builder.nextAccessor("biped/skill/charge_hold", accessor ->
                new ActionAnimation(0.15F, accessor, Armatures.BIPED)
                        .addProperty(ActionAnimationProperty.STOP_MOVEMENT, true)
                        .addProperty(StaticAnimationProperty.PLAY_SPEED_MODIFIER, Animations.ReusableSources.CHARGING)
                        .addProperty(StaticAnimationProperty.RESET_LIVING_MOTION, LivingMotions.IDLE));
        AnimationAccessor<ActionAnimation> strike = builder.nextAccessor("biped/skill/charge_strike", accessor ->
                new ActionAnimation(0.05F, accessor, Armatures.BIPED));
        AnimationAccessor<StaticAnimation> cancel = registerOnce(builder, "biped/skill/charge_cancel");
        AnimationAccessor<StaticAnimation> holdMove = registerLoop(builder, "biped/living/charge_hold_move");
        return new Charge(hold, strike, cancel, holdMove);
    }

    private static Flight registerFlight(AnimationBuilder builder) {
        AnimationAccessor<StaticAnimation> loop = builder.nextAccessor("biped/living/second_stage_flight_loop",
                accessor -> new StaticAnimation(true, accessor, Armatures.BIPED)
                        .addProperty(StaticAnimationProperty.FIXED_HEAD_ROTATION, true));
        AnimationAccessor<MainFrameAnimation> crash = builder.nextAccessor("biped/skill/second_stage_flight_crash",
                accessor -> new MainFrameAnimation(0.05F, accessor, Armatures.BIPED)
                        .newTimePair(0.0F, Float.MAX_VALUE)
                        .addState(EntityState.UPDATE_LIVING_MOTION, false)
                        .addProperty(StaticAnimationProperty.FIXED_HEAD_ROTATION, true));
        AnimationAccessor<StaticAnimation> plungeFall = registerLoop(builder, "biped/living/plunge_fall");
        AnimationAccessor<MainFrameAnimation> plungeLand = builder.nextAccessor("biped/skill/plunge_land",
                accessor -> new MainFrameAnimation(0.05F, accessor, Armatures.BIPED)
                        .newTimePair(0.0F, PLUNGE_LAND_LOCK)
                        .addState(EntityState.MOVEMENT_LOCKED, true)
                        .addState(EntityState.UPDATE_LIVING_MOTION, false)
                        .addState(EntityState.COMBO_ATTACKS_DOABLE, false)
                        .addState(EntityState.SKILL_EXECUTABLE, false)
                        .addProperty(StaticAnimationProperty.FIXED_HEAD_ROTATION, true));
        return new Flight(loop, crash, plungeFall, plungeLand);
    }

    private static Arms registerArms(AnimationBuilder builder) {
        return new Arms(registerOnce(builder, "biped/skill/shield_raise"),
                registerOnce(builder, "biped/skill/throw_sweep"),
                registerOnce(builder, "biped/skill/throw_punch_right"),
                registerOnce(builder, "biped/skill/throw_punch_left"),
                registerOnce(builder, "biped/skill/use_reach"),
                registerLoop(builder, "biped/living/refine_loop"));
    }

    private static Meditation registerMeditation(AnimationBuilder builder) {
        AnimationAccessor<MainFrameAnimation> sit = builder.nextAccessor("biped/skill/meditate_sit", accessor ->
                new MainFrameAnimation(0.1F, accessor, Armatures.BIPED)
                        .newTimePair(0.0F, Float.MAX_VALUE)
                        .addState(EntityState.UPDATE_LIVING_MOTION, false)
                        .addProperty(StaticAnimationProperty.FIXED_HEAD_ROTATION, true));
        AnimationAccessor<StaticAnimation> loop = builder.nextAccessor("biped/living/meditate_loop", accessor ->
                new StaticAnimation(true, accessor, Armatures.BIPED)
                        .addProperty(StaticAnimationProperty.FIXED_HEAD_ROTATION, true));
        AnimationAccessor<MainFrameAnimation> stand = builder.nextAccessor("biped/skill/meditate_stand", accessor ->
                new MainFrameAnimation(0.05F, accessor, Armatures.BIPED)
                        .newTimePair(0.0F, MEDITATE_STAND_HOLD)
                        .addState(EntityState.UPDATE_LIVING_MOTION, false)
                        .addProperty(StaticAnimationProperty.FIXED_HEAD_ROTATION, true));
        return new Meditation(sit, loop, stand);
    }

    private static AnimationAccessor<StaticAnimation> registerOnce(AnimationBuilder builder, String path) {
        return builder.nextAccessor(path, accessor -> new StaticAnimation(0.05F, false, accessor, Armatures.BIPED));
    }

    private static AnimationAccessor<StaticAnimation> registerLoop(AnimationBuilder builder, String path) {
        return builder.nextAccessor(path, accessor -> new StaticAnimation(true, accessor, Armatures.BIPED));
    }
    //endregion

    //region Clips [片段]
    record Clips(Dash dash, Charge charge, Flight flight, Arms arms, Meditation meditation) {}

    record Dash(AnimationAccessor<DodgeAnimation> forward, AnimationAccessor<DodgeAnimation> backward,
                AnimationAccessor<DodgeAnimation> left, AnimationAccessor<DodgeAnimation> right) {}

    record Charge(AnimationAccessor<ActionAnimation> hold, AnimationAccessor<ActionAnimation> strike,
                  AnimationAccessor<StaticAnimation> cancel, AnimationAccessor<StaticAnimation> holdMove) {}

    record Flight(AnimationAccessor<StaticAnimation> loop, AnimationAccessor<MainFrameAnimation> crash,
                  AnimationAccessor<StaticAnimation> plungeFall, AnimationAccessor<MainFrameAnimation> plungeLand) {}

    record Arms(AnimationAccessor<StaticAnimation> shieldRaise, AnimationAccessor<StaticAnimation> throwSweep,
                AnimationAccessor<StaticAnimation> throwPunchRight, AnimationAccessor<StaticAnimation> throwPunchLeft,
                AnimationAccessor<StaticAnimation> useReach, AnimationAccessor<StaticAnimation> refineLoop) {}

    record Meditation(AnimationAccessor<MainFrameAnimation> sit, AnimationAccessor<StaticAnimation> loop,
                      AnimationAccessor<MainFrameAnimation> stand) {}
    //endregion

    private static final class DashAnimation extends DodgeAnimation {

        private DashAnimation(float transitionTime, AnimationAccessor<DodgeAnimation> accessor,
                              float width, float height, AssetAccessor<? extends Armature> armature) {
            super(transitionTime, accessor, width, height, armature);
            this.addProperty(ActionAnimationProperty.MOVE_ON_LINK, false);
            this.addProperty(ActionAnimationProperty.AFFECT_SPEED, false);
            this.addProperty(ActionAnimationProperty.STOP_MOVEMENT, true);
            this.addProperty(ActionAnimationProperty.REMOVE_DELTA_MOVEMENT, true);
            this.addProperty(StaticAnimationProperty.PLAY_SPEED_MODIFIER, this::getDashSpeed);
        }

        private float getDashSpeed(DynamicAnimation animation, LivingEntityPatch<?> entityPatch, float speed,
                                   float prevElapsedTime, float elapsedTime) {
            if (prevElapsedTime != elapsedTime) return speed;
            if (!(entityPatch.getOriginal() instanceof Player player)) return speed;

            CrashSources sources = CrashSources.of(player);
            float played = (float) (speed * sources.getPlaySpeed());
            if (animation != this) return played;
            TransformSheet coord = getCoord();
            return CrashDash.limitSpeed(played, elapsedTime, sources.getScale(),
                    (from, to) -> coord.getInterpolatedTranslation((float) from)
                            .distance(coord.getInterpolatedTranslation((float) to)));
        }

        @Override
        protected Vec3 getCoordVector(LivingEntityPatch<?> entityPatch,
                                      AssetAccessor<? extends DynamicAnimation> animation) {
            if (!(entityPatch.getOriginal() instanceof Player player)) {
                return super.getCoordVector(entityPatch, animation).scale(CrashDash.COORD_SCALE);
            }
            Vec3 level = super.getCoordVector(entityPatch, animation).scale(CrashSources.of(player).getScale());
            if (!player.isLocalPlayer() || !(localLeap > 0.0F)) return level;

            Vec3 motion = player.getDeltaMovement();
            player.setDeltaMovement(motion.x, 0.0D, motion.z);
            return EpicFightIntegration.tilt(level, localLeap);
        }
    }
}
