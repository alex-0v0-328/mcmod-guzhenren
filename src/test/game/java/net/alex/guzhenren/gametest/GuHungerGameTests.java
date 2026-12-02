package net.alex.guzhenren.gametest;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;
import net.alex.guzhenren.Guzhenren;
import net.alex.guzhenren.core.Ticks;
import net.alex.guzhenren.gameplay.immortalaperture.state.BlissfulLand;
import net.alex.guzhenren.gameplay.immortalaperture.state.BlissfulLandData;
import net.alex.guzhenren.gameplay.immortalaperture.storage.BlissfulStorage;
import net.alex.guzhenren.item.gu.stack.GuRation;
import net.alex.guzhenren.item.gu.stack.RefinedGuState;
import net.alex.guzhenren.item.gu.tending.GuHunger;
import net.alex.guzhenren.item.gu.tending.GuUpkeep;
import net.alex.guzhenren.item.gu.tending.TendedGuItem;
import net.alex.guzhenren.registry.item.ModDataComponents;
import net.alex.guzhenren.registry.item.ModItems;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import static net.alex.guzhenren.gametest.GameTestPlayers.messages;

/**
 * 持续照顾型蛊[Tended Gu]的饱食[Hunger]日钟，及天数条（{@code GuHunger.DayBar}）的天数、当天次数与透支。
 */

@GameTestHolder(Guzhenren.MOD_ID)
@PrefixGameTestTemplate(false)
public final class GuHungerGameTests {
    private static final String HUNGRY_KEY = "guzhenren.item.gu.hungry";
    private static final String STARVED_KEY = "guzhenren.item.gu.starved";

    private GuHungerGameTests() {}

    @GameTest(template = "empty9x9x9")
    public static void tendedGuHungerClock(GameTestHelper helper) {
        List<Component> inbox = new ArrayList<>();
        ServerPlayer player = GameTestPlayers.survival(helper, "gzr-gametest-mock").inbox(inbox).unconnected()
                .build();
        ItemStack gu = new ItemStack(ModItems.WHITE_BOAR_GU_1.get());
        gu.set(ModDataComponents.REFINED_GU_STATE, new RefinedGuState(true, 0, 0, 3));
        player.getInventory().setItem(0, gu);

        GuUpkeep.tickCarried(player, 0L);
        helper.assertValueEqual(TendedGuItem.getState(gu).hunger(), 3, "hunger without a day boundary");
        helper.assertTrue(messages(inbox, HUNGRY_KEY).isEmpty(), "hungry broadcast without a day boundary");

        GuUpkeep.tickCarried(player, 1L);
        helper.assertValueEqual(TendedGuItem.getState(gu).hunger(), 2, "hunger after one day");
        helper.assertTrue(messages(inbox, HUNGRY_KEY).isEmpty(), "hungry broadcast while above the threshold");

        GuUpkeep.tickCarried(player, 1L);
        helper.assertValueEqual(TendedGuItem.getState(gu).hunger(), 1, "hunger at the hungry threshold");
        helper.assertValueEqual(messages(inbox, HUNGRY_KEY).size(), 1, "hungry broadcast count");

        GuUpkeep.tickCarried(player, 0L);
        helper.assertValueEqual(messages(inbox, HUNGRY_KEY).size(), 1,
                "hungry broadcast latched to once per day");

        GuUpkeep.tickCarried(player, 1L);
        helper.assertTrue(player.getInventory().getItem(0).isEmpty(), "starved Gu was removed from the inventory");
        helper.assertValueEqual(TendedGuItem.getState(gu).hunger(), 0, "hunger after starving");
        helper.assertValueEqual(messages(inbox, STARVED_KEY).size(), 1, "starved broadcast count");
        helper.succeed();
    }

    @GameTest(template = "empty9x9x9")
    public static void hungryGuEatFromTheLandStorageAfterTheBag(GameTestHelper helper) {
        ServerPlayer player = GameTestPlayers.survival(helper, "gzr-gametest-larder-mock").unconnected().build();
        ItemStack gu = new ItemStack(ModItems.WHITE_BOAR_GU_1.get());
        gu.set(ModDataComponents.REFINED_GU_STATE, new RefinedGuState(true, 0, 0, 3));
        player.getInventory().setItem(0, gu);
        TendedGuItem item = (TendedGuItem) gu.getItem();
        GuHunger.HungerBar bar = (GuHunger.HungerBar) item.getGuProperties().buildHunger();
        Item food = BuiltInRegistries.ITEM.stream()
                .filter(each -> item.getGuProperties().eats(new ItemStack(each))).findFirst().orElseThrow();
        BlissfulStorage storage = BlissfulStorage.of(BlissfulLandData.create(BlissfulLand.FOX_IMMORTAL));
        storage.insert(new ItemStack(food, 200));

        bar.feed(item, player, gu);
        helper.assertValueEqual(TendedGuItem.getState(gu).hunger(), 3,
                "outside the owner's land the storage is not touched");
        bar.feedFrom(item, player, gu, storage);
        helper.assertValueEqual(TendedGuItem.getState(gu).hunger(), bar.max(), "storage food fills the bar");
        long left = storage.count(stack -> stack.is(food));
        helper.assertTrue(left < 200 && left > 0, "only what the gu ate leaves storage, the rest goes back");
        helper.succeed();
    }

    @GameTest(template = "empty9x9x9")
    public static void drivenGuCountDaysByRankAndUsesByFrequency(GameTestHelper helper) {
        List<Supplier<Item>> blades = List.of(ModItems.MOONLIGHT_GU_1, ModItems.MOONGLOW_GU_2,
                ModItems.BLOOD_MOON_GU_3);
        List<Supplier<Item>> others = List.of(ModItems.FLOWER_BOAR_GU_1, ModItems.BRUTE_FORCE_LONGHORN_BEETLE_GU_1,
                ModItems.HORIZONTAL_CRASH_GU_3, ModItems.VERTICAL_CRASH_GU_3, ModItems.CHARGING_CRASH_GU_4,
                ModItems.CHARGING_CRASH_GU_5, ModItems.SELF_RELIANCE_GU_2, ModItems.SELF_RELIANCE_GU_3,
                ModItems.SELF_RELIANCE_GU_4, ModItems.HARDSHIP_STRENGTH_GU_4, ModItems.ALL_OUT_EFFORT_GU_3,
                ModItems.ALL_OUT_EFFORT_GU_4, ModItems.ALL_OUT_EFFORT_GU_5, ModItems.HEAVENLY_MUGWORT_GU_3,
                ModItems.JADE_SKIN_GU_1, ModItems.WHITE_JADE_GU_2, ModItems.AMPLIFY_EFFECT_GU_2,
                ModItems.AMPLIFY_EFFECT_GU_3, ModItems.AMPLIFY_EFFECT_GU_4, ModItems.AMPLIFY_EFFECT_GU_5,
                ModItems.LITTLE_LIGHT_GU_1, ModItems.LIQUOR_WORM_1, ModItems.NINE_EYES_LIQUOR_WORM_4,
                ModItems.ROAMING_ZOMBIE_GU_2, ModItems.ASURA_ZOMBIE_GU_5);
        int[] days = {0, 2, 5, 9, 14, 20};
        for (Supplier<Item> entry : blades) assertDayBar(helper, entry.get(), days, 40, 5);
        for (Supplier<Item> entry : others) assertDayBar(helper, entry.get(), days, 10, 3);
        helper.succeed();
    }

    private static void assertDayBar(GameTestHelper helper, Item item, int[] days, int perDay, int overdraft) {
        TendedGuItem gu = (TendedGuItem) item;
        int rank = gu.getGuProperties().getRank().ordinal();
        GuHunger.DayBar bar = (GuHunger.DayBar) gu.getGuProperties().buildHunger();
        helper.assertValueEqual(bar.max(), days[rank], gu + " days");
        helper.assertValueEqual(bar.perDay(), perDay, gu + " uses a day");
        helper.assertValueEqual(bar.maxOverdraft(), overdraft, gu + " overdraft");
    }

    @GameTest(template = "empty9x9x9")
    public static void anIdleDrivenGuNeverStarves(GameTestHelper helper) {
        List<Component> inbox = new ArrayList<>();
        ServerPlayer player = GameTestPlayers.survival(helper, "gzr-gametest-mock").inbox(inbox).unconnected()
                .build();
        ItemStack gu = GameTestGu.inSlot(player, 0, ModItems.SELF_RELIANCE_GU_4.get(), 1);

        GuUpkeep.tickCarried(player, 30L);
        helper.assertValueEqual(GameTestGu.hunger(player.getInventory().getItem(0)), 1, "an unused day cost a day");
        helper.assertTrue(messages(inbox, HUNGRY_KEY).isEmpty() && messages(inbox, STARVED_KEY).isEmpty(),
                "an idle Gu was warned or starved");
        helper.assertTrue(gu == player.getInventory().getItem(0), "the idle Gu left the bag");
        helper.succeed();
    }

    @GameTest(template = "empty9x9x9")
    public static void aDayOfUsesCostsOneDayThenTheNextOpensAndOverdraftCaps(GameTestHelper helper) {
        ServerPlayer player = GameTestPlayers.survival(helper, "gzr-gametest-mock").unconnected().build();
        ItemStack gu = GameTestGu.inSlot(player, 0, ModItems.MOONLIGHT_GU_1.get(), 2);
        GuHunger.DayBar bar = (GuHunger.DayBar) ((TendedGuItem) gu.getItem()).getGuProperties().buildHunger();

        for (int i = 0; i < 40; i++) helper.assertFalse(bar.spendUse(player, gu, 1), "a paid use was forced");
        helper.assertValueEqual(bar.getDays(gu), 1, "forty uses cost one day");
        helper.assertValueEqual(GameTestGu.used(gu), 40, "uses counted today");

        helper.assertFalse(bar.spendUse(player, gu, 1), "the next day's use was forced");
        helper.assertValueEqual(bar.getDays(gu), 0, "the forty-first use opened the next day");
        helper.assertValueEqual(GameTestGu.used(gu), 1, "the opened day counts from one");

        for (int i = 0; i < 39 + 5; i++) helper.assertFalse(bar.spendUse(player, gu, 1), "an overdraft use was forced");
        helper.assertValueEqual(GameTestGu.owed(gu), 5, "overdraft stops at its cap");
        helper.assertTrue(bar.isShortOfUse(player, gu, 1), "a full overdraft could still pay");
        helper.assertTrue(bar.spendUse(player, gu, 1), "the use past the overdraft was not forced");
        helper.succeed();
    }

    @GameTest(template = "empty9x9x9")
    public static void yesterdaysLeftoverUsesLapseAtTheDayBoundary(GameTestHelper helper) {
        ServerPlayer player = GameTestPlayers.survival(helper, "gzr-gametest-mock").unconnected().build();
        ItemStack gu = GameTestGu.inSlot(player, 0, ModItems.JADE_SKIN_GU_1.get(), 2);
        long today = helper.getLevel().getDayTime() / Ticks.DAY;
        gu.set(ModDataComponents.GU_RATION, GuHunger.DayBar.getRation(gu).withToday(today - 1, 7));
        GuHunger.DayBar bar = (GuHunger.DayBar) ((TendedGuItem) gu.getItem()).getGuProperties().buildHunger();

        GuUpkeep.tickCarried(player, 1L);
        helper.assertValueEqual(GameTestGu.used(gu), 0, "yesterday's count survived the boundary");
        bar.spendUse(player, gu, 1);
        helper.assertValueEqual(bar.getDays(gu), 1, "the first use of a new day did not open a day");
        helper.succeed();
    }

    @GameTest(template = "empty9x9x9")
    public static void aRefinedDayBarKeepsItsDaysInTheRation(GameTestHelper helper) {
        ServerPlayer player = GameTestPlayers.survival(helper, "gzr-gametest-mock").at(GameTestPlayers.STAND);
        ItemStack gu = new ItemStack(ModItems.MOONGLOW_GU_2.get());
        ((TendedGuItem) gu.getItem()).refineAtBirth(player, gu);

        helper.assertValueEqual(GuHunger.DayBar.getRation(gu), GuRation.NONE.withDays(5), "a refined Gu's store");
        helper.assertValueEqual(TendedGuItem.getState(gu).hunger(), 0, "days also went into the refined state");
        helper.succeed();
    }

    @GameTest(template = "empty9x9x9")
    public static void theItemBarCountsUsesLeftAcrossDays(GameTestHelper helper) {
        ServerPlayer player = GameTestPlayers.survival(helper, "gzr-gametest-mock").unconnected().build();
        ItemStack gu = GameTestGu.inSlot(player, 0, ModItems.FLOWER_BOAR_GU_1.get(), 2);
        TendedGuItem item = (TendedGuItem) gu.getItem();
        GuHunger.DayBar bar = (GuHunger.DayBar) item.getGuProperties().buildHunger();
        helper.assertFalse(item.isBarVisible(gu), "a full store showed a bar");

        bar.spendUse(player, gu, 1);
        helper.assertTrue(item.isBarVisible(gu), "a used Gu hid its bar");
        helper.assertValueEqual(item.getBarWidth(gu), Math.round(19 / 20.0F * 13), "one use of twenty cost more");

        GameTestGu.spent(gu);
        helper.assertTrue(item.isBarVisible(gu), "an overdrawn Gu hid its bar");
        helper.assertValueEqual(item.getBarWidth(gu), 0, "an overdrawn bar was not empty");
        helper.succeed();
    }

    @GameTest(template = "empty9x9x9")
    public static void foodClearsTheOverdraftBeforeAddingDays(GameTestHelper helper) {
        ServerPlayer player = GameTestPlayers.survival(helper, "gzr-gametest-mock").unconnected().build();
        ItemStack gu = GameTestGu.spent(GameTestGu.inSlot(player, 0, ModItems.JADE_SKIN_GU_1.get(), 0));
        TendedGuItem item = (TendedGuItem) gu.getItem();
        Item food = BuiltInRegistries.ITEM.stream()
                .filter(each -> item.getGuProperties().eats(new ItemStack(each))).findFirst().orElseThrow();
        player.getInventory().setItem(1, new ItemStack(food, 2));

        item.getGuProperties().buildHunger().feed(item, player, gu);
        helper.assertValueEqual(GameTestGu.owed(gu), 0, "the first food did not clear the overdraft");
        helper.assertValueEqual(GameTestGu.hunger(gu), 1, "the second food did not add a day");
        helper.assertTrue(player.getInventory().getItem(1).isEmpty(), "two foods were not both eaten");
        helper.succeed();
    }
}
