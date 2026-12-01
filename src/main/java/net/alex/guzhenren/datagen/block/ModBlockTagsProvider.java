package net.alex.guzhenren.datagen.block;

import java.util.concurrent.CompletableFuture;
import net.alex.guzhenren.Guzhenren;
import net.alex.guzhenren.registry.block.ModBlockTags;
import net.alex.guzhenren.registry.block.ModBlocks;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.Registries;
import net.minecraft.data.PackOutput;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.common.Tags;
import net.neoforged.neoforge.common.data.BlockTagsProvider;
import net.neoforged.neoforge.common.data.ExistingFileHelper;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/**
 * 本模组方块标签数据生成器。
 * <ul>
 *   <li>如故蛊[As Before Gu]地形恢复标签（{@link ModBlockTags#AS_BEFORE_TERRAIN}）仅收录天然地基方块（岩石、泥土、沙
 *       子、陶瓦、砂岩等），排除苔藓、冰、雪层与流体；剥离标签（{@link ModBlockTags#AS_BEFORE_STRIPPED}）收录矿石与粗金
 *       属块。</li>
 *   <li>荡魂山石进 {@link BlockTags#SNOW_LAYER_CANNOT_SURVIVE_ON}：冻结地物与降雪都先问雪层能否存活，山上因此不积雪；跟
 *       方块走而非跟生成走，山石被移到别处也不积雪。</li>
 *   <li>知心草作物加入 {@link BlockTags#MAINTAINS_FARMLAND}（防止下方干耕地退化为泥土）与 {@link BlockTags#CROPS}（使蜜
 *       蜂授粉、剑挖掘加速及黑土耕地随机刻加速生效），并加入农夫乐事的沃土排除标签 {@link #UNAFFECTED_BY_RICH_SOIL} 以
 *       禁止沃土对其触发骨粉催熟（未安装农夫乐事时该标签静默闲置）。</li>
 *   <li>黑土耕地加入原版耕地所属的锹挖掘、大型垂滴叶可放置与村民耕地三个标签；钢块加入镐挖掘、石质工具门槛、信标基座及
 *       通用钢块存储标签 {@link #STORAGE_BLOCKS_STEEL}（{@code c:storage_blocks/steel}）。</li>
 *   <li>荡魂山石同基岩加入凋灵免疫、末影龙免疫与地物不可替换三个标签，否则凋灵会啃穿山体、树等地物会覆盖山表；胆石加入
 *       镐挖掘（只加速，不要求工具）。两者都进 {@link ModBlockTags#MORTAL_AS_BEFORE_IMMUNE}：荡魂山只有仙蛊能还原，凡蛊
 *       山如故、江如故跳过它们。</li>
 *   <li>{@link ModBlockTags#NOT_GROUND}：福地找真实地面（开垦、圈地、传送、选址）时，没有碰撞箱的方块本就跳过，这里补上
 *       碰撞箱很小的薄件（地毯、雪层、灯笼、蜡烛、花盆、头颅、锁链、梯子、末地烛、避雷针、中继器、比较器、海泡菜、紫水晶
 *       芽簇、滴水石锥、海龟蛋、胆石），整合包可再扩充；地图画不画不归它管。</li>
 *   <li>{@code ModBlockTags.MAP_*}：福地地图显示白名单，一类一个，尽量引用原版与 {@code c:} 通用标签，他模组方块进了通用
 *       标签就自动显示，农夫乐事沃土按可选条目进泥土（沃土耕地已在村民耕地标签里）；各类收录见 Wiki《福地洞天#地图》
 *       （Alex 定）。</li>
 * </ul>
 */

public class ModBlockTagsProvider extends BlockTagsProvider {

    private static final TagKey<Block> STORAGE_BLOCKS_STEEL =
            TagKey.create(Registries.BLOCK, ResourceLocation.fromNamespaceAndPath("c", "storage_blocks/steel"));
    private static final ResourceLocation RICH_SOIL =
            ResourceLocation.fromNamespaceAndPath("farmersdelight", "rich_soil");
    private static final TagKey<Block> UNAFFECTED_BY_RICH_SOIL = TagKey.create(Registries.BLOCK,
            ResourceLocation.fromNamespaceAndPath("farmersdelight", "unaffected_by_rich_soil"));

    public ModBlockTagsProvider(PackOutput output, CompletableFuture<HolderLookup.Provider> lookupProvider,
                                @Nullable ExistingFileHelper existingFileHelper) {
        super(output, lookupProvider, Guzhenren.MOD_ID, existingFileHelper);
    }

    @Override
    protected void addTags(HolderLookup.@NotNull Provider provider) {
        tag(BlockTags.MINEABLE_WITH_PICKAXE).add(ModBlocks.STEEL_BLOCK.get(), ModBlocks.GUTS_STONE.get());
        tag(BlockTags.WITHER_IMMUNE).add(ModBlocks.SOULSUNDER_STONE.get());
        tag(BlockTags.DRAGON_IMMUNE).add(ModBlocks.SOULSUNDER_STONE.get());
        tag(BlockTags.FEATURES_CANNOT_REPLACE).add(ModBlocks.SOULSUNDER_STONE.get());
        tag(BlockTags.SNOW_LAYER_CANNOT_SURVIVE_ON).add(ModBlocks.SOULSUNDER_STONE.get());
        tag(ModBlockTags.MORTAL_AS_BEFORE_IMMUNE).add(ModBlocks.SOULSUNDER_STONE.get(), ModBlocks.GUTS_STONE.get());
        tag(BlockTags.NEEDS_STONE_TOOL).add(ModBlocks.STEEL_BLOCK.get());
        tag(BlockTags.BEACON_BASE_BLOCKS).add(ModBlocks.STEEL_BLOCK.get());
        tag(STORAGE_BLOCKS_STEEL).add(ModBlocks.STEEL_BLOCK.get());
        tag(Tags.Blocks.STORAGE_BLOCKS).addTag(STORAGE_BLOCKS_STEEL);
        tag(BlockTags.CROPS).add(ModBlocks.INTIMATE_GRASS_CROP.get(), ModBlocks.BLUE_DEGREE_GRASS_CROP.get());
        tag(ModBlockTags.NOT_GROUND, BlockTags.WOOL_CARPETS, BlockTags.CANDLES, BlockTags.CANDLE_CAKES,
                BlockTags.FLOWER_POTS).add(Blocks.MOSS_CARPET, Blocks.SNOW, Blocks.LANTERN, Blocks.SOUL_LANTERN,
                Blocks.CHAIN, Blocks.LADDER, Blocks.END_ROD, Blocks.LIGHTNING_ROD, Blocks.REPEATER, Blocks.COMPARATOR,
                Blocks.SEA_PICKLE, Blocks.SMALL_AMETHYST_BUD, Blocks.MEDIUM_AMETHYST_BUD, Blocks.LARGE_AMETHYST_BUD,
                Blocks.AMETHYST_CLUSTER, Blocks.POINTED_DRIPSTONE, Blocks.TURTLE_EGG, Blocks.SKELETON_SKULL,
                Blocks.SKELETON_WALL_SKULL, Blocks.WITHER_SKELETON_SKULL, Blocks.WITHER_SKELETON_WALL_SKULL,
                Blocks.ZOMBIE_HEAD, Blocks.ZOMBIE_WALL_HEAD, Blocks.PLAYER_HEAD, Blocks.PLAYER_WALL_HEAD,
                Blocks.CREEPER_HEAD, Blocks.CREEPER_WALL_HEAD, Blocks.DRAGON_HEAD, Blocks.DRAGON_WALL_HEAD,
                Blocks.PIGLIN_HEAD, Blocks.PIGLIN_WALL_HEAD, ModBlocks.GUTS_STONE.get());
        addMapTags();
        tag(BlockTags.MAINTAINS_FARMLAND)
                .add(ModBlocks.INTIMATE_GRASS_CROP.get(), ModBlocks.BLUE_DEGREE_GRASS_CROP.get());
        tag(UNAFFECTED_BY_RICH_SOIL).add(ModBlocks.INTIMATE_GRASS_CROP.get(), ModBlocks.BLUE_DEGREE_GRASS_CROP.get());
        tag(BlockTags.MINEABLE_WITH_SHOVEL).add(ModBlocks.BLACK_SOIL_FARMLAND.get());
        tag(BlockTags.BIG_DRIPLEAF_PLACEABLE).add(ModBlocks.BLACK_SOIL_FARMLAND.get());
        tag(Tags.Blocks.VILLAGER_FARMLANDS).add(ModBlocks.BLACK_SOIL_FARMLAND.get());
        tag(ModBlockTags.AS_BEFORE_TERRAIN, BlockTags.BASE_STONE_OVERWORLD, BlockTags.BASE_STONE_NETHER, BlockTags.SAND,
                BlockTags.TERRACOTTA, Tags.Blocks.SANDSTONE_UNCOLORED_BLOCKS, Tags.Blocks.SANDSTONE_RED_BLOCKS)
                .add(Blocks.DIRT, Blocks.GRASS_BLOCK, Blocks.PODZOL, Blocks.COARSE_DIRT, Blocks.MYCELIUM,
                        Blocks.ROOTED_DIRT, Blocks.MUD, Blocks.GRAVEL, Blocks.CLAY, Blocks.CALCITE,
                        Blocks.DRIPSTONE_BLOCK);
        tag(ModBlockTags.AS_BEFORE_STRIPPED, Tags.Blocks.ORES, Tags.Blocks.STORAGE_BLOCKS_RAW_IRON,
                Tags.Blocks.STORAGE_BLOCKS_RAW_COPPER, Tags.Blocks.STORAGE_BLOCKS_RAW_GOLD);
    }

    //region Land map [福地地图]
    private void addMapTags() {
        tag(ModBlockTags.MAP_GRASS).add(Blocks.GRASS_BLOCK, Blocks.MOSS_BLOCK);
        tag(ModBlockTags.MAP_FOLIAGE).addTag(BlockTags.LEAVES)
                .add(Blocks.RED_MUSHROOM_BLOCK, Blocks.BROWN_MUSHROOM_BLOCK, Blocks.CACTUS, Blocks.BAMBOO);
        tag(ModBlockTags.MAP_WOOD, BlockTags.LOGS, BlockTags.PLANKS, BlockTags.WOODEN_SLABS, BlockTags.WOODEN_STAIRS,
                BlockTags.WOODEN_DOORS, BlockTags.WOODEN_TRAPDOORS)
                .add(Blocks.MUSHROOM_STEM, Blocks.BAMBOO_BLOCK, Blocks.STRIPPED_BAMBOO_BLOCK)
                .add(Blocks.BAMBOO_MOSAIC, Blocks.BAMBOO_MOSAIC_SLAB, Blocks.BAMBOO_MOSAIC_STAIRS,
                        Blocks.PETRIFIED_OAK_SLAB);
        tag(ModBlockTags.MAP_FENCE, BlockTags.FENCES, BlockTags.FENCE_GATES, BlockTags.WALLS);
        tag(ModBlockTags.MAP_STONE, Tags.Blocks.STONES, Tags.Blocks.COBBLESTONES, Tags.Blocks.ORES,
                BlockTags.STONE_BRICKS, BlockTags.TERRACOTTA, Tags.Blocks.OBSIDIANS)
                .add(Blocks.CALCITE, Blocks.DRIPSTONE_BLOCK, Blocks.SMOOTH_BASALT, Blocks.SMOOTH_STONE,
                        Blocks.AMETHYST_BLOCK, Blocks.BUDDING_AMETHYST, Blocks.INFESTED_STONE,
                        Blocks.INFESTED_DEEPSLATE)
                .add(Blocks.ANDESITE_SLAB, Blocks.ANDESITE_STAIRS, Blocks.COBBLED_DEEPSLATE_SLAB,
                        Blocks.COBBLED_DEEPSLATE_STAIRS, Blocks.COBBLESTONE_SLAB, Blocks.COBBLESTONE_STAIRS,
                        Blocks.DEEPSLATE_BRICK_SLAB, Blocks.DEEPSLATE_BRICK_STAIRS, Blocks.DEEPSLATE_TILE_SLAB,
                        Blocks.DEEPSLATE_TILE_STAIRS, Blocks.DIORITE_SLAB, Blocks.DIORITE_STAIRS, Blocks.GRANITE_SLAB,
                        Blocks.GRANITE_STAIRS, Blocks.MOSSY_COBBLESTONE_SLAB, Blocks.MOSSY_COBBLESTONE_STAIRS,
                        Blocks.MOSSY_STONE_BRICK_SLAB, Blocks.MOSSY_STONE_BRICK_STAIRS, Blocks.MUD_BRICK_SLAB,
                        Blocks.MUD_BRICK_STAIRS, Blocks.POLISHED_ANDESITE_SLAB, Blocks.POLISHED_ANDESITE_STAIRS,
                        Blocks.POLISHED_DEEPSLATE_SLAB, Blocks.POLISHED_DEEPSLATE_STAIRS, Blocks.POLISHED_DIORITE_SLAB,
                        Blocks.POLISHED_DIORITE_STAIRS, Blocks.POLISHED_GRANITE_SLAB, Blocks.POLISHED_GRANITE_STAIRS,
                        Blocks.POLISHED_TUFF_SLAB, Blocks.POLISHED_TUFF_STAIRS, Blocks.STONE_BRICK_SLAB,
                        Blocks.STONE_BRICK_STAIRS, Blocks.STONE_SLAB, Blocks.STONE_STAIRS, Blocks.TUFF_BRICK_SLAB,
                        Blocks.TUFF_BRICK_STAIRS, Blocks.TUFF_SLAB, Blocks.TUFF_STAIRS, Blocks.SMOOTH_STONE_SLAB,
                        Blocks.POLISHED_ANDESITE, Blocks.POLISHED_DIORITE, Blocks.POLISHED_GRANITE,
                        Blocks.POLISHED_DEEPSLATE, Blocks.POLISHED_TUFF, Blocks.DEEPSLATE_BRICKS,
                        Blocks.CRACKED_DEEPSLATE_BRICKS, Blocks.DEEPSLATE_TILES, Blocks.CRACKED_DEEPSLATE_TILES,
                        Blocks.CHISELED_DEEPSLATE, Blocks.TUFF_BRICKS, Blocks.CHISELED_TUFF,
                        Blocks.CHISELED_TUFF_BRICKS, Blocks.MUD_BRICKS);
        tag(ModBlockTags.MAP_DIRT).add(Blocks.DIRT, Blocks.COARSE_DIRT, Blocks.PODZOL, Blocks.MYCELIUM,
                Blocks.ROOTED_DIRT, Blocks.CLAY).addOptional(RICH_SOIL);
        tag(ModBlockTags.MAP_MUD).add(Blocks.MUD, Blocks.MUDDY_MANGROVE_ROOTS, Blocks.PACKED_MUD);
        tag(ModBlockTags.MAP_SAND, Tags.Blocks.SANDS, Tags.Blocks.SANDSTONE_BLOCKS).add(Blocks.SUSPICIOUS_SAND)
                .add(Blocks.SANDSTONE_SLAB, Blocks.RED_SANDSTONE_SLAB, Blocks.SMOOTH_SANDSTONE_SLAB,
                        Blocks.SMOOTH_RED_SANDSTONE_SLAB, Blocks.CUT_SANDSTONE_SLAB, Blocks.CUT_RED_SANDSTONE_SLAB,
                        Blocks.SANDSTONE_STAIRS, Blocks.RED_SANDSTONE_STAIRS, Blocks.SMOOTH_SANDSTONE_STAIRS,
                        Blocks.SMOOTH_RED_SANDSTONE_STAIRS);
        tag(ModBlockTags.MAP_GRAVEL).addTag(Tags.Blocks.GRAVELS).add(Blocks.SUSPICIOUS_GRAVEL);
        tag(ModBlockTags.MAP_SNOW).addTag(BlockTags.SNOW);
        tag(ModBlockTags.MAP_ICE).addTag(BlockTags.ICE);
        tag(ModBlockTags.MAP_FARMLAND).add(Blocks.FARMLAND, ModBlocks.BLACK_SOIL_FARMLAND.get())
                .addTag(Tags.Blocks.VILLAGER_FARMLANDS);
        tag(ModBlockTags.MAP_PATH).add(Blocks.DIRT_PATH);
        tag(ModBlockTags.MAP_SOULSUNDER_STONE).add(ModBlocks.SOULSUNDER_STONE.get());
        tag(ModBlockTags.MAP_BUILDING, Tags.Blocks.GLASS_BLOCKS, BlockTags.WOOL, Tags.Blocks.CONCRETES,
                Tags.Blocks.GLAZED_TERRACOTTAS, Tags.Blocks.STORAGE_BLOCKS)
                .add(Blocks.BRICKS)
                .add(Blocks.BRICK_SLAB, Blocks.BRICK_STAIRS, Blocks.QUARTZ_BLOCK, Blocks.CHISELED_QUARTZ_BLOCK,
                        Blocks.QUARTZ_PILLAR, Blocks.QUARTZ_BRICKS, Blocks.SMOOTH_QUARTZ, Blocks.QUARTZ_SLAB,
                        Blocks.QUARTZ_STAIRS, Blocks.SMOOTH_QUARTZ_SLAB, Blocks.SMOOTH_QUARTZ_STAIRS, Blocks.PRISMARINE,
                        Blocks.PRISMARINE_BRICKS, Blocks.DARK_PRISMARINE, Blocks.PRISMARINE_SLAB,
                        Blocks.PRISMARINE_BRICK_SLAB, Blocks.DARK_PRISMARINE_SLAB, Blocks.PRISMARINE_STAIRS,
                        Blocks.PRISMARINE_BRICK_STAIRS, Blocks.DARK_PRISMARINE_STAIRS, Blocks.PURPUR_BLOCK,
                        Blocks.PURPUR_PILLAR, Blocks.PURPUR_SLAB, Blocks.PURPUR_STAIRS, Blocks.GLOWSTONE,
                        Blocks.SEA_LANTERN, Blocks.REDSTONE_LAMP, Blocks.JACK_O_LANTERN, Blocks.IRON_DOOR,
                        Blocks.IRON_TRAPDOOR)
                .add(Blocks.CHISELED_COPPER, Blocks.COPPER_BULB, Blocks.COPPER_DOOR, Blocks.COPPER_GRATE,
                        Blocks.COPPER_TRAPDOOR, Blocks.CUT_COPPER, Blocks.CUT_COPPER_SLAB, Blocks.CUT_COPPER_STAIRS,
                        Blocks.EXPOSED_CHISELED_COPPER, Blocks.EXPOSED_COPPER, Blocks.EXPOSED_COPPER_BULB,
                        Blocks.EXPOSED_COPPER_DOOR, Blocks.EXPOSED_COPPER_GRATE, Blocks.EXPOSED_COPPER_TRAPDOOR,
                        Blocks.EXPOSED_CUT_COPPER, Blocks.EXPOSED_CUT_COPPER_SLAB, Blocks.EXPOSED_CUT_COPPER_STAIRS,
                        Blocks.OXIDIZED_CHISELED_COPPER, Blocks.OXIDIZED_COPPER, Blocks.OXIDIZED_COPPER_BULB,
                        Blocks.OXIDIZED_COPPER_DOOR, Blocks.OXIDIZED_COPPER_GRATE, Blocks.OXIDIZED_COPPER_TRAPDOOR,
                        Blocks.OXIDIZED_CUT_COPPER, Blocks.OXIDIZED_CUT_COPPER_SLAB, Blocks.OXIDIZED_CUT_COPPER_STAIRS,
                        Blocks.WAXED_CHISELED_COPPER, Blocks.WAXED_COPPER_BLOCK, Blocks.WAXED_COPPER_BULB,
                        Blocks.WAXED_COPPER_DOOR, Blocks.WAXED_COPPER_GRATE, Blocks.WAXED_COPPER_TRAPDOOR,
                        Blocks.WAXED_CUT_COPPER, Blocks.WAXED_CUT_COPPER_SLAB, Blocks.WAXED_CUT_COPPER_STAIRS,
                        Blocks.WAXED_EXPOSED_CHISELED_COPPER, Blocks.WAXED_EXPOSED_COPPER,
                        Blocks.WAXED_EXPOSED_COPPER_BULB, Blocks.WAXED_EXPOSED_COPPER_DOOR,
                        Blocks.WAXED_EXPOSED_COPPER_GRATE, Blocks.WAXED_EXPOSED_COPPER_TRAPDOOR,
                        Blocks.WAXED_EXPOSED_CUT_COPPER, Blocks.WAXED_EXPOSED_CUT_COPPER_SLAB,
                        Blocks.WAXED_EXPOSED_CUT_COPPER_STAIRS, Blocks.WAXED_OXIDIZED_CHISELED_COPPER,
                        Blocks.WAXED_OXIDIZED_COPPER, Blocks.WAXED_OXIDIZED_COPPER_BULB,
                        Blocks.WAXED_OXIDIZED_COPPER_DOOR, Blocks.WAXED_OXIDIZED_COPPER_GRATE,
                        Blocks.WAXED_OXIDIZED_COPPER_TRAPDOOR, Blocks.WAXED_OXIDIZED_CUT_COPPER,
                        Blocks.WAXED_OXIDIZED_CUT_COPPER_SLAB, Blocks.WAXED_OXIDIZED_CUT_COPPER_STAIRS,
                        Blocks.WAXED_WEATHERED_CHISELED_COPPER, Blocks.WAXED_WEATHERED_COPPER,
                        Blocks.WAXED_WEATHERED_COPPER_BULB, Blocks.WAXED_WEATHERED_COPPER_DOOR,
                        Blocks.WAXED_WEATHERED_COPPER_GRATE, Blocks.WAXED_WEATHERED_COPPER_TRAPDOOR,
                        Blocks.WAXED_WEATHERED_CUT_COPPER, Blocks.WAXED_WEATHERED_CUT_COPPER_SLAB,
                        Blocks.WAXED_WEATHERED_CUT_COPPER_STAIRS, Blocks.WEATHERED_CHISELED_COPPER,
                        Blocks.WEATHERED_COPPER, Blocks.WEATHERED_COPPER_BULB, Blocks.WEATHERED_COPPER_DOOR,
                        Blocks.WEATHERED_COPPER_GRATE, Blocks.WEATHERED_COPPER_TRAPDOOR, Blocks.WEATHERED_CUT_COPPER,
                        Blocks.WEATHERED_CUT_COPPER_SLAB, Blocks.WEATHERED_CUT_COPPER_STAIRS);
    }
    //endregion

    @SafeVarargs
    private IntrinsicTagAppender<Block> tag(TagKey<Block> key, TagKey<Block>... parents) {
        IntrinsicTagAppender<Block> appender = tag(key);
        for (TagKey<Block> parent : parents) appender.addTag(parent);
        return appender;
    }
}
