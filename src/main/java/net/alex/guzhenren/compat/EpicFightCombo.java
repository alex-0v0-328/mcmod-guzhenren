package net.alex.guzhenren.compat;

import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;
import net.alex.guzhenren.Guzhenren;
import net.alex.guzhenren.gameplay.path.strength.AreaDamage;
import net.alex.guzhenren.gameplay.path.strength.AttackDamageService;
import net.alex.guzhenren.gameplay.path.strength.ComboRound;
import net.alex.guzhenren.gameplay.path.strength.StoreStrength;
import net.alex.guzhenren.item.gu.form.effect.punch.QiWaveService;
import net.alex.guzhenren.particle.RingConeEmitter;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import yesman.epicfight.api.animation.property.AnimationProperty.AttackPhaseProperty;
import yesman.epicfight.api.animation.types.AirSlashAnimation;
import yesman.epicfight.api.animation.types.AttackAnimation;
import yesman.epicfight.api.animation.types.ComboAttackAnimation;
import yesman.epicfight.api.animation.types.DashAttackAnimation;
import yesman.epicfight.api.asset.AssetAccessor;
import yesman.epicfight.api.event.EpicFightEventHooks;
import yesman.epicfight.api.event.types.animation.AttackPhaseEndEvent;
import yesman.epicfight.api.event.types.animation.StartActionEvent;
import yesman.epicfight.api.event.types.player.ComboAttackEvent;
import yesman.epicfight.api.event.types.player.ModifyComboCounter;
import yesman.epicfight.world.capabilities.entitypatch.player.ServerPlayerPatch;
import yesman.epicfight.world.capabilities.item.CapabilityItem;

/**
 * Epic Fight 连击事件与连招轮[Combo Round]挂点，由 {@link EpicFightIntegration#initialize} 注册。
 * <ul>
 *   <li>{@link #onComboAttack} 在惯力蛊[Habitual Strength Gu]可移动蓄力期间（{@link StoreStrength#isMobile}）拦截普
 *       通连击。</li>
 *   <li>连招轮只认 Epic Fight 战斗模式下的空手拳击（类别为 {@code FIST} 且 {@link AttackDamageService#isFistHand} 成
 *       立的连击、冲刺攻击或空中攻击，排除拳套、副手镜像挥击与武器固有技能）：{@link #onStartAction} 在出招起播时按
 *       {@link #isFinisher} 判定收尾招（自动攻击动作表最后一段连击，或冲刺、空中攻击；不在动作表里的连击动作按一下一轮
 *       算），调 {@link ComboRound#beginStrike} 并通知 {@link QiWaveService#onStrike} 配对远程攻击。</li>
 *   <li>{@link #onModifyComboCounter} 在连段计数从非零被清零时调 {@link ComboRound#abandon}，若清零正是刚起播的冲刺
 *       或空中收尾招引起则忽略、保留这一招（Epic Fight 的清零与起播事件先后不定）。</li>
 *   <li>{@link #onAttackPhaseEnd} 在收尾招最后一段判定结束时调 {@link ComboRound#complete}，若正常结束、未改由远程攻
 *       击出手且人力钧力流本轮暴击（{@link ComboRound#rollsArea}，挥空也掷），先放范围伤害（{@link AreaDamage#release}，
 *       跳过本段已判定过的实体，按溢出结算）与冲击环（{@link RingConeEmitter#areaDamageRing}）及命中音效；兽力虚影流收
 *       尾招不放锥形。</li>
 *   <li>⚠ 收尾招的每一记命中都按「最后一下」算：Epic Fight 空手的三个收尾动作各只有一段判定，若日后收尾动作带多段判
 *       定，前几段命中也会被当成收尾。</li>
 * </ul>
 */

final class EpicFightCombo {

    private static final Map<ServerPlayer, AttackAnimation> finishers = new WeakHashMap<>();

    private EpicFightCombo() {}

    static void initialize() {
        EpicFightEventHooks.Player.COMBO_ATTACK.registerEvent(EpicFightCombo::onComboAttack, Guzhenren.MOD_ID);
        EpicFightEventHooks.Player.MODIFY_COMBO_COUNTER.registerEvent(EpicFightCombo::onModifyComboCounter,
                Guzhenren.MOD_ID);
        EpicFightEventHooks.Animation.START_ACTION.registerEvent(EpicFightCombo::onStartAction, Guzhenren.MOD_ID);
        EpicFightEventHooks.Animation.ATTACK_PHASE_END.registerEvent(EpicFightCombo::onAttackPhaseEnd,
                Guzhenren.MOD_ID);
    }

    private static void onComboAttack(ComboAttackEvent event) {
        if (StoreStrength.isMobile(event.getPlayerPatch().getOriginal())) event.cancel();
    }

    private static void onStartAction(StartActionEvent event) {
        if (!(event.getEntityPatch() instanceof ServerPlayerPatch patch)) return;
        ServerPlayer player = patch.getOriginal();
        if (!(event.getAnimation().get() instanceof AttackAnimation attack) || !isFistStrike(patch, attack)) {
            if (finishers.remove(player) != null) ComboRound.complete(player);
            return;
        }

        boolean finishing = isFinisher(attack, patch.getPrimaryItemCapability().getAutoAttackMotion(patch));
        if (finishing) finishers.put(player, attack);
        else finishers.remove(player);
        ComboRound.beginStrike(player, finishing);
        QiWaveService.onStrike(player, finishing);
    }

    private static void onModifyComboCounter(ModifyComboCounter event) {
        if (event.getPrevValue() <= 0 || event.getNextValue() != 0) return;
        ServerPlayer player = event.getPlayerPatch().getOriginal();
        if (event.getAnimation() != null && finishers.get(player) == event.getAnimation().get()) return;
        ComboRound.abandon(player);
    }

    private static void onAttackPhaseEnd(AttackPhaseEndEvent event) {
        if (!(event.getEntityPatch() instanceof ServerPlayerPatch patch)) return;
        AttackAnimation animation = event.getAnimation().get();
        ServerPlayer player = patch.getOriginal();
        if (finishers.get(player) != animation || event.getPhaseOrder() < animation.phases.length - 1) return;

        finishers.remove(player);
        if (!event.isAnimationTerminated() && isFistStrike(patch, animation) && !ComboRound.isRanged(player)
                && ComboRound.rollsArea(player)) {
            releaseArea(patch, event.getPhase());
        }
        ComboRound.complete(player);
    }

    private static void releaseArea(ServerPlayerPatch patch, AttackAnimation.Phase phase) {
        ServerPlayer player = patch.getOriginal();
        Vec3 look = player.getLookAngle();
        RingConeEmitter.areaDamageRing(player, look,
                AreaDamage.getRange(AreaDamage.getPoints(player), AreaDamage.getWidenTier(player)));
        List<LivingEntity> landed = AreaDamage.release(player, look, patch.getCurrentlyAttackTriedEntities());
        SoundEvent sound = phase.getProperty(AttackPhaseProperty.HIT_SOUND)
                .orElseGet(() -> patch.getWeaponHitSound(phase.effectiveHand(patch)));
        if (sound == null) return;

        ServerLevel level = player.serverLevel();
        for (LivingEntity target : landed) {
            level.playSound(null, target.getX(), target.getY(), target.getZ(), sound, target.getSoundSource(),
                    1.0F, 1.0F);
        }
    }

    private static boolean isFistStrike(ServerPlayerPatch patch, AttackAnimation animation) {
        return patch.isEpicFightMode() && isFistStrike(animation)
                && patch.getPrimaryItemCapability().getWeaponCategory() == CapabilityItem.WeaponCategories.FIST
                && AttackDamageService.isFistHand(patch.getOriginal());
    }

    private static boolean isFistStrike(AttackAnimation animation) {
        return animation instanceof ComboAttackAnimation || animation instanceof DashAttackAnimation
                || animation instanceof AirSlashAnimation;
    }

    static boolean isFinisher(AttackAnimation animation,
                              List<? extends AssetAccessor<? extends AttackAnimation>> motions) {
        if (!(animation instanceof ComboAttackAnimation)) return true;
        int combos = motions.size() - 2;
        for (int i = 0; i < combos; i++) {
            if (motions.get(i).get() == animation) return isLastCombo(i, motions.size());
        }
        return true;
    }

    static boolean isLastCombo(int index, int motions) { return index == motions - 3; }
}
