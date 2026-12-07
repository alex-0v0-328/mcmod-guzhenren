package net.alex.guzhenren.item.gunext.form.shared;

import net.alex.guzhenren.gameplay.aperture.Aperture;
import net.alex.guzhenren.gameplay.aperture.ApertureChangedEvent;
import net.alex.guzhenren.gameplay.aperture.ApertureData;
import net.alex.guzhenren.gameplay.aperture.ApertureService;
import net.alex.guzhenren.gameplay.aperture.Rank;
import net.alex.guzhenren.gameplay.body.BodyData;
import net.alex.guzhenren.gameplay.body.BodyService;
import net.alex.guzhenren.gameplay.body.Physique;
import net.alex.guzhenren.gameplay.body.PhysiqueChangedEvent;
import net.alex.guzhenren.gameplay.path.PathEffect;
import net.alex.guzhenren.gameplay.path.PathEffectEndedEvent;
import net.alex.guzhenren.gameplay.path.PathEffectEndedEvent.Reason;
import net.alex.guzhenren.gameplay.path.PathEffectService;
import net.alex.guzhenren.gameplay.path.PathEffectType;
import net.alex.guzhenren.gameplay.path.timed.TimedBuff;
import net.alex.guzhenren.item.gunext.form.CastContext;
import net.alex.guzhenren.item.gunext.form.EffectNumbers;
import net.alex.guzhenren.item.gunext.row.GuRow;
import net.alex.guzhenren.item.gunext.row.GuRows;
import net.alex.guzhenren.item.gunext.tag.GuType;
import net.alex.guzhenren.registry.effect.ModPathEffectTypes;
import net.minecraft.core.Holder;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Unit;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.item.Item;
import net.neoforged.bus.api.SubscribeEvent;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/**
 * 状态类凡蛊（临时僵尸化、精炼空窍真元、石窍蛊[Stone Aperture Gu]石化空窍、随意蛊[Casual Gu]与恶念蛊[Malicious
 * Thought Gu]限时增加念头）的流派效果管理与同步工具，从旧框架迁入，改按 {@link CastContext} 与 {@link EffectStamp} 写
 * 效果。
 * <ul>
 *   <li>⚠ 蛊虫重建过渡期类上不加 {@code @EventBusSubscriber}；方法上的 {@code @SubscribeEvent} 保留，整合时补类注解
 *       {@code @EventBusSubscriber(modid = Guzhenren.MOD_ID)}。</li>
 *   <li>念头与精炼的流派效果即状态真值，原版药水效果只投影图标、倒计时与等级；同类念头效果只留一个来源，再催动取较晚的
 *       到期时刻（主会话补充裁定）。</li>
 *   <li>僵尸形态与石化空窍的真值分别在 {@code BodyData} 与 {@code Aperture}，命令改状态无需调本类：{@link #syncZombie}、
 *       {@link #syncStone} 在变更事件与玩家登录时由真值推出流派效果。找回写它的蛊按形态键反查：临时僵尸化键为尸种名
 *       （{@code BodyData.zombieStrain}，由催动的蛊记下）；无来源（命令、旧框架）或尸种已不在表上时，取该档位
 *       （具名数值 {@link #ZOMBIE_TIER} 等于 {@code BodyData.zombieTier}）先注册的那只；石窍键为转数（{@link Rank}）。
 *       同形态内键须唯一，重复时取先注册的。</li>
 *   <li>⚠ 只有临时僵尸化带变化道流派效果：转为永久僵尸化时 {@link #syncZombie} 把结束刻改为当下并立刻触发到期，按自然
 *       到期而非移除结束，{@link #onEnded} 才保留僵尸形态，此后登录或命令都不再补挂。</li>
 *   <li>⚠ 临时僵尸效果被显式移除（{@code Reason.REMOVED}）时 {@link #onEnded} 一并清僵尸体质，自然到期则交
 *       {@code UndeadService.tickTemporaryZombie} 恢复肉体；石化空窍不随流派效果结束解封，下次空窍写入时重新补齐效果。</li>
 * </ul>
 */

public final class StateEffects {

    public static final String ZOMBIE_TIER = "zombie_tier";

    private StateEffects() {}

    //region thought and refining [念头与精炼]
    public static void grantThought(@NotNull CastContext context, @NotNull PathEffectType<TimedBuff> type,
                                    @NotNull Holder<MobEffect> effect, int amplifier, long durationTicks) {
        ServerPlayer player = context.player();
        EffectStamp stamp = EffectStamp.of(context);
        ResourceLocation source = stamp.source();
        PathEffectService.remove(player, other -> other.type() == type && !other.source().equals(source));
        long endTick = TimedEffects.getLaterEnd(PathEffectService.find(player, type, source),
                player.level().getGameTime() + durationTicks);
        PathEffectService.apply(player, stamp.create(type, endTick, TimedBuff.of(effect, amplifier)));
        TimedEffects.markAmplified(context, type);
    }

    public static void grantDistilling(@NotNull CastContext context, int tier, long durationTicks) {
        ServerPlayer player = context.player();
        PathEffectService.apply(player, EffectStamp.of(context).create(ModPathEffectTypes.LIQUOR_DISTILLING,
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

        BodyData body = BodyService.get(player);
        EffectStamp stamp = findZombieStamp(body.zombieStrain(), Math.max(0, body.zombieTier()));
        if (stamp == null) return;

        long endTick = player.level().getGameTime() + BodyService.getTemporaryZombieTicksLeft(player);
        if (current != null && current.source().equals(stamp.source())) {
            if (current.endTick() != endTick) {
                PathEffectService.update(player, ModPathEffectTypes.ZOMBIE, stamp.source(),
                        effect -> effect.withEndTick(endTick));
            }
            return;
        }
        PathEffectService.apply(player, stamp.create(ModPathEffectTypes.ZOMBIE, endTick, Unit.INSTANCE));
    }

    private static @Nullable EffectStamp findZombieStamp(String strain, int tier) {
        if (!strain.equals(BodyData.NO_ZOMBIE_STRAIN)) {
            EffectStamp stamp = EffectStamp.find(GuType.TEMPORARY_ZOMBIE, strain);
            if (stamp != null) return stamp;
        }
        Item first = GuRows.findRow(GuType.TEMPORARY_ZOMBIE, row -> isOfTier(row, tier));
        return first == null ? null : EffectStamp.of(first);
    }

    private static boolean isOfTier(GuRow row, int tier) {
        EffectNumbers numbers = row.getForm().getNumbers(row.getRank());
        return numbers.has(ZOMBIE_TIER) && (int) numbers.get(ZOMBIE_TIER) == tier;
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
        EffectStamp stamp = EffectStamp.find(GuType.STONE_APERTURE, rank);
        if (stamp == null || current != null && current.source().equals(stamp.source())) return;

        PathEffectService.apply(player, stamp.create(ModPathEffectTypes.STONE_APERTURE, PathEffect.PERMANENT,
                Unit.INSTANCE));
    }
    //endregion

    public static void sync(@NotNull ServerPlayer player) {
        syncZombie(player);
        syncStone(player);
    }

    @SubscribeEvent
    public static void onEnded(PathEffectEndedEvent event) {
        Reason reason = event.getReason();
        if (event.getEffect().type() != ModPathEffectTypes.ZOMBIE || reason != Reason.REMOVED) return;

        ServerPlayer player = event.getPlayer();
        BodyService.removePhysique(player, Physique.ZOMBIE);
        BodyService.removePhysique(player, Physique.TEMPORARY_ZOMBIE);
    }
}
