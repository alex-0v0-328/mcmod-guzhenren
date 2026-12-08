package net.alex.guzhenren.gametest;

import java.util.ArrayList;
import java.util.List;
import net.alex.guzhenren.Guzhenren;
import net.alex.guzhenren.core.Ticks;
import net.alex.guzhenren.gameplay.aperture.ApertureData;
import net.alex.guzhenren.gameplay.aperture.ApertureEssenceService;
import net.alex.guzhenren.gameplay.aperture.ApertureService;
import net.alex.guzhenren.gameplay.aperture.storage.ApertureStorage;
import net.alex.guzhenren.gameplay.aperture.storage.ApertureStorageService;
import net.alex.guzhenren.gameplay.body.BodyService;
import net.alex.guzhenren.gameplay.data.PlayerData;
import net.alex.guzhenren.gameplay.path.GuPath;
import net.alex.guzhenren.item.gu.engine.passive.GuHeartbeat;
import net.alex.guzhenren.item.gu.form.resource.LotusYield;
import net.alex.guzhenren.item.gu.form.resource.Storage;
import net.alex.guzhenren.item.gu.stack.VitalGuState;
import net.alex.guzhenren.lifecycle.Heartbeat;
import net.alex.guzhenren.registry.item.ModItems;
import net.alex.guzhenren.vault.ApertureStorageMenu;
import net.alex.guzhenren.vault.VitalGuMenu;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import static net.alex.guzhenren.gametest.GameTestApertures.awakenedMortal;
import static net.alex.guzhenren.gametest.GameTestApertures.openStorage;
import static net.alex.guzhenren.gametest.GameTestApertures.openVital;
import static net.alex.guzhenren.gametest.GameTestPlayers.serverTicks;

/**
 * 空窍存储与本命蛊界面：放置与 Shift 移动受负载上限约束；本命蛊在超负载与负载内的交换、空手取出、Shift 放入与
 * 心跳刷新，本命蛊界面全部槽位在界面框内；界面须保留的存储蛊维护写入；每日结算时本命槽补食而令牌与主修不变，野生存储蛊
 * 不吃食。
 * <ul>
 *   <li>存储格里的宝莲在心跳的被动步（真元回复之后）产出，每日结算不再另产：跨日那一拍真元恰比无宝莲的对照多最大真元的
 *       5%，元老蛊恰多 1 块（三转宝莲每秒 1 块）。⚠ 该例改主世界 {@code dayTime}，单开 batch 并在同一次同步调用内还原。</li>
 * </ul>
 */

@GameTestHolder(Guzhenren.MOD_ID)
@PrefixGameTestTemplate(false)
public final class ApertureStorageMenuGameTests {
    private static final int WORM_FULL = 2;
    private static final int FIFTH_RANK_FULL = 8;
    private static final long ELDER_STONES = 10L;
    private static final int ITEM_SIZE = 16;
    private static final String DAY_TURN_BATCH = "lotus_day_turn";
    private static final int FIRST_HOTBAR_SLOT =
            VitalGuMenu.VITAL_SLOT + 1 + Inventory.INVENTORY_SIZE - Inventory.getSelectionSize();

    private ApertureStorageMenuGameTests() {}

    @GameTest(template = "empty9x9x9")
    public static void storageMousePlacementStopsAtTheLoad(GameTestHelper helper) {
        ServerPlayer player = awakenedMortal(helper);
        PlayerData.get(player).setApertureStorage(ApertureStorage.DEFAULT.with(ApertureData.PRIMARY,
                fifthRank(FIFTH_RANK_FULL - 1)));
        ApertureStorageMenu menu = new ApertureStorageMenu(1, player.getInventory(), ApertureData.PRIMARY, 0);

        menu.setCarried(new ItemStack(ModItems.SECOND_APERTURE_GU_5.get()));
        menu.clicked(FIFTH_RANK_FULL - 1, 0, ClickType.PICKUP, player);
        helper.assertValueEqual(storedCount(player, ApertureData.PRIMARY), FIFTH_RANK_FULL,
                "mouse placement under the load");
        helper.assertTrue(menu.getCarried().isEmpty(), "mouse placement under the load left the gu on the cursor");

        menu.setCarried(new ItemStack(ModItems.SECOND_APERTURE_GU_5.get()));
        menu.clicked(FIFTH_RANK_FULL, 0, ClickType.PICKUP, player);
        helper.assertValueEqual(storedCount(player, ApertureData.PRIMARY), FIFTH_RANK_FULL,
                "mouse placement over the load");
        helper.assertValueEqual(menu.getCarried().getCount(), 1, "mouse placement over the load took the gu");
        helper.succeed();
    }

    @GameTest(template = "empty9x9x9")
    public static void storageShiftMoveStopsAtTheLoad(GameTestHelper helper) {
        ServerPlayer player = awakenedMortal(helper);
        PlayerData.get(player).setApertureStorage(ApertureStorage.DEFAULT.with(ApertureData.PRIMARY,
                fifthRank(FIFTH_RANK_FULL - 1)));
        player.getInventory().setItem(0, new ItemStack(ModItems.SECOND_APERTURE_GU_5.get()));
        player.getInventory().setItem(1, new ItemStack(ModItems.SECOND_APERTURE_GU_5.get()));
        ApertureStorageMenu menu = new ApertureStorageMenu(1, player.getInventory(), ApertureData.PRIMARY, 0);

        menu.clicked(ApertureStorageMenu.PAGE_SIZE + 27, 0, ClickType.QUICK_MOVE, player);
        menu.clicked(ApertureStorageMenu.PAGE_SIZE + 28, 0, ClickType.QUICK_MOVE, player);

        helper.assertValueEqual(storedCount(player, ApertureData.PRIMARY), FIFTH_RANK_FULL,
                "shift move accepted count");
        helper.assertTrue(player.getInventory().getItem(0).isEmpty(), "shift move under the load left the gu behind");
        helper.assertValueEqual(player.getInventory().getItem(1).getCount(), 1,
                "shift move over the load took the gu");
        helper.succeed();
    }

    @GameTest(template = "empty9x9x9")
    public static void storageSyncedLoadLimitsSlot(GameTestHelper helper) {
        ServerPlayer player = awakenedMortal(helper);
        ApertureStorageMenu menu = new ApertureStorageMenu(1, player.getInventory(), ApertureData.PRIMARY, 0);
        ItemStack incoming = new ItemStack(ModItems.SECOND_APERTURE_GU_5.get());

        menu.setData(2, 224);
        helper.assertValueEqual(menu.getSlot(0).getMaxStackSize(incoming), 1,
                "synced load slot limit");
        menu.setData(2, ApertureStorageService.MAX_LOAD);
        helper.assertValueEqual(menu.getSlot(0).getMaxStackSize(incoming), 0,
                "synced full load slot limit");
        helper.succeed();
    }

    @GameTest(template = "empty9x9x9")
    public static void storageLegacyOverloadCanBeReducedBySwap(GameTestHelper helper) {
        ServerPlayer player = awakenedMortal(helper);
        PlayerData.get(player).setApertureStorage(ApertureStorage.DEFAULT.with(ApertureData.PRIMARY,
                fifthRank(FIFTH_RANK_FULL + 2)));
        ApertureStorageMenu menu = new ApertureStorageMenu(1, player.getInventory(), ApertureData.PRIMARY, 0);
        menu.setCarried(new ItemStack(ModItems.SECOND_APERTURE_GU_1.get()));

        menu.clicked(1, 0, ClickType.PICKUP, player);

        helper.assertTrue(ApertureStorageService.getItems(player, ApertureData.PRIMARY).get(1)
                .is(ModItems.SECOND_APERTURE_GU_1.get()), "legacy overload replacement was blocked");
        helper.assertValueEqual(ApertureStorageService.load(player, ApertureData.PRIMARY), 290,
                "legacy overload reduced load");
        helper.assertTrue(menu.getCarried().is(ModItems.SECOND_APERTURE_GU_5.get()),
                "legacy overload kept replaced gu on cursor");
        helper.succeed();
    }

    @GameTest(template = "empty9x9x9")
    public static void vitalMouseSwapOverLoadKeepsBothGu(GameTestHelper helper) {
        ItemStack vital = GameTestGu.refined(ModItems.LIQUOR_WORM_1.get(), 3);
        ServerPlayer player = fullVitalPlayer(helper, vital);
        ItemStack heavier = GameTestGu.refined(ModItems.FOUR_FLAVORS_LIQUOR_WORM_2.get(), 3);
        VitalGuMenu menu = openVital(player);
        menu.setCarried(heavier.copy());

        menu.clicked(VitalGuMenu.VITAL_SLOT, 0, ClickType.PICKUP, player);

        assertVitalKept(helper, player, menu, vital);
        helper.assertTrue(ItemStack.matches(menu.getCarried(), heavier), "over-load mouse swap took the heavier gu");
        helper.succeed();
    }

    @GameTest(template = "empty9x9x9")
    public static void vitalKeySwapOverLoadKeepsBothGu(GameTestHelper helper) {
        ItemStack vital = GameTestGu.refined(ModItems.LIQUOR_WORM_1.get(), 3);
        ServerPlayer player = fullVitalPlayer(helper, vital);
        ItemStack heavier = GameTestGu.refined(ModItems.FOUR_FLAVORS_LIQUOR_WORM_2.get(), 3);
        player.getInventory().setItem(0, heavier.copy());
        VitalGuMenu menu = openVital(player);

        menu.clicked(VitalGuMenu.VITAL_SLOT, 0, ClickType.SWAP, player);

        assertVitalKept(helper, player, menu, vital);
        helper.assertTrue(ItemStack.matches(player.getInventory().getItem(0), heavier),
                "over-load key swap took the heavier gu");
        helper.succeed();
    }

    @GameTest(template = "empty9x9x9")
    public static void vitalSlotTakesNoElderGu(GameTestHelper helper) {
        Slot slot = openVital(awakenedMortal(helper)).getSlot(VitalGuMenu.VITAL_SLOT);

        helper.assertFalse(slot.mayPlace(GameTestGu.refined(ModItems.PRIMEVAL_ELDER_GU_1.get(), 3)),
                "the vital slot took a Primeval Elder Gu");
        helper.assertTrue(slot.mayPlace(GameTestGu.refined(ModItems.LITTLE_LIGHT_GU_1.get(), 2)),
                "the vital slot refused a plain Little Light Gu");
        helper.succeed();
    }

    @GameTest(template = "empty9x9x9")
    public static void vitalMouseSwapWithinLoadReplacesVital(GameTestHelper helper) {
        ItemStack vital = GameTestGu.refined(ModItems.LIQUOR_WORM_1.get(), 3);
        ServerPlayer player = fullVitalPlayer(helper, vital);
        VitalGuMenu menu = openVital(player);
        menu.setCarried(GameTestGu.refined(ModItems.FLOWER_BOAR_GU_1.get(), 3));

        menu.clicked(VitalGuMenu.VITAL_SLOT, 0, ClickType.PICKUP, player);

        helper.assertTrue(ApertureStorageService.getVital(player, ApertureData.PRIMARY)
                .is(ModItems.FLOWER_BOAR_GU_1.get()), "equal-load vital swap was refused");
        helper.assertTrue(menu.getCarried().is(ModItems.LIQUOR_WORM_1.get()) && menu.getCarried().getCount() == 1,
                "replaced vital gu missing from the cursor");
        helper.assertTrue(!VitalGuState.isVital(menu.getCarried()), "the replaced vital gu kept its mark");
        helper.assertValueEqual(ApertureStorageService.load(player, ApertureData.PRIMARY),
                ApertureStorageService.MAX_LOAD, "equal-load vital swap load");
        helper.succeed();
    }

    @GameTest(template = "empty9x9x9")
    public static void vitalEmptyHandTakesTheVitalOut(GameTestHelper helper) {
        ItemStack vital = GameTestGu.refined(ModItems.LIQUOR_WORM_1.get(), 3);
        ServerPlayer player = fullVitalPlayer(helper, vital);
        VitalGuMenu menu = openVital(player);

        menu.clicked(VitalGuMenu.VITAL_SLOT, 0, ClickType.PICKUP, player);

        helper.assertTrue(ApertureStorageService.getVital(player, ApertureData.PRIMARY).isEmpty(),
                "an empty-hand click left the vital gu in the slot");
        helper.assertTrue(menu.getCarried().is(ModItems.LIQUOR_WORM_1.get()), "the taken vital gu is not on the cursor");
        helper.assertTrue(ApertureStorageService.load(player, ApertureData.PRIMARY) < ApertureStorageService.MAX_LOAD,
                "taking the vital gu out kept its load");
        helper.assertValueEqual(menu.getLoad(), ApertureStorageService.load(player, ApertureData.PRIMARY),
                "the synced load after taking the vital gu out");
        helper.succeed();
    }

    @GameTest(template = "empty9x9x9")
    public static void vitalShiftMoveBindsTheGu(GameTestHelper helper) {
        ServerPlayer player = awakenedMortal(helper);
        player.getInventory().setItem(0, GameTestGu.refined(ModItems.FLOWER_BOAR_GU_1.get(), 3));
        VitalGuMenu menu = openVital(player);

        menu.clicked(FIRST_HOTBAR_SLOT, 0, ClickType.QUICK_MOVE, player);

        ItemStack bound = ApertureStorageService.getVital(player, ApertureData.PRIMARY);
        helper.assertTrue(bound.is(ModItems.FLOWER_BOAR_GU_1.get()), "shift move did not reach the vital slot");
        helper.assertTrue(VitalGuState.isCurrentVital(bound, player), "the shift-moved gu was not bound");
        helper.assertTrue(player.getInventory().getItem(0).isEmpty(), "shift move left a copy in the hotbar");
        helper.assertTrue(ApertureService.getAperture(player, ApertureData.PRIMARY).primaryPath() == GuPath.STRENGTH,
                "the new vital gu did not set the primary path");
        helper.succeed();
    }

    @GameTest(template = "empty9x9x9")
    public static void vitalViewFollowsTheHeartbeat(GameTestHelper helper) {
        ItemStack vital = GameTestGu.refined(ModItems.LIQUOR_WORM_1.get(), 3);
        ServerPlayer player = fullVitalPlayer(helper, vital);
        VitalGuMenu menu = openVital(player);
        ApertureStorageService.setVital(player, ApertureData.PRIMARY, ItemStack.EMPTY);

        player.tickCount = Heartbeat.HEARTBEAT_TICKS * 10;
        Heartbeat.beat(player);

        helper.assertTrue(menu.getSlot(VitalGuMenu.VITAL_SLOT).getItem().isEmpty(),
                "the open vital view kept a gu the store no longer holds");
        player.containerMenu = player.inventoryMenu;
        helper.succeed();
    }

    @GameTest(template = "empty9x9x9")
    public static void vitalSlotsSitInsideTheFrame(GameTestHelper helper) {
        VitalGuMenu menu = openVital(awakenedMortal(helper));

        for (Slot slot : menu.slots) {
            helper.assertTrue(slot.x >= 0 && slot.y >= 0 && slot.x + ITEM_SIZE <= VitalGuMenu.WIDTH
                    && slot.y + ITEM_SIZE <= VitalGuMenu.HEIGHT, "slot " + slot.index + " sits outside the frame");
        }
        helper.succeed();
    }

    @GameTest(template = "empty9x9x9")
    public static void storageCloseKeepsHeartbeatUpkeep(GameTestHelper helper) {
        ServerPlayer player = mintingLotusPlayer(helper);
        ApertureStorageMenu menu = openStorage(player);

        serverTicks(player, Ticks.SECOND);
        helper.assertTrue(storedElderStones(player) > ELDER_STONES, "heartbeat did not mint into the stored elder");
        menu.removed(player);

        helper.assertTrue(storedElderStones(player) > ELDER_STONES, "closing the menu undid the heartbeat upkeep");
        helper.succeed();
    }

    @GameTest(template = "empty9x9x9")
    public static void storageClickKeepsHeartbeatUpkeep(GameTestHelper helper) {
        ServerPlayer player = mintingLotusPlayer(helper);
        ApertureStorageMenu menu = openStorage(player);

        serverTicks(player, Ticks.SECOND);
        menu.setCarried(new ItemStack(ModItems.SECOND_APERTURE_GU_1.get()));
        menu.clicked(2, 0, ClickType.PICKUP, player);

        helper.assertTrue(storedElderStones(player) > ELDER_STONES, "a slot click undid the heartbeat upkeep");
        helper.assertTrue(ApertureStorageService.getItems(player, ApertureData.PRIMARY).get(2)
                .is(ModItems.SECOND_APERTURE_GU_1.get()), "the click after the heartbeat was not stored");
        helper.succeed();
    }

    @GameTest(template = "empty9x9x9")
    public static void storedLotusStonesSurviveTheDayTurn(GameTestHelper helper) {
        ServerPlayer player = wormPlayer(helper);
        List<ItemStack> stored = new ArrayList<>(ApertureStorageService.getItems(player, ApertureData.PRIMARY));
        stored.add(GameTestGu.refined(ModItems.HEAVENLY_ESSENCE_TREASURE_LOTUS_GU_3.get(), 3));
        stored.add(GameTestGu.refined(ModItems.PRIMEVAL_ELDER_GU_1.get(), 3));
        PlayerData.get(player).setApertureStorage(ApertureStorage.DEFAULT.with(ApertureData.PRIMARY, stored));

        GuHeartbeat.tickPassive(player);
        GuHeartbeat.tickUpkeep(player, 1L, false);

        List<ItemStack> after = ApertureStorageService.getItems(player, ApertureData.PRIMARY);
        helper.assertValueEqual(GameTestGu.hunger(after.get(0)), WORM_FULL, "the worm's feeding was lost");
        helper.assertTrue(Storage.getStored(after.get(2)) > 0L,
                "stones the lotus minted into the stored elder were written over");
        helper.succeed();
    }

    @GameTest(template = "empty9x9x9", batch = DAY_TURN_BATCH)
    public static void aStoredLotusPaysOnceInTheBeatThatTurnsTheDay(GameTestHelper helper) {
        ServerPlayer lotus = lotusAndElderPlayer(helper, "gzr-lotus-day-turn", true);
        ServerPlayer plain = lotusAndElderPlayer(helper, "gzr-lotus-day-turn-plain", false);
        ServerLevel overworld = helper.getLevel().getServer().overworld();
        long before = overworld.getDayTime();
        try {
            for (ServerPlayer player : List.of(lotus, plain)) {
                BodyService.tickAging(player);
                ApertureEssenceService.set(player, ApertureData.PRIMARY, 0L);
            }
            overworld.setDayTime((before / Ticks.DAY + 1L) * Ticks.DAY);
            for (ServerPlayer player : List.of(lotus, plain)) {
                player.tickCount = 2 * Heartbeat.HEARTBEAT_TICKS;
                Heartbeat.beat(player);
            }
        } finally {
            overworld.setDayTime(before);
        }

        long regen = LotusYield.getEssenceRegen(ApertureEssenceService.getMaxEssence(lotus));
        helper.assertTrue(regen > 0L, "the lotus holder's pool is too small to show the 5% regen");
        helper.assertValueEqual(ApertureEssenceService.getCurrentEssence(lotus),
                ApertureEssenceService.getCurrentEssence(plain) + regen,
                "the day-turn beat paid the lotus essence other than once");
        helper.assertValueEqual(storedElderStones(lotus), ELDER_STONES + 1L,
                "the day-turn beat minted other than one stone into the stored elder");
        helper.assertValueEqual(storedElderStones(plain), ELDER_STONES, "the elder gained stones with no lotus");
        helper.succeed();
    }

    @GameTest(template = "empty9x9x9")
    public static void aVitalGuEatsAtTheRolloverAndKeepsItsBinding(GameTestHelper helper) {
        ServerPlayer player = awakenedMortal(helper);
        ItemStack vital = GameTestGu.refined(ModItems.LIQUOR_WORM_1.get(), 1);
        VitalGuState.bind(vital, player, ApertureData.PRIMARY);
        PlayerData.get(player).setApertureStorage(
                ApertureStorage.DEFAULT.withVital(ApertureData.PRIMARY, vital.copy()));
        ApertureStorageService.adoptVital(player, ApertureData.PRIMARY, vital);
        ItemStack liquor = new ItemStack(ModItems.LIQUOR.get(), 16);
        player.getInventory().setItem(9, liquor);
        int kind = ApertureService.get(player).getKindAt(ApertureData.PRIMARY);
        long token = ApertureStorageService.getVitalToken(player, kind);
        GuPath path = ApertureService.getAperture(player, ApertureData.PRIMARY).primaryPath();

        GuHeartbeat.tickUpkeep(player, 1L, false);

        ItemStack after = ApertureStorageService.getVital(player, ApertureData.PRIMARY);
        helper.assertValueEqual(GameTestGu.hunger(after), WORM_FULL, "the vital worm was not fed back to full");
        helper.assertTrue(liquor.getCount() < 16, "the vital worm ate nothing from the holder's bag");
        helper.assertTrue(VitalGuState.isCurrentVital(after, player), "the upkeep write unbound the vital gu");
        helper.assertValueEqual(ApertureStorageService.getVitalToken(player, kind), token,
                "the upkeep write changed the vital token");
        helper.assertTrue(ApertureService.getAperture(player, ApertureData.PRIMARY).primaryPath() == path,
                "the upkeep write changed the primary path");
        helper.succeed();
    }

    @GameTest(template = "empty9x9x9")
    public static void aWildStoredGuEatsAndSettlesNothing(GameTestHelper helper) {
        ServerPlayer player = awakenedMortal(helper);
        ItemStack wild = new ItemStack(ModItems.WHITE_BOAR_GU_1.get());
        PlayerData.get(player).setApertureStorage(ApertureStorage.DEFAULT.with(ApertureData.PRIMARY, List.of(wild)));
        ItemStack pork = new ItemStack(Items.PORKCHOP, 5);
        player.getInventory().setItem(9, pork);

        GuHeartbeat.tickUpkeep(player, 1L, false);

        ItemStack after = ApertureStorageService.getItems(player, ApertureData.PRIMARY).getFirst();
        helper.assertTrue(ItemStack.matches(wild, after), "a wild stored gu was changed by the rollover");
        helper.assertValueEqual(pork.getCount(), 5, "a wild stored gu ate");
        helper.succeed();
    }

    private static ServerPlayer fullVitalPlayer(GameTestHelper helper, ItemStack vital) {
        ServerPlayer player = awakenedMortal(helper);
        VitalGuState.bind(vital, player, ApertureData.PRIMARY);
        List<ItemStack> stored = fifthRank(FIFTH_RANK_FULL - 1);
        stored.add(new ItemStack(ModItems.SECOND_APERTURE_GU_4.get()));
        stored.add(new ItemStack(ModItems.SECOND_APERTURE_GU_3.get()));
        stored.add(new ItemStack(ModItems.SECOND_APERTURE_GU_2.get()));
        stored.add(new ItemStack(ModItems.SECOND_APERTURE_GU_1.get()));
        PlayerData.get(player).setApertureStorage(ApertureStorage.DEFAULT.with(ApertureData.PRIMARY, stored)
                .withVital(ApertureData.PRIMARY, vital.copy()));
        ApertureStorageService.adoptVital(player, ApertureData.PRIMARY, vital);
        helper.assertValueEqual(ApertureStorageService.load(player, ApertureData.PRIMARY),
                ApertureStorageService.MAX_LOAD, "full aperture setup load");
        return player;
    }

    private static void assertVitalKept(GameTestHelper helper, ServerPlayer player, VitalGuMenu menu,
                                        ItemStack vital) {
        helper.assertTrue(ItemStack.matches(ApertureStorageService.getVital(player, ApertureData.PRIMARY), vital),
                "over-load swap replaced the vital gu");
        helper.assertTrue(ItemStack.matches(menu.getSlot(VitalGuMenu.VITAL_SLOT).getItem(), vital),
                "over-load swap left the vital slot out of sync");
        helper.assertValueEqual(ApertureStorageService.load(player, ApertureData.PRIMARY),
                ApertureStorageService.MAX_LOAD, "over-load swap changed the load");
        helper.assertTrue(!menu.getCarried().is(vital.getItem())
                        && player.getInventory().countItem(vital.getItem()) == 0,
                "over-load swap copied the vital gu");
    }

    // A Liquor Worm short of its 2 days, with food in the holder's bag to eat at the rollover.
    private static ServerPlayer wormPlayer(GameTestHelper helper) {
        ServerPlayer player = awakenedMortal(helper);
        ItemStack worm = GameTestGu.refined(ModItems.LIQUOR_WORM_1.get(), 1);
        PlayerData.get(player).setApertureStorage(ApertureStorage.DEFAULT.with(ApertureData.PRIMARY, List.of(worm)));
        player.getInventory().setItem(9, new ItemStack(ModItems.LIQUOR.get(), 16));
        return player;
    }

    // A stored lotus mints into the stored Elder Gu every heartbeat, day rollover or not: a write the menu must keep.
    private static ServerPlayer mintingLotusPlayer(GameTestHelper helper) {
        ServerPlayer player = awakenedMortal(helper);
        ItemStack elder = GameTestGu.elder((int) ELDER_STONES);
        ItemStack lotus = GameTestGu.refined(ModItems.HEAVENLY_ESSENCE_TREASURE_LOTUS_GU_3.get(), 3);
        PlayerData.get(player).setApertureStorage(ApertureStorage.DEFAULT.with(ApertureData.PRIMARY,
                List.of(elder, lotus)));
        return player;
    }

    // A stored Elder Gu with a stored lotus after it, or the Elder Gu alone as the control.
    private static ServerPlayer lotusAndElderPlayer(GameTestHelper helper, String name, boolean withLotus) {
        ServerPlayer player = GameTestPlayers.survival(helper, name).at(GameTestPlayers.STAND);
        ApertureService.awaken(player, 80);
        List<ItemStack> stored = new ArrayList<>(List.of(GameTestGu.elder((int) ELDER_STONES)));
        if (withLotus) stored.add(GameTestGu.refined(ModItems.HEAVENLY_ESSENCE_TREASURE_LOTUS_GU_3.get()));
        PlayerData.get(player).setApertureStorage(ApertureStorage.DEFAULT.with(ApertureData.PRIMARY, stored));
        return player;
    }

    private static long storedElderStones(ServerPlayer player) {
        return Storage.getStored(ApertureStorageService.getItems(player, ApertureData.PRIMARY).getFirst());
    }

    private static List<ItemStack> fifthRank(int count) {
        List<ItemStack> stacks = new ArrayList<>();
        for (int i = 0; i < count; i++) stacks.add(new ItemStack(ModItems.SECOND_APERTURE_GU_5.get()));
        return stacks;
    }

    private static int storedCount(ServerPlayer player, int aperture) {
        return ApertureStorageService.getItems(player, aperture).stream().mapToInt(ItemStack::getCount).sum();
    }
}
