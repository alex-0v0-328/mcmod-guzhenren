package net.alex.guzhenren.gametest;

import java.util.ArrayList;
import java.util.List;
import net.alex.guzhenren.Guzhenren;
import net.alex.guzhenren.gameplay.aperture.ApertureData;
import net.alex.guzhenren.gameplay.aperture.storage.ApertureStorageService;
import net.alex.guzhenren.gameplay.data.PlayerData;
import net.alex.guzhenren.gameplay.dimension.TossStashData;
import net.alex.guzhenren.item.gu.stack.VitalGuState;
import net.alex.guzhenren.registry.item.ModItems;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.living.LivingDropsEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import static net.alex.guzhenren.gametest.GameTestApertures.awakenedMortal;

/**
 * 本命蛊随主人身死：非保留物品栏死亡时掉落物、末影箱与宝黄天暂存里的现任本命蛊消亡，主人自己的旧本命标记清除；保留物品栏
 * 死亡不动本命蛊。
 */

@GameTestHolder(Guzhenren.MOD_ID)
@PrefixGameTestTemplate(false)
public final class VitalGuDeathGameTests {

    private VitalGuDeathGameTests() {}

    @GameTest(template = "empty9x9x9")
    public static void carriedVitalGuDiesWithItsOwner(GameTestHelper helper) {
        ServerPlayer player = awakenedMortal(helper);
        ItemStack vital = takenOutVital(helper, player);
        ItemStack stale = GameTestGu.refined(ModItems.WHITE_BOAR_GU_1.get(), 3);
        VitalGuState.bind(stale, player, ApertureData.PRIMARY);
        ItemStack plain = GameTestGu.refined(ModItems.WHITE_BOAR_GU_1.get(), 3);
        List<ItemEntity> drops = new ArrayList<>();
        for (ItemStack stack : List.of(vital, stale, plain)) {
            drops.add(new ItemEntity(helper.getLevel(), player.getX(), player.getY(), player.getZ(), stack));
        }

        NeoForge.EVENT_BUS.post(new LivingDropsEvent(player, player.damageSources().genericKill(), drops, true));

        helper.assertTrue(drops.stream().noneMatch(drop -> drop.getItem().is(ModItems.LIQUOR_WORM_1.get())),
                "the vital gu dropped from its dead owner");
        helper.assertValueEqual(drops.size(), 2, "drops left beside the vital gu");
        helper.assertTrue(drops.stream().noneMatch(drop -> VitalGuState.isVital(drop.getItem())),
                "a stale vital mark outlived its owner");
        helper.succeed();
    }

    @GameTest(template = "empty9x9x9")
    public static void storedVitalGuDiesWithItsOwner(GameTestHelper helper) {
        ServerPlayer player = awakenedMortal(helper);
        ItemStack vital = takenOutVital(helper, player);
        player.getEnderChestInventory().setItem(0, vital.copy());
        PlayerData.get(player).setTossStash(TossStashData.DEFAULT.with(vital.copy()));

        ServerPlayer reborn = GameTestPlayers.respawn(helper, player, true, false);

        helper.assertTrue(reborn.getEnderChestInventory().isEmpty(), "the vital gu outlived its owner in the ender chest");
        helper.assertTrue(PlayerData.get(reborn).getTossStash().isEmpty(), "the vital gu outlived its owner in the stash");
        helper.succeed();
    }

    @GameTest(template = "empty9x9x9")
    public static void keptInventoryDeathKeepsTheVitalGu(GameTestHelper helper) {
        ServerPlayer player = awakenedMortal(helper);
        player.getEnderChestInventory().setItem(0, takenOutVital(helper, player));

        ServerPlayer reborn = GameTestPlayers.respawn(helper, player, true, true);

        helper.assertTrue(VitalGuState.isCurrentVital(reborn.getEnderChestInventory().getItem(0), reborn),
                "a kept-inventory death took the vital gu");
        helper.succeed();
    }

    // The player's report: bound in the vital slot, then taken back out of it.
    private static ItemStack takenOutVital(GameTestHelper helper, ServerPlayer player) {
        ItemStack vital = GameTestGu.refined(ModItems.LIQUOR_WORM_1.get(), 3);
        VitalGuState.bind(vital, player, ApertureData.PRIMARY);
        ApertureStorageService.setVital(player, ApertureData.PRIMARY, vital.copy());
        ApertureStorageService.setVital(player, ApertureData.PRIMARY, ItemStack.EMPTY);
        helper.assertTrue(VitalGuState.isCurrentVital(vital, player), "the taken-out gu is no longer the vital gu");
        return vital;
    }
}
