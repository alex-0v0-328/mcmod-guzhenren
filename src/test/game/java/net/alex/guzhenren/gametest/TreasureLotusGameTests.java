package net.alex.guzhenren.gametest;

import net.alex.guzhenren.Guzhenren;
import net.alex.guzhenren.gameplay.aperture.ApertureData;
import net.alex.guzhenren.gameplay.aperture.ApertureEssenceService;
import net.alex.guzhenren.gameplay.aperture.Rank;
import net.alex.guzhenren.item.gu.engine.passive.GuHeartbeat;
import net.alex.guzhenren.item.gu.form.resource.LotusYield;
import net.alex.guzhenren.item.gu.form.resource.Storage;
import net.alex.guzhenren.registry.item.ModItems;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import static net.alex.guzhenren.gametest.GameTestGu.inSlot;
import static net.alex.guzhenren.gametest.UnitAsserts.assertEquals;

/**
 * 三转天元宝莲[Heavenly Essence Treasure Lotus Gu]的被动产出（经 {@code GuHeartbeat.tickPassive}）。
 * <ul>
 *   <li>已炼化的宝莲随身时每拍回复最大真元的 5%、产出 1 块元石[Primeval Stone]；两只各算各的，叠加。</li>
 *   <li>元石先存进随身已炼化的元老蛊[Primeval Elder Gu]，没有时放进主背包。</li>
 *   <li>未炼化（野生）的宝莲不产出。</li>
 * </ul>
 */

@GameTestHolder(Guzhenren.MOD_ID)
@PrefixGameTestTemplate(false)
public final class TreasureLotusGameTests {

    private static final int BAG_SLOT = 9;

    private TreasureLotusGameTests() {}

    @GameTest(template = "empty9x9x9")
    public static void aRefinedLotusRestoresFivePercentAndYieldsOneStoneABeat(GameTestHelper helper) {
        ServerPlayer player = drained(helper);
        inSlot(player, BAG_SLOT, ModItems.HEAVENLY_ESSENCE_TREASURE_LOTUS_GU_3.get());
        long regen = LotusYield.getEssenceRegen(ApertureEssenceService.getMaxEssence(player));

        GuHeartbeat.tickPassive(player);

        assertEquals(regen, ApertureEssenceService.getCurrentEssence(player), "not 5% of the maximum essence");
        assertEquals(1, stones(player), "the lotus did not yield one stone");
        helper.succeed();
    }

    @GameTest(template = "empty9x9x9")
    public static void twoLotusesEachYieldTheirOwn(GameTestHelper helper) {
        ServerPlayer player = drained(helper);
        inSlot(player, BAG_SLOT, ModItems.HEAVENLY_ESSENCE_TREASURE_LOTUS_GU_3.get());
        inSlot(player, BAG_SLOT + 1, ModItems.HEAVENLY_ESSENCE_TREASURE_LOTUS_GU_3.get());
        long regen = LotusYield.getEssenceRegen(ApertureEssenceService.getMaxEssence(player));

        GuHeartbeat.tickPassive(player);

        assertEquals(2L * regen, ApertureEssenceService.getCurrentEssence(player), "the lotuses did not stack");
        assertEquals(2, stones(player), "the lotuses did not stack their stones");
        helper.succeed();
    }

    @GameTest(template = "empty9x9x9")
    public static void theStoneGoesIntoACarriedElderGuFirst(GameTestHelper helper) {
        ServerPlayer player = drained(helper);
        inSlot(player, BAG_SLOT, ModItems.HEAVENLY_ESSENCE_TREASURE_LOTUS_GU_3.get());
        ItemStack elder = GameTestGu.elder(0);
        player.getInventory().setItem(BAG_SLOT + 1, elder);

        GuHeartbeat.tickPassive(player);

        assertEquals(1L, Storage.getStored(player.getInventory().getItem(BAG_SLOT + 1)),
                "the stone skipped the Primeval Elder Gu");
        assertEquals(0, stones(player), "a loose stone was given beside the Primeval Elder Gu");
        helper.succeed();
    }

    @GameTest(template = "empty9x9x9")
    public static void aWildLotusYieldsNothing(GameTestHelper helper) {
        ServerPlayer player = drained(helper);
        player.getInventory().setItem(BAG_SLOT, new ItemStack(ModItems.HEAVENLY_ESSENCE_TREASURE_LOTUS_GU_3.get()));

        GuHeartbeat.tickPassive(player);

        assertEquals(0L, ApertureEssenceService.getCurrentEssence(player), "a wild lotus restored essence");
        assertEquals(0, stones(player), "a wild lotus yielded a stone");
        helper.succeed();
    }

    private static int stones(ServerPlayer player) {
        return player.getInventory().countItem(ModItems.PRIMEVAL_STONE.get());
    }

    private static ServerPlayer drained(GameTestHelper helper) {
        ServerPlayer player = GameTestGu.awakened(
                GameTestPlayers.survival(helper, "gzr-treasure-lotus-gametest").onGround(), Rank.THREE);
        ApertureEssenceService.set(player, ApertureData.PRIMARY, 0L);
        assertEquals(0L, ApertureEssenceService.getCurrentEssence(player), "the essence was not drained");
        return player;
    }
}
