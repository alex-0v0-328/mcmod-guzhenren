package net.alex.guzhenren.gametest;

import java.util.List;
import java.util.function.Predicate;
import net.alex.guzhenren.Guzhenren;
import net.alex.guzhenren.core.StoneVault;
import net.alex.guzhenren.gameplay.aperture.Aperture;
import net.alex.guzhenren.gameplay.aperture.ApertureData;
import net.alex.guzhenren.gameplay.aperture.ApertureEssenceService;
import net.alex.guzhenren.gameplay.aperture.ApertureService;
import net.alex.guzhenren.gameplay.aperture.Rank;
import net.alex.guzhenren.gameplay.aperture.storage.ApertureStorage;
import net.alex.guzhenren.gameplay.aperture.storage.ApertureStorageService;
import net.alex.guzhenren.gameplay.data.PlayerData;
import net.alex.guzhenren.gameplay.immortalaperture.state.BlissfulLand;
import net.alex.guzhenren.gameplay.immortalaperture.state.BlissfulLandData;
import net.alex.guzhenren.gameplay.immortalaperture.storage.BlissfulStorage;
import net.alex.guzhenren.gameplay.path.strength.BeastStrength;
import net.alex.guzhenren.gameplay.path.strength.PathStrengthService;
import net.alex.guzhenren.item.gu.engine.passive.GuHeartbeat;
import net.alex.guzhenren.item.gu.engine.upkeep.UpkeepEngine;
import net.alex.guzhenren.item.gu.form.resource.Storage;
import net.alex.guzhenren.item.gu.stack.RefinedGuState;
import net.alex.guzhenren.item.gu.supply.GuFoodSources;
import net.alex.guzhenren.item.gu.supply.PrimevalStoneSupply;
import net.alex.guzhenren.registry.effect.ModEffects;
import net.alex.guzhenren.registry.item.ModItems;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import static net.alex.guzhenren.gametest.GameTestGu.channel;
import static net.alex.guzhenren.gametest.GameTestGu.charge;
import static net.alex.guzhenren.gametest.GameTestGu.clearCooldown;
import static net.alex.guzhenren.gametest.GameTestGu.elder;
import static net.alex.guzhenren.gametest.GameTestGu.hold;
import static net.alex.guzhenren.gametest.GameTestGu.hunger;
import static net.alex.guzhenren.gametest.GameTestGu.owed;
import static net.alex.guzhenren.gametest.GameTestGu.refined;
import static net.alex.guzhenren.gametest.GameTestGu.turnDay;
import static net.alex.guzhenren.gametest.GameTestPlayers.STAND;
import static net.alex.guzhenren.gametest.UnitAsserts.assertEquals;
import static net.alex.guzhenren.gametest.UnitAsserts.assertFalse;
import static net.alex.guzhenren.gametest.UnitAsserts.assertNotNull;
import static net.alex.guzhenren.gametest.UnitAsserts.assertTrue;

/**
 * 活玩家需照顾蛊[Tended Gu]的两种自动补给。
 * <ul>
 *   <li>补食只在三处：催动或灌注后天数类透支剩 1 次、道痕蚀刻类存粮落到停灌线（2 份）时从身上吃 1 份；道痕蚀刻类存粮不
 *       够灌时先吃到够灌 1 份再灌；每日结算先扣再补满（随身或在空窍[Aperture]里）。催动前与日内心跳都不吃。</li>
 *   <li>蛊粮来源先背包、后福地库藏：库藏查找换成自建福地存档（GameTest 进不了福地维度），背包有粮时库藏不动，背包吃空才
 *       从库藏吃多少取多少（那一行的流水号不变）；创造模式算吃够但不动库藏。</li>
 *   <li>元石[Primeval Stone]：付费时主空窍可花真元[Essence]（精炼池计 1:2）低于一半补到 80%，余缺也烧元
 *       石；门槛计随身元石；散装先于元老蛊[Primeval Elder Gu]存量；只认已炼化的元老蛊，任意格可付，存储中的最后
 *       付；炼化逐步烧；无空窍时无用；创造模式不耗（炼蛊台供给格是手放的，照扣）。</li>
 *   <li>花豕蛊[Flower Boar Gu]为天数类中频（一转，40 真元，存粮 2 天、每天 10 次、透支 3 次，猪排每块 1
 *       份）；白豕蛊[White Boar Gu]为道痕蚀刻类（一转上限 4 份、每份 200 真元、一轮 8 份共 1,600、剩 2 份即
 *       停），经 {@code onUseTick} 逐步驱动，按蛊节奏一轮 8 步、每步 200（1 份）、隔 2 tick。</li>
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
    public static void aUseEatsOnlyOnceTheOverdraftIsDownToOne(GameTestHelper helper) {
        ServerPlayer player = holder(helper, Rank.ONE);
        ItemStack boar = hold(player, ModItems.FLOWER_BOAR_GU_1.get(), 0);
        ItemStack pork = bag(player, BAG_SLOT, Items.PORKCHOP, 20);

        charge(helper, player, boar);

        assertTrue(player.hasEffect(ModEffects.FLOWER_BOAR_GU), "the use did not land");
        assertEquals(1, owed(boar), "a use on an empty store did not take an overdraft");
        assertEquals(20, pork.getCount(), "a use ate before or after while two overdrafts were left");

        clearCooldown(player, boar);
        charge(helper, player, boar);

        assertEquals(0, owed(boar), "the meal after the use did not refill the overdraft");
        assertEquals(0, hunger(boar), "the meal went to the store before the overdraft");
        assertEquals(19, pork.getCount(), "the use that left one overdraft did not eat exactly one");
        helper.succeed();
    }

    @GameTest(template = "empty9x9x9")
    public static void theDayClockTopsUpACarriedGuWithoutDraining(GameTestHelper helper) {
        ServerPlayer player = holder(helper, Rank.ONE);
        ItemStack boar = hold(player, ModItems.FLOWER_BOAR_GU_1.get(), 1);
        ItemStack pork = bag(player, BAG_SLOT, Items.PORKCHOP, 5);

        GuHeartbeat.tickUpkeep(player, 0L, false);
        assertEquals(1, hunger(boar), "a heartbeat inside the day fed it");
        assertEquals(5, pork.getCount());

        turnDay(player);

        assertEquals(2, hunger(boar), "the day clock drained an unused day or left the store short");
        assertEquals(4, pork.getCount());
        helper.succeed();
    }

    @GameTest(template = "empty9x9x9")
    public static void theDayClockFeedsAGuInTheApertureFromTheHoldersBag(GameTestHelper helper) {
        ServerPlayer player = holder(helper, Rank.ONE);
        ItemStack stored = refined(ModItems.FLOWER_BOAR_GU_1.get(), 1);
        ItemStack pork = bag(player, BAG_SLOT, Items.PORKCHOP, 5);

        UpkeepEngine.tickDay(player, stored, 1L, false);

        assertEquals(2, hunger(stored));
        assertEquals(4, pork.getCount());
        helper.succeed();
    }

    @GameTest(template = "empty9x9x9")
    public static void aCarriedCarvingGuLosesAShareThenEatsToFullAtTheRollover(GameTestHelper helper) {
        ServerPlayer player = holder(helper, Rank.ONE);
        ItemStack boar = hold(player, ModItems.WHITE_BOAR_GU_1.get(), 1);
        ItemStack pork = bag(player, BAG_SLOT, Items.PORKCHOP, 25);

        GuHeartbeat.tickUpkeep(player, 0L, false);
        assertEquals(1, hunger(boar), "a heartbeat inside the day fed it");

        turnDay(player);

        assertTrue(player.getMainHandItem() == boar, "the carving Gu left the hand at the rollover");
        assertEquals(4, hunger(boar));
        assertEquals(21, pork.getCount(), "the rollover did not take 1 share first and then eat the 4 missing");
        helper.succeed();
    }

    @GameTest(template = "empty9x9x9")
    public static void aCarvingGuInTheApertureLosesAShareThenEatsToFullAtTheRollover(GameTestHelper helper) {
        ServerPlayer player = holder(helper, Rank.ONE);
        PlayerData.get(player).setApertureStorage(ApertureStorage.DEFAULT.with(ApertureData.PRIMARY,
                List.of(refined(ModItems.WHITE_BOAR_GU_1.get(), 1))));
        ItemStack pork = bag(player, BAG_SLOT, Items.PORKCHOP, 25);

        turnDay(player);

        List<ItemStack> after = ApertureStorageService.getItems(player, ApertureData.PRIMARY);
        assertTrue(!after.isEmpty() && after.getFirst().is(ModItems.WHITE_BOAR_GU_1.get()),
                "the stored carving Gu left the aperture at the rollover");
        assertEquals(4, hunger(after.getFirst()));
        assertEquals(21, pork.getCount(), "the rollover did not take 1 share first and then eat the 4 missing");
        helper.succeed();
    }

    @GameTest(template = "empty9x9x9")
    public static void aChannelStepAboveTheStopLineEatsNothing(GameTestHelper helper) {
        ServerPlayer player = holder(helper, Rank.FIVE);
        ItemStack boar = hold(player, ModItems.WHITE_BOAR_GU_1.get(), 4);
        ItemStack pork = bag(player, BAG_SLOT, Items.PORKCHOP, 10);

        boar.getItem().onUseTick(helper.getLevel(), player, boar, boar.getUseDuration(player));

        assertEquals(200, RefinedGuState.get(boar).investedEssence(), "a Gu-paced step pours one share of 200");
        assertEquals(3, hunger(boar), "the share poured was not billed");
        assertEquals(10, pork.getCount(), "a step that left the store above the stop line ate");
        helper.succeed();
    }

    @GameTest(template = "empty9x9x9")
    public static void aCarvingGuOnTheStopLineEatsUpToOneShareBeforePouring(GameTestHelper helper) {
        ServerPlayer player = holder(helper, Rank.FIVE);
        ItemStack boar = hold(player, ModItems.WHITE_BOAR_GU_1.get(), 2);
        ItemStack pork = bag(player, BAG_SLOT, Items.PORKCHOP, 1);

        channel(helper, player, boar, 16);

        assertTrue(pork.isEmpty(), "the meal before the pour was not eaten");
        assertEquals(200, RefinedGuState.get(boar).investedEssence(), "the meal did not buy one share to pour");
        assertEquals(2, hunger(boar), "the share poured did not bring the store back to the stop line");
        assertFalse(player.isUsingItem(), "pouring went on at the stop line with no food left");
        helper.succeed();
    }

    @GameTest(template = "empty9x9x9")
    public static void aChannelOutOfFoodStopsOnTheStopLineAndRefusesTheNextHold(GameTestHelper helper) {
        ServerPlayer player = holder(helper, Rank.FIVE);
        ItemStack boar = hold(player, ModItems.WHITE_BOAR_GU_1.get(), 3);

        channel(helper, player, boar, 16);

        assertFalse(player.isUsingItem(), "a store on the stop line with no food kept pouring");
        assertEquals(200, RefinedGuState.get(boar).investedEssence(), "the one share above the line was not poured");
        assertEquals(2, hunger(boar), "pouring went below the stop line of 2 shares");
        assertFalse(PathStrengthService.has(player, BeastStrength.WHITE_BOAR), "one share of eight landed the round");

        boar.use(helper.getLevel(), player, InteractionHand.MAIN_HAND);
        assertFalse(player.isUsingItem(), "a hold on the stop line with no food was not refused");
        assertEquals(200, RefinedGuState.get(boar).investedEssence(), "the stopped round lost its progress");
        helper.succeed();
    }

    @GameTest(template = "empty9x9x9")
    public static void aGuPacedRoundTakesSixteenTicksAndEightShares(GameTestHelper helper) {
        ServerPlayer player = holder(helper, Rank.FIVE);
        ItemStack boar = hold(player, ModItems.WHITE_BOAR_GU_1.get(), 4);
        ItemStack pork = bag(player, BAG_SLOT, Items.PORKCHOP, 20);
        int start = boar.getUseDuration(player);

        for (int elapsed = 0; elapsed < 14; elapsed++) {
            boar.getItem().onUseTick(helper.getLevel(), player, boar, start - elapsed);
        }
        assertFalse(PathStrengthService.has(player, BeastStrength.WHITE_BOAR), "the round landed before its last step");
        assertEquals(1_400, RefinedGuState.get(boar).investedEssence(), "seven steps pour seven shares");
        assertEquals(14, pork.getCount(), "steps 2 to 7 each left the stop line and did not eat one share back");

        boar.getItem().onUseTick(helper.getLevel(), player, boar, start - 14);

        assertTrue(PathStrengthService.has(player, BeastStrength.WHITE_BOAR), "the eighth step did not land the round");
        assertEquals(0, RefinedGuState.get(boar).investedEssence(), "the round did not reset");
        assertEquals(3, hunger(boar), "the last step did not eat back to one share above the stop line");
        assertEquals(13, pork.getCount(), "a round of 8 shares from a full store of 4 ate other than 7");
        helper.succeed();
    }

    @GameTest(template = "empty9x9x9")
    public static void withFoodInTheBagAndTheLandStorageTheBagIsEatenFirst(GameTestHelper helper) {
        ServerPlayer player = holder(helper, Rank.ONE);
        Predicate<ItemStack> isFood = GameTestGu.row(ModItems.FLOWER_BOAR_GU_1.get())::eats;
        ItemStack pork = bag(player, BAG_SLOT, Items.PORKCHOP, 2);
        BlissfulStorage storage = BlissfulStorage.of(BlissfulLandData.create(BlissfulLand.FOX_IMMORTAL));
        storage.insert(new ItemStack(Items.PORKCHOP, 30));
        List<GuFoodSources.Source> sources = GuFoodSources.inOrder(owner -> storage);

        assertEquals(2, GuFoodSources.take(sources, player, isFood, 2), "two shares were not eaten");
        assertTrue(pork.isEmpty(), "the bag was not eaten first");
        assertEquals(30L, storage.count(isFood), "the land storage fed while the bag still had food");

        assertTrue(GuFoodSources.has(sources, player, isFood), "the land storage's food went uncounted");
        assertFalse(GuFoodSources.has(GuFoodSources.inOrder(owner -> null), player, isFood),
                "food was counted with an empty bag and no land storage at hand");
        long row = storage.entries().getFirst().serial();
        assertEquals(3, GuFoodSources.take(sources, player, isFood, 3), "the land storage did not make up the meal");
        assertEquals(27L, storage.count(isFood), "the land storage gave other than the three shares asked for");
        assertEquals(1, storage.entries().size(), "the eaten row was split");
        assertEquals(row, storage.entries().getFirst().serial(), "the eaten row was dropped and listed anew");

        player.getAbilities().instabuild = true;
        long revision = storage.revision();
        assertEquals(3, GuFoodSources.take(sources, player, isFood, 3), "a creative meal went uncounted");
        assertEquals(revision, storage.revision(), "a creative meal touched the land storage");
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
        vault(wild).storeStones(wild, 10);
        player.getInventory().setItem(BAG_SLOT, wild);
        drainTo(player, 0L);

        assertFalse(PrimevalStoneSupply.canAfford(player, 40L), "a wild Elder Gu counted as worth on hand");
        assertFalse(PrimevalStoneSupply.pay(player, 40L), "a wild Elder Gu paid");

        assertEquals(10L, Storage.getStored(wild), "stones left a wild Elder Gu");
        helper.succeed();
    }

    @GameTest(template = "empty9x9x9")
    public static void theSupplyFindsARefinedElderGuThroughItsVaultAndSkipsAWildOne(GameTestHelper helper) {
        ServerPlayer player = holder(helper, Rank.ONE);
        ItemStack wild = new ItemStack(ModItems.PRIMEVAL_ELDER_GU_1.get());
        vault(wild).storeStones(wild, 10);
        ItemStack refined = elder(10);
        assertFalse(vault(wild).isVaultReady(wild), "a wild Elder Gu's vault reads as ready");
        assertTrue(vault(refined).isVaultReady(refined), "a refined Elder Gu's vault reads as not ready");
        player.getInventory().setItem(BAG_SLOT, wild);
        drainTo(player, 0L);
        assertFalse(PrimevalStoneSupply.canAfford(player, 40L), "a wild Elder Gu counted as a source");

        player.getInventory().setItem(BAG_SLOT + 1, refined);

        assertTrue(PrimevalStoneSupply.canAfford(player, 40L), "a refined Elder Gu was not found as a source");
        assertTrue(PrimevalStoneSupply.pay(player, 40L), "a refined Elder Gu did not pay");
        assertEquals(9L, Storage.getStored(refined), "the refined Elder Gu did not pay the one stone of the top-up");
        assertEquals(10L, Storage.getStored(wild), "the wild Elder Gu paid");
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
        assertEquals(10L, Storage.getStored(elder), "the Elder Gu paid before the loose stones ran out");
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
        assertEquals(9L, Storage.getStored(elder));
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
        assertEquals(0L, Storage.getStored(carried), "the carried Elder Gu was not emptied first");
        ItemStack stored = ApertureStorageService.getView(player, ApertureData.PRIMARY).getFirst();
        assertEquals(5L, Storage.getStored(stored), "the stored Elder Gu did not pay the other 5");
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

        assertTrue(RefinedGuState.isRefined(boar), "the held click did not refine it");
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

    private static StoneVault vault(ItemStack stack) {
        return assertNotNull(stack.getCapability(StoneVault.CAPABILITY), () -> stack + " exposes no stone vault");
    }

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
