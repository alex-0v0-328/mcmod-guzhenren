package net.alex.guzhenren.client.camera;

import net.alex.guzhenren.Guzhenren;
import net.alex.guzhenren.gameplay.data.PlayerData;
import net.alex.guzhenren.gameplay.flight.SecondStageService;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.util.Mth;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;

/**
 * 二段飞行[Second-Stage Flight]的本地视角控制器，仅运行于客户端：进入时强制背后第三人称，按油门给出镜头离眼睛的格数，退
 * 出后收回。
 * <ul>
 *   <li>{@link #onClientTick} 排在原版按键处理之后：二段中遇第一人称即切到背后第三人称，F5 因此只能在背后与正面之间切
 *       换；从第一人称进入时记下 {@code forced} 并让镜头从眼睛处起步，退出后等镜头收到眼睛再切回第一人称；进入前已在第
 *       三人称则退出后留在第三人称。</li>
 *   <li>{@link CombatCameraRig#getFrame} 在接管期间（{@link #isEngaged}）每帧调一次 {@link #advance} 取格数，摆好机位
 *       后经 {@link #setReach} 写回被方块截短的实际值，离开遮挡后从该值按拉远半衰期缓回。</li>
 *   <li>格数目标随油门从 {@link #NEAR_REACH} 线性到 {@link #FAR_REACH}（{@link #getReachTarget}）；{@link #step} 二
 *       段中按 {@link #PULL_HALF_LIFE} 趋近目标，退出后按 {@link #RETURN_HALF_LIFE} 收回：{@code forced} 时朝眼睛后方
 *       {@link #RETURN_OVERSHOOT} 格收并在 0 处截止（有限时间内到达眼睛），否则回到原第三人称距离。</li>
 *   <li>格数不足 {@link #HIDE_REACH} 时机位不画本地玩家，避免镜头穿过自身模型。</li>
 *   <li>⚠ 切视角必须走 {@code setCameraType}：与原版 F5 一样同步实体后处理着色器并标记区块重建。</li>
 * </ul>
 */

@EventBusSubscriber(modid = Guzhenren.MOD_ID, value = Dist.CLIENT)
public final class SecondStageView {

    private SecondStageView() {}

    static final float NEAR_REACH = 4.0F;
    static final float FAR_REACH = 8.0F;
    static final float HIDE_REACH = 1.0F;
    static final float PULL_HALF_LIFE = 0.2F;
    static final float RETURN_HALF_LIFE = 0.1F;
    static final float RETURN_OVERSHOOT = 0.5F;
    private static final float SETTLED = 0.02F;

    private static final class State {

        boolean engaged;
        boolean forced;
        float reach = Float.NaN;
    }

    private static final State STATE = new State();

    @SubscribeEvent
    public static void onClientTick(ClientTickEvent.Post event) {
        Minecraft minecraft = Minecraft.getInstance();
        LocalPlayer player = minecraft.player;
        if (player == null) return;
        boolean firstPerson = minecraft.options.getCameraType().isFirstPerson();
        if (isActive(player)) {
            if (firstPerson) {
                if (!STATE.engaged) {
                    STATE.forced = true;
                    STATE.reach = 0.0F;
                }
                setCameraType(minecraft, CameraType.THIRD_PERSON_BACK);
            } else if (!STATE.engaged) {
                STATE.reach = Float.NaN;
            }
            STATE.engaged = true;
        } else if (STATE.engaged && firstPerson) {
            reset();
        } else if (STATE.engaged && STATE.forced && STATE.reach <= 0.0F) {
            setCameraType(minecraft, CameraType.FIRST_PERSON);
            reset();
        }
    }

    @SubscribeEvent
    public static void onLoggingOut(ClientPlayerNetworkEvent.LoggingOut event) {
        Minecraft minecraft = Minecraft.getInstance();
        if (STATE.forced && !minecraft.options.getCameraType().isFirstPerson()) {
            minecraft.options.setCameraType(CameraType.FIRST_PERSON);
        }
        reset();
    }

    static boolean isEngaged() { return STATE.engaged; }

    static float advance(LocalPlayer player, float base, float seconds) {
        boolean active = isActive(player);
        if (Float.isNaN(STATE.reach)) STATE.reach = base;
        float throttle = active ? (float) PlayerData.get(player).getSecondStageThrottle() : 0.0F;
        STATE.reach = step(STATE.reach, active, STATE.forced, throttle, base, seconds);
        if (!active && !STATE.forced && Math.abs(STATE.reach - base) <= SETTLED) {
            reset();
            return base;
        }
        return STATE.reach;
    }

    static void setReach(float reach) {
        if (STATE.engaged) STATE.reach = reach;
    }

    static float getReachTarget(float throttle) {
        return Mth.lerp(Mth.clamp(throttle, 0.0F, 1.0F), NEAR_REACH, FAR_REACH);
    }

    static float step(float reach, boolean active, boolean forced, float throttle, float base, float seconds) {
        if (active) return CombatCameraRig.approach(reach, getReachTarget(throttle), seconds, PULL_HALF_LIFE);
        if (!forced) return CombatCameraRig.approach(reach, base, seconds, RETURN_HALF_LIFE);
        return Math.max(0.0F, CombatCameraRig.approach(reach, -RETURN_OVERSHOOT, seconds, RETURN_HALF_LIFE));
    }

    private static boolean isActive(LocalPlayer player) {
        return player.getAbilities().flying && SecondStageService.isActive(player);
    }

    private static void setCameraType(Minecraft minecraft, CameraType type) {
        boolean wasFirstPerson = minecraft.options.getCameraType().isFirstPerson();
        minecraft.options.setCameraType(type);
        if (wasFirstPerson != type.isFirstPerson()) {
            minecraft.gameRenderer.checkEntityPostEffect(type.isFirstPerson() ? minecraft.getCameraEntity() : null);
        }
        minecraft.levelRenderer.needsUpdate();
    }

    private static void reset() {
        STATE.engaged = false;
        STATE.forced = false;
        STATE.reach = Float.NaN;
    }
}
