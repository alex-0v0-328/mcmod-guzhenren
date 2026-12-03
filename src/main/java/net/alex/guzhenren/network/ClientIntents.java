package net.alex.guzhenren.network;

import net.alex.guzhenren.compat.EpicFightIntegration;
import net.alex.guzhenren.gameplay.aperture.ApertureNourishService;
import net.alex.guzhenren.gameplay.aperture.ApertureService;
import net.alex.guzhenren.gameplay.aperture.awakening.AwakeningRitualService;
import net.alex.guzhenren.gameplay.flight.SecondStageService;
import net.alex.guzhenren.gameplay.immortalaperture.managementpanel.EarthSpiritPanel;
import net.alex.guzhenren.gameplay.immortalaperture.managementpanel.PanelAction;
import net.alex.guzhenren.gameplay.path.GuPath;
import net.alex.guzhenren.gameplay.path.strength.StoreStrength;
import net.alex.guzhenren.gameplay.path.strength.StoreStrengthChargeEvent;
import net.alex.guzhenren.gameplay.path.timed.TimedBuffs;
import net.alex.guzhenren.gameplay.plunge.PlungeService;
import net.alex.guzhenren.item.gu.killingmove.KillingMoveService;
import net.alex.guzhenren.item.gu.mortal.path.moon.MoonBladeDrive;
import net.alex.guzhenren.item.gu.mortal.path.qi.QiWaveService;
import net.alex.guzhenren.item.gu.mortal.path.rule.AmplifyEffectGuItem;
import net.alex.guzhenren.item.gu.mortal.path.space.PrimevalElderGuItem;
import net.alex.guzhenren.item.gu.mortal.path.strength.ChargedPunch;
import net.alex.guzhenren.network.payload.ApertureNourishAction;
import net.alex.guzhenren.network.payload.KillingMoveTooltipPayload;
import net.alex.guzhenren.network.payload.PrimevalElderAction;
import net.alex.guzhenren.network.payload.StoreStrengthAction;
import net.alex.guzhenren.refinement.RefinementMenu;
import net.alex.guzhenren.registry.effect.ModEffects;
import net.alex.guzhenren.registry.world.ModDimensions;
import net.alex.guzhenren.vault.ApertureStorageMenu;
import net.alex.guzhenren.vault.VitalGuMenu;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.network.PacketDistributor;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/**
 * 服务端对客户端交互意图的统一处理与权限校验入口（由 {@link ModPayloads} 解码后调用）。
 * <ul>
 *   <li>覆盖三个容器菜单（空窍存储、本命蛊、炼蛊）、辅修流派设置、三种修炼动作、冲刺、二段飞行开关、坠击、功倍蛊
 *       [Amplify Effect Gu]轮盘选取、元老蛊[Primeval Elder Gu]存取、力气蛊[Strength Qi Gu]气波、蓄力蛊[Store Strength
 *       Gu]蓄力以及刃类蛊催动（可携带杀招并回传提示），以及地灵经营面板的全部操作（转交
 *       {@code EarthSpiritPanel#handle} 复判主人与参数）。</li>
 *   <li>除二段飞行开关与坠击（由 {@code PlungeService#canStart} 自行判定）外，玩家位于宝黄天[Treasure Yellow Heaven]时
 *       一律通过 {@link #isOutsideTyh} 拒绝其余操作；修炼、出招与催动另经 {@link #canAct} 拒绝旁观者与已死亡的玩家
 *       （原版物品使用对旁观者无效，载荷路径须自行补上）。各种「取消」不设门槛，免得玩家被带进宝黄天后停不下来。</li>
 *   <li>所有意图载荷均来自面板按钮、移动输入或按住手势且不附带玩家数据，任何状态变更一律由服务端经同步附件或通知下
 *       发。</li>
 *   <li>⚠ 客户端置灰按钮不构成安全边界：所有伪造或过期网络包均落入本类方法，每项前置门槛必须在服务端与客户端界面同步校
 *       验。</li>
 * </ul>
 */

public final class ClientIntents {

    private ClientIntents() {}

    private static final String STORAGE_TITLE = "guzhenren.menu.aperture_storage";
    private static final String REFINEMENT_TITLE = "guzhenren.menu.refinement";
    private static final String VITAL_TITLE = "guzhenren.menu.vital_gu";
    private static final String APERTURE_NAME = "guzhenren.display.aperture_";

    private static boolean isOutsideTyh(@NotNull ServerPlayer player) {
        return !player.level().dimension().equals(ModDimensions.TREASURE_YELLOW_HEAVEN);
    }

    private static boolean canAct(@NotNull ServerPlayer player) {
        return isOutsideTyh(player) && !player.isSpectator() && player.isAlive();
    }

    private static boolean hasAperture(@NotNull ServerPlayer player, int index) {
        return index >= 0 && index < ApertureService.get(player).count();
    }

    public static boolean canDash(int vertical, int horizontal,
                                  boolean horizontalCrash, boolean verticalCrash, boolean chargingCrash) {
        if (vertical == 0 && horizontal == 0) return false;
        return (horizontal == 0 || horizontalCrash || chargingCrash)
                && (vertical == 0 || verticalCrash || chargingCrash);
    }

    public static void nourishAperture(@NotNull ServerPlayer player, @NotNull ApertureNourishAction action,
            int aperture) {
        switch (action) {
            case START -> {
                if (canAct(player) && hasAperture(player, aperture)) ApertureNourishService.start(player, aperture);
            }
            case CANCEL -> ApertureNourishService.cancel(player);
        }
    }

    public static void impactApertureWall(@NotNull ServerPlayer player) {
        if (canAct(player)) ApertureNourishService.impactWall(player);
    }

    public static void dash(@NotNull ServerPlayer player, int vertical, int horizontal, float yRot) {
        if (!canAct(player)) return;
        if (vertical < -1 || vertical > 1 || horizontal < -1 || horizontal > 1 || !Float.isFinite(yRot)) return;
        if (!canDash(vertical, horizontal,
                TimedBuffs.hasBuff(player, ModEffects.HORIZONTAL_CRASH_GU),
                TimedBuffs.hasBuff(player, ModEffects.VERTICAL_CRASH_GU),
                TimedBuffs.hasBuff(player, ModEffects.CHARGING_CRASH_GU))) return;
        if (ApertureNourishService.isCultivating(player) || AwakeningRitualService.holdsStill(player)) return;
        EpicFightIntegration.dash(player, vertical, horizontal, yRot);
    }

    public static void toggleSecondStage(@NotNull ServerPlayer player) { SecondStageService.toggle(player); }

    public static void plunge(@NotNull ServerPlayer player) { PlungeService.start(player); }

    public static void amplifyDrive(@NotNull ServerPlayer player, int slot) {
        if (canAct(player)) AmplifyEffectGuItem.driveFromHotbar(player, slot);
    }

    /** 主手元老蛊[Primeval Elder Gu]的轻点（即催动，存入）或滑条选取 {@code stacks} 组。 */
    public static void primevalElder(@NotNull ServerPlayer player, @NotNull PrimevalElderAction action, int stacks) {
        ItemStack stack = player.getMainHandItem();
        if (!canAct(player)) return;
        if (!(stack.getItem() instanceof PrimevalElderGuItem elder)) return;
        if (!elder.isRefined(stack)) return;
        switch (action) {
            case DEPOSIT -> elder.tryUseInPlace(player, stack);
            case WITHDRAW -> elder.tryWithdraw(player, stack, stacks);
        }
    }

    /** 朝客户端的锁定目标催动主手的刃类蛊；无目标传 {@code NO_TARGET}。 */
    public static void killingMove(@NotNull ServerPlayer player, @NotNull String move, int target) {
        if (!canAct(player)) return;

        KillingMoveService.Cast cast = MoonBladeDrive.drive(player, move, target);
        if (cast != null) PacketDistributor.sendToPlayer(player, KillingMoveTooltipPayload.of(cast));
    }

    /** 力气蛊[Strength Qi Gu]的出拳，化作气波打向客户端选定的目标。 */
    public static void qiWave(@NotNull ServerPlayer player, int target) {
        if (canAct(player)) QiWaveService.request(player, target);
    }

    public static void storeStrength(@NotNull ServerPlayer player, @NotNull StoreStrengthAction action, int target) {
        switch (action) {
            case START -> {
                if (canAct(player) && StoreStrength.start(player)) {
                    if (!StoreStrength.isMobile(player)) EpicFightIntegration.holdCharge(player);
                } else {
                    StoreStrengthNotices.send(player, StoreStrengthChargeEvent.Change.DROPPED);
                }
            }
            case CANCEL -> {
                if (StoreStrength.isCharging(player) && !StoreStrength.isMobile(player)) {
                    EpicFightIntegration.cancelCharge(player);
                }
                StoreStrength.cancel(player);
            }
            case RELEASE -> {
                boolean posed = StoreStrength.isCharging(player) && !StoreStrength.isMobile(player);
                if (canAct(player) && ChargedPunch.release(player, target)) {
                    EpicFightIntegration.strikeCharge(player);
                } else {
                    StoreStrength.cancel(player);
                    if (posed) EpicFightIntegration.cancelCharge(player);
                }
            }
        }
    }

    public static void openRefinement(@NotNull ServerPlayer player) {
        if (!isOutsideTyh(player) || !ApertureService.isAwakened(player)) return;
        player.openMenu(new SimpleMenuProvider(
                (id, inventory, p) -> new RefinementMenu(id, inventory),
                Component.translatable(REFINEMENT_TITLE)));
    }

    public static void setSecondaryPath(@NotNull ServerPlayer player, int aperture, @Nullable GuPath path) {
        if (!isOutsideTyh(player) || !hasAperture(player, aperture)) return;
        ApertureService.setSecondaryPath(player, aperture, path);
    }

    public static void openApertureStorage(@NotNull ServerPlayer player, int aperture) {
        if (!isOutsideTyh(player) || !hasAperture(player, aperture)) return;
        player.openMenu(new SimpleMenuProvider(
                (id, inventory, p) -> new ApertureStorageMenu(id, inventory, aperture, 0),
                Component.translatable(STORAGE_TITLE)), buffer -> buffer.writeVarInt(aperture));
    }

    public static void openVitalGu(@NotNull ServerPlayer player, int aperture) {
        if (!isOutsideTyh(player) || !hasAperture(player, aperture)) return;
        int number = ApertureService.getAperture(player, aperture).second() ? 2 : 1;
        Component title = Component.translatable(VITAL_TITLE, Component.translatable(APERTURE_NAME + number));
        player.openMenu(new SimpleMenuProvider((id, inventory, p) -> new VitalGuMenu(id, inventory, aperture), title),
                buffer -> buffer.writeVarInt(aperture));
    }

    public static void earthSpirit(@NotNull ServerPlayer player, @NotNull PanelAction action) {
        EarthSpiritPanel.handle(player, action);
    }
}
