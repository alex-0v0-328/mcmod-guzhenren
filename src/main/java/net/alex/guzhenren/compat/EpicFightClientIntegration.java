package net.alex.guzhenren.compat;

import com.mojang.math.Axis;
import it.unimi.dsi.fastutil.ints.Int2ObjectMap;
import it.unimi.dsi.fastutil.ints.Int2ObjectMaps;
import it.unimi.dsi.fastutil.ints.Int2ObjectOpenHashMap;
import it.unimi.dsi.fastutil.objects.ObjectIterator;
import java.util.List;
import net.alex.guzhenren.Guzhenren;
import net.alex.guzhenren.gameplay.flight.SecondStageService;
import net.alex.guzhenren.gameplay.path.strength.StoreStrength;
import net.alex.guzhenren.gameplay.plunge.PlungeService;
import net.alex.guzhenren.item.armor.ClothingItem;
import net.alex.guzhenren.item.gu.engine.cast.ChannelFlow;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.resources.PlayerSkin;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import org.jetbrains.annotations.Nullable;
import yesman.epicfight.api.animation.LivingMotions;
import yesman.epicfight.api.client.camera.EpicFightCameraAPI;
import yesman.epicfight.api.client.event.EpicFightClientEventHooks;
import yesman.epicfight.api.client.event.types.entity.ModifyPlayerLivingMotionEvent;
import yesman.epicfight.api.client.event.types.render.AnimatedArmorTextureEvent;
import yesman.epicfight.api.client.event.types.render.PrepareModelEvent;
import yesman.epicfight.api.client.model.SkinnedMesh;
import yesman.epicfight.api.event.EpicFightEventHooks;
import yesman.epicfight.api.event.types.animation.InitAnimatorEvent;
import yesman.epicfight.client.renderer.patched.layer.WearableItemLayer;
import yesman.epicfight.client.world.capabilites.entitypatch.player.AbstractClientPlayerPatch;

/**
 * Epic Fight 联动的客户端动画、模型姿态、护甲网格部件与锁定目标桥接。
 * <ul>
 *   <li>{@link #initialize} 在客户端初始化时向 Epic Fight 注册事件钩子。</li>
 *   <li>基础层常态动作（{@link #onLivingMotion}）在无高优动作占用且玩家未濒死时于坠击、二段飞行[Second-Stage Flight]
 *       与打坐之间切换；三类状态均已同步至所有可见客户端（坠击启动时会终止二段飞行，两端标记在网络传输中可能短暂交
 *       错）；打坐的入座与起身过渡动画由服务端下发并短暂接管基础层。</li>
 *   <li>二段飞行俯仰倾斜（{@link #onPrepareModel}）的权重在 {@link #onClientTick} 中按 {@link #LEAN_TICKS} 线性渐入渐出
 *       并在帧间插值；本地玩家第一人称时不倾斜（二段中恒为第三人称，仅退出后渐出的几 tick 用得上）。</li>
 *   <li>合成层（{@link #onCompositeMotion}，{@code chest_arms} 上半身遮罩）：惯力蛊[Habitual Strength Gu]可移动蓄力在
 *       {@code HIGH} 叠加层播放 {@link EpicFightLivingMotions#CHARGE_HOLD_MOVE}，优先于 {@code MIDDLE} 叠加层的野生蛊炼
 *       化持握 {@link EpicFightLivingMotions#REFINE_LOOP}；基础层播攻击、落地等主帧动画时由 Epic Fight 自动让位。</li>
 *   <li>服饰[Clothing]（{@link #onAnimatedArmorTexture}）：EF 每件护甲共用一份网格，绘制前按穿戴者皮肤只留上衣网格中匹
 *       配的袖子（标准 {@code leftArm}/{@code rightArm}，纤细 {@code *ArmSlim}），第一人称已隐藏的手臂保持隐藏；
 *       短打与大氅下摆的两份由 {@link ClothingHemSwing} 按哪条腿在前留一份，坐下（打坐）时大氅换成
 *       {@link ClothingHemDrape} 的随腿那份。</li>
 * </ul>
 */

@EventBusSubscriber(modid = Guzhenren.MOD_ID, value = Dist.CLIENT)
public final class EpicFightClientIntegration {

    private static final int LEAN_TICKS = 6;
    private static final Int2ObjectMap<float[]> LEANS = new Int2ObjectOpenHashMap<>();

    private EpicFightClientIntegration() {}

    public static void initialize() {
        EpicFightClientEventHooks.Entity.MODIFY_PLAYER_LIVING_MOTION_BASE.registerEvent(
                EpicFightClientIntegration::onLivingMotion, Guzhenren.MOD_ID);
        EpicFightClientEventHooks.Entity.MODIFY_PLAYER_LIVING_MOTION_COMPOSITE.registerEvent(
                EpicFightClientIntegration::onCompositeMotion, Guzhenren.MOD_ID);
        EpicFightClientEventHooks.Render.PREPARE_MODEL_TO_RENDER.registerEvent(
                EpicFightClientIntegration::onPrepareModel, Guzhenren.MOD_ID);
        EpicFightClientEventHooks.Render.ANIMATED_ARMOR_TEXTURE.registerEvent(
                EpicFightClientIntegration::onAnimatedArmorTexture, Guzhenren.MOD_ID, -1000);
        EpicFightEventHooks.Animation.INIT_ANIMATOR.registerEvent(
                EpicFightClientIntegration::onInitAnimator, Guzhenren.MOD_ID);
    }

    public static @Nullable LivingEntity getLockOnTarget() {
        EpicFightCameraAPI camera = EpicFightCameraAPI.getInstance();
        if (!camera.isLockingOnTarget()) return null;
        LivingEntity target = camera.getFocusingEntity();
        return target != null && target.isAlive() ? target : null;
    }

    /** 本机下一次冲撞的跃起仰角（度，水平为 0）；须在发冲撞包前调用，每次冲撞都覆盖。 */
    public static void aimDash(float leapDegrees) { EpicFightAnimations.setLocalLeap(leapDegrees); }

    @SubscribeEvent
    public static void onClientTick(ClientTickEvent.Post event) {
        Minecraft minecraft = Minecraft.getInstance();
        ClientLevel level = minecraft.level;
        if (level == null || minecraft.isPaused()) return;
        for (Player player : level.players()) {
            if (isLeaning(player) && !LEANS.containsKey(player.getId())) LEANS.put(player.getId(), new float[2]);
        }
        for (ObjectIterator<Int2ObjectMap.Entry<float[]>> it = Int2ObjectMaps.fastIterator(LEANS); it.hasNext(); ) {
            Int2ObjectMap.Entry<float[]> entry = it.next();
            float[] lean = entry.getValue();
            lean[0] = lean[1];
            boolean leaning = level.getEntity(entry.getIntKey()) instanceof Player player && isLeaning(player);
            lean[1] = Mth.clamp(lean[1] + (leaning ? 1.0F : -1.0F) / LEAN_TICKS, 0.0F, 1.0F);
            if (!leaning && lean[0] == 0.0F && lean[1] == 0.0F) it.remove();
        }
    }

    @SubscribeEvent
    public static void onLoggingOut(ClientPlayerNetworkEvent.LoggingOut event) { LEANS.clear(); }

    private static void onLivingMotion(ModifyPlayerLivingMotionEvent.BaseLayer event) {
        if (event.inaction() || event.getMotion() == LivingMotions.DEATH) return;
        Player player = event.getPlayerPatch().getOriginal();
        if (PlungeService.isActive(player)) {
            event.setMotion(EpicFightLivingMotions.PLUNGE_FALL);
        } else if (isLeaning(player)) {
            event.setMotion(EpicFightLivingMotions.SECOND_STAGE_FLIGHT_LOOP);
        } else if (EpicFightIntegration.isMeditating(player)) {
            event.setMotion(EpicFightLivingMotions.MEDITATE_LOOP);
        }
    }

    private static void onCompositeMotion(ModifyPlayerLivingMotionEvent.CompositeLayer event) {
        Player player = event.getPlayerPatch().getOriginal();
        if (StoreStrength.isMobile(player)) {
            event.setMotion(EpicFightLivingMotions.CHARGE_HOLD_MOVE);
        } else if (ChannelFlow.isRefining(player)) {
            event.setMotion(EpicFightLivingMotions.REFINE_LOOP);
        }
    }

    private static void onInitAnimator(InitAnimatorEvent event) {
        EpicFightAnimations.Clips clips = EpicFightAnimations.getClips();
        if (!(event.getEntityPatch() instanceof AbstractClientPlayerPatch<?>) || clips == null) return;
        event.getAnimator().addLivingAnimation(EpicFightLivingMotions.SECOND_STAGE_FLIGHT_LOOP, clips.flight().loop());
        event.getAnimator().addLivingAnimation(EpicFightLivingMotions.PLUNGE_FALL, clips.flight().plungeFall());
        event.getAnimator().addLivingAnimation(EpicFightLivingMotions.MEDITATE_LOOP, clips.meditation().loop());
        event.getAnimator().addLivingAnimation(EpicFightLivingMotions.REFINE_LOOP, clips.arms().refineLoop());
        event.getAnimator().addLivingAnimation(EpicFightLivingMotions.CHARGE_HOLD_MOVE, clips.charge().holdMove());
    }

    private static void onPrepareModel(PrepareModelEvent event) {
        if (!(event.getEntityPatch().getOriginal() instanceof AbstractClientPlayer player)) return;
        Minecraft minecraft = Minecraft.getInstance();
        if (player == minecraft.player && minecraft.options.getCameraType().isFirstPerson()) return;
        float[] lean = LEANS.get(player.getId());
        if (lean == null) return;
        float partialTick = event.getPartialTicks();
        float amount = Mth.lerp(partialTick, lean[0], lean[1]);
        if (amount <= 0.0F) return;
        event.getPoseStack().mulPose(Axis.XP.rotationDegrees(-amount * player.getViewXRot(partialTick)));
    }

    private static void onAnimatedArmorTexture(AnimatedArmorTextureEvent event) {
        if (!(event.getItemStack().getItem() instanceof ClothingItem item)) return;
        event.setResultLocation(null);
        if (event.getEquipmentSlot() != EquipmentSlot.CHEST) return;
        SkinnedMesh mesh = WearableItemLayer.getCachedModel(item);
        if (mesh == null) return;
        boolean slim = event.getLivingEntity() instanceof AbstractClientPlayer player
                && player.getSkin().model() == PlayerSkin.Model.SLIM;
        for (String arm : List.of("leftArm", "rightArm")) {
            if (!mesh.hasPart(arm) || !mesh.hasPart(arm + "Slim")) continue;
            boolean shown = !mesh.getPart(arm).isHidden();
            mesh.getPart(arm).setHidden(!shown || slim);
            mesh.getPart(arm + "Slim").setHidden(!shown || !slim);
        }
        ClothingHemSwing.pick(mesh, event.getLivingEntity());
        ClothingHemDrape.pick(mesh, event.getLivingEntity());
    }

    private static boolean isLeaning(Player player) {
        return !player.isPassenger() && SecondStageService.isActive(player);
    }
}
