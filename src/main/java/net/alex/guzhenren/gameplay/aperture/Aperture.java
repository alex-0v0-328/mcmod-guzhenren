package net.alex.guzhenren.gameplay.aperture;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.Collections;
import java.util.EnumMap;
import java.util.Map;
import java.util.Optional;
import net.alex.guzhenren.core.ModByteBufs;
import net.alex.guzhenren.gameplay.path.GuPath;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.util.Mth;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/**
 * 单个空窍的不可变数据记录，嵌于 {@link ApertureData}，决定真元容量并承载修为与状态。
 * <ul>
 *   <li>⚠ {@code baseEssence} 为正时夹取到 {@code [MIN_BASE, MAX_BASE]}（20 至 100）；{@code 0} 专属于
 *       {@link #NONE}，{@code 1} 至 {@code 19} 是无意义的空洞区间而非合法取值。</li>
 *   <li>⚠ 两个 {@link GuPath} 是仅有的可空字段（网络用 {@code writeNullableEnum}），{@link #encode} 与
 *       {@link #decode} 为手写实现；兼修流派与主修相同时在紧凑构造器中自动清空。</li>
 *   <li>⚠ {@code second} 标记该空窍由第二空窍蛊[Second Aperture Gu]开启（而非希望蛊[Hope Gu]）：列表下标仅反映当前
 *       排位，此标记才是区分第一、第二空窍的身份依据。</li>
 *   <li>⚠ {@code rank}、{@code stage}、{@code nourishProgress} 是玩家所在域（{@code site}）的修为；其余各域在当地修到
 *       的修为存于 {@code elsewhere}（不含 {@code site}）。{@link #moveTo} 是换域的唯一入口：新域取「当地记录」与「全域
 *       最高修为降一转」（{@link Cultivation#lowered}）中较高者，两池真元按上限比例缩放。</li>
 *   <li>⚠ 区域气息[Regional Aura] {@code aura} 恒指向修为最高的一域：紧凑构造器在别域修为超过它时改写，打平不改；
 *       {@link #isSuppressed} 即当前修为低于全域最高。紧凑构造器另把当前修为托在保底之上（掉阶不会低于保底）。</li>
 *   <li>⚠ 同时改转数与小境界一律用 {@link #withRealm} 一次写入：{@code withRank} 接 {@code withStage} 会经过一个更
 *       高的中间修为，打平时误把气息改到所在域。</li>
 *   <li>十三参构造器把气息与所在域记为中州、无他域记录；{@link #bornIn} 给新开的空窍盖上出生域。</li>
 * </ul>
 */

public record Aperture(
        Rank rank,
        Stage stage,
        int baseEssence,
        long currentEssence,
        @Nullable GuPath primaryPath,
        @Nullable GuPath secondaryPath,
        long distilledEssence,
        int pressure,
        long pressureDeadlineTick,
        int nourishProgress,
        boolean petrified,
        boolean distilling,
        boolean second,
        Region aura,
        Region site,
        Map<Region, Cultivation> elsewhere
) {

    public static final int MIN_BASE = 20;
    public static final int MAX_BASE = 100;
    public static final int MAX_PRESSURE = 100;
    public static final int PRESSURE_COUNTDOWN_START = MAX_PRESSURE - 1;
    public static final int SECOND_BASE = 80;
    public static final Aperture NONE = new Aperture(
            Rank.NONE, Stage.NONE, 0, 0L, null, null, 0L, 0, 0L, 0, false, false, false);
    public static final Codec<Aperture> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            Rank.CODEC.optionalFieldOf("rank", Rank.NONE).forGetter(Aperture::rank),
            Stage.CODEC.optionalFieldOf("stage", Stage.NONE).forGetter(Aperture::stage),
            Codec.INT.optionalFieldOf("base_essence", 0).forGetter(Aperture::baseEssence),
            Codec.LONG.optionalFieldOf("current_essence", 0L).forGetter(Aperture::currentEssence),
            GuPath.CODEC.optionalFieldOf("primary_path")
                    .forGetter(aperture -> Optional.ofNullable(aperture.primaryPath())),
            GuPath.CODEC.optionalFieldOf("secondary_path")
                    .forGetter(aperture -> Optional.ofNullable(aperture.secondaryPath())),
            Codec.LONG.optionalFieldOf("distilled_essence", 0L).forGetter(Aperture::distilledEssence),
            Codec.INT.optionalFieldOf("pressure", 0).forGetter(Aperture::pressure),
            Codec.LONG.optionalFieldOf("pressure_deadline_tick", 0L).forGetter(Aperture::pressureDeadlineTick),
            Codec.INT.optionalFieldOf("nourish_progress", 0).forGetter(Aperture::nourishProgress),
            Codec.BOOL.optionalFieldOf("petrified", false).forGetter(Aperture::petrified),
            Codec.BOOL.optionalFieldOf("distilling", false).forGetter(Aperture::distilling),
            Codec.BOOL.optionalFieldOf("second", false).forGetter(Aperture::second),
            Region.CODEC.optionalFieldOf("aura", Region.CENTRAL_CONTINENT).forGetter(Aperture::aura),
            Region.CODEC.optionalFieldOf("site", Region.CENTRAL_CONTINENT).forGetter(Aperture::site),
            Codec.unboundedMap(Region.CODEC, Cultivation.CODEC).optionalFieldOf("elsewhere", Map.of())
                    .forGetter(Aperture::elsewhere)
    ).apply(instance, (rank, stage, base, essence, primary, secondary, distilled, pressure, deadline,
                       nourishProgress, petrified, distilling, second, aura, site, elsewhere) ->
            new Aperture(rank, stage, base, essence, primary.orElse(null), secondary.orElse(null), distilled,
                    pressure, deadline, nourishProgress, petrified, distilling, second, aura, site, elsewhere)));
    public static @NotNull Aperture decode(@NotNull FriendlyByteBuf buf) {
        return new Aperture(
                ModByteBufs.readEnum(buf, Rank.class),
                ModByteBufs.readEnum(buf, Stage.class),
                buf.readVarInt(),
                buf.readVarLong(),
                ModByteBufs.readNullableEnum(buf, GuPath.class),
                ModByteBufs.readNullableEnum(buf, GuPath.class),
                buf.readVarLong(),
                buf.readVarInt(),
                buf.readVarLong(),
                buf.readVarInt(),
                buf.readBoolean(),
                buf.readBoolean(),
                buf.readBoolean(),
                ModByteBufs.readEnum(buf, Region.class),
                ModByteBufs.readEnum(buf, Region.class),
                ModByteBufs.readEnumMap(buf, Region.class, Cultivation::decode));
    }

    public static void encode(@NotNull FriendlyByteBuf buf, @NotNull Aperture value) {
        ModByteBufs.writeEnum(buf, value.rank());
        ModByteBufs.writeEnum(buf, value.stage());
        buf.writeVarInt(value.baseEssence());
        buf.writeVarLong(value.currentEssence());
        ModByteBufs.writeNullableEnum(buf, value.primaryPath());
        ModByteBufs.writeNullableEnum(buf, value.secondaryPath());
        buf.writeVarLong(value.distilledEssence());
        buf.writeVarInt(value.pressure());
        buf.writeVarLong(value.pressureDeadlineTick());
        buf.writeVarInt(value.nourishProgress());
        buf.writeBoolean(value.petrified());
        buf.writeBoolean(value.distilling());
        buf.writeBoolean(value.second());
        ModByteBufs.writeEnum(buf, value.aura());
        ModByteBufs.writeEnum(buf, value.site());
        ModByteBufs.writeEnumMap(buf, value.elsewhere(), Cultivation::encode);
    }

    public Aperture {
        elsewhere = copyWithout(elsewhere, site);
        Cultivation floor = peakOf(elsewhere);
        if (floor != null && new Cultivation(rank, stage, 0).compareTo(floor.lowered()) < 0) {
            rank = floor.lowered().rank();
            stage = floor.lowered().stage();
        }
        baseEssence = baseEssence <= 0 ? 0 : Mth.clamp(baseEssence, MIN_BASE, MAX_BASE);
        currentEssence = Math.clamp(currentEssence, 0L, computeMaxEssence(rank, stage, baseEssence));
        distilledEssence = Math.clamp(distilledEssence, 0L, computeMaxEssence(rank, stage, baseEssence));
        pressure = Mth.clamp(pressure, 0, MAX_PRESSURE);
        pressureDeadlineTick = pressure == PRESSURE_COUNTDOWN_START ? Math.max(0L, pressureDeadlineTick) : 0L;
        nourishProgress = Mth.clamp(nourishProgress, 0, ApertureNourishData.FULL);
        if (secondaryPath != null && secondaryPath == primaryPath) secondaryPath = null;
        aura = resolveAura(aura, site, new Cultivation(rank, stage, nourishProgress), elsewhere);
    }

    public Aperture(Rank rank, Stage stage, int baseEssence, long currentEssence, @Nullable GuPath primaryPath,
                    @Nullable GuPath secondaryPath, long distilledEssence, int pressure, long pressureDeadlineTick,
                    int nourishProgress, boolean petrified, boolean distilling, boolean second) {
        this(rank, stage, baseEssence, currentEssence, primaryPath, secondaryPath, distilledEssence, pressure,
                pressureDeadlineTick, nourishProgress, petrified, distilling, second, Region.CENTRAL_CONTINENT,
                Region.CENTRAL_CONTINENT, Map.of());
    }

    //region regional aura [区域气息]
    private static Map<Region, Cultivation> copyWithout(Map<Region, Cultivation> source, Region site) {
        EnumMap<Region, Cultivation> copy = new EnumMap<>(Region.class);
        copy.putAll(source);
        copy.remove(site);
        return Collections.unmodifiableMap(copy);
    }

    private static @Nullable Cultivation peakOf(Map<Region, Cultivation> elsewhere) {
        Cultivation peak = null;
        for (Cultivation other : elsewhere.values()) if (peak == null || other.compareTo(peak) > 0) peak = other;
        return peak;
    }

    private static Region resolveAura(Region aura, Region site, Cultivation here, Map<Region, Cultivation> elsewhere) {
        Cultivation peak = here;
        Region holder = site;
        for (Map.Entry<Region, Cultivation> entry : elsewhere.entrySet()) {
            if (entry.getValue().compareTo(peak) > 0) {
                peak = entry.getValue();
                holder = entry.getKey();
            }
        }
        Cultivation kept = aura == site ? here : elsewhere.get(aura);
        return kept != null && kept.compareTo(peak) == 0 ? aura : holder;
    }

    public Cultivation getCultivation() { return new Cultivation(rank, stage, nourishProgress); }

    public Cultivation getPeak() {
        Cultivation peak = getCultivation();
        for (Cultivation other : elsewhere.values()) if (other.compareTo(peak) > 0) peak = other;
        return peak;
    }

    public boolean isSuppressed() { return getCultivation().compareTo(getPeak()) < 0; }

    public Aperture bornIn(Region region) {
        return new Aperture(rank, stage, baseEssence, currentEssence, primaryPath, secondaryPath, distilledEssence,
                pressure, pressureDeadlineTick, nourishProgress, petrified, distilling, second, region, region,
                Map.of());
    }

    public Aperture moveTo(Region to) {
        if (to == site) return this;

        Map<Region, Cultivation> ledger = new EnumMap<>(Region.class);
        ledger.putAll(elsewhere);
        ledger.put(site, getCultivation());
        Cultivation floor = getPeak().lowered();
        Cultivation kept = ledger.remove(to);
        Cultivation next = kept != null && kept.compareTo(floor) >= 0 ? kept : floor;
        long before = getMaxEssence();
        long after = computeMaxEssence(next.rank(), next.stage(), baseEssence);
        return new Aperture(next.rank(), next.stage(), baseEssence, rescale(currentEssence, before, after),
                primaryPath, secondaryPath, rescale(distilledEssence, before, after), pressure,
                pressureDeadlineTick, next.nourishProgress(), petrified, distilling, second, aura, to, ledger);
    }

    private static long rescale(long value, long before, long after) {
        return before <= 0L ? 0L : value * after / before;
    }
    //endregion

    public static Aperture createOpened() { return createOpenedAt(Talent.randomPercent(Talent.randomTalent())); }

    public static Aperture createOpenedAt(int baseEssence) {
        long max = computeMaxEssence(Rank.ONE, Stage.INITIAL, baseEssence);
        return new Aperture(Rank.ONE, Stage.INITIAL, baseEssence, max, null, null, 0L, 0, 0L, 0, false, false, false);
    }

    public static Aperture createSecond(Rank rank) {
        long max = computeMaxEssence(rank, Stage.INITIAL, SECOND_BASE);
        return new Aperture(rank, Stage.INITIAL, SECOND_BASE, max, null, null, 0L, 0, 0L, 0, false, false, true);
    }

    public static long computeMaxEssence(Rank rank, Stage stage, int base) {
        return Math.max(0L, (long) base * stage.getEssenceMultiplier() * rank.getRankBase());
    }

    public long getMaxEssence() { return computeMaxEssence(rank, stage, baseEssence); }

    public Talent getTalent() { return Talent.fromPercent(baseEssence); }

    public Aperture withFullEssence() { return withCurrentEssence(getMaxEssence()); }

    public Aperture withRank(Rank value) {
        return new Aperture(value, stage, baseEssence, currentEssence, primaryPath, secondaryPath, distilledEssence,
                pressure, pressureDeadlineTick, nourishProgress, petrified, distilling, second, aura, site, elsewhere);
    }

    public Aperture withRealm(Rank rankValue, Stage stageValue) {
        return new Aperture(rankValue, stageValue, baseEssence, currentEssence, primaryPath, secondaryPath,
                distilledEssence, pressure, pressureDeadlineTick, nourishProgress, petrified, distilling, second, aura,
                site, elsewhere);
    }

    public Aperture withStage(Stage value) {
        return new Aperture(rank, value, baseEssence, currentEssence, primaryPath, secondaryPath, distilledEssence,
                pressure, pressureDeadlineTick, nourishProgress, petrified, distilling, second, aura, site, elsewhere);
    }

    public Aperture withBaseEssence(int value) {
        return new Aperture(rank, stage, value, currentEssence, primaryPath, secondaryPath, distilledEssence,
                pressure, pressureDeadlineTick, nourishProgress, petrified, distilling, second, aura, site, elsewhere);
    }

    public Aperture withCurrentEssence(long value) {
        return new Aperture(rank, stage, baseEssence, value, primaryPath, secondaryPath, distilledEssence,
                pressure, pressureDeadlineTick, nourishProgress, petrified, distilling, second, aura, site, elsewhere);
    }

    public Aperture withPrimaryPath(@Nullable GuPath value) {
        return new Aperture(rank, stage, baseEssence, currentEssence, value, secondaryPath, distilledEssence,
                pressure, pressureDeadlineTick, nourishProgress, petrified, distilling, second, aura, site, elsewhere);
    }

    public Aperture withSecondaryPath(@Nullable GuPath value) {
        return new Aperture(rank, stage, baseEssence, currentEssence, primaryPath, value, distilledEssence,
                pressure, pressureDeadlineTick, nourishProgress, petrified, distilling, second, aura, site, elsewhere);
    }

    public Aperture withDistilledEssence(long value) {
        return new Aperture(rank, stage, baseEssence, currentEssence, primaryPath, secondaryPath, value,
                pressure, pressureDeadlineTick, nourishProgress, petrified, distilling, second, aura, site, elsewhere);
    }

    public Aperture withPressure(int value) {
        return new Aperture(rank, stage, baseEssence, currentEssence, primaryPath, secondaryPath, distilledEssence,
                value, 0L, nourishProgress, petrified, distilling, second, aura, site, elsewhere);
    }

    public Aperture withPressureAndDeadline(int value, long deadline) {
        return new Aperture(rank, stage, baseEssence, currentEssence, primaryPath, secondaryPath, distilledEssence,
                value, deadline, nourishProgress, petrified, distilling, second, aura, site, elsewhere);
    }

    public Aperture withNourishProgress(int value) {
        return new Aperture(rank, stage, baseEssence, currentEssence, primaryPath, secondaryPath, distilledEssence,
                pressure, pressureDeadlineTick, value, petrified, distilling, second, aura, site, elsewhere);
    }

    public Aperture withPetrified(boolean value) {
        return new Aperture(rank, stage, baseEssence, currentEssence, primaryPath, secondaryPath, distilledEssence,
                pressure, pressureDeadlineTick, nourishProgress, value, distilling, second, aura, site, elsewhere);
    }

    public Aperture withDistilling(boolean value) {
        return new Aperture(rank, stage, baseEssence, currentEssence, primaryPath, secondaryPath, distilledEssence,
                pressure, pressureDeadlineTick, nourishProgress, petrified, value, second, aura, site, elsewhere);
    }

    public Aperture withSecond(boolean value) {
        return new Aperture(rank, stage, baseEssence, currentEssence, primaryPath, secondaryPath, distilledEssence,
                pressure, pressureDeadlineTick, nourishProgress, petrified, distilling, value, aura, site, elsewhere);
    }
}
