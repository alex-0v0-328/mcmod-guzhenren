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
import net.alex.guzhenren.item.gu.mortal.path.strength.AutoUse;
import net.alex.guzhenren.item.gu.tending.TendedGuItem;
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
 *       （{@link EpicFightCombo}）及本类的耐力与目标规则；三者同包、后两者包级私有，Epic Fight 类型不出
 *       {@code compat} 包。</li>
 *   <li>⚠ 耐力系统的当前值、自然回复、HUD 与常规消耗完全由 Epic Fight 管理；本模组不改耐力上限，仅免除不死之躯
 *       （{@link BodyService#isUndead}）的技能耐力消耗（{@link #onSkillConsume}），不另建耐力附件或疾跑跳跃扣费逻辑。
 *       </li>
 *   <li>目标过滤：{@link #onSetTarget} 阻止锁定野生蛊（{@link WildGuEntity}）。</li>
 *   <li>冲撞冲刺（{@link #dash}）：客户端上报模型朝向 {@code yRot} 与水平键盘轴 {@code vertical}/{@code horizontal}，由
 *       {@link #getDashClip} 选择前撞、背撞、左肩撞或右肩撞动画，并通过 {@link #getRingYawOffset} 还原实际水平冲刺方向
 *       （仅含后退的输入翻转 180°）；若玩家具备破障硬度上限，服务端在播放动画前先调用 {@link CrashBreach#clear} 沿路清
 *       障，并登记起点弹坑与终点打击（{@link CrashStrike#start}）。</li>
 *   <li>全身动作动画：蓄力蛊[Store Strength Gu]原地蓄力调用 {@link #holdCharge}（锁定移动转向并禁止连击与技能）、出拳调
 *       用 {@link #strikeCharge}、中断调用 {@link #cancelCharge}；二段飞行[Second-Stage Flight]撞墙时由服务端调用
 *       {@link #crashFlight} 播放反弹主帧动画并短暂冻结常态动作切换；坠击在落差达标落地时由服务端调用
 *       {@link #landPlunge} 播放落地主帧动画。</li>
 *   <li>上半身叠加动画：护盾展开（{@link #raiseShield}）、投射物挥臂（{@link #throwProjectile}，上一个挥臂片段还没播完
 *       就按横扫、左直拳、右直拳续接，播完则从横扫重来，窗口取片段自身时长）与凡蛊通用伸手催动（{@link #useGu}）均配置
 *       在 {@code HIGH} 叠加层与 {@code chest_arms} 遮罩下，仅通过 {@code playAnimationInClientSide} 下发给可见客户端而
 *       不进入服务端单轨动画器，以免打断正在执行的全身动作。</li>
 *   <li>{@link #playsReach} 负责过滤通用伸手动画：同一游戏刻已播放护盾或投掷专属动画（记录在 {@link #ownClips}）、处于
 *       打坐状态（{@link #isMeditating}）或由自动催动触发（{@link AutoUse#isStarting}）时均跳过通用伸手。</li>
 *   <li>打坐：{@link #isMeditating} 在温养[Nourish]空窍、开窍[Awakening]仪式定身或灌注类蛊[Channeled Gu]注入真元时为
 *       真，由服务端每刻调用 {@link #tickMeditation} 检测状态翻转并广播入座（{@code meditate_sit}）与起身
 *       （{@code meditate_stand}）主帧动画；二段飞行、坠击下落与打坐循环、惯力蛊[Habitual Strength Gu]可移动蓄力与野生蛊
 *       炼化持握由客户端（{@link EpicFightClientIntegration}）直接映射为常态或上半身合成层循环。</li>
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
    public static void dash(ServerPlayer player, int vertical, int horizontal, float yRot) {
        ServerPlayerPatch patch = EpicFightCapabilities.getServerPlayerPatch(player);
        if (patch == null) return;
        if (!EpicFightSkills.STEP.get().isExecutableState(patch)) return;
        Clips clips = EpicFightAnimations.clips();
        if (clips == null) return;

        AnimationAccessor<DodgeAnimation> animation = switch (getDashClip(vertical, horizontal)) {
            case BACKWARD -> clips.dash().backward();
            case LEFT -> clips.dash().left();
            case RIGHT -> clips.dash().right();
            case FORWARD -> clips.dash().forward();
        };
        Vec3 direction = dashDirection(vertical, yRot);
        CrashSources sources = CrashSources.of(player);
        CrashBreach.clear(player, direction, sources.getTravel(), sources.getMaxHardness());
        patch.playAnimationSynchronized(animation, 0.0F);
        patch.setModelYRot(yRot, true);
        RingConeEmitter.dashCone(player, direction);
        CrashStrike.start(player, direction, sources);
    }

    public static double getDashScale(Player player) { return CrashSources.of(player).getScale(); }

    private static Vec3 dashDirection(int vertical, float yRot) {
        float radians = (yRot + getRingYawOffset(vertical)) * ((float) Math.PI / 180.0F);
        return new Vec3(-Mth.sin(radians), 0.0D, Mth.cos(radians));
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
        Clips clips = EpicFightAnimations.clips();
        if (patch != null && clips != null) patch.playAnimationSynchronized(clip.apply(clips), 0.0F);
    }
    //endregion

    //region Upper Body [上半身叠加]
    public static void raiseShield(ServerPlayer player) {
        ownClips.put(player, player.serverLevel().getGameTime());
        ServerPlayerPatch patch = EpicFightCapabilities.getServerPlayerPatch(player);
        Clips clips = EpicFightAnimations.clips();
        if (patch == null || clips == null || player.isDeadOrDying()) return;
        patch.playAnimationInClientSide(clips.arms().shieldRaise(), 0.0F);
    }

    public static void throwProjectile(ServerPlayer player) {
        long now = player.serverLevel().getGameTime();
        ThrowRun last = throwRuns.get(player);
        ThrowClip clip = last == null ? ThrowClip.SWEEP : getThrowClip(last.clip(), now - last.tick(), last.ticks());
        Clips clips = EpicFightAnimations.clips();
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

    public static void useGu(ServerPlayer player) {
        ServerPlayerPatch patch = EpicFightCapabilities.getServerPlayerPatch(player);
        Clips clips = EpicFightAnimations.clips();
        if (patch == null || clips == null || player.isDeadOrDying()) return;
        if (!playsReach(AutoUse.isStarting(player), isMeditating(player), ownClips.get(player),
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
                || TendedGuItem.isChanneling(player);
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
