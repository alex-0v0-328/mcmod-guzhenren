package net.alex.guzhenren.gametest;

import java.util.ArrayList;
import java.util.List;
import java.util.function.LongSupplier;
import net.alex.guzhenren.Guzhenren;
import net.alex.guzhenren.gameplay.aperture.ApertureData;
import net.alex.guzhenren.gameplay.aperture.ApertureEssenceService;
import net.alex.guzhenren.gameplay.aperture.Rank;
import net.alex.guzhenren.gameplay.aperture.storage.ApertureStorageService;
import net.alex.guzhenren.gameplay.path.strength.BeastStrength;
import net.alex.guzhenren.gameplay.path.strength.PathStrengthService;
import net.alex.guzhenren.item.gu.engine.cast.ChannelFlow;
import net.alex.guzhenren.item.gu.engine.passive.GuHeartbeat;
import net.alex.guzhenren.item.gu.engine.upkeep.UpkeepEngine;
import net.alex.guzhenren.item.gu.stack.GuSatiety;
import net.alex.guzhenren.item.gu.stack.RefinedGuState;
import net.alex.guzhenren.item.gu.stack.VitalGuState;
import net.alex.guzhenren.registry.effect.ModEffects;
import net.alex.guzhenren.registry.item.ModDataComponents;
import net.alex.guzhenren.registry.item.ModItems;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemCooldowns;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import static net.alex.guzhenren.gametest.GameTestGu.channel;
import static net.alex.guzhenren.gametest.GameTestGu.charge;
import static net.alex.guzhenren.gametest.GameTestGu.click;
import static net.alex.guzhenren.gametest.GameTestGu.clickAgain;
import static net.alex.guzhenren.gametest.GameTestGu.full;
import static net.alex.guzhenren.gametest.GameTestGu.hold;
import static net.alex.guzhenren.gametest.GameTestGu.hunger;
import static net.alex.guzhenren.gametest.GameTestGu.inSlot;
import static net.alex.guzhenren.gametest.GameTestGu.refined;
import static net.alex.guzhenren.gametest.GameTestGu.satiety;
import static net.alex.guzhenren.gametest.GameTestGu.setSatiety;
import static net.alex.guzhenren.gametest.GameTestGu.row;
import static net.alex.guzhenren.gametest.GameTestGu.spent;
import static net.alex.guzhenren.gametest.GameTestGu.turnDay;
import static net.alex.guzhenren.gametest.GameTestPlayers.STAND;
import static net.alex.guzhenren.gametest.GameTestPlayers.messages;
import static net.alex.guzhenren.gametest.GameTestPlayers.starved;
import static net.alex.guzhenren.gametest.UnitAsserts.assertEquals;
import static net.alex.guzhenren.gametest.UnitAsserts.assertFalse;
import static net.alex.guzhenren.gametest.UnitAsserts.assertTrue;

/**
 * 活玩家身上的蛊虫饱食度（{@code GU_SATIETY}）：记账、提示、饿死与日切，按规格第六节逐条落到真实物品栈上。
 * <ul>
 *   <li>天数类每扣 1 次透支都提示（剩 1 次改发「下一次透支就会死亡」）；最后 1 次透支不限途径，当次效果照常生效，随后
 *       饿死。中频每饿满 2 天、低频每饿满 3 天才扣 1 次透支。</li>
 *   <li>日切（{@link GameTestGu#turnDay}，经 {@code GuHeartbeat.tickUpkeep}）先扣、再喂（身上的蛊粮先补透支、再加存粮）、后判
 *       死，本命槽先于随身进食；日切扣了透支、随后又吃回的，照常提示「十分饥饿」；上线首拍的离线结算死讯用「离开期间」
 *       文案，长离线也只结算 1 天。</li>
 *   <li>道痕蚀刻类每天扣 1 份，落到 1 份提示「撑不过明天」，归零饿死，未完的一轮灌注随物品栈作废；日切不发「虚弱无法
 *       继续使用」。</li>
 *   <li>创造模式照常记账但不饿死，灌注让存粮在 1 → 0 → 1 间循环时不重复提示「撑不过明天」；仅余透支时物品条变红；
 *       手动炼化完成即写满饱食度，并在原版物品冷却上挂 10 刻防抖（不进「玩家 × 形态」冷却）；物品条读显示日，用例
 *       临时换上持有者的已结算日。</li>
 * </ul>
 */

@GameTestHolder(Guzhenren.MOD_ID)
@PrefixGameTestTemplate(false)
public final class GuSatietyGameTests {

    private static final String HUNGRY = "guzhenren.item.gu.satiety.hungry";
    private static final String LAST_OVERDRAFT = "guzhenren.item.gu.satiety.last_overdraft";
    private static final String ONE_SHARE_LEFT = "guzhenren.item.gu.satiety.one_share_left";
    private static final String TOO_WEAK = "guzhenren.item.gu.satiety.too_weak";
    private static final String STARVED_OFFLINE = "guzhenren.item.gu.satiety.starved_offline";
    private static final int BAG_SLOT = 9;

    private GuSatietyGameTests() {}

    //region overdraft and death [透支与饿死]
    @GameTest(template = "empty9x9x9")
    public static void everyOverdraftTakenSpeaksUntilTheGuStarves(GameTestHelper helper) {
        List<Component> inbox = new ArrayList<>();
        ServerPlayer player = connected(helper, inbox);
        ItemStack moon = inSlot(player, 0, ModItems.MOONLIGHT_GU_1.get(), 0);

        for (int i = 0; i < 4; i++) clickAgain(helper, player, moon);

        assertEquals(3, messages(inbox, HUNGRY).size(), "each of the first three overdrafts did not speak");
        assertEquals(1, messages(inbox, LAST_OVERDRAFT).size(), "the fourth overdraft did not warn of death");
        assertEquals(1, satiety(moon).overdraftLeft(), "five overdrafts less four");
        assertFalse(starved(inbox), "the Gu starved with one overdraft left");

        clickAgain(helper, player, moon);
        assertTrue(moon.isEmpty(), "the last overdraft was refused or the Gu outlived it");
        assertTrue(starved(inbox), "no starved message");
        helper.succeed();
    }

    @GameTest(template = "empty9x9x9")
    public static void theLastOverdraftLandsItsEffectThenTheGuStarves(GameTestHelper helper) {
        List<Component> inbox = new ArrayList<>();
        ServerPlayer player = connected(helper, inbox);
        ItemStack boar = spent(hold(player, ModItems.FLOWER_BOAR_GU_1.get(), 0));

        charge(helper, player, boar);

        assertTrue(player.hasEffect(ModEffects.FLOWER_BOAR_GU), "the last overdraft did not land its effect");
        assertTrue(player.getMainHandItem().isEmpty(), "the Gu outlived its last overdraft");
        assertTrue(starved(inbox), "no starved message");
        helper.succeed();
    }
    //endregion

    //region the day turn [日切]
    @GameTest(template = "empty9x9x9")
    public static void theDayTurnDeductsThenFeedsThenChecksForDeath(GameTestHelper helper) {
        List<Component> inbox = new ArrayList<>();
        ServerPlayer player = connected(helper, inbox);
        ItemStack boar = setSatiety(inSlot(player, 0, ModItems.FLOWER_BOAR_GU_1.get()),
                new GuSatiety(0, GuSatiety.NO_DAY, 0, 1, 1, GuSatiety.NO_DAY, 0));
        ItemStack pork = bag(player, BAG_SLOT, 1);

        turnDay(player);

        assertFalse(boar.isEmpty(), "the meal after the deduction did not save the Gu");
        assertFalse(starved(inbox), "the death check ran before the meal");
        assertEquals(new GuSatiety(0, GuSatiety.NO_DAY, 0, 3, 0, GuSatiety.NO_DAY, 0), satiety(boar),
                "the deduction did not come first, or the one food did not refill the overdraft");
        assertTrue(pork.isEmpty(), "the food was not eaten");
        assertEquals(1, messages(inbox, HUNGRY).size(), "an overdraft taken by the day turn did not speak");
        helper.succeed();
    }

    @GameTest(template = "empty9x9x9")
    public static void aMidFrequencyGuStarvesOnItsSecondHungryDayAndALowOneOnItsThird(GameTestHelper helper) {
        List<Component> inbox = new ArrayList<>();
        ServerPlayer player = connected(helper, inbox);
        ItemStack boar = spent(inSlot(player, 0, ModItems.FLOWER_BOAR_GU_1.get(), 0));
        ItemStack zombie = spent(inSlot(player, 1, ModItems.ROAMING_ZOMBIE_GU_2.get(), 0));

        turnDay(player);
        assertFalse(boar.isEmpty() || zombie.isEmpty(), "one hungry day cost a mid or low frequency overdraft");

        turnDay(player);
        assertTrue(boar.isEmpty(), "the mid frequency Gu outlived two hungry days on its last overdraft");
        assertFalse(zombie.isEmpty(), "two hungry days cost a low frequency overdraft");

        turnDay(player);
        assertTrue(zombie.isEmpty(), "the low frequency Gu outlived three hungry days on its last overdraft");
        assertEquals(2, messages(inbox, "guzhenren.item.gu.satiety.starved").size(), "two Gu starved");
        helper.succeed();
    }

    @GameTest(template = "empty9x9x9")
    public static void aGuStarvingAtTheFirstHeartbeatAfterLoginDiedWhileAway(GameTestHelper helper) {
        List<Component> inbox = new ArrayList<>();
        ServerPlayer player = connected(helper, inbox);
        ItemStack moon = spent(inSlot(player, 0, ModItems.MOONLIGHT_GU_1.get(), 0));

        turnDay(player, true);

        assertTrue(moon.isEmpty(), "a high frequency Gu outlived a hungry day on its last overdraft");
        assertEquals(1, messages(inbox, STARVED_OFFLINE).size(), "the death was not reported as while away");
        assertFalse(starved(inbox), "the death was reported as just now");
        helper.succeed();
    }

    @GameTest(template = "empty9x9x9")
    public static void aLongAbsenceSettlesOnlyOneDay(GameTestHelper helper) {
        List<Component> inbox = new ArrayList<>();
        ServerPlayer player = connected(helper, inbox);
        ItemStack boar = spent(inSlot(player, 0, ModItems.FLOWER_BOAR_GU_1.get(), 0));

        GuHeartbeat.tickUpkeep(player, 30L, true);

        assertFalse(boar.isEmpty(), "thirty days away were settled as more than one");
        assertEquals(new GuSatiety(0, GuSatiety.NO_DAY, 0, 1, 1, GuSatiety.NO_DAY, 0), satiety(boar),
                "one hungry day was not counted");
        assertTrue(messages(inbox, STARVED_OFFLINE).isEmpty(), "a Gu was reported dead");
        helper.succeed();
    }

    @GameTest(template = "empty9x9x9")
    public static void theVitalSlotEatsFirstAtTheDayTurn(GameTestHelper helper) {
        ServerPlayer player = GameTestGu.awakened(GameTestPlayers.survival(helper, "gzr-satiety-mock").build(),
                Rank.ONE);
        ItemStack vital = refined(ModItems.FLOWER_BOAR_GU_1.get(), 0);
        VitalGuState.bind(vital, player, ApertureData.PRIMARY);
        assertTrue(ApertureStorageService.setVital(player, ApertureData.PRIMARY, vital),
                "the vital slot refused the Flower Boar Gu");
        ItemStack carried = inSlot(player, BAG_SLOT, ModItems.FLOWER_BOAR_GU_1.get(), 0);
        ItemStack pork = bag(player, BAG_SLOT + 1, 1);

        turnDay(player);

        assertEquals(1, hunger(ApertureStorageService.getVital(player, ApertureData.PRIMARY)),
                "the vital did not eat the only food");
        assertEquals(0, hunger(carried), "the carried Gu ate before the vital");
        assertTrue(pork.isEmpty());
        helper.succeed();
    }

    @GameTest(template = "empty9x9x9")
    public static void aCarvingGuLosesAShareADayAndStarvesWithItsUnfinishedRound(GameTestHelper helper) {
        List<Component> inbox = new ArrayList<>();
        ServerPlayer player = connected(helper, inbox);
        ItemStack boar = inSlot(player, 0, ModItems.WHITE_BOAR_GU_1.get(), 3);
        boar.set(ModDataComponents.REFINED_GU_STATE,
                new RefinedGuState(true, (int) row(boar).getRefineEssence(), 400));

        turnDay(player);
        assertEquals(2, hunger(boar), "the day turn did not take one share");
        assertTrue(messages(inbox, TOO_WEAK).isEmpty(), "the day turn said the Gu is too weak");

        turnDay(player);
        assertEquals(1, hunger(boar), "the day turn did not take one share");
        assertEquals(1, messages(inbox, ONE_SHARE_LEFT).size(), "one share left did not warn of tomorrow");
        assertEquals(400, RefinedGuState.get(boar).investedEssence(), "the day turn touched the round");

        turnDay(player);
        assertTrue(boar.isEmpty(), "an empty store did not starve the Gu and its unfinished round");
        assertTrue(starved(inbox), "no starved message");
        helper.succeed();
    }
    //endregion

    //region exemptions and display [豁免与显示]
    @GameTest(template = "empty9x9x9")
    public static void aCreativePourThatCyclesOneShareDoesNotRepeatTheWarning(GameTestHelper helper) {
        List<Component> inbox = new ArrayList<>();
        ServerPlayer player = GameTestGu.awakened(GameTestPlayers.survival(helper, "gzr-satiety-mock").inbox(inbox)
                .at(STAND), Rank.FIVE);
        player.getAbilities().instabuild = true;
        ItemStack boar = hold(player, ModItems.WHITE_BOAR_GU_1.get(), 1);
        ItemStack pork = bag(player, BAG_SLOT, 4);

        channel(helper, player, boar, 2_000);

        assertTrue(PathStrengthService.has(player, BeastStrength.WHITE_BOAR),
                "the creative pour did not land its round of eight shares");
        assertFalse(boar.isEmpty(), "the Gu starved in creative");
        assertEquals(1, hunger(boar), "the store did not settle on the one share creative eats back");
        assertEquals(4, pork.getCount(), "creative used up the Gu food");
        assertTrue(messages(inbox, ONE_SHARE_LEFT).size() <= 1, "every share crossed warned of tomorrow again: "
                + messages(inbox, ONE_SHARE_LEFT).size());
        helper.succeed();
    }

    @GameTest(template = "empty9x9x9")
    public static void creativeKeepsTheBooksButNeverStarves(GameTestHelper helper) {
        List<Component> inbox = new ArrayList<>();
        ServerPlayer player = connected(helper, inbox);
        player.getAbilities().instabuild = true;
        ItemStack boar = spent(hold(player, ModItems.FLOWER_BOAR_GU_1.get(), 0));
        ItemStack moon = spent(inSlot(player, BAG_SLOT, ModItems.MOONLIGHT_GU_1.get(), 0));

        charge(helper, player, boar);

        assertTrue(player.hasEffect(ModEffects.FLOWER_BOAR_GU), "the use did not land in creative");
        assertTrue(player.getMainHandItem() == boar && !boar.isEmpty(), "the Gu starved in creative");
        assertEquals(0, satiety(boar).overdraftLeft(), "creative did not keep the books");

        turnDay(player);

        assertFalse(boar.isEmpty() || moon.isEmpty(), "a day turn starved a Gu in creative");
        assertFalse(starved(inbox), "a starved message in creative");
        helper.succeed();
    }

    @GameTest(template = "empty9x9x9")
    public static void theItemBarTurnsRedWhenOnlyTheOverdraftIsLeft(GameTestHelper helper) {
        ServerPlayer player = connected(helper, null);
        ItemStack boar = inSlot(player, 0, ModItems.FLOWER_BOAR_GU_1.get());
        Item gu = boar.getItem();
        int red = Mth.hsvToRgb(0.0F, 1.0F, 1.0F);
        long today = UpkeepEngine.getToday(player);
        LongSupplier before = UpkeepEngine.showOnClient(() -> today);
        try {
            assertFalse(gu.isBarVisible(boar), "a full store showed a bar");

            click(helper, player, boar);
            assertTrue(gu.isBarVisible(boar), "a use was refused or the used Gu hid its bar");
            assertEquals(Math.round(1 / 2.0F * 13), gu.getBarWidth(boar),
                    "the first use of a day did not take one of two days");
            assertFalse(gu.getBarColor(boar) == red, "a bar with uses left was red");

            spent(boar);
            assertTrue(gu.isBarVisible(boar), "an overdraft-only Gu hid its bar");
            assertEquals(red, gu.getBarColor(boar), "an overdraft-only bar was not red");
        } finally {
            UpkeepEngine.showOnClient(before);
        }
        helper.succeed();
    }

    @GameTest(template = "empty9x9x9")
    public static void aGuRefinedByHandIsBornFullAndDebouncesTenTicks(GameTestHelper helper) {
        ServerPlayer player = GameTestGu.awakened(GameTestPlayers.survival(helper, "gzr-satiety-mock").at(STAND),
                Rank.TWO);
        ItemStack boar = new ItemStack(ModItems.FLOWER_BOAR_GU_1.get());
        player.setItemInHand(InteractionHand.MAIN_HAND, boar);
        player.getInventory().setItem(BAG_SLOT, new ItemStack(ModItems.PRIMEVAL_STONE.get(), 64));

        channel(helper, player, boar, 100);

        assertTrue(RefinedGuState.isRefined(boar), "the held click did not refine it");
        assertEquals(full(boar), satiety(boar), "a Gu refined by hand was not born full");
        assertEquals(10, ChannelFlow.REFINE_DEBOUNCE_TICKS, "the refine debounce is not ten ticks");
        ApertureEssenceService.refill(player);
        InteractionResult early = player.gameMode.useItem(player, helper.getLevel(), boar, InteractionHand.MAIN_HAND);
        assertEquals(InteractionResult.PASS, early, "the Gu was used inside its refine debounce");
        assertFalse(player.isUsingItem() || player.hasEffect(ModEffects.FLOWER_BOAR_GU),
                "the Gu was used inside its refine debounce");
        ItemCooldowns cooldowns = player.getCooldowns();
        for (int tick = 1; tick < ChannelFlow.REFINE_DEBOUNCE_TICKS; tick++) {
            cooldowns.tick();
            assertTrue(cooldowns.isOnCooldown(boar.getItem()), "the refine debounce ended at tick " + tick);
        }
        cooldowns.tick();
        assertFalse(cooldowns.isOnCooldown(boar.getItem()), "the refine debounce ran past ten ticks");
        helper.succeed();
    }
    //endregion

    private static ServerPlayer connected(GameTestHelper helper, List<Component> inbox) {
        return GameTestGu.awakened(GameTestPlayers.survival(helper, "gzr-satiety-mock").inbox(inbox).at(STAND),
                Rank.ONE);
    }

    private static ItemStack bag(ServerPlayer player, int slot, int porkchops) {
        ItemStack stack = new ItemStack(Items.PORKCHOP, porkchops);
        player.getInventory().setItem(slot, stack);
        return stack;
    }
}
