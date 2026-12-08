package net.alex.guzhenren.gametest;

import net.alex.guzhenren.Guzhenren;
import net.alex.guzhenren.block.IntimateGrassCropBlock;
import net.alex.guzhenren.registry.block.ModBlocks;
import net.alex.guzhenren.registry.item.ModItems;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.BoneMealItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.CropBlock;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import static net.alex.guzhenren.gametest.GameTestPlayers.CENTER_POS;

/**
 * 知心草的野生采集与种植：野生两格草不论工具、打哪半都只掉一份（2 草束加 1–4 种子）；种子只能种在耕地（含黑土耕地）
 * 上；作物成熟掉 1 草束加 1–2 种子，未成熟退 1 种子；骨粉同小麦；生长次数是同条件小麦的 1/4；作物在农夫乐事的沃土
 * 排除标签里。采集、种植、生长对照走 {@link GameTestCrops} 的共用场景。
 */

@GameTestHolder(Guzhenren.MOD_ID)
@PrefixGameTestTemplate(false)
public final class IntimateGrassGameTests {

    private static final long GROWTH_SEED = 20261118L;
    private static final int WHEAT_TO_CROP = 4;
    private static final double GROWTH_TOLERANCE = 0.6D;

    private IntimateGrassGameTests() {}

    @GameTest(template = "empty9x9x9")
    public static void wildGrassDropsOnceFromEitherHalfWithAnyTool(GameTestHelper helper) {
        GameTestCrops.assertWildGrassDropsOnceFromEitherHalfWithAnyTool(helper, ModBlocks.INTIMATE_GRASS.get(),
                ModItems.INTIMATE_GRASS_BUNDLE.get(), ModItems.INTIMATE_GRASS_SEEDS.get());
        helper.succeed();
    }

    @GameTest(template = "empty9x9x9")
    public static void seedsPlantOnFarmlandOnly(GameTestHelper helper) {
        BlockPos blackSoil = CENTER_POS.below().west(3);
        helper.setBlock(blackSoil, ModBlocks.BLACK_SOIL_FARMLAND.get());
        ServerPlayer player = GameTestCrops.assertSeedsSkipDirtAndPlantOnFarmland(helper,
                ModItems.INTIMATE_GRASS_SEEDS.get(), ModBlocks.INTIMATE_GRASS_CROP.get(), 3);

        GameTestCrops.useOnTop(helper, player, blackSoil);
        helper.assertBlockPresent(ModBlocks.INTIMATE_GRASS_CROP.get(), blackSoil.above());
        helper.assertValueEqual(player.getMainHandItem().getCount(), 1, "one more seed spent on black soil");
        helper.succeed();
    }

    @GameTest(template = "empty9x9x9")
    public static void matureCropGivesABundleAndSeedsButASeedlingReturnsItsSeed(GameTestHelper helper) {
        GameTestCrops.assertMatureCropGivesABundleAndSeedsButAYoungOneReturnsItsSeed(helper,
                ModBlocks.INTIMATE_GRASS_CROP.get(), CropBlock.MAX_AGE - 1, ModItems.INTIMATE_GRASS_BUNDLE.get(),
                ModItems.INTIMATE_GRASS_SEEDS.get());
        helper.succeed();
    }

    @GameTest(template = "empty9x9x9")
    public static void boneMealAdvancesTheCropLikeWheat(GameTestHelper helper) {
        GameTestCrops.plantCrop(helper, CENTER_POS, ModBlocks.INTIMATE_GRASS_CROP.get(), 0);
        ItemStack boneMeal = new ItemStack(Items.BONE_MEAL);

        helper.assertTrue(
                BoneMealItem.applyBonemeal(boneMeal, helper.getLevel(), helper.absolutePos(CENTER_POS), null),
                "bone meal applies");

        int age = helper.getBlockState(CENTER_POS).getValue(CropBlock.AGE);
        helper.assertTrue(age >= 2 && age <= 5, "2 to 5 stages per bone meal, got " + age);
        helper.assertTrue(boneMeal.isEmpty(), "the bone meal is spent");
        helper.succeed();
    }

    @GameTest(template = "empty9x9x9")
    public static void cropGrowsAtAQuarterOfWheatSpeedAndRichSoilLeavesItAlone(GameTestHelper helper) {
        GameTestCrops.assertGrowsSlowerThanWheatAndRichSoilLeavesItAlone(helper, ModBlocks.INTIMATE_GRASS_CROP.get(),
                IntimateGrassCropBlock.GROWTH_SLOWDOWN, WHEAT_TO_CROP, GROWTH_TOLERANCE, GROWTH_SEED);
        helper.succeed();
    }
}
