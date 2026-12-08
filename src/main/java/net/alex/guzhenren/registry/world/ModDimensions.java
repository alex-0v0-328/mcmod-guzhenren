package net.alex.guzhenren.registry.world;

import java.util.Locale;
import java.util.Map;
import java.util.stream.Stream;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/**
 * 本模组跨维度旅行所使用的锚定维度 {@link ResourceKey} 与落点白名单定义。
 * <ul>
 *   <li>维度的实际类型、群系、{@code LevelStem}、天空渲染与显示名 {@code dimension.<namespace>.<path>} 归配套模组
 *       Gu World（{@code guworld}）；未安装时维度不存在，{@code /guworld enter …} 因
 *       {@link net.alex.guzhenren.gameplay.dimension.DimensionTravelService#enter} 找不到目标维度而拒绝传送。</li>
 *   <li>⚠ 本模组不能反向依赖 Gu World 的类，{@link #TREASURE_YELLOW_HEAVEN} 等维度键直接手写 {@code guworld} 命名空
 *       间：Gu World 侧修改任意维度 ID 时本类必须同步修改，否则维度传送将失效。</li>
 *   <li>{@link #ANCHORED_DIMENSIONS} 作为安全白名单，后续新增福地与洞天统一在此登记；{@link AnchoredDimension} 为
 *       {@code /guworld enter <分组> <dimension>} 的合法目标（经 {@code /guworld exit} 沿记录点返回），分组子命令名取
 *       {@link Group#literal}，按 {@code rank} 分组：凡间记 0 归四域 {@link Group#REGION}，六、七转归福地
 *       {@link Group#BLISSFUL_LAND}，八转起归洞天 {@link Group#GROTTO_HEAVEN}（宝黄天）；{@code timeRate} 为相对主世界的时间流速倍率，只让福地
 *       维度每服务端刻多跑几遍（{@code BlissfulLand#timeSpeed}），不进玩家的时间换算。</li>
 *   <li>{@link Arrival#FLIGHT} 降落在固定坐标并授予区域飞行权限，{@link Arrival#SURFACE} 则忽略坐标 y 值、降落在该柱面
 *       最高的阻挡移动或含流体方块顶面且不授予飞行；{@link Arrival#REALM} 同 {@code SURFACE}，但 {@code spawn} 是相对本
 *       维度天地秘境山心的水平偏移（山心随世界种子挑址，见 {@code SecretRealms}），该列顶是流体时改落最近的干地。</li>
 *   <li>{@link #allowsSelfExit} 标记可免权限自退的维度。</li>
 * </ul>
 */

public final class ModDimensions {

    private ModDimensions() {}

    public static final ResourceKey<Level> TREASURE_YELLOW_HEAVEN = createGuWorldLevel("treasure_yellow_heaven");
    public static final Vec3 TREASURE_YELLOW_HEAVEN_SPAWN = new Vec3(0.5, 64.0, 0.5);
    public static final ResourceKey<Level> SOUTHERN_BORDER = createGuWorldLevel("southern_border");
    public static final ResourceKey<Level> WESTERN_DESERT = createGuWorldLevel("western_desert");
    public static final ResourceKey<Level> EASTERN_SEA = createGuWorldLevel("eastern_sea");
    public static final ResourceKey<Level> NORTHERN_PLAINS = createGuWorldLevel("northern_plains");
    public static final ResourceKey<Level> BLISSFUL_LAND_FOX_IMMORTAL =
            createGuWorldLevel("blissful_land_fox_immortal");
    public static final Vec3 BLISSFUL_LAND_FOX_IMMORTAL_SPAWN = new Vec3(0.5, 0.0, 160.5);
    private static final Vec3 REGION_ORIGIN = new Vec3(0.5, 0.0, 0.5);
    private static final int GROTTO_HEAVEN_RANK = 8;

    public enum Arrival { FLIGHT, SURFACE, REALM }

    public enum Group {
        REGION, BLISSFUL_LAND, GROTTO_HEAVEN;

        public String literal() { return name().toLowerCase(Locale.ROOT); }
    }

    public record AnchoredDimension(ResourceKey<Level> level, Vec3 spawn, Arrival arrival, int rank, double timeRate) {

        public Group group() {
            if (rank >= GROTTO_HEAVEN_RANK) return Group.GROTTO_HEAVEN;
            return rank > 0 ? Group.BLISSFUL_LAND : Group.REGION;
        }
    }

    public static final Map<ResourceKey<Level>, AnchoredDimension> ANCHORED_DIMENSIONS = Map.of(
            TREASURE_YELLOW_HEAVEN,
            new AnchoredDimension(TREASURE_YELLOW_HEAVEN, TREASURE_YELLOW_HEAVEN_SPAWN, Arrival.FLIGHT, 8, 1.0),
            SOUTHERN_BORDER, new AnchoredDimension(SOUTHERN_BORDER, REGION_ORIGIN, Arrival.SURFACE, 0, 1.0),
            WESTERN_DESERT, new AnchoredDimension(WESTERN_DESERT, REGION_ORIGIN, Arrival.SURFACE, 0, 1.0),
            EASTERN_SEA, new AnchoredDimension(EASTERN_SEA, REGION_ORIGIN, Arrival.SURFACE, 0, 1.0),
            NORTHERN_PLAINS, new AnchoredDimension(NORTHERN_PLAINS, REGION_ORIGIN, Arrival.SURFACE, 0, 1.0),
            BLISSFUL_LAND_FOX_IMMORTAL, new AnchoredDimension(BLISSFUL_LAND_FOX_IMMORTAL,
                    BLISSFUL_LAND_FOX_IMMORTAL_SPAWN, Arrival.REALM, 6, 5.0));

    private static ResourceKey<Level> createGuWorldLevel(String path) {
        return ResourceKey.create(Registries.DIMENSION, ResourceLocation.fromNamespaceAndPath("guworld", path));
    }

    public static Stream<AnchoredDimension> anchored(Group group) {
        return ANCHORED_DIMENSIONS.values().stream().filter(dimension -> dimension.group() == group);
    }

    /** {@code level} 登记在 {@code group} 里时给它的条目，否则 null（未登记或属另一组）。 */
    public static @Nullable AnchoredDimension anchored(Group group, ResourceKey<Level> level) {
        AnchoredDimension dimension = ANCHORED_DIMENSIONS.get(level);
        return dimension != null && dimension.group() == group ? dimension : null;
    }

    public static double getTimeRate(ResourceKey<Level> level) {
        AnchoredDimension dimension = ANCHORED_DIMENSIONS.get(level);
        return dimension == null ? 1.0 : dimension.timeRate();
    }

    public static boolean allowsSelfExit(ResourceKey<Level> level) {
        return level == TREASURE_YELLOW_HEAVEN || level == BLISSFUL_LAND_FOX_IMMORTAL;
    }

    public static boolean isFlightGranted(ResourceKey<Level> level) {
        AnchoredDimension dimension = ANCHORED_DIMENSIONS.get(level);
        return dimension != null && dimension.arrival() == Arrival.FLIGHT;
    }
}
