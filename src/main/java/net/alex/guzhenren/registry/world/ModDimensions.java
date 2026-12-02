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
 *   <li>维度的实际类型、群系、{@code LevelStem} 与天空渲染归属配套模组 Gu World（{@code guworld}）；因本模组不能反向依
 *       赖 Gu World 的类，此处仅按 ID 字符串约定声明维度键；未安装 Gu World 时维度不存在，{@code /guworld enter …} 会因
 *       {@link net.alex.guzhenren.gameplay.dimension.DimensionTravelService#enter} 找不到目标维度而拒绝传送，显示名
 *       {@code dimension.<namespace>.<path>} 亦由 Gu World 提供。</li>
 *   <li>⚠ {@link #TREASURE_YELLOW_HEAVEN} 与四地区维度键直接手写 {@code guworld} 命名空间（无法直接引用其常量）：若 Gu
 *       World 侧修改任意维度 ID，本类必须同步修改，否则维度传送将失效。</li>
 *   <li>{@link AnchoredDimension} 描述 {@code /guworld enter <分组> <dimension>} 的合法目标（进入后应通过 {@code /guworld exit} 沿记录点返
 *       回）：{@code spawn} 为固定目标坐标，{@code rank} 标明转数（6–7 为福地、8–9 为洞天，凡间记 0），
 *       {@code timeRate} 为相对主世界的时间流速倍率（{@link #getTimeRate} 给未登记的维度回 1.0）：只让福地维度每服务端
 *       刻多跑几遍（{@code BlissfulLand#timeSpeed}），不进玩家的时间换算；狐仙福地 5.0（原著五倍，Alex 定），其余 1.0。</li>
 *   <li>{@link Group} 按 {@code rank} 分组（Alex 定）：凡间（0）是 {@link Group#REGION}，有转数的福地与洞天（狐仙福地、
 *       宝黄天）是 {@link Group#BLISSFUL_LAND}；{@code enter} 的子命令名取 {@link Group#literal}，新登记的维度按转数自动
 *       归组。</li>
 *   <li>{@link #allowsSelfExit}：站在宝黄天或狐仙福地里的玩家可以不要权限，对自己用不带参数的 {@code /guworld exit} 离
 *       开（宝黄天的守卫不给别的出路；福地没有门户，Alex 定与宝黄天一致）；四域仍要权限 2。</li>
 *   <li>{@link Arrival#FLIGHT} 降落在固定坐标并授予区域飞行权限，{@link Arrival#SURFACE} 则忽略坐标 y 值、降落在该柱面
 *       最高的阻挡移动或含流体方块顶面且不授予飞行；{@link Arrival#REALM} 同 {@code SURFACE}，但 {@code spawn} 是相对本
 *       维度天地秘境山心的水平偏移（山心随世界种子挑址，见 {@code SecretRealms}），该列顶是流体时改落
 *       {@code 16} 格内最近的干地。</li>
 *   <li>{@link #ANCHORED_DIMENSIONS} 作为安全白名单：宝黄天[Treasure Yellow Heaven]为以飞行进入的八转洞天，凡间四地区
 *       （南疆、西漠、东海、北原）则步行进入并落于原点上方地表（东海若原点无岛则落于海面）；六转狐仙福地[Fox Immortal
 *       Blissful Land]步行进入，落在荡魂山山心正南 160 格的地表；后续新增福地与洞天统一在此登
 *       记。</li>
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

    public enum Arrival { FLIGHT, SURFACE, REALM }

    public enum Group {
        REGION, BLISSFUL_LAND;

        public String literal() { return name().toLowerCase(Locale.ROOT); }
    }

    public record AnchoredDimension(ResourceKey<Level> level, Vec3 spawn, Arrival arrival, int rank, double timeRate) {

        public Group group() { return rank > 0 ? Group.BLISSFUL_LAND : Group.REGION; }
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
