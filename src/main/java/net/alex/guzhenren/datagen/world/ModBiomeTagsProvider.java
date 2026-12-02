package net.alex.guzhenren.datagen.world;

import java.util.List;
import java.util.concurrent.CompletableFuture;
import net.alex.guzhenren.Guzhenren;
import net.alex.guzhenren.registry.world.ModBiomeTags;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.Registries;
import net.minecraft.data.PackOutput;
import net.minecraft.data.tags.TagsProvider;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.Biomes;
import net.neoforged.neoforge.common.data.ExistingFileHelper;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/**
 * 野生蛊与本模组野兽自然刷怪群系标签的数据生成器。
 * <ul>
 *   <li>三类野生蛊刷怪标签（{@link ModBiomeTags#HOPE_GU_SPAWNS}、{@link ModBiomeTags#BOAR_GU_SPAWNS}、
 *       {@link ModBiomeTags#RHINOCEROS_BEETLE_GU_SPAWNS}）共用包含 39 个主世界陆地群系的 {@link #LAND_SPAWN_BIOMES}（配
 *       套模组 Gu World 为元泉[Spirit Spring]维护了同一份主世界陆地群系表），并可选引用 Gu World 的陆地群系标签
 *       {@code #guworld:land}（{@link #GU_WORLD_LAND}，中州、四域与狐仙福地能生成的全部陆地群系，由 Gu World 按各域名单
 *       生成），未安装 Gu World 时也能正常加载数据包。</li>
 *   <li>野兽刷怪标签按栖息地划分且仅包含原版主世界群系（四域不额外生成模组野兽）：野猪分布于 5 个温带森林，熊分布于全部
 *       12 个森林与针叶林、丛林，虎分布于 3 个丛林，象分布于热带草原与丛林，陆龟分布于草地表的干燥群系，牛类则对齐原版
 *       牛所在的 21 个群系。</li>
 *   <li>⚠ 严禁将陆地刷怪群系表简化替换为包含海洋与河流的 {@code #minecraft:is_overworld}。</li>
 *   <li>⚠ 跨仓只靠标签 ID {@code guworld:land}；改这个 ID 两仓齐改，Gu World 改名单不必动这里。</li>
 * </ul>
 */

public class ModBiomeTagsProvider extends TagsProvider<Biome> {

    private static final List<ResourceKey<Biome>> WILD_BOAR_BIOMES = List.of(
            Biomes.FOREST,
            Biomes.FLOWER_FOREST,
            Biomes.BIRCH_FOREST,
            Biomes.OLD_GROWTH_BIRCH_FOREST,
            Biomes.DARK_FOREST);
    private static final List<ResourceKey<Biome>> BEAR_BIOMES = List.of(
            Biomes.FOREST,
            Biomes.FLOWER_FOREST,
            Biomes.BIRCH_FOREST,
            Biomes.OLD_GROWTH_BIRCH_FOREST,
            Biomes.DARK_FOREST,
            Biomes.TAIGA,
            Biomes.SNOWY_TAIGA,
            Biomes.OLD_GROWTH_PINE_TAIGA,
            Biomes.OLD_GROWTH_SPRUCE_TAIGA,
            Biomes.JUNGLE,
            Biomes.SPARSE_JUNGLE,
            Biomes.BAMBOO_JUNGLE);
    private static final List<ResourceKey<Biome>> TIGER_BIOMES = List.of(
            Biomes.JUNGLE,
            Biomes.SPARSE_JUNGLE,
            Biomes.BAMBOO_JUNGLE);
    private static final List<ResourceKey<Biome>> TORTOISE_BIOMES = List.of(
            Biomes.SAVANNA,
            Biomes.SAVANNA_PLATEAU,
            Biomes.WINDSWEPT_SAVANNA,
            Biomes.SPARSE_JUNGLE);
    private static final List<ResourceKey<Biome>> CATTLE_BIOMES = List.of(
            Biomes.PLAINS,
            Biomes.SUNFLOWER_PLAINS,
            Biomes.FOREST,
            Biomes.FLOWER_FOREST,
            Biomes.BIRCH_FOREST,
            Biomes.OLD_GROWTH_BIRCH_FOREST,
            Biomes.DARK_FOREST,
            Biomes.TAIGA,
            Biomes.SNOWY_TAIGA,
            Biomes.OLD_GROWTH_PINE_TAIGA,
            Biomes.OLD_GROWTH_SPRUCE_TAIGA,
            Biomes.WINDSWEPT_HILLS,
            Biomes.WINDSWEPT_GRAVELLY_HILLS,
            Biomes.WINDSWEPT_FOREST,
            Biomes.WINDSWEPT_SAVANNA,
            Biomes.SAVANNA,
            Biomes.SAVANNA_PLATEAU,
            Biomes.JUNGLE,
            Biomes.SPARSE_JUNGLE,
            Biomes.BAMBOO_JUNGLE,
            Biomes.SWAMP);
    private static final List<ResourceKey<Biome>> ELEPHANT_BIOMES = List.of(
            Biomes.SAVANNA,
            Biomes.SAVANNA_PLATEAU,
            Biomes.WINDSWEPT_SAVANNA,
            Biomes.JUNGLE,
            Biomes.SPARSE_JUNGLE,
            Biomes.BAMBOO_JUNGLE);
    private static final TagKey<Biome> GU_WORLD_LAND = TagKey.create(Registries.BIOME,
            ResourceLocation.fromNamespaceAndPath("guworld", "land"));
    private static final List<ResourceKey<Biome>> LAND_SPAWN_BIOMES = List.of(
            Biomes.PLAINS,
            Biomes.SUNFLOWER_PLAINS,
            Biomes.MEADOW,
            Biomes.CHERRY_GROVE,
            Biomes.FLOWER_FOREST,

            Biomes.FOREST,
            Biomes.BIRCH_FOREST,
            Biomes.DARK_FOREST,
            Biomes.OLD_GROWTH_BIRCH_FOREST,
            Biomes.WINDSWEPT_FOREST,

            Biomes.TAIGA,
            Biomes.SNOWY_TAIGA,
            Biomes.OLD_GROWTH_PINE_TAIGA,
            Biomes.OLD_GROWTH_SPRUCE_TAIGA,
            Biomes.GROVE,

            Biomes.SAVANNA,
            Biomes.SAVANNA_PLATEAU,
            Biomes.WINDSWEPT_SAVANNA,

            Biomes.JUNGLE,
            Biomes.SPARSE_JUNGLE,
            Biomes.BAMBOO_JUNGLE,

            Biomes.DESERT,
            Biomes.BADLANDS,
            Biomes.WOODED_BADLANDS,
            Biomes.ERODED_BADLANDS,

            Biomes.SNOWY_PLAINS,
            Biomes.ICE_SPIKES,
            Biomes.SNOWY_SLOPES,
            Biomes.FROZEN_PEAKS,
            Biomes.JAGGED_PEAKS,
            Biomes.STONY_PEAKS,

            Biomes.WINDSWEPT_HILLS,
            Biomes.WINDSWEPT_GRAVELLY_HILLS,

            Biomes.SWAMP,
            Biomes.MANGROVE_SWAMP,

            Biomes.BEACH,
            Biomes.SNOWY_BEACH,
            Biomes.STONY_SHORE,

            Biomes.MUSHROOM_FIELDS);

    public ModBiomeTagsProvider(PackOutput output, CompletableFuture<HolderLookup.Provider> lookupProvider,
                                @Nullable ExistingFileHelper existingFileHelper) {
        super(output, Registries.BIOME, lookupProvider, Guzhenren.MOD_ID, existingFileHelper);
    }

    @Override
    protected void addTags(HolderLookup.@NotNull Provider provider) {
        for (ResourceKey<Biome> biome : LAND_SPAWN_BIOMES) {
            tag(ModBiomeTags.HOPE_GU_SPAWNS).add(biome);
            tag(ModBiomeTags.BOAR_GU_SPAWNS).add(biome);
            tag(ModBiomeTags.RHINOCEROS_BEETLE_GU_SPAWNS).add(biome);
        }
        for (ResourceKey<Biome> biome : WILD_BOAR_BIOMES) {
            tag(ModBiomeTags.WILD_BOAR_SPAWNS).add(biome);
        }
        for (ResourceKey<Biome> biome : BEAR_BIOMES) {
            tag(ModBiomeTags.BEAR_SPAWNS).add(biome);
        }
        for (ResourceKey<Biome> biome : TIGER_BIOMES) {
            tag(ModBiomeTags.TIGER_SPAWNS).add(biome);
        }
        for (ResourceKey<Biome> biome : TORTOISE_BIOMES) {
            tag(ModBiomeTags.TORTOISE_SPAWNS).add(biome);
        }
        for (ResourceKey<Biome> biome : CATTLE_BIOMES) {
            tag(ModBiomeTags.CATTLE_SPAWNS).add(biome);
        }
        for (ResourceKey<Biome> biome : ELEPHANT_BIOMES) {
            tag(ModBiomeTags.ELEPHANT_SPAWNS).add(biome);
        }
        tag(ModBiomeTags.HOPE_GU_SPAWNS).addOptionalTag(GU_WORLD_LAND);
        tag(ModBiomeTags.BOAR_GU_SPAWNS).addOptionalTag(GU_WORLD_LAND);
        tag(ModBiomeTags.RHINOCEROS_BEETLE_GU_SPAWNS).addOptionalTag(GU_WORLD_LAND);
    }


}
