package net.alex.guzhenren.lifecycle;

import net.alex.guzhenren.core.Ticks;
import net.alex.guzhenren.gameplay.aperture.ApertureEssenceService;
import net.alex.guzhenren.gameplay.aperture.ApertureNourishService;
import net.alex.guzhenren.gameplay.aperture.AperturePressureService;
import net.alex.guzhenren.gameplay.body.BodyService;
import net.alex.guzhenren.gameplay.body.ShieldService;
import net.alex.guzhenren.gameplay.body.SkinService;
import net.alex.guzhenren.gameplay.body.UndeadService;
import net.alex.guzhenren.gameplay.clock.Beat;
import net.alex.guzhenren.gameplay.clock.TimeFlow;
import net.alex.guzhenren.gameplay.immortalaperture.BlissfulLands;
import net.alex.guzhenren.gameplay.mind.MindService;
import net.alex.guzhenren.gameplay.path.PathEffectService;
import net.alex.guzhenren.gameplay.path.strength.AttackDamageService;
import net.alex.guzhenren.gameplay.secretrealm.SecretRealms;
import net.alex.guzhenren.gameplay.soul.SoulService;
import net.alex.guzhenren.item.gu.mortal.path.strength.AutoUse;
import net.alex.guzhenren.item.gu.mortal.path.time.AsBeforeGuItem;
import net.alex.guzhenren.item.gu.tending.GuUpkeep;
import net.alex.guzhenren.registry.damage.ModDamageTypes;
import net.alex.guzhenren.vault.ApertureStorageView;
import net.alex.guzhenren.vault.ApertureStorageTick;
import net.minecraft.server.level.ServerPlayer;

/**
 * 服务端玩家每秒执行一次的心跳调度器，按固定先后顺序推进各领域状态（由 {@link PlayerTickEvents} 逐刻调用并自行门控）。
 * <ul>
 *   <li>时间流速仅在本拍开头读取一次存入 {@link Beat}，供后续按时间缩放的步骤共用（中途改倍率下一拍生效）；生命周期入口
 *       归 {@link PlayerDataService}，业务归各领域，唯 {@code checkLethalState} 因跨领域死亡优先级留在本类。</li>
 *   <li>⚠ 下列步骤顺序隐含跨领域数据依赖，严禁随意调换；新增步骤须在列表对应位置写明前置依赖与原因。</li>
 *   <li>⚠ {@code checkLethalState} 必须在心跳末尾执行且首中即返回，优先级固定为空窍压力、寿元耗尽、魂魄崩溃、脑海爆
 *       裂。</li>
 *   <li>⚠ 心跳内按 {@code tickCount % N} 门控的慢周期步骤，N 必须为 {@code HEARTBEAT_TICKS} 的整数倍，否则只在
 *       {@code lcm(20, N)} 刻触发而悄然变慢（如 {@code MindService.ZOMBIE_THOUGHT_INTERVAL_TICKS}）。</li>
 * </ul>
 * <ol>
 *   <li>{@code BodyService.tickAging}（返回跨日天数，不扣寿元）与 {@code TimeFlow.getRate} 采样存入 {@link Beat}。</li>
 *   <li>{@code ApertureStorageTick.tickVitals} 再 {@code GuUpkeep.tickCarried}：按第 (1) 步的天数先推进本命槽、再推进
 *       背包内蛊虫的养护与日切（本命蛊优先进食，跨几天都只结算 1 天，可能饿死蛊）；上线后的第一拍（{@code tickCount} 不
 *       超过一拍）记为离线结算，死讯用「离开期间」文案。</li>
 *   <li>{@code ApertureStorageTick.tickStores}：同上推进空窍存储格内蛊虫，排在本命槽与随身之后进食。</li>
 *   <li>{@code ApertureStorageView.refresh}（仅开着存储或本命蛊界面时）：须在第 (3) 步之后，防旧视图写回覆盖刚完成的
 *       养护。</li>
 *   <li>{@code VitalLossService.settleOfflineVitalLoss}：紧跟第 (2)、(3) 步，魂魄与脑海减半先于第 (15)、(20) 步。</li>
 *   <li>{@code PathEffectService.tick}：须在第 (5) 步之后、读取形态或资源池之前摘除到期流派效果并重投图标。</li>
 *   <li>{@code ApertureEssenceService.closeDistilling}：须在第 (13) 步之前，使酒虫精炼的真元退还先于自动回复选池。</li>
 *   <li>{@code UndeadService.tickTemporaryZombie}：可能结束临时僵尸形态，第 (10) 至 (15) 步依赖本步定下的形态。</li>
 *   <li>{@code SkinService.tickSkin} 与 {@code ShieldService.tickShield}：褪去到期玉皮与护盾层并投射效果图标，与第 (8)
 *       步同属形态投射（后续心跳步骤不读皮盾，受击时实时读取）。</li>
 *   <li>{@code UndeadService.pinHunger}：须在第 (8) 步之后，否则刚结束僵尸形态的玩家仍被锁定饱食[Hunger]。</li>
 *   <li>{@code AttackDamageService.refresh}：须在第 (8) 步之后，因僵尸形态是 {@code getBonus} 的组成项。</li>
 *   <li>{@code BodyService.tickLifespan}：须在第 (8) 步之后（不死之躯免扣寿元）、第 (20) 步之前，供致死检查读取寿元
 *       耗尽。</li>
 *   <li>{@code ApertureEssenceService.regenStep}：须在第 (7)、(8) 步之后，按最新形态与精炼池状态回复真元。</li>
 *   <li>{@code ApertureNourishService.tickNourish}：须在第 (13) 步之后，先回本秒真元再扣温养[Nourish]消耗。</li>
 *   <li>{@code MindService.regenStep}：须在第 (8) 步之后，以反映僵尸的念头节拍。</li>
 *   <li>{@code AutoUse.tryStart}：须在第 (13) 步之后，使自动催动能用本秒刚回复的真元。</li>
 *   <li>{@code SecretRealms.tickPlayer}：天地秘境[Secret Realm]每秒钩子（荡魂山扣魂、山外清胆识蛊）；须在第 (18) 步之前
 *       使快照含本拍扣魂、第 (20) 步之前使扣到 0 当拍按魂魄衰竭处死；之后若开着空窍存储界面再刷新一次，免旧视图写回刚
 *       清掉的胆识蛊。紧接 {@code BlissfulLands.tickPlayer} 判定福地[Blissful Land]认主（同属本步，不另编号）。</li>
 *   <li>{@code AsBeforeGuItem.remember}：须在第 (8)、(12)、(15)、(17) 步之后、第 (20) 步之前记录本秒已结算的身体快照
 *       （含临时僵尸、寿元耗尽与念头），以原样保留濒死瞬间。</li>
 *   <li>{@code AperturePressureService.tick}：内部自控每分钟推进与爆炸倒计时，满压交第 (20) 步结算。</li>
 *   <li>{@code checkLethalState}：全部领域结算完毕后统一致死判定。</li>
 * </ol>
 */

public final class Heartbeat {

    private Heartbeat() {}

    public static final int HEARTBEAT_TICKS = Ticks.SECOND;

    public static void beat(ServerPlayer player) {
        if (player.isRemoved() || player.isDeadOrDying()) return;
        if (player.tickCount % HEARTBEAT_TICKS != 0) return;

        Beat beat = new Beat(BodyService.tickAging(player), TimeFlow.getRate(player), player.getRandom());
        tickGu(player, beat.days(), player.tickCount <= HEARTBEAT_TICKS);

        if (player.containerMenu instanceof ApertureStorageView view) view.refresh();
        VitalLossService.settleOfflineVitalLoss(player);

        PathEffectService.tick(player);
        ApertureEssenceService.closeDistilling(player);
        UndeadService.tickTemporaryZombie(player);
        SkinService.tickSkin(player);
        ShieldService.tickShield(player);
        UndeadService.pinHunger(player);
        AttackDamageService.refresh(player);
        BodyService.tickLifespan(player, beat);
        ApertureEssenceService.regenStep(player, beat);
        ApertureNourishService.tickNourish(player, beat);
        MindService.regenStep(player, beat);
        AutoUse.tryStart(player);
        SecretRealms.tickPlayer(player);
        BlissfulLands.tickPlayer(player);
        if (player.containerMenu instanceof ApertureStorageView view) view.refresh();
        AsBeforeGuItem.remember(player);
        AperturePressureService.tick(player);
        checkLethalState(player);
    }

    /** 第 (2)、(3) 步：本命槽、随身背包、空窍存储格依次推进蛊虫养护与日切，顺序即日切进食的先后。 */
    public static void tickGu(ServerPlayer player, long days, boolean away) {
        ApertureStorageTick.tickVitals(player, days, away);
        GuUpkeep.tickCarried(player, days, away);
        ApertureStorageTick.tickStores(player, days, away);
    }

    private static void checkLethalState(ServerPlayer player) {
        if (player.isCreative() || player.isSpectator()) return;

        if (AperturePressureService.isFull(player)) {
            if (!ApertureNourishService.convertPetrifiedPressure(player)) AperturePressureService.detonate(player);
            return;
        }
        if (BodyService.get(player).isExhausted()) {
            player.hurt(ModDamageTypes.source(player, ModDamageTypes.LIFESPAN_EXHAUSTED), Float.MAX_VALUE);
            return;
        }
        if (SoulService.get(player).isCollapsed()) {
            player.hurt(ModDamageTypes.source(player, ModDamageTypes.SOUL_COLLAPSE), Float.MAX_VALUE);
            return;
        }
        if (MindService.get(player).isOverflowing()) {
            player.hurt(ModDamageTypes.source(player, ModDamageTypes.MIND_OCEAN_SHATTERED), Float.MAX_VALUE);
        }
    }
}
