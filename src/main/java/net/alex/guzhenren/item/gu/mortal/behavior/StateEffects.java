package net.alex.guzhenren.item.gu.mortal.behavior;

import net.alex.guzhenren.Guzhenren;
import net.alex.guzhenren.gameplay.aperture.Aperture;
import net.alex.guzhenren.gameplay.aperture.ApertureChangedEvent;
import net.alex.guzhenren.gameplay.aperture.ApertureData;
import net.alex.guzhenren.gameplay.aperture.ApertureService;
import net.alex.guzhenren.gameplay.aperture.Rank;
import net.alex.guzhenren.gameplay.body.BodyService;
import net.alex.guzhenren.gameplay.body.Physique;
import net.alex.guzhenren.gameplay.body.PhysiqueChangedEvent;
import net.alex.guzhenren.gameplay.path.PathEffect;
import net.alex.guzhenren.gameplay.path.PathEffectEndedEvent;
import net.alex.guzhenren.gameplay.path.PathEffectEndedEvent.Reason;
import net.alex.guzhenren.gameplay.path.PathEffectService;
import net.alex.guzhenren.gameplay.path.PathEffectType;
import net.alex.guzhenren.gameplay.path.timed.TimedBuff;
import net.alex.guzhenren.item.gu.MortalGuItem;
import net.alex.guzhenren.item.gu.mortal.path.earth.PetrifyBehavior;
import net.alex.guzhenren.item.gu.mortal.path.transformation.ZombieBehavior;
import net.alex.guzhenren.registry.effect.ModPathEffectTypes;
import net.alex.guzhenren.registry.item.ModItems;
import net.minecraft.core.Holder;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Unit;
import net.minecraft.world.effect.MobEffect;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import org.jetbrains.annotations.NotNull;

/**
 * 状态类凡蛊（僵尸形态、酒虫[Liquor Worm]精炼、石窍蛊[Stone Aperture Gu]石化空窍、随意蛊[Casual Gu]与
 * 恶念蛊[Malicious Thought Gu]念头充塞）的流派效果管理与同步工具。
 * <ul>
 *   <li>念头充塞与精炼的流派效果即状态真值，原版药水效果仅作图标、倒计时与等级投影。</li>
 *   <li>僵尸形态与石化空窍的真值分别存于 {@code BodyData} 与 {@code Aperture}，命令改状态无需调用本类：
 *       {@link #syncZombie}、{@link #syncStone} 在变更事件与玩家登录时由真值推导流派效果。</li>
 *   <li>⚠ 仅临时僵尸化带变化道流派效果：转为永久僵尸化时 {@link #syncZombie} 经 {@link #dissipate} 将结束 tick 改为当前
 *       时刻并立刻触发到期，按自然到期而非移除结束，{@link #onEnded} 才保留僵尸形态，此后登录或命令均不再补挂。</li>
 *   <li>⚠ 临时僵尸效果被显式移除（{@code Reason.REMOVED}）时 {@link #onEnded} 一并清除僵尸体质，自然到期则交由
 *       {@code UndeadService.tickTemporaryZombie} 恢复肉体；
 *       石化空窍不随流派效果结束解封，下次空窍写入时重新补齐效果。</li>
 * </ul>
 */

@EventBusSubscriber(modid = Guzhenren.MOD_ID)
public final class StateEffects {

    private StateEffects() {}

    //region thought and distilling [念与精炼]
    public static void grantThought(@NotNull ServerPlayer player, @NotNull MortalGuItem gu,
                                    @NotNull PathEffectType<TimedBuff> type, @NotNull Holder<MobEffect> effect,
                                    int amplifier, long durationTicks) {
        ResourceLocation source = gu.getEffectSource();
        PathEffectService.remove(player, other -> other.type() == type && !other.source().equals(source));
        long endTick = TimedEffects.getLaterEnd(PathEffectService.find(player, type, source),
                player.level().getGameTime() + durationTicks);
        PathEffectService.apply(player, gu.createEffect(type, endTick, TimedBuff.of(effect, amplifier)));
        TimedEffects.markAmplified(player, type, gu);
    }

    public static void grantDistilling(@NotNull ServerPlayer player, @NotNull MortalGuItem gu, int tier,
                                       long durationTicks) {
        PathEffectService.apply(player, gu.createEffect(ModPathEffectTypes.LIQUOR_DISTILLING,
                player.level().getGameTime() + durationTicks, tier));
    }
    //endregion

    //region zombie [僵尸]
    @SubscribeEvent
    public static void onPhysiqueChanged(PhysiqueChangedEvent event) { syncZombie(event.getPlayer()); }

    public static void syncZombie(@NotNull ServerPlayer player) {
        PathEffect<Unit> current = PathEffectService.find(player, ModPathEffectTypes.ZOMBIE);
        if (BodyService.isZombie(player)) {
            if (current != null) dissipate(player, current);
            return;
        }
        if (!BodyService.isTemporaryZombie(player)) {
            if (current != null) PathEffectService.removeType(player, ModPathEffectTypes.ZOMBIE);
            return;
        }
        if (BodyService.hasTemporaryZombieRunOut(player)) return;

        int rung = Math.max(0, BodyService.get(player).zombieTier());
        MortalGuItem gu = ModItems.findGu(MortalGuItem.class,
                item -> item.getBehavior(ZombieBehavior.class) != null && ZombieBehavior.getRung(item) == rung);
        if (gu == null) return;

        long endTick = player.level().getGameTime() + BodyService.getTemporaryZombieTicksLeft(player);
        ResourceLocation source = gu.getEffectSource();
        if (current != null && current.source().equals(source)) {
            if (current.endTick() != endTick) {
                PathEffectService.update(player, ModPathEffectTypes.ZOMBIE, source,
                        effect -> effect.withEndTick(endTick));
            }
            return;
        }
        PathEffectService.apply(player, gu.createEffect(ModPathEffectTypes.ZOMBIE, endTick, Unit.INSTANCE));
    }

    private static void dissipate(ServerPlayer player, PathEffect<Unit> current) {
        long now = player.level().getGameTime();
        PathEffectService.update(player, ModPathEffectTypes.ZOMBIE, current.source(),
                effect -> effect.withEndTick(now));
        PathEffectService.tick(player);
    }
    //endregion

    //region stone aperture [石窍]
    @SubscribeEvent
    public static void onApertureChanged(ApertureChangedEvent event) { syncStone(event.getPlayer()); }

    public static void syncStone(@NotNull ServerPlayer player) {
        Rank rank = null;
        ApertureData data = ApertureService.get(player);
        for (int i = 0; i < data.count(); i++) {
            Aperture aperture = data.get(i);
            if (aperture.petrified() && (rank == null || aperture.rank().ordinal() > rank.ordinal())) {
                rank = aperture.rank();
            }
        }
        PathEffect<Unit> current = PathEffectService.find(player, ModPathEffectTypes.STONE_APERTURE);
        if (rank == null) {
            if (current != null) PathEffectService.removeType(player, ModPathEffectTypes.STONE_APERTURE);
            return;
        }
        Rank petrified = rank;
        MortalGuItem gu = ModItems.findGu(MortalGuItem.class,
                item -> item.getBehavior(PetrifyBehavior.class) != null && item.getRank() == petrified);
        if (gu == null || current != null && current.source().equals(gu.getEffectSource())) return;

        PathEffectService.apply(player,
                gu.createEffect(ModPathEffectTypes.STONE_APERTURE, PathEffect.PERMANENT, Unit.INSTANCE));
    }
    //endregion

    public static void sync(@NotNull ServerPlayer player) {
        syncZombie(player);
        syncStone(player);
    }

    @SubscribeEvent
    public static void onEnded(PathEffectEndedEvent event) {
        Reason reason = event.getReason();
        if (event.getEffect().type() != ModPathEffectTypes.ZOMBIE || reason != Reason.REMOVED) {
            return;
        }
        ServerPlayer player = event.getPlayer();
        BodyService.removePhysique(player, Physique.ZOMBIE);
        BodyService.removePhysique(player, Physique.TEMPORARY_ZOMBIE);
    }
}
