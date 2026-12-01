package net.alex.guzhenren.datagen.loot;

import java.util.Set;
import net.alex.guzhenren.block.BlueDegreeGrassCropBlock;
import net.alex.guzhenren.gameplay.secretrealm.GutsStones;
import net.alex.guzhenren.registry.block.ModBlocks;
import net.alex.guzhenren.registry.item.ModItems;
import net.minecraft.advancements.critereon.BlockPredicate;
import net.minecraft.advancements.critereon.ItemPredicate;
import net.minecraft.advancements.critereon.LocationPredicate;
import net.minecraft.advancements.critereon.StatePropertiesPredicate;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.Registries;
import net.minecraft.data.loot.BlockLootSubProvider;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.flag.FeatureFlags;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.level.block.DoublePlantBlock;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.level.storage.loot.LootPool;
import net.minecraft.world.level.storage.loot.LootTable;
import net.minecraft.world.level.storage.loot.entries.LootItem;
import net.minecraft.world.level.storage.loot.entries.LootPoolEntryContainer;
import net.minecraft.world.level.storage.loot.functions.ApplyBonusCount;
import net.minecraft.world.level.storage.loot.functions.SetItemCountFunction;
import net.minecraft.world.level.storage.loot.predicates.AllOfCondition;
import net.minecraft.world.level.storage.loot.predicates.AnyOfCondition;
import net.minecraft.world.level.storage.loot.predicates.LocationCheck;
import net.minecraft.world.level.storage.loot.predicates.LootItemBlockStatePropertyCondition;
import net.minecraft.world.level.storage.loot.predicates.LootItemCondition;
import net.minecraft.world.level.storage.loot.predicates.LootItemRandomChanceCondition;
import net.minecraft.world.level.storage.loot.predicates.MatchTool;
import net.minecraft.world.level.storage.loot.providers.number.ConstantValue;
import org.jetbrains.annotations.NotNull;

/**
 * 本模组方块的战利品表子生成器。
 * <ul>
 *   <li>{@link #getKnownBlocks} 遍历本模组注册的全部方块（流体方块无战利品表），确保新增有形方块漏写战利品表时在
 *       {@code runData} 阶段直接报错；三转九叶生机草[Nine Leaf Vitality Grass]直接掉落满叶状态的野生蛊物品，黑土耕地掉
 *       落泥土，钢块掉落自身；胆石[Guts Stone]每块一个池，不论工具各自 50% 掉一只一转胆识蛊（第 k 个池只在块数不少于 k
 *       时掷，爆炸另按原版存活概率逐块判定）；玩家逐块敲碎时方块按 1 块的状态掷表。</li>
 *   <li>知心草与蓝度草的野生草和作物同一套掉落（{@link #createWildGrassDrops}、{@link #createCropDrops}）：各掉本草的
 *       草束与籽（籽数应用原版小麦的时运二项分布加成与爆炸衰减）；{@link #hasHoe} 提供锄头工具匹配条件供
 *       {@link ModLootModifierProvider} 复用。</li>
 *   <li>⚠ 野生草作为双层植物（{@link DoublePlantBlock}），在一半被破坏时另一半会因失去支撑紧接着破坏并各自结算一次
 *       战利品表；因此必须通过 {@link #isHalfWithOtherHalf} 限制仅当对应另一半方块尚存时才掉落战利品，确保无论破坏上半
 *       格还是下半格都只掉落一份。</li>
 * </ul>
 */

public final class ModBlockLootProvider extends BlockLootSubProvider {

    private static final int WILD_BUNDLES = 2;
    private static final int WILD_SEED_ROLLS = 3;
    private static final int CROP_SEED_ROLLS = 1;
    private static final float SEED_ROLL_CHANCE = 0.5714286F;
    private static final float GUTS_GU_CHANCE = 0.5F;

    public ModBlockLootProvider(HolderLookup.Provider registries) {
        super(Set.of(), FeatureFlags.REGISTRY.allFlags(), registries);
    }

    static LootItemCondition.Builder hasHoe() {
        return MatchTool.toolMatches(ItemPredicate.Builder.item().of(ItemTags.HOES));
    }

    @Override
    protected @NotNull Iterable<Block> getKnownBlocks() {
        return ModBlocks.BLOCKS.getEntries().stream().map(Holder::value)::iterator;
    }

    @Override
    protected void generate() {
        dropOther(ModBlocks.NINE_LEAF_VITALITY_GRASS_3.get(), ModItems.NINE_LEAF_VITALITY_GRASS_3.get());
        add(ModBlocks.INTIMATE_GRASS.get(), block -> createWildGrassDrops(block,
                ModItems.INTIMATE_GRASS_BUNDLE.get(), ModItems.INTIMATE_GRASS_SEEDS.get()));
        add(ModBlocks.INTIMATE_GRASS_CROP.get(), block -> createCropDrops(block, CropBlock.AGE, CropBlock.MAX_AGE,
                ModItems.INTIMATE_GRASS_BUNDLE.get(), ModItems.INTIMATE_GRASS_SEEDS.get()));
        add(ModBlocks.BLUE_DEGREE_GRASS.get(), block -> createWildGrassDrops(block,
                ModItems.BLUE_DEGREE_GRASS_BUNDLE.get(), ModItems.BLUE_DEGREE_GRASS_SEEDS.get()));
        add(ModBlocks.BLUE_DEGREE_GRASS_CROP.get(), block -> createCropDrops(block, BlueDegreeGrassCropBlock.AGE,
                BlueDegreeGrassCropBlock.MAX_AGE, ModItems.BLUE_DEGREE_GRASS_BUNDLE.get(),
                ModItems.BLUE_DEGREE_GRASS_SEEDS.get()));
        dropOther(ModBlocks.BLACK_SOIL_FARMLAND.get(), Blocks.DIRT);
        dropSelf(ModBlocks.STEEL_BLOCK.get());
        add(ModBlocks.GUTS_STONE.get(), this::createGutsStoneDrops);
    }

    //region Guts stone [胆石]
    private LootTable.Builder createGutsStoneDrops(Block block) {
        LootTable.Builder table = LootTable.lootTable();
        for (int stone = 1; stone <= GutsStones.MAX_STONES; stone++) {
            LootPool.Builder pool = LootPool.lootPool().add(LootItem.lootTableItem(ModItems.GUTS_GU_1.get())
                    .when(LootItemRandomChanceCondition.randomChance(GUTS_GU_CHANCE)));
            if (stone > 1) pool.when(hasAtLeastStones(block, stone));
            table.withPool(applyExplosionCondition(block, pool));
        }
        return table;
    }

    private static LootItemCondition.Builder hasAtLeastStones(Block block, int least) {
        AnyOfCondition.Builder any = AnyOfCondition.anyOf();
        for (int stones = least; stones <= GutsStones.MAX_STONES; stones++) {
            any.or(LootItemBlockStatePropertyCondition.hasBlockStateProperties(block).setProperties(
                    StatePropertiesPredicate.Builder.properties().hasProperty(GutsStones.STONES, stones)));
        }
        return any;
    }
    //endregion

    //region Herb grass [蛊植草]
    private LootTable.Builder createWildGrassDrops(Block block, Item bundle, Item seeds) {
        LootItemCondition.Builder intact = AnyOfCondition.anyOf(
                isHalfWithOtherHalf(block, DoubleBlockHalf.LOWER, DoubleBlockHalf.UPPER, 1),
                isHalfWithOtherHalf(block, DoubleBlockHalf.UPPER, DoubleBlockHalf.LOWER, -1));
        return applyExplosionDecay(block, LootTable.lootTable()
                .withPool(LootPool.lootPool().when(intact)
                        .add(LootItem.lootTableItem(bundle)
                                .apply(SetItemCountFunction.setCount(ConstantValue.exactly(WILD_BUNDLES)))))
                .withPool(LootPool.lootPool().when(intact)
                        .add(createSeeds(seeds, WILD_SEED_ROLLS))));
    }

    private LootTable.Builder createCropDrops(Block block, IntegerProperty age, int maxAge, Item bundle, Item seeds) {
        LootItemCondition.Builder mature = LootItemBlockStatePropertyCondition.hasBlockStateProperties(block)
                .setProperties(StatePropertiesPredicate.Builder.properties().hasProperty(age, maxAge));
        return applyExplosionDecay(block, LootTable.lootTable()
                .withPool(LootPool.lootPool()
                        .add(LootItem.lootTableItem(bundle).when(mature)
                                .otherwise(LootItem.lootTableItem(seeds))))
                .withPool(LootPool.lootPool().when(mature)
                        .add(createSeeds(seeds, CROP_SEED_ROLLS))));
    }

    private LootPoolEntryContainer.Builder<?> createSeeds(Item seeds, int extraRolls) {
        Holder<Enchantment> fortune = registries.lookupOrThrow(Registries.ENCHANTMENT).getOrThrow(Enchantments.FORTUNE);
        return LootItem.lootTableItem(seeds)
                .apply(ApplyBonusCount.addBonusBinomialDistributionCount(fortune, SEED_ROLL_CHANCE, extraRolls));
    }

    private static LootItemCondition.Builder isHalfWithOtherHalf(Block block, DoubleBlockHalf half,
                                                                 DoubleBlockHalf other, int otherOffsetY) {
        return AllOfCondition.allOf(
                LootItemBlockStatePropertyCondition.hasBlockStateProperties(block)
                        .setProperties(StatePropertiesPredicate.Builder.properties()
                                .hasProperty(DoublePlantBlock.HALF, half)),
                LocationCheck.checkLocation(LocationPredicate.Builder.location()
                        .setBlock(BlockPredicate.Builder.block().of(block)
                                .setProperties(StatePropertiesPredicate.Builder.properties()
                                        .hasProperty(DoublePlantBlock.HALF, other))),
                        new BlockPos(0, otherOffsetY, 0)));
    }
    //endregion
}
