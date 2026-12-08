package net.alex.guzhenren.gametest;

import java.util.List;
import net.alex.guzhenren.Guzhenren;
import net.alex.guzhenren.core.Ticks;
import net.alex.guzhenren.gameplay.aperture.ApertureData;
import net.alex.guzhenren.gameplay.aperture.ApertureService;
import net.alex.guzhenren.gameplay.aperture.Rank;
import net.alex.guzhenren.gameplay.aperture.storage.ApertureStorageService;
import net.alex.guzhenren.gameplay.path.GuPath;
import net.alex.guzhenren.gameplay.path.PathService;
import net.alex.guzhenren.gameplay.soul.SoulService;
import net.alex.guzhenren.item.GuItem;
import net.alex.guzhenren.item.gu.engine.cast.CastFlow;
import net.alex.guzhenren.item.gu.stack.VitalGuState;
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
 * 炼蛊仪式结算测试：直接驱动仪式逐刻走完，玩家为生存模式。
 * <ul>
 *   <li>成功扣认领量并交付；需照顾蛊产物生来已炼化、饱食度写满，不挂任何冷却（形态冷却与原版物品冷却都没有）。</li>
 *   <li>唯一凡蛊产物继承被吃的本命，被消耗的一次性蛊产物不继承。</li>
 *   <li>失败时非蛊材料每格损一半（向上取整），作材料的凡蛊原样留下、不受伤（缺元石与掷骰失败同此）；缺元石在窗口末当场
 *       失败；魂魄不足按 10:1 折算扣上限。</li>
 *   <li>⚠ 掷骰失败用基础成功率 0 触发：新玩家炼道造诣为无、加成 0，成功率 0 必败，免随机抖动。</li>
 * </ul>
 */

@GameTestHolder(Guzhenren.MOD_ID)
@PrefixGameTestTemplate(false)
public final class RefinementRitualGameTests {

    private static final int CORE_SLOT = GuRecipe.RING_SIZE;

    private RefinementRitualGameTests() {}

    @GameTest(template = "empty9x9x9")
    public static void successfulRitualConsumesTheClaimAndDeliversTheProductBornRefined(GameTestHelper helper) {
        ServerPlayer player = holder(helper);
        RefinementRitualProbe ritual = new RefinementRitualProbe();
        ritual.input.setItem(0, new ItemStack(ModItems.SOUR_LIQUOR.get(), 2));
        assertTrue(ritual.start(liquorRecipe(2, 0)), "the recipe did not claim the grid");

        ritual.runToEnd(player);

        assertFalse(ritual.isRunning(), "the ritual never settled");
        assertTrue(ritual.input.getItem(0).isEmpty(), "the claimed materials were not consumed");
        ItemStack made = ritual.output.getItem(0);
        assertTrue(made.is(ModItems.LIQUOR_WORM_1.get()), "the product was not delivered");
        assertTrue(CastFlow.isReady(made), "the product was delivered unrefined");
        assertEquals(GameTestGu.full(made), GameTestGu.satiety(made), "the product was not born full");
        assertEquals(0, GameTestGu.cooldownLeft(player, made), "the product was born cooling");
        assertFalse(player.getCooldowns().isOnCooldown(made.getItem()), "the product was born with an item cooldown");
        helper.succeed();
    }

    @GameTest(template = "empty9x9x9")
    public static void aSoleGuProductInheritsTheEatenVitalButAConsumedOneNever(GameTestHelper helper) {
        ServerPlayer player = holder(helper);
        ItemStack vital = boundVital(player);
        ApertureService.setPrimaryPath(player, ApertureData.PRIMARY, GuPath.WOOD);
        RefinementRitualProbe ritual = new RefinementRitualProbe();
        ritual.input.setItem(CORE_SLOT, vital);
        assertTrue(ritual.start(guRecipe(ModItems.WHITE_BOAR_GU_1.get(), ModItems.FLOWER_BOAR_GU_1.get())),
                "the recipe did not claim the grid");
        ritual.runToEnd(player);
        ItemStack made = ritual.output.getItem(0);
        assertTrue(VitalGuState.isCurrentVital(made, player), "the product did not inherit the vital");
        assertTrue(ApertureService.getAperture(player, ApertureData.PRIMARY).primaryPath()
                == ((GuItem) made.getItem()).getPath(), "the heir aperture did not take the product's path");

        ServerPlayer eater = holder(helper);
        ItemStack eaten = boundVital(eater);
        int kind = ApertureService.get(eater).getKindAt(ApertureData.PRIMARY);
        long token = ApertureStorageService.getVitalToken(eater, kind);
        RefinementRitualProbe consumed = new RefinementRitualProbe();
        consumed.input.setItem(CORE_SLOT, eaten);
        assertTrue(consumed.start(guRecipe(ModItems.WHITE_BOAR_GU_1.get(), ModItems.CASUAL_GU_1.get())),
                "the recipe did not claim the grid");
        consumed.runToEnd(eater);
        ItemStack casual = consumed.output.getItem(0);
        assertTrue(casual.is(ModItems.CASUAL_GU_1.get()), "the product was not delivered");
        assertFalse(VitalGuState.isVital(casual), "a consumed Gu was bound as the vital");
        assertEquals(token, ApertureStorageService.getVitalToken(eater, kind), "the vital token changed");
        assertTrue(ApertureService.getAperture(eater, ApertureData.PRIMARY).primaryPath() == GuPath.STRENGTH,
                "the main path was rewritten");
        helper.succeed();
    }

    @GameTest(template = "empty9x9x9")
    public static void aLostRollOrAFailureForStonesKeepsTheMortalGu(GameTestHelper helper) {
        ServerPlayer player = holder(helper);
        assertEquals(0, PathService.getAttainment(player, GuPath.REFINEMENT).getRefinementBonus(),
                "a new player has a refinement bonus, the roll is not a sure loss");
        RefinementRitualProbe rolled = new RefinementRitualProbe();
        ItemStack rolledGu = guMaterial(rolled);
        assertTrue(rolled.start(guMaterialRecipe(0, 0)), "the recipe did not claim the grid");
        rolled.runToEnd(player);
        assertFalse(rolled.isRunning(), "the ritual never settled");
        assertTrue(rolled.output.getItem(0).isEmpty(), "a ritual at 0% success delivered a product");
        assertEquals(1, rolled.input.getItem(0).getCount(), "the lost roll did not spoil half the material");
        assertTrue(ItemStack.matches(rolledGu, rolled.input.getItem(CORE_SLOT)), "the lost roll took or harmed the Gu");

        RefinementRitualProbe ritual = new RefinementRitualProbe();
        ItemStack gu = guMaterial(ritual);
        assertTrue(ritual.start(guMaterialRecipe(1, 100)), "the recipe did not claim the grid");
        ritual.runToEnd(player);
        assertEquals(1, ritual.input.getItem(0).getCount(), "the material did not lose half");
        assertTrue(ItemStack.matches(gu, ritual.input.getItem(CORE_SLOT)), "the failed ritual took or harmed the Gu");
        helper.succeed();
    }

    @GameTest(template = "empty9x9x9")
    public static void missingStonesFailTheRitualAtTheEndOfTheWindowLosingHalfTheMaterialRoundedUp(
            GameTestHelper helper) {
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

        RefinementRitualProbe only = new RefinementRitualProbe();
        only.input.setItem(0, new ItemStack(ModItems.SOUR_LIQUOR.get(), 1));
        assertTrue(only.start(liquorRecipe(1, 1)), "the recipe did not claim the grid");
        only.runToEnd(player);
        assertFalse(only.isRunning(), "the ritual never ended");
        assertTrue(only.input.getItem(0).isEmpty(), "one of one material was not lost");
        assertTrue(only.output.getItem(0).isEmpty(), "a failed ritual delivered a product");

        RefinementRitualProbe three = new RefinementRitualProbe();
        three.input.setItem(0, new ItemStack(ModItems.SOUR_LIQUOR.get(), 3));
        assertTrue(three.start(liquorRecipe(3, 1)), "the recipe did not claim the grid");
        three.runToEnd(player);
        assertEquals(1, three.input.getItem(0).getCount(), "three claimed did not leave one");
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

    /** 网格放 2 份酸酒与核心格 1 只存粮 3 份的已炼化白豕蛊，返回该蛊结算前的副本。 */
    private static ItemStack guMaterial(RefinementRitualProbe ritual) {
        ItemStack gu = GameTestGu.refined(ModItems.WHITE_BOAR_GU_1.get(), 3);
        ritual.input.setItem(0, new ItemStack(ModItems.SOUR_LIQUOR.get(), 2));
        ritual.input.setItem(CORE_SLOT, gu);
        return gu.copy();
    }

    private static GuRecipe guMaterialRecipe(int stones, int baseSuccess) {
        return new GuRecipe(List.of(GuIngredient.of(ModItems.SOUR_LIQUOR.get(), 2),
                GuIngredient.of(ModItems.WHITE_BOAR_GU_1.get(), 1)), List.of(List.of(0), List.of(CORE_SLOT)),
                List.of(new ItemStack(ModItems.LIQUOR_WORM_1.get())), 0L, 0L, List.of(stones), baseSuccess);
    }

    private static GuRecipe guRecipe(Item eaten, Item made) {
        return new GuRecipe(List.of(GuIngredient.of(eaten, 1)), List.of(List.of(CORE_SLOT)),
                List.of(new ItemStack(made)), 0L, 0L, List.of(0), 100);
    }
}
