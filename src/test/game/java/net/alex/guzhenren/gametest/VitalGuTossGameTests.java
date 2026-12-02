package net.alex.guzhenren.gametest;

import java.util.List;
import net.alex.guzhenren.Guzhenren;
import net.alex.guzhenren.gameplay.aperture.ApertureData;
import net.alex.guzhenren.gameplay.aperture.storage.ApertureStorageService;
import net.alex.guzhenren.item.gu.stack.VitalGuState;
import net.alex.guzhenren.registry.item.ModItems;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import static net.alex.guzhenren.gametest.GameTestApertures.awakenedMortal;

/**
 * 本命蛊可丢弃：Q 键与容器界面外拖出都让它落地，落地后仍是主人的现任本命蛊且永不自然消失。只数本测试玩家的本命蛊：相邻
 * 测试的掉落物可能落进范围。
 */

@GameTestHolder(Guzhenren.MOD_ID)
@PrefixGameTestTemplate(false)
public final class VitalGuTossGameTests {
    private static final int UNLIMITED_AGE = Short.MIN_VALUE;

    private VitalGuTossGameTests() {}

    @GameTest(template = "empty9x9x9")
    public static void vitalGuLeavesTheHotbarOnTheDropKey(GameTestHelper helper) {
        ServerPlayer player = awakenedMortal(helper);
        player.getInventory().selected = 0;
        player.getInventory().setItem(0, boundVital(player));

        player.drop(false);

        helper.assertTrue(player.getInventory().getItem(0).isEmpty(), "the drop key kept the vital gu in the hotbar");
        assertDroppedVital(helper, player);
        helper.succeed();
    }

    @GameTest(template = "empty9x9x9")
    public static void vitalGuLeavesTheCursorOutsideAScreen(GameTestHelper helper) {
        ServerPlayer player = awakenedMortal(helper);
        player.inventoryMenu.setCarried(boundVital(player));

        player.inventoryMenu.clicked(AbstractContainerMenu.SLOT_CLICKED_OUTSIDE, 0, ClickType.PICKUP, player);

        helper.assertTrue(player.inventoryMenu.getCarried().isEmpty() && player.getInventory().isEmpty(),
                "a toss outside the screen put the vital gu back");
        assertDroppedVital(helper, player);
        helper.succeed();
    }

    private static ItemStack boundVital(ServerPlayer player) {
        ItemStack vital = GameTestGu.refined(ModItems.LIQUOR_WORM_1.get(), 3);
        VitalGuState.bind(vital, player, ApertureData.PRIMARY);
        ApertureStorageService.adoptVital(player, ApertureData.PRIMARY, vital);
        return vital;
    }

    private static void assertDroppedVital(GameTestHelper helper, ServerPlayer player) {
        List<ItemEntity> drops = helper.getLevel().getEntitiesOfClass(ItemEntity.class,
                player.getBoundingBox().inflate(4.0D), drop -> drop.getItem().is(ModItems.LIQUOR_WORM_1.get())
                        && VitalGuState.isCurrentVital(drop.getItem(), player));
        helper.assertValueEqual(drops.size(), 1, "dropped vital gu");
        ItemEntity drop = drops.getFirst();
        helper.assertTrue(VitalGuState.isCurrentVital(drop.getItem(), player), "the dropped gu lost its vital binding");
        helper.assertValueEqual(drop.getAge(), UNLIMITED_AGE, "the dropped vital gu can despawn");
        drop.discard();
    }
}
