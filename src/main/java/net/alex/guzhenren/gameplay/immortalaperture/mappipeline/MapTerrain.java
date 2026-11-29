package net.alex.guzhenren.gameplay.immortalaperture.mappipeline;

import java.util.List;
import java.util.Map;
import net.alex.guzhenren.registry.block.ModBlockTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/**
 * 福地地图[Land Map]的地貌号：地图片每列表面方块归到一类，客户端按类上色；序号即线上字节，只许在末尾追加。
 * <ul>
 *   <li>{@link #UNKNOWN} 只作客户端缺省值（迷雾），服务端从不发；{@link #VOID} 是已割弃或疆域外的整片；
 *       {@link #CROP_GROWING}、{@link #CROP_MATURE}、{@link #FLOWER}、{@link #GUTS_STONE} 也不再发，只为保住后面各类的
 *       序号。</li>
 *   <li>{@link #of} 只认白名单方块标签 {@code guzhenren:map/<类>}（{@link Whitelist#TAGS}，Alex 定），不在任何一个里的返回
 *       {@code null}（地图不画它）；建筑标签画作 {@link #OTHER}。水与岩浆不走标签，由 {@link MapScanner} 看流体判。
 *       各标签收录见 Wiki《福地洞天#地图》。</li>
 *   <li>⚠ 各标签应互不相交；同一方块进了两个时取 {@link Whitelist#TAGS} 里靠前的。</li>
 * </ul>
 */

public enum MapTerrain {
    UNKNOWN, VOID, GRASS, FOLIAGE, WATER, SAND, STONE, SNOW, ICE, DIRT, GRAVEL, MUD,
    FARMLAND, CROP_GROWING, CROP_MATURE, FENCE, WOOD, PATH, FLOWER, LAVA, SOULSUNDER_STONE, GUTS_STONE, OTHER;

    private static final MapTerrain[] VALUES = values();

    public static @NotNull MapTerrain byId(int id) { return id >= 0 && id < VALUES.length ? VALUES[id] : UNKNOWN; }

    public byte id() { return (byte) ordinal(); }

    //region Classify [归类]
    public static @Nullable MapTerrain of(@NotNull BlockState state) {
        for (Map.Entry<TagKey<Block>, MapTerrain> entry : Whitelist.TAGS) {
            if (state.is(entry.getKey())) return entry.getValue();
        }
        return null;
    }
    //endregion

    /** 白名单标签表，单放一个类：只在服务端归类时才加载，纯渲染测试碰 {@link MapTerrain} 不牵出注册表。 */
    static final class Whitelist {

        static final List<Map.Entry<TagKey<Block>, MapTerrain>> TAGS = List.of(
                Map.entry(ModBlockTags.MAP_SOULSUNDER_STONE, SOULSUNDER_STONE),
                Map.entry(ModBlockTags.MAP_FARMLAND, FARMLAND), Map.entry(ModBlockTags.MAP_FENCE, FENCE),
                Map.entry(ModBlockTags.MAP_FOLIAGE, FOLIAGE), Map.entry(ModBlockTags.MAP_WOOD, WOOD),
                Map.entry(ModBlockTags.MAP_PATH, PATH), Map.entry(ModBlockTags.MAP_ICE, ICE),
                Map.entry(ModBlockTags.MAP_SNOW, SNOW), Map.entry(ModBlockTags.MAP_SAND, SAND),
                Map.entry(ModBlockTags.MAP_GRAVEL, GRAVEL), Map.entry(ModBlockTags.MAP_MUD, MUD),
                Map.entry(ModBlockTags.MAP_GRASS, GRASS), Map.entry(ModBlockTags.MAP_DIRT, DIRT),
                Map.entry(ModBlockTags.MAP_STONE, STONE), Map.entry(ModBlockTags.MAP_BUILDING, OTHER));

        private Whitelist() {}
    }
}
