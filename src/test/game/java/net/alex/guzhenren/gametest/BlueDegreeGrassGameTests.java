package net.alex.guzhenren.gametest;

import net.alex.guzhenren.Guzhenren;
import net.alex.guzhenren.block.BlueDegreeGrassCropBlock;
import net.alex.guzhenren.block.BlueDegreeGrassPoison;
import net.alex.guzhenren.registry.block.ModBlocks;
import net.alex.guzhenren.registry.item.ModItems;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.animal.Pig;
import net.minecraft.world.item.BoneMealItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import static net.alex.guzhenren.gametest.GameTestPlayers.CENTER_POS;

/**
 * 蓝度草的野生采集、种植与接触毒：野生两格草不论工具、打哪半都只掉一份（2 草束加 1–4 籽）；籽种在耕地上；作物只有 0–1
 * 两个阶段，一次骨粉即熟；成熟掉 1 草束加 1–2 籽，未成熟退 1 籽；每阶段生长概率是小麦的 1/2；碰到野生草或成熟作物中毒
 * I 3 秒，刚种下的不毒；作物在农夫乐事的沃土排除标签里。采集、种植、生长对照走 {@link GameTestCrops} 的共用场景。
 */

@GameTestHolder(Guzhenren.MOD_ID)
@PrefixGameTestTemplate(false)
public final class BlueDegreeGrassGameTests {

    private static final long GROWTH_SEED = 20261201L;
    private static final int WHEAT_TO_CROP = 2;
    private static final double GROWTH_TOLERANCE = 0.3D;
    private static final int POISON_TICKS = 60;

    private BlueDegreeGrassGameTests() {}

    @GameTest(template = "empty9x9x9")
    public static void wildGrassDropsOnceFromEitherHalfWithAnyTool(GameTestHelper helper) {
        GameTestCrops.assertWildGrassDropsOnceFromEitherHalfWithAnyTool(helper, ModBlocks.BLUE_DEGREE_GRASS.get(),
                ModItems.BLUE_DEGREE_GRASS_BUNDLE.get(), ModItems.BLUE_DEGREE_GRASS_SEEDS.get());
        helper.succeed();
    }

    @GameTest(template = "empty9x9x9")
    public static void seedsPlantOnFarmlandOnly(GameTestHelper helper) {
        GameTestCrops.assertSeedsSkipDirtAndPlantOnFarmland(helper, ModItems.BLUE_DEGREE_GRASS_SEEDS.get(),
                ModBlocks.BLUE_DEGREE_GRASS_CROP.get(), 2);
        helper.succeed();
    }

    @GameTest(template = "empty9x9x9")
    public static void cropHasTwoStagesAndOneBoneMealRipensIt(GameTestHelper helper) {
        BlueDegreeGrassCropBlock crop = ModBlocks.BLUE_DEGREE_GRASS_CROP.get();
        helper.assertValueEqual(crop.getStateDefinition().getPossibleStates().size(), 2, "two block states");
        helper.assertValueEqual(crop.getMaxAge(), 1, "the last age");
        GameTestCrops.plantCrop(helper, CENTER_POS, crop, 0);
        ItemStack boneMeal = new ItemStack(Items.BONE_MEAL);

        helper.assertTrue(
                BoneMealItem.applyBonemeal(boneMeal, helper.getLevel(), helper.absolutePos(CENTER_POS), null),
                "bone meal applies");

        helper.assertTrue(crop.isMaxAge(helper.getBlockState(CENTER_POS)), "one bone meal ripens the crop");
        helper.assertTrue(boneMeal.isEmpty(), "the bone meal is spent");
        helper.succeed();
    }

    @GameTest(template = "empty9x9x9")
    public static void matureCropGivesABundleAndSeedsButASeedlingReturnsItsSeed(GameTestHelper helper) {
        GameTestCrops.assertMatureCropGivesABundleAndSeedsButAYoungOneReturnsItsSeed(helper,
                ModBlocks.BLUE_DEGREE_GRASS_CROP.get(), 0, ModItems.BLUE_DEGREE_GRASS_BUNDLE.get(),
                ModItems.BLUE_DEGREE_GRASS_SEEDS.get());
        helper.succeed();
    }

    @GameTest(template = "empty9x9x9")
    public static void cropGrowsAtHalfTheChanceOfAWheatStageAndRichSoilLeavesItAlone(GameTestHelper helper) {
        GameTestCrops.assertGrowsSlowerThanWheatAndRichSoilLeavesItAlone(helper,
                ModBlocks.BLUE_DEGREE_GRASS_CROP.get(), BlueDegreeGrassCropBlock.GROWTH_SLOWDOWN, WHEAT_TO_CROP,
                GROWTH_TOLERANCE, GROWTH_SEED);
        helper.succeed();
    }

    @GameTest(template = "empty9x9x9")
    public static void wildGrassAndMatureCropPoisonButASeedlingDoesNot(GameTestHelper helper) {
        BlockPos wild = CENTER_POS.west(3);
        BlockPos mature = CENTER_POS;
        BlockPos seedling = CENTER_POS.east(3);
        GameTestCrops.plantWildGrass(helper, wild, ModBlocks.BLUE_DEGREE_GRASS.get());
        GameTestCrops.plantCrop(helper, mature, ModBlocks.BLUE_DEGREE_GRASS_CROP.get(),
                BlueDegreeGrassCropBlock.MAX_AGE);
        GameTestCrops.plantCrop(helper, seedling, ModBlocks.BLUE_DEGREE_GRASS_CROP.get(), 0);

        helper.assertValueEqual(BlueDegreeGrassPoison.POISON_TICKS, POISON_TICKS, "the poison length");
        for (BlockPos pos : new BlockPos[] { wild, wild.above(), mature }) {
            MobEffectInstance poison = touch(helper, pos).getEffect(MobEffects.POISON);
            helper.assertTrue(poison != null && poison.getAmplifier() == 0
                    && poison.getDuration() == POISON_TICKS, "poison I for 3 seconds at " + pos + ", got " + poison);
        }
        helper.assertFalse(touch(helper, seedling).hasEffect(MobEffects.POISON), "a seedling is harmless");
        helper.succeed();
    }

    //region Scene [场景]
    private static Pig touch(GameTestHelper helper, BlockPos pos) {
        Pig pig = helper.spawn(EntityType.PIG, pos);
        BlockPos absolute = helper.absolutePos(pos);
        helper.getLevel().getBlockState(absolute).entityInside(helper.getLevel(), absolute, pig);
        return pig;
    }
    //endregion
}
