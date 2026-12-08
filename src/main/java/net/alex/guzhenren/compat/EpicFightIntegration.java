package net.alex.guzhenren.compat;

import java.util.Map;
import java.util.WeakHashMap;
import java.util.function.Function;
import net.alex.guzhenren.Guzhenren;
import net.alex.guzhenren.compat.EpicFightAnimations.Clips;
import net.alex.guzhenren.core.Ticks;
import net.alex.guzhenren.entity.gu.WildGuEntity;
import net.alex.guzhenren.gameplay.aperture.ApertureNourishService;
import net.alex.guzhenren.gameplay.aperture.awakening.AwakeningRitualService;
import net.alex.guzhenren.gameplay.body.BodyService;
import net.alex.guzhenren.gameplay.path.strength.CrashBreach;
import net.alex.guzhenren.gameplay.path.strength.CrashSources;
import net.alex.guzhenren.gameplay.path.strength.CrashStrike;
import net.alex.guzhenren.item.gu.engine.cast.ChannelFlow;
import net.alex.guzhenren.particle.RingConeEmitter;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.IEventBus;
import org.jetbrains.annotations.Nullable;
import yesman.epicfight.api.animation.AnimationManager.AnimationAccessor;
import yesman.epicfight.api.animation.AnimationManager.AnimationRegistryEvent;
import yesman.epicfight.api.animation.LivingMotion;
import yesman.epicfight.api.animation.types.DodgeAnimation;
import yesman.epicfight.api.animation.types.StaticAnimation;
import yesman.epicfight.api.asset.AssetAccessor;
import yesman.epicfight.api.event.EpicFightEventHooks;
import yesman.epicfight.api.event.types.player.SetTargetEvent;
import yesman.epicfight.api.event.types.player.SkillConsumeEvent;
import yesman.epicfight.registry.entries.EpicFightSkills;
import yesman.epicfight.skill.Skill;
import yesman.epicfight.world.capabilities.EpicFightCapabilities;
import yesman.epicfight.world.capabilities.entitypatch.player.ServerPlayerPatch;

/**
 * Epic Fight 联动对外入口：其余模组代码只经本类的公开方法触发 Epic Fight 动画与战斗规则。
 * <ul>
 *   <li>{@link #initialize} 在模组构造期挂上动画注册（{@link EpicFightAnimations}）、连击与连招轮挂点
 *       （{@link EpicFightCombo}）及本类的耐力与目标规则；前两者包级私有，Epic Fight 类型不出本包。</li>
 *   <li>⚠ 耐力的当前值、自然回复、HUD 与常规消耗全由 Epic Fight 管理：本模组不改耐力上限、不另建耐力附件或疾跑跳跃扣费
 *       逻辑，仅免除不死之躯（{@link BodyService#isUndead}）的技能耐力消耗（{@link #onSkillConsume}）。</li>
 *   <li>冲撞冲刺（{@link #dash}）由客户端上报模型朝向 {@code yRot} 与水平键盘轴；服务端先 {@link CrashBreach#clear} 沿
 *       路清障再播动画，并登记起点弹坑与终点打击（{@link CrashStrike#start}）。跃起仰角经 {@link #tilt} 把方向抬离水平
 *       面，清障、冲刺环与终点打击同用这条三维方向。</li>
 *   <li>上半身叠加动画（{@link #raiseShield}、{@link #throwProjectile}、{@link #useGu}）配置在 {@code HIGH} 叠加层与
 *       {@code chest_arms} 遮罩下，仅经 {@code playAnimationInClientSide} 下发给可见客户端而不进入服务端单轨动画器，以
 *       免打断正在执行的全身动作；挥臂续接窗口取片段自身时长。护盾与挥臂把当刻记入 {@link #ownClips}，
 *       {@link #playsReach} 据此及打坐、被动催动（{@code GuUsedEvent.isPassive}）跳过通用伸手，故同一游戏刻须先于
 *       {@link #useGu} 调用。</li>
 *   <li>打坐：服务端每刻调用 {@link #tickMeditation} 检测 {@link #isMeditating} 翻转并广播入座与起身主帧动画；各循环由
 *       客户端（{@link EpicFightClientIntegration}）直接映射为常态或上半身合成层循环。</li>
 * </ul>
 */

public final class EpicFightIntegration {

    private static final Map<ServerPlayer, ThrowRun> throwRuns = new WeakHashMap<>();
    private static final Map<ServerPlayer, Boolean> meditating = new WeakHashMap<>();
    private static final Map<ServerPlayer, Long> ownClips = new WeakHashMap<>();

    private EpicFightIntegration() {}

    public static void initialize(IEventBus modEventBus) {
        modEventBus.addListener(AnimationRegistryEvent.class, EpicFightAnimations::onRegistry);
        LivingMotion.ENUM_MANAGER.registerEnumCls(Guzhenren.MOD_ID, EpicFightLivingMotions.class);
        EpicFightEventHooks.Player.CONSUME_SKILL.registerEvent(EpicFightIntegration::onSkillConsume, Guzhenren.MOD_ID);
        EpicFightEventHooks.Player.SET_TARGET.registerEvent(EpicFightIntegration::onSetTarget, Guzhenren.MOD_ID);
        EpicFightCombo.initialize();
    }

    private static void onSkillConsume(SkillConsumeEvent event) {
        if (event.getResourceType() != Skill.Resource.STAMINA) return;
        if (event.getEntityPatch().getOriginal() instanceof Player player
                && BodyService.isUndead(player)) {
            event.setAmount(0.0F);
        }
    }

    private static void onSetTarget(SetTargetEvent event) {
        if (event.getTarget() instanceof WildGuEntity) event.cancel();
    }

    //region Dash [冲撞冲刺]
    public static void dash(ServerPlayer player, int vertical, int horizontal, float yRot, float leapDegrees) {
        ServerPlayerPatch patch = EpicFightCapabilities.getServerPlayerPatch(player);
        if (patch == null) return;
        if (!EpicFightSkills.STEP.get().isExecutableState(patch)) return;
        Clips clips = EpicFightAnimations.getClips();
        if (clips == null) return;

        AnimationAccessor<DodgeAnimation> animation = switch (getDashClip(vertical, horizontal)) {
            case BACKWARD -> clips.dash().backward();
            case LEFT -> clips.dash().left();
            case RIGHT -> clips.dash().right();
            case FORWARD -> clips.dash().forward();
        };
        Vec3 direction = getDashDirection(vertical, yRot, leapDegrees);
        CrashSources sources = CrashSources.of(player);
        CrashBreach.clear(player, direction, sources.getTravel(), sources.getMaxHardness());
        patch.playAnimationSynchronized(animation, 0.0F);
        patch.setModelYRot(yRot, true);
        RingConeEmitter.dashCone(player, direction);
        CrashStrike.start(player, direction, sources);
    }

    static Vec3 getDashDirection(int vertical, float yRot, float leapDegrees) {
        float radians = (yRot + getRingYawOffset(vertical)) * ((float) Math.PI / 180.0F);
        return tilt(new Vec3(-Mth.sin(radians), 0.0D, Mth.cos(radians)), leapDegrees);
    }

    /** 把水平位移抬起 {@code leapDegrees} 度，长度不变；仰角不为正时原样返回。 */
    static Vec3 tilt(Vec3 level, float leapDegrees) {
        if (!(leapDegrees > 0.0F)) return level;

        double radians = Math.toRadians(leapDegrees);
        double run = Math.cos(radians);
        return new Vec3(level.x * run, Math.hypot(level.x, level.z) * Math.sin(radians), level.z * run);
    }

    static float getRingYawOffset(int vertical) {
        return vertical < 0 ? 180.0F : 0.0F;
    }

    static DashClip getDashClip(int vertical, int horizontal) {
        if (vertical < 0) return DashClip.BACKWARD;
        if (vertical > 0 || horizontal == 0) return DashClip.FORWARD;
        return horizontal > 0 ? DashClip.LEFT : DashClip.RIGHT;
    }
    //endregion

    //region Full Body [全身动作]
    public static void holdCharge(ServerPlayer player) { play(player, clips -> clips.charge().hold()); }

    public static void strikeCharge(ServerPlayer player) { play(player, clips -> clips.charge().strike()); }

    public static void cancelCharge(ServerPlayer player) { play(player, clips -> clips.charge().cancel()); }

    public static void crashFlight(ServerPlayer player) {
        if (!player.isDeadOrDying()) play(player, clips -> clips.flight().crash());
    }

    public static void landPlunge(ServerPlayer player) {
        if (!player.isDeadOrDying()) play(player, clips -> clips.flight().plungeLand());
    }

    private static void play(ServerPlayer player, Function<Clips, AssetAccessor<? extends StaticAnimation>> clip) {
        ServerPlayerPatch patch = EpicFightCapabilities.getServerPlayerPatch(player);
        Clips clips = EpicFightAnimations.getClips();
        if (patch != null && clips != null) patch.playAnimationSynchronized(clip.apply(clips), 0.0F);
    }
    //endregion

    //region Upper Body [上半身叠加]
    public static void raiseShield(ServerPlayer player) {
        ownClips.put(player, player.serverLevel().getGameTime());
        ServerPlayerPatch patch = EpicFightCapabilities.getServerPlayerPatch(player);
        Clips clips = EpicFightAnimations.getClips();
        if (patch == null || clips == null || player.isDeadOrDying()) return;
        patch.playAnimationInClientSide(clips.arms().shieldRaise(), 0.0F);
    }

    public static void throwProjectile(ServerPlayer player) {
        long now = player.serverLevel().getGameTime();
        ThrowRun last = throwRuns.get(player);
        ThrowClip clip = last == null ? ThrowClip.SWEEP : getThrowClip(last.clip(), now - last.tick(), last.ticks());
        Clips clips = EpicFightAnimations.getClips();
        AnimationAccessor<StaticAnimation> animation = clips == null ? null : getThrowAnimation(clips.arms(), clip);
        throwRuns.put(player, new ThrowRun(clip, now, getClipTicks(animation)));
        ownClips.put(player, now);

        ServerPlayerPatch patch = EpicFightCapabilities.getServerPlayerPatch(player);
        if (patch == null || animation == null || player.isDeadOrDying()) return;
        patch.playAnimationInClientSide(animation, 0.0F);
    }

    private static AnimationAccessor<StaticAnimation> getThrowAnimation(EpicFightAnimations.Arms arms,
                                                                        ThrowClip clip) {
        return switch (clip) {
            case SWEEP -> arms.throwSweep();
            case PUNCH_RIGHT -> arms.throwPunchRight();
            case PUNCH_LEFT -> arms.throwPunchLeft();
        };
    }

    static long getClipTicks(@Nullable AssetAccessor<? extends StaticAnimation> animation) {
        return animation == null ? 0L : Math.round(animation.get().getTotalTime() * Ticks.SECOND);
    }

    static ThrowClip getThrowClip(ThrowClip last, long gap, long playing) {
        if (gap < 0L || gap > playing) return ThrowClip.SWEEP;
        return last == ThrowClip.PUNCH_LEFT ? ThrowClip.PUNCH_RIGHT : ThrowClip.PUNCH_LEFT;
    }

    public static void useGu(ServerPlayer player, boolean passive) {
        ServerPlayerPatch patch = EpicFightCapabilities.getServerPlayerPatch(player);
        Clips clips = EpicFightAnimations.getClips();
        if (patch == null || clips == null || player.isDeadOrDying()) return;
        if (!playsReach(passive, isMeditating(player), ownClips.get(player),
                player.serverLevel().getGameTime())) return;
        patch.playAnimationInClientSide(clips.arms().useReach(), 0.0F);
    }

    static boolean playsReach(boolean autoUse, boolean seated, Long ownClipTick, long now) {
        return !autoUse && !seated && (ownClipTick == null || ownClipTick != now);
    }
    //endregion

    //region Meditation [打坐]
    public static boolean isMeditating(Player player) {
        return ApertureNourishService.isCultivating(player) || AwakeningRitualService.holdsStill(player)
                || ChannelFlow.isChanneling(player);
    }

    public static void tickMeditation(ServerPlayer player) {
        boolean seated = isMeditating(player);
        MeditationCue cue = getMeditationCue(meditating.put(player, seated), seated);
        if (cue == MeditationCue.NONE || player.isDeadOrDying()) return;
        play(player, clips -> cue == MeditationCue.SIT ? clips.meditation().sit() : clips.meditation().stand());
    }

    static MeditationCue getMeditationCue(Boolean last, boolean seated) {
        if (last == null || last == seated) return MeditationCue.NONE;
        return seated ? MeditationCue.SIT : MeditationCue.STAND;
    }
    //endregion

    enum DashClip { FORWARD, BACKWARD, LEFT, RIGHT }

    enum ThrowClip { SWEEP, PUNCH_RIGHT, PUNCH_LEFT }

    enum MeditationCue { NONE, SIT, STAND }

    private record ThrowRun(ThrowClip clip, long tick, long ticks) {}
}
