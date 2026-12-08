package net.alex.guzhenren.gametest;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.TagKey;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.level.block.DoublePlantBlock;
import net.minecraft.world.level.block.FarmBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

import static net.alex.guzhenren.gametest.GameTestPlayers.CENTER_POS;

/**
 * 草药作物（蓝度草、知心草）GameTest 的共用场景：野生两格草的采集、种子只种耕地、成熟与未成熟作物的掉落、对照小麦的生长
 * 次数与农夫乐事沃土排除标签。
 * <ul>
 *   <li>破坏均为真实生存 {@code gameMode.destroyBlock}；生长对照用固定种子的随机源直接驱动随机刻，结果确定。</li>
 * </ul>
 */

final class GameTestCrops {

    private static final TagKey<Block> UNAFFECTED_BY_RICH_SOIL = TagKey.create(Registries.BLOCK,
            ResourceLocation.fromNamespaceAndPath("farmersdelight", "unaffected_by_rich_soil"));
    private static final int GROWTH_ROLLS = 12_000;
    private static final int LIGHT_TO_GROW = 9;

    private GameTestCrops() {}

    /** 两株野生草，一株空手打下半、一株木锄打上半，各只掉 2 草束加 1–4 种子，两半都不留。 */
    static void assertWildGrassDropsOnceFromEitherHalfWithAnyTool(GameTestHelper helper, Block wild, Item bundle,
                                                                  Item seeds) {
        BlockPos lower = CENTER_POS;
        BlockPos other = CENTER_POS.east(3);
        plantWildGrass(helper, lower, wild);
        plantWildGrass(helper, other, wild);

        breakWith(helper, ItemStack.EMPTY, lower);
        breakWith(helper, new ItemStack(Items.WOODEN_HOE), other.above());

        for (BlockPos pos : new BlockPos[] { lower, other }) {
            helper.assertValueEqual(count(helper, pos, bundle), 2, "bundles at " + pos);
            int dropped = count(helper, pos, seeds);
            helper.assertTrue(dropped >= 1 && dropped <= 4, "1 to 4 seeds at " + pos + ", got " + dropped);
            helper.assertBlockNotPresent(wild, pos);
            helper.assertBlockNotPresent(wild, pos.above());
        }
    }

    /** 手持 {@code count} 粒种子：点泥土不种不耗，点耕地种下 0 龄作物并耗 1 粒；返回持种玩家。 */
    static ServerPlayer assertSeedsSkipDirtAndPlantOnFarmland(GameTestHelper helper, Item seeds, CropBlock crop,
                                                              int count) {
        BlockPos farmland = CENTER_POS.below();
        BlockPos dirt = farmland.east(3);
        helper.setBlock(farmland, Blocks.FARMLAND);
        helper.setBlock(dirt, Blocks.DIRT);
        ServerPlayer player = GameTestPlayers.survival(helper, "gzr-seed-mock").build();
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(seeds, count));

        useOnTop(helper, player, dirt);
        helper.assertBlockNotPresent(crop, dirt.above());
        helper.assertValueEqual(player.getMainHandItem().getCount(), count, "seeds kept on dirt");

        useOnTop(helper, player, farmland);
        helper.assertBlockState(CENTER_POS, state -> state.is(crop) && crop.getAge(state) == 0,
                () -> "a seedling on the farmland");
        helper.assertValueEqual(player.getMainHandItem().getCount(), count - 1, "one seed spent");
        return player;
    }

    /** 成熟作物掉 1 草束加 1–2 种子，{@code youngAge} 龄的未成熟作物只退 1 种子。 */
    static void assertMatureCropGivesABundleAndSeedsButAYoungOneReturnsItsSeed(GameTestHelper helper, CropBlock crop,
                                                                               int youngAge, Item bundle, Item seeds) {
        BlockPos mature = CENTER_POS;
        BlockPos young = CENTER_POS.east(3);
        plantCrop(helper, mature, crop, crop.getMaxAge());
        plantCrop(helper, young, crop, youngAge);

        breakWith(helper, ItemStack.EMPTY, mature);
        breakWith(helper, ItemStack.EMPTY, young);

        helper.assertValueEqual(count(helper, mature, bundle), 1, "mature bundles");
        int dropped = count(helper, mature, seeds);
        helper.assertTrue(dropped >= 1 && dropped <= 2, "1 to 2 seeds from a mature crop, got " + dropped);
        helper.assertValueEqual(count(helper, young, bundle), 0, "seedling bundles");
        helper.assertValueEqual(count(helper, young, seeds), 1, "seedling seeds");
    }

    /**
     * 同一随机源下小麦长的次数约为作物的 {@code wheatToCrop} 倍（误差 {@code tolerance}），减速常数即
     * {@code wheatToCrop}；作物在农夫乐事的沃土排除标签里。
     */
    static void assertGrowsSlowerThanWheatAndRichSoilLeavesItAlone(GameTestHelper helper, CropBlock crop,
                                                                   int slowdown, int wheatToCrop, double tolerance,
                                                                   long seed) {
        int grown = countGrowths(helper, CENTER_POS, crop, seed);
        int wheat = countGrowths(helper, CENTER_POS.east(3), (CropBlock) Blocks.WHEAT, seed);

        helper.assertValueEqual(slowdown, wheatToCrop, "the slowdown constant");
        helper.assertTrue(grown > 0, "the crop grows at all");
        double ratio = wheat / (double) grown;
        helper.assertTrue(Math.abs(ratio - wheatToCrop) <= tolerance,
                "wheat grows " + wheatToCrop + " times as often, got " + wheat + " to " + grown);
        helper.assertTrue(crop.defaultBlockState().is(UNAFFECTED_BY_RICH_SOIL),
                "the crop is in the Farmer's Delight rich soil exclusion tag");
    }

    static void plantWildGrass(GameTestHelper helper, BlockPos lower, Block wild) {
        helper.setBlock(lower.below(), Blocks.GRASS_BLOCK);
        DoublePlantBlock.placeAt(helper.getLevel(), wild.defaultBlockState(), helper.absolutePos(lower),
                Block.UPDATE_ALL);
    }

    static void plantCrop(GameTestHelper helper, BlockPos pos, CropBlock crop, int age) {
        helper.setBlock(pos.below(), Blocks.FARMLAND.defaultBlockState()
                .setValue(FarmBlock.MOISTURE, FarmBlock.MAX_MOISTURE));
        helper.setBlock(pos, crop.getStateForAge(age));
    }

    static void useOnTop(GameTestHelper helper, ServerPlayer player, BlockPos pos) {
        BlockPos absolute = helper.absolutePos(pos);
        BlockHitResult hit = new BlockHitResult(Vec3.atCenterOf(absolute).add(0.0D, 0.5D, 0.0D), Direction.UP,
                absolute, false);
        player.getMainHandItem().useOn(new UseOnContext(player, InteractionHand.MAIN_HAND, hit));
    }

    private static void breakWith(GameTestHelper helper, ItemStack tool, BlockPos pos) {
        ServerPlayer player = GameTestPlayers.survival(helper, "gzr-harvest-mock").build();
        player.setItemInHand(InteractionHand.MAIN_HAND, tool);
        helper.assertTrue(player.gameMode.destroyBlock(helper.absolutePos(pos)), "the survival break lands");
    }

    private static int count(GameTestHelper helper, BlockPos pos, Item item) {
        int total = 0;
        for (ItemEntity drop : helper.getEntities(EntityType.ITEM, pos, 1.0)) {
            if (drop.getItem().is(item)) total += drop.getItem().getCount();
        }
        return total;
    }

    private static int countGrowths(GameTestHelper helper, BlockPos pos, CropBlock crop, long seed) {
        plantCrop(helper, pos, crop, 0);
        ServerLevel level = helper.getLevel();
        BlockPos absolute = helper.absolutePos(pos);
        helper.assertTrue(level.getRawBrightness(absolute, 0) >= LIGHT_TO_GROW, "the scene is lit enough to grow");
        BlockState seedling = crop.getStateForAge(0);
        RandomSource random = RandomSource.create(seed);
        int growths = 0;
        for (int roll = 0; roll < GROWTH_ROLLS; roll++) {
            seedling.randomTick(level, absolute, random);
            if (crop.getAge(level.getBlockState(absolute)) == 0) continue;

            growths++;
            level.setBlock(absolute, seedling, Block.UPDATE_CLIENTS);
        }
        return growths;
    }
}
