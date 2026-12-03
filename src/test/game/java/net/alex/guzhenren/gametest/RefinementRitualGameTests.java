package net.alex.guzhenren.gametest;

import java.util.List;
import net.alex.guzhenren.Guzhenren;
import net.alex.guzhenren.core.Ticks;
import net.alex.guzhenren.gameplay.aperture.ApertureData;
import net.alex.guzhenren.gameplay.aperture.ApertureService;
import net.alex.guzhenren.gameplay.aperture.Rank;
import net.alex.guzhenren.gameplay.aperture.storage.ApertureStorageService;
import net.alex.guzhenren.gameplay.path.GuPath;
import net.alex.guzhenren.gameplay.soul.SoulService;
import net.alex.guzhenren.item.GuItem;
import net.alex.guzhenren.item.gu.stack.VitalGuState;
import net.alex.guzhenren.item.gu.tending.TendedGuItem;
import net.alex.guzhenren.refinement.RefinementRitualProbe;
import net.alex.guzhenren.refinement.recipe.GuIngredient;
import net.alex.guzhenren.refinement.recipe.GuRecipe;
import net.alex.guzhenren.registry.item.ModItems;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import static net.alex.guzhenren.gametest.UnitAsserts.assertEquals;
import static net.alex.guzhenren.gametest.UnitAsserts.assertFalse;
import static net.alex.guzhenren.gametest.UnitAsserts.assertTrue;

/**
 * 炼蛊仪式结算测试：直接驱动仪式逐刻走完，覆盖成功扣认领量并交付、产物生来已炼化、唯一凡蛊继承本命、失败时材料损一半
 * 而凡蛊保留、缺元石当场失败、魂魄不足折算扣上限。失败一律用缺元石触发，免掷骰；玩家为生存模式。
 */

@GameTestHolder(Guzhenren.MOD_ID)
@PrefixGameTestTemplate(false)
public final class RefinementRitualGameTests {

    private static final int CORE_SLOT = GuRecipe.RING_SIZE;

    private RefinementRitualGameTests() {}

    @GameTest(template = "empty9x9x9")
    public static void successfulRitualConsumesTheClaimAndDeliversTheProduct(GameTestHelper helper) {
        ServerPlayer player = holder(helper);
        RefinementRitualProbe ritual = new RefinementRitualProbe();
        ritual.input.setItem(0, new ItemStack(ModItems.SOUR_LIQUOR.get(), 2));
        assertTrue(ritual.start(liquorRecipe(2, 0)), "the recipe did not claim the grid");

        ritual.runToEnd(player);

        assertFalse(ritual.isRunning(), "the ritual never settled");
        assertTrue(ritual.input.getItem(0).isEmpty(), "the claimed materials were not consumed");
        assertTrue(ritual.output.getItem(0).is(ModItems.LIQUOR_WORM_1.get()), "the product was not delivered");
        helper.succeed();
    }

    @GameTest(template = "empty9x9x9")
    public static void ritualProductIsBornRefined(GameTestHelper helper) {
        ServerPlayer player = holder(helper);
        RefinementRitualProbe ritual = new RefinementRitualProbe();
        ritual.input.setItem(0, new ItemStack(ModItems.SOUR_LIQUOR.get(), 2));
        assertTrue(ritual.start(liquorRecipe(2, 0)), "the recipe did not claim the grid");

        ritual.runToEnd(player);

        ItemStack made = ritual.output.getItem(0);
        assertTrue(((TendedGuItem) made.getItem()).isRefined(made), "the product was delivered unrefined");
        helper.succeed();
    }

    @GameTest(template = "empty9x9x9")
    public static void soleGuProductInheritsTheEatenVital(GameTestHelper helper) {
        ServerPlayer player = holder(helper);
        ItemStack vital = boundVital(player);
        ApertureService.setPrimaryPath(player, ApertureData.PRIMARY, GuPath.WOOD);
        RefinementRitualProbe ritual = new RefinementRitualProbe();
        ritual.input.setItem(CORE_SLOT, vital);
        assertTrue(ritual.start(guRecipe(ModItems.WHITE_BOAR_GU_1.get(), ModItems.WHITE_BOAR_GU_1.get())),
                "the recipe did not claim the grid");

        ritual.runToEnd(player);

        ItemStack made = ritual.output.getItem(0);
        assertTrue(VitalGuState.isCurrentVital(made, player), "the product did not inherit the vital");
        assertTrue(ApertureService.getAperture(player, ApertureData.PRIMARY).primaryPath()
                == ((GuItem) made.getItem()).getPath(), "the heir aperture did not take the product's path");
        helper.succeed();
    }

    @GameTest(template = "empty9x9x9")
    public static void consumedGuProductNeverInheritsTheEatenVital(GameTestHelper helper) {
        ServerPlayer player = holder(helper);
        ItemStack vital = boundVital(player);
        int kind = ApertureService.get(player).getKindAt(ApertureData.PRIMARY);
        long token = ApertureStorageService.getVitalToken(player, kind);
        RefinementRitualProbe ritual = new RefinementRitualProbe();
        ritual.input.setItem(CORE_SLOT, vital);
        assertTrue(ritual.start(guRecipe(ModItems.WHITE_BOAR_GU_1.get(), ModItems.CASUAL_GU_1.get())),
                "the recipe did not claim the grid");

        ritual.runToEnd(player);

        ItemStack made = ritual.output.getItem(0);
        assertTrue(made.is(ModItems.CASUAL_GU_1.get()), "the product was not delivered");
        assertFalse(VitalGuState.isVital(made), "a consumed Gu was bound as the vital");
        assertEquals(token, ApertureStorageService.getVitalToken(player, kind), "the vital token changed");
        assertTrue(ApertureService.getAperture(player, ApertureData.PRIMARY).primaryPath() == GuPath.STRENGTH,
                "the main path was rewritten");
        helper.succeed();
    }

    @GameTest(template = "empty9x9x9")
    public static void failedRitualLosesTheOnlyMaterial(GameTestHelper helper) {
        ServerPlayer player = holder(helper);
        RefinementRitualProbe ritual = new RefinementRitualProbe();
        ritual.input.setItem(0, new ItemStack(ModItems.SOUR_LIQUOR.get(), 1));
        assertTrue(ritual.start(liquorRecipe(1, 1)), "the recipe did not claim the grid");

        ritual.runToEnd(player);

        assertFalse(ritual.isRunning(), "the ritual never ended");
        assertTrue(ritual.input.getItem(0).isEmpty(), "one of one material was not lost");
        assertTrue(ritual.output.getItem(0).isEmpty(), "a failed ritual delivered a product");
        helper.succeed();
    }

    @GameTest(template = "empty9x9x9")
    public static void failedRitualLosesHalfTheMaterialRoundedUp(GameTestHelper helper) {
        ServerPlayer player = holder(helper);
        RefinementRitualProbe ritual = new RefinementRitualProbe();
        ritual.input.setItem(0, new ItemStack(ModItems.SOUR_LIQUOR.get(), 3));
        assertTrue(ritual.start(liquorRecipe(3, 1)), "the recipe did not claim the grid");

        ritual.runToEnd(player);

        assertEquals(1, ritual.input.getItem(0).getCount(), "three claimed did not leave one");
        helper.succeed();
    }

    @GameTest(template = "empty9x9x9")
    public static void failedRitualKeepsTheMortalGu(GameTestHelper helper) {
        ServerPlayer player = holder(helper);
        RefinementRitualProbe ritual = new RefinementRitualProbe();
        ritual.input.setItem(0, new ItemStack(ModItems.SOUR_LIQUOR.get(), 2));
        ritual.input.setItem(CORE_SLOT, GameTestGu.refined(ModItems.WHITE_BOAR_GU_1.get(), 3));
        GuRecipe recipe = new GuRecipe(
                List.of(GuIngredient.of(ModItems.SOUR_LIQUOR.get(), 2), GuIngredient.of(ModItems.WHITE_BOAR_GU_1.get(), 1)),
                List.of(List.of(0), List.of(CORE_SLOT)), List.of(new ItemStack(ModItems.LIQUOR_WORM_1.get())),
                0L, 0L, List.of(1), 100);
        assertTrue(ritual.start(recipe), "the recipe did not claim the grid");

        ritual.runToEnd(player);

        assertEquals(1, ritual.input.getItem(0).getCount(), "the material did not lose half");
        assertTrue(ritual.input.getItem(CORE_SLOT).is(ModItems.WHITE_BOAR_GU_1.get()), "the failed ritual took the Gu");
        helper.succeed();
    }

    @GameTest(template = "empty9x9x9")
    public static void missingStonesFailTheRitualAtTheEndOfTheWindow(GameTestHelper helper) {
        ServerPlayer player = holder(helper);
        RefinementRitualProbe ritual = new RefinementRitualProbe();
        ritual.input.setItem(0, new ItemStack(ModItems.SOUR_LIQUOR.get(), 2));
        assertTrue(ritual.start(liquorRecipe(2, 1)), "the recipe did not claim the grid");

        ritual.advance(player, GuRecipe.WINDOW_TICKS - 1);
        assertTrue(ritual.isRunning(), "the ritual failed before its window closed");
        ritual.advance(player, 1);

        assertFalse(ritual.isRunning(), "the ritual survived a window without stones");
        assertTrue(ritual.output.getItem(0).isEmpty(), "a stoneless ritual delivered a product");
        assertEquals(1, ritual.input.getItem(0).getCount(), "the stoneless failure did not spoil the material");
        helper.succeed();
    }

    @GameTest(template = "empty9x9x9")
    public static void soulShortfallCutsTheSoulCapacityAtTenToOne(GameTestHelper helper) {
        ServerPlayer player = holder(helper);
        SoulService.setMax(player, 1_000L);
        SoulService.setCurrent(player, 5L);
        RefinementRitualProbe ritual = new RefinementRitualProbe();
        ritual.input.setItem(0, new ItemStack(ModItems.SOUR_LIQUOR.get(), 2));
        GuRecipe recipe = new GuRecipe(List.of(GuIngredient.of(ModItems.SOUR_LIQUOR.get(), 2)), List.of(List.of(0)),
                List.of(new ItemStack(ModItems.LIQUOR_WORM_1.get())), 0L, 25L, List.of(0), 100);
        assertTrue(ritual.start(recipe), "the recipe did not claim the grid");

        ritual.advance(player, Ticks.SECOND);

        assertEquals(0L, SoulService.get(player).currentSoul(), "the soul was not spent first");
        assertEquals(998L, SoulService.get(player).maxSoul(), "twenty owed did not cost two capacity");
        helper.succeed();
    }

    private static ServerPlayer holder(GameTestHelper helper) {
        ServerPlayer player = GameTestPlayers.survival(helper, "gzr-ritual-mock").build();
        return GameTestGu.awakened(player, Rank.ONE);
    }

    private static ItemStack boundVital(ServerPlayer player) {
        ApertureService.setPrimaryPath(player, ApertureData.PRIMARY, GuPath.STRENGTH);
        ItemStack vital = GameTestGu.refined(ModItems.WHITE_BOAR_GU_1.get(), 3);
        VitalGuState.bind(vital, player, ApertureData.PRIMARY);
        ApertureStorageService.adoptVital(player, ApertureData.PRIMARY, vital);
        return vital;
    }

    private static GuRecipe liquorRecipe(int count, int stones) {
        return new GuRecipe(List.of(GuIngredient.of(ModItems.SOUR_LIQUOR.get(), count)), List.of(List.of(0)),
                List.of(new ItemStack(ModItems.LIQUOR_WORM_1.get())), 0L, 0L, List.of(stones), 100);
    }

    private static GuRecipe guRecipe(Item eaten, Item made) {
        return new GuRecipe(List.of(GuIngredient.of(eaten, 1)), List.of(List.of(CORE_SLOT)),
                List.of(new ItemStack(made)), 0L, 0L, List.of(0), 100);
    }
}
