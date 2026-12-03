package net.alex.guzhenren.gametest;

import java.util.List;
import net.alex.guzhenren.Guzhenren;
import net.alex.guzhenren.gameplay.aperture.Aperture;
import net.alex.guzhenren.gameplay.aperture.ApertureData;
import net.alex.guzhenren.gameplay.aperture.ApertureEssenceService;
import net.alex.guzhenren.gameplay.aperture.ApertureService;
import net.alex.guzhenren.gameplay.aperture.Rank;
import net.alex.guzhenren.gameplay.aperture.storage.ApertureStorage;
import net.alex.guzhenren.gameplay.aperture.storage.ApertureStorageService;
import net.alex.guzhenren.gameplay.data.PlayerData;
import net.alex.guzhenren.gameplay.path.strength.BeastStrength;
import net.alex.guzhenren.gameplay.path.strength.PathStrengthService;
import net.alex.guzhenren.item.gu.PrimevalStoneSupply;
import net.alex.guzhenren.item.gu.mortal.path.space.PrimevalElderGuItem;
import net.alex.guzhenren.item.gu.stack.GuCondition;
import net.alex.guzhenren.item.gu.tending.GuHealth;
import net.alex.guzhenren.item.gu.tending.GuUpkeep;
import net.alex.guzhenren.item.gu.tending.TendedGuItem;
import net.alex.guzhenren.registry.effect.ModEffects;
import net.alex.guzhenren.registry.item.ModItems;
import net.alex.guzhenren.vault.ApertureStorageTick;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import static net.alex.guzhenren.gametest.GameTestGu.charge;
import static net.alex.guzhenren.gametest.GameTestGu.elder;
import static net.alex.guzhenren.gametest.GameTestGu.hold;
import static net.alex.guzhenren.gametest.GameTestGu.hunger;
import static net.alex.guzhenren.gametest.GameTestGu.refined;
import static net.alex.guzhenren.gametest.GameTestPlayers.STAND;
import static net.alex.guzhenren.gametest.UnitAsserts.assertEquals;
import static net.alex.guzhenren.gametest.UnitAsserts.assertFalse;
import static net.alex.guzhenren.gametest.UnitAsserts.assertTrue;

/**
 * 活玩家持续照顾型蛊[Tended Gu]的两种自动补给。
 * <ul>
 *   <li>补食：饱食[Hunger]有空位时催动前从背包吃，每次扣量（催动、灌注[Channel]一步、日钟；随身或在空窍[Aperture]里）后
 *       也吃；总吃满，食物不治伤；日切不扣只补，没有蛊会饿死。</li>
 *   <li>元石[Primeval Stone]：付费时主空窍可花真元[Essence]（精炼池计 1:2）低于一半补到 80%，余缺也烧元石；门槛计随身元石；散装先于元老蛊[Primeval Elder Gu]存量；只认已炼化的元老蛊，任意格可付，
 *       存储中的最后付；炼化逐步烧；无空窍时无用；创造模式不耗（炼蛊台供给格是手放的，照扣）。</li>
 *   <li>花豕蛊[Flower Boar Gu]为普通催动（一转，40 真元，存粮 2 天、每天 10 次，猪排每块 1 天）；白豕蛊[White Boar Gu]为灌注（每轮
 *       1,800 真元、8 饱食，满条 4 够半轮），经 {@code onUseTick} 逐步驱动，按蛊节奏一轮 8 步、每步 225、隔 2 tick。</li>
 *   <li>一转基数 80 的空窍容 80 真元，低于 40 起补、补到 64；二转容 800（白豕蛊炼化费）；元石每块 100，溢出作废。</li>
 * </ul>
 */

@GameTestHolder(Guzhenren.MOD_ID)
@PrefixGameTestTemplate(false)
public final class GuSupplyGameTests {
    private static final int BAG_SLOT = 9;

    private GuSupplyGameTests() {}

    //region feeding [喂食]
    @GameTest(template = "empty9x9x9")
    public static void aUseOnAnEmptyBarEatsFirstAndEatsBackToFullAfter(GameTestHelper helper) {
        ServerPlayer player = holder(helper, Rank.ONE);
        ItemStack boar = hold(player, ModItems.FLOWER_BOAR_GU_1.get(), 0);
        ItemStack pork = bag(player, BAG_SLOT, Items.PORKCHOP, 20);

        charge(helper, player, boar);

        assertTrue(player.hasEffect(ModEffects.FLOWER_BOAR_GU), "the use did not land");
        assertTrue(player.getMainHandItem() == boar, "a Gu with food in the bag died of exhaustion");
        assertEquals(2, hunger(boar), "not fed back to full after the use");
        assertEquals(20 - 2 - 1, pork.getCount(), "2 before the use and 1 after the day it opened");
        helper.succeed();
    }

    @GameTest(template = "empty9x9x9")
    public static void anInjuredGuEatsOnlyToRefillItsBar(GameTestHelper helper) {
        ServerPlayer player = holder(helper, Rank.ONE);
        ItemStack boar = hold(player, ModItems.FLOWER_BOAR_GU_1.get(), 2);
        GuHealth.set(boar, GuCondition.Stage.INJURED);
        ItemStack pork = bag(player, BAG_SLOT, Items.PORKCHOP, 10);

        GuUpkeep.tickCarried(player, 0L);
        assertEquals(10, pork.getCount(), "a full bar ate for its wound");

        charge(helper, player, boar);

        assertEquals(2, hunger(boar));
        assertEquals(9, pork.getCount(), "only the day the use opened was eaten");
        assertEquals(GuCondition.Stage.INJURED, GuHealth.getStage(boar), "food changed the wound");
        helper.succeed();
    }

    @GameTest(template = "empty9x9x9")
    public static void theDayClockTopsUpACarriedGuWithoutDraining(GameTestHelper helper) {
        ServerPlayer player = holder(helper, Rank.ONE);
        ItemStack boar = hold(player, ModItems.FLOWER_BOAR_GU_1.get(), 1);
        ItemStack pork = bag(player, BAG_SLOT, Items.PORKCHOP, 5);

        GuUpkeep.tickCarried(player, 1L);

        assertEquals(2, hunger(boar), "the day clock drained an unused day or left the bar short");
        assertEquals(4, pork.getCount());
        helper.succeed();
    }

    @GameTest(template = "empty9x9x9")
    public static void theDayClockFeedsAGuInTheApertureFromTheHoldersBag(GameTestHelper helper) {
        ServerPlayer player = holder(helper, Rank.ONE);
        ItemStack stored = refined(ModItems.FLOWER_BOAR_GU_1.get(), 1);
        ItemStack pork = bag(player, BAG_SLOT, Items.PORKCHOP, 5);

        GuUpkeep.tickInContainer(player, stored, 1L);

        assertEquals(2, hunger(stored));
        assertEquals(4, pork.getCount());
        helper.succeed();
    }

    @GameTest(template = "empty9x9x9")
    public static void aCarriedChannelGuEatsToFullOnlyAtTheRollover(GameTestHelper helper) {
        ServerPlayer player = holder(helper, Rank.ONE);
        ItemStack boar = hold(player, ModItems.WHITE_BOAR_GU_1.get(), 1);
        ItemStack pork = bag(player, BAG_SLOT, Items.PORKCHOP, 25);

        GuUpkeep.tickCarried(player, 0L);
        assertEquals(1, hunger(boar), "a heartbeat inside the day fed it");

        GuUpkeep.tickCarried(player, 1L);

        assertTrue(player.getMainHandItem() == boar, "the channel Gu left the hand at the rollover");
        assertEquals(4, hunger(boar));
        assertEquals(22, pork.getCount(), "the rollover ate other than the 3 points missing");
        helper.succeed();
    }

    @GameTest(template = "empty9x9x9")
    public static void aChannelGuInTheApertureEatsToFullAtTheRollover(GameTestHelper helper) {
        ServerPlayer player = holder(helper, Rank.ONE);
        PlayerData.get(player).setApertureStorage(ApertureStorage.DEFAULT.with(ApertureData.PRIMARY,
                List.of(refined(ModItems.WHITE_BOAR_GU_1.get(), 1))));
        ItemStack pork = bag(player, BAG_SLOT, Items.PORKCHOP, 25);

        ApertureStorageTick.tickStored(player, 1L);

        List<ItemStack> after = ApertureStorageService.getItems(player, ApertureData.PRIMARY);
        assertTrue(!after.isEmpty() && after.getFirst().is(ModItems.WHITE_BOAR_GU_1.get()),
                "the stored channel Gu left the aperture at the rollover");
        assertEquals(4, hunger(after.getFirst()));
        assertEquals(22, pork.getCount(), "the rollover ate other than the 3 points missing");
        helper.succeed();
    }

    @GameTest(template = "empty9x9x9")
    public static void aChannelStepEatsBackToFull(GameTestHelper helper) {
        ServerPlayer player = holder(helper, Rank.FIVE);
        ItemStack boar = hold(player, ModItems.WHITE_BOAR_GU_1.get(), 4);
        ItemStack pork = bag(player, BAG_SLOT, Items.PORKCHOP, 10);

        boar.getItem().onUseTick(helper.getLevel(), player, boar, boar.getUseDuration(player));

        assertEquals(225, TendedGuItem.getState(boar).investedEssence(), "a Gu-paced step pours an eighth of a round");
        assertEquals(4, hunger(boar), "not fed back to full after the step");
        assertEquals(9, pork.getCount(), "an eighth of a round bills the 1 point it has passed");
        helper.succeed();
    }

    @GameTest(template = "empty9x9x9")
    public static void aChannelOutOfFoodMidRoundStopsAndKeepsItsProgress(GameTestHelper helper) {
        ServerPlayer player = holder(helper, Rank.FIVE);
        ItemStack boar = hold(player, ModItems.WHITE_BOAR_GU_1.get(), 1);
        boar.use(helper.getLevel(), player, InteractionHand.MAIN_HAND);
        int start = player.getUseItemRemainingTicks();

        for (int elapsed = 0; elapsed < 16 && player.isUsingItem(); elapsed++) {
            boar.getItem().onUseTick(helper.getLevel(), player, boar, start - elapsed);
        }

        assertFalse(player.isUsingItem(), "an empty bar with no food kept pouring");
        assertEquals(225, TendedGuItem.getState(boar).investedEssence(), "the one point did not pour one step");
        assertEquals(0, hunger(boar), "the bar was not spent");
        assertFalse(PathStrengthService.has(player, BeastStrength.WHITE_BOAR), "half a step landed the round");
        helper.succeed();
    }

    @GameTest(template = "empty9x9x9")
    public static void aGuPacedRoundTakesSixteenTicksAndTwoFullBars(GameTestHelper helper) {
        ServerPlayer player = holder(helper, Rank.FIVE);
        ItemStack boar = hold(player, ModItems.WHITE_BOAR_GU_1.get(), 4);
        ItemStack pork = bag(player, BAG_SLOT, Items.PORKCHOP, 20);
        int start = boar.getUseDuration(player);

        for (int elapsed = 0; elapsed < 14; elapsed++) {
            boar.getItem().onUseTick(helper.getLevel(), player, boar, start - elapsed);
        }
        assertFalse(PathStrengthService.has(player, BeastStrength.WHITE_BOAR), "the round landed before its last step");
        assertEquals(1_575, TendedGuItem.getState(boar).investedEssence(), "seven steps pour seven eighths");
        assertEquals(13, pork.getCount(), "seven eighths of a round bill 7 points");

        boar.getItem().onUseTick(helper.getLevel(), player, boar, start - 14);

        assertTrue(PathStrengthService.has(player, BeastStrength.WHITE_BOAR), "the eighth step did not land the round");
        assertEquals(0, TendedGuItem.getState(boar).investedEssence(), "the round did not reset");
        assertEquals(4, hunger(boar), "not fed back to full after the round");
        assertEquals(12, pork.getCount(), "a round billed other than 8 points");
        helper.succeed();
    }
    //endregion

    //region stones [元石]
    @GameTest(template = "empty9x9x9")
    public static void stonesCoverAShortPoolAndTopItUpToEightyPercent(GameTestHelper helper) {
        ServerPlayer player = holder(helper, Rank.ONE);
        ItemStack boar = hold(player, ModItems.FLOWER_BOAR_GU_1.get(), 12);
        ItemStack stones = bag(player, BAG_SLOT, ModItems.PRIMEVAL_STONE.get(), 10);
        drainTo(player, 10L);

        charge(helper, player, boar);

        assertTrue(player.hasEffect(ModEffects.FLOWER_BOAR_GU), "a pool of 10 with stones on hand was refused");
        assertEquals(9, stones.getCount(), "the top-up took 1 stone: 10 up to 64 needs 54");
        assertEquals(80L - 40L, ApertureEssenceService.getSpendable(player), "the stone filled the pool of 80");
        helper.succeed();
    }

    @GameTest(template = "empty9x9x9")
    public static void aCostPastTheTopUpBurnsStonesForTheRest(GameTestHelper helper) {
        ServerPlayer player = holder(helper, Rank.ONE);
        ItemStack stones = bag(player, BAG_SLOT, ModItems.PRIMEVAL_STONE.get(), 10);
        drainTo(player, 10L);

        assertTrue(PrimevalStoneSupply.pay(player, 100L), "a cost above the cap was refused");

        assertEquals(8, stones.getCount(), "1 to top up, 1 more for the 20 the pool could not cover");
        assertEquals(80L, ApertureEssenceService.getSpendable(player), "the change of the last stone");
        helper.succeed();
    }

    @GameTest(template = "empty9x9x9")
    public static void aFullDistilledPoolPaysWithoutBurningStones(GameTestHelper helper) {
        ServerPlayer player = holder(helper, Rank.ONE);
        ItemStack stones = bag(player, BAG_SLOT, ModItems.PRIMEVAL_STONE.get(), 10);
        Aperture aperture = ApertureService.getAperture(player);
        ApertureService.set(player, ApertureData.PRIMARY, aperture.withCurrentEssence(0L)
                .withDistilledEssence(aperture.getMaxEssence()).withDistilling(true));

        assertTrue(PrimevalStoneSupply.pay(player, 40L), "a full distilled pool could not pay 40");

        assertEquals(10, stones.getCount(), "stones burned although the distilled pool covered the cost");
        assertEquals(aperture.getMaxEssence() * 2L - 40L, ApertureEssenceService.getSpendable(player),
                "the distilled pool paid other than the 40 asked");
        assertEquals(0L, ApertureEssenceService.getCurrentEssence(player),
                "the plain pool was topped up while distilling");
        helper.succeed();
    }

    @GameTest(template = "empty9x9x9")
    public static void aSourceStackTopsUpThePoolInsteadOfTheBag(GameTestHelper helper) {
        ServerPlayer player = holder(helper, Rank.ONE);
        ItemStack bagStones = bag(player, BAG_SLOT, ModItems.PRIMEVAL_STONE.get(), 10);
        ItemStack source = new ItemStack(ModItems.PRIMEVAL_STONE.get(), 10);
        drainTo(player, 10L);

        PrimevalStoneSupply.topUpFrom(player, source);

        assertEquals(9, source.getCount(), "the source stack did not pay the top-up of 1 stone");
        assertEquals(10, bagStones.getCount(), "the bag paid for the source's top-up");
        assertEquals(80L, ApertureEssenceService.getSpendable(player), "the stone filled the pool of 80");
        helper.succeed();
    }

    @GameTest(template = "empty9x9x9")
    public static void aSourceStackPaysEvenInCreative(GameTestHelper helper) {
        ServerPlayer player = holder(helper, Rank.ONE);
        player.getAbilities().instabuild = true;
        ItemStack source = new ItemStack(ModItems.PRIMEVAL_STONE.get(), 10);
        drainTo(player, 10L);

        PrimevalStoneSupply.topUpFrom(player, source);

        assertEquals(9, source.getCount(), "a hand-placed supply stack went free in creative");
        assertEquals(80L, ApertureEssenceService.getSpendable(player));
        helper.succeed();
    }

    @GameTest(template = "empty9x9x9")
    public static void anUnrefinedElderGuIsNoStoneSource(GameTestHelper helper) {
        ServerPlayer player = holder(helper, Rank.ONE);
        ItemStack wild = new ItemStack(ModItems.PRIMEVAL_ELDER_GU_1.get());
        ((PrimevalElderGuItem) wild.getItem()).storeStones(wild, 10);
        player.getInventory().setItem(BAG_SLOT, wild);
        drainTo(player, 0L);

        assertFalse(PrimevalStoneSupply.canAfford(player, 40L), "a wild Elder Gu counted as worth on hand");
        assertFalse(PrimevalStoneSupply.pay(player, 40L), "a wild Elder Gu paid");

        assertEquals(10L, PrimevalElderGuItem.getStored(wild), "stones left a wild Elder Gu");
        helper.succeed();
    }

    @GameTest(template = "empty9x9x9")
    public static void creativeDrawsNoStone(GameTestHelper helper) {
        ServerPlayer player = holder(helper, Rank.ONE);
        player.getAbilities().instabuild = true;
        ItemStack boar = hold(player, ModItems.FLOWER_BOAR_GU_1.get(), 12);
        ItemStack stones = bag(player, BAG_SLOT, ModItems.PRIMEVAL_STONE.get(), 10);
        drainTo(player, 10L);

        charge(helper, player, boar);

        assertTrue(player.hasEffect(ModEffects.FLOWER_BOAR_GU), "creative with a short pool was refused");
        assertEquals(10, stones.getCount(), "creative drew a stone");
        assertEquals(0L, ApertureEssenceService.getSpendable(player), "the pool paid what it had; the rest went free");
        helper.succeed();
    }

    @GameTest(template = "empty9x9x9")
    public static void looseStonesGoBeforeAnElderGu(GameTestHelper helper) {
        ServerPlayer player = holder(helper, Rank.ONE);
        ItemStack boar = hold(player, ModItems.FLOWER_BOAR_GU_1.get(), 12);
        ItemStack elder = elder(10);
        player.setItemInHand(InteractionHand.OFF_HAND, elder);
        ItemStack stones = bag(player, BAG_SLOT, ModItems.PRIMEVAL_STONE.get(), 10);
        drainTo(player, 0L);

        charge(helper, player, boar);

        assertEquals(9, stones.getCount(), "the top-up of 64 did not start with the loose stones");
        assertEquals(10L, PrimevalElderGuItem.getStored(elder), "the Elder Gu paid before the loose stones ran out");
        assertEquals(40L, ApertureEssenceService.getSpendable(player));
        helper.succeed();
    }

    @GameTest(template = "empty9x9x9")
    public static void anElderGuPaysFromAnySlot(GameTestHelper helper) {
        ServerPlayer player = holder(helper, Rank.ONE);
        ItemStack boar = hold(player, ModItems.FLOWER_BOAR_GU_1.get(), 12);
        ItemStack elder = elder(10);
        player.getInventory().setItem(BAG_SLOT + 3, elder);
        drainTo(player, 0L);

        charge(helper, player, boar);

        assertTrue(player.hasEffect(ModEffects.FLOWER_BOAR_GU), "an Elder Gu in the bag did not count");
        assertEquals(9L, PrimevalElderGuItem.getStored(elder));
        assertEquals(40L, ApertureEssenceService.getSpendable(player));
        helper.succeed();
    }

    @GameTest(template = "empty9x9x9")
    public static void anElderGuInTheApertureIsTheLastSource(GameTestHelper helper) {
        ServerPlayer player = holder(helper, Rank.TWO);
        ItemStack boar = hold(player, ModItems.FLOWER_BOAR_GU_1.get(), 12);
        ItemStack carried = elder(2);
        player.getInventory().setItem(BAG_SLOT + 3, carried);
        ApertureStorageService.set(player, ApertureData.PRIMARY, List.of(elder(10)));
        drainTo(player, 0L);

        charge(helper, player, boar);

        assertTrue(player.hasEffect(ModEffects.FLOWER_BOAR_GU), "an Elder Gu in the aperture did not count");
        assertEquals(0L, PrimevalElderGuItem.getStored(carried), "the carried Elder Gu was not emptied first");
        ItemStack stored = ApertureStorageService.getView(player, ApertureData.PRIMARY).getFirst();
        assertEquals(5L, PrimevalElderGuItem.getStored(stored), "the stored Elder Gu did not pay the other 5");
        assertEquals(700L - 40L, ApertureEssenceService.getSpendable(player));
        helper.succeed();
    }

    @GameTest(template = "empty9x9x9")
    public static void refiningBurnsStonesFromTheBagStepByStep(GameTestHelper helper) {
        ServerPlayer player = holder(helper, Rank.TWO);
        ItemStack boar = new ItemStack(ModItems.WHITE_BOAR_GU_1.get());
        player.setItemInHand(InteractionHand.MAIN_HAND, boar);
        ItemStack stones = bag(player, BAG_SLOT, ModItems.PRIMEVAL_STONE.get(), 64);
        drainTo(player, 0L);

        boar.use(helper.getLevel(), player, InteractionHand.MAIN_HAND);
        assertTrue(player.isUsingItem(), "a wild Gu with stones on hand was refused");
        int start = player.getUseItemRemainingTicks();
        for (int remaining = start; remaining > start - 100 && player.isUsingItem(); remaining--) {
            boar.onUseTick(helper.getLevel(), player, remaining);
        }

        assertTrue(((TendedGuItem) boar.getItem()).isRefined(boar), "the held click did not refine it");
        assertFalse(player.isUsingItem(), "the refining charge ends once refined");
        assertEquals(50, stones.getCount(), "an empty rank II pool of 800 tops up to 640, 7 stones a step, twice");
        assertEquals(600L, ApertureEssenceService.getSpendable(player), "the second top-up paid the 100 left");
        helper.succeed();
    }

    @GameTest(template = "empty9x9x9")
    public static void stonesWithoutAnApertureBuyNothing(GameTestHelper helper) {
        ServerPlayer player = GameTestPlayers.survival(helper, "gzr-supply-mortal-mock").at(STAND);
        ItemStack boar = hold(player, ModItems.FLOWER_BOAR_GU_1.get(), 12);
        ItemStack stones = bag(player, BAG_SLOT, ModItems.PRIMEVAL_STONE.get(), 10);

        boar.use(helper.getLevel(), player, InteractionHand.MAIN_HAND);

        assertFalse(player.isUsingItem(), "a mortal without an aperture paid with stones");
        assertFalse(player.hasEffect(ModEffects.FLOWER_BOAR_GU));
        assertEquals(10, stones.getCount());
        helper.succeed();
    }
    //endregion

    private static ServerPlayer holder(GameTestHelper helper, Rank rank) {
        return GameTestGu.awakened(GameTestPlayers.survival(helper, "gzr-supply-mock").at(STAND), rank);
    }

    private static void drainTo(ServerPlayer player, long left) {
        ApertureEssenceService.consume(player, ApertureEssenceService.getSpendable(player) - left);
    }

    private static ItemStack bag(ServerPlayer player, int slot, Item item, int count) {
        ItemStack stack = new ItemStack(item, count);
        player.getInventory().setItem(slot, stack);
        return stack;
    }
}
