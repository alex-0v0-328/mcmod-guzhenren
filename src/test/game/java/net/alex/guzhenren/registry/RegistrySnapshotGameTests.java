package net.alex.guzhenren.registry;

import java.util.List;
import net.alex.guzhenren.Guzhenren;
import net.alex.guzhenren.block.SpiritSpringBlock;
import net.alex.guzhenren.gameplay.aperture.Rank;
import net.alex.guzhenren.gameplay.path.GuPath;
import net.alex.guzhenren.item.AdvancementIconItem;
import net.alex.guzhenren.item.BookletItem;
import net.alex.guzhenren.item.armor.ClothingItem;
import net.alex.guzhenren.item.gu.MortalGuItem;
import net.alex.guzhenren.item.gu.killingmove.KillingMoveBookItem;
import net.alex.guzhenren.item.material.GuMaterialItem;
import net.alex.guzhenren.refinement.GuRecipeItem;
import net.alex.guzhenren.registry.item.ModItems;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.BucketItem;
import net.minecraft.world.item.Item;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import static net.alex.guzhenren.gametest.UnitAsserts.assertEquals;
import static net.alex.guzhenren.gametest.UnitAsserts.assertTrue;

/**
 * ModItems 注册的物品类别（测试运行时解析）：蛊 {@code MortalGuItem}、蛊材 {@code GuMaterialItem}、流体物品
 * （元泉[Spirit Spring]方块物品、纯水桶）、进度图标、杀招[Killing Move]书、书册、钢锭、钢块、知心草籽、蓝度草籽、黑土耕地；
 * 不钉总数：内容常增删，{@code WikiItemsGameTests} 已对到文档分组，凡蛊由 {@code GuTagTableGameTests} 的蛊表逐只覆盖。
 * <ul>
 *   <li>蛊虫框架大改造获批的 ID 改动：四转铁皮蛊改精铁皮蛊 {@code essence_iron_skin_gu_4}、四转铜皮蛊改古铜皮蛊
 *       {@code ancient_bronze_skin_gu_4}、杀招书改 {@code mortal_killing_move_little_light_amplify}；新 ID 已注册为原类别，
 *       旧 ID 不再注册（不兼容旧档）。</li>
 * </ul>
 */

@GameTestHolder(Guzhenren.MOD_ID)
@PrefixGameTestTemplate(false)
public final class RegistrySnapshotGameTests {

    private RegistrySnapshotGameTests() {}

    @GameTest(template = "empty9x9x9")
    public static void itemClassesArePinned(GameTestHelper helper) {
        for (Holder<Item> holder : ModItems.ITEMS.getEntries()) {
            Item item = holder.value();
            assertTrue(item instanceof MortalGuItem || item instanceof GuMaterialItem
                            || item instanceof BlockItem blockItem
                            && blockItem.getBlock() instanceof SpiritSpringBlock
                            || item instanceof BucketItem || item instanceof AdvancementIconItem
                            || item instanceof KillingMoveBookItem || item instanceof BookletItem
                            || item instanceof GuRecipeItem || item instanceof ClothingItem
                            || item == ModItems.STEEL_INGOT.get() || item == ModItems.STEEL_BLOCK.get()
                            || item == ModItems.INTIMATE_GRASS_SEEDS.get()
                            || item == ModItems.BLUE_DEGREE_GRASS_SEEDS.get()
                            || item == ModItems.BLACK_SOIL_FARMLAND.get(),
                    () -> "unexpected item class: " + item);
        }
        helper.succeed();
    }

    @GameTest(template = "empty9x9x9")
    public static void theApprovedRenamesAreInTheRegistry(GameTestHelper helper) {
        for (String renamed : List.of("essence_iron_skin_gu_4", "ancient_bronze_skin_gu_4",
                "mortal_killing_move_little_light_amplify")) {
            assertTrue(BuiltInRegistries.ITEM.containsKey(Guzhenren.id(renamed)), () -> renamed + " is not registered");
        }
        for (String gone : List.of("iron_skin_gu_4", "bronze_skin_gu_4", "killing_move_mortal_little_light_amplify")) {
            assertTrue(!BuiltInRegistries.ITEM.containsKey(Guzhenren.id(gone)), () -> gone + " is still registered");
        }
        helper.succeed();
    }

    @GameTest(template = "empty9x9x9")
    public static void theRenamedItemsKeepTheirClassAndRank(GameTestHelper helper) {
        MortalGuItem iron = (MortalGuItem) ModItems.ESSENCE_IRON_SKIN_GU_4.get();
        MortalGuItem bronze = (MortalGuItem) ModItems.ANCIENT_BRONZE_SKIN_GU_4.get();
        assertEquals(Rank.FOUR, iron.getGuProperties().getRank());
        assertEquals(Rank.FOUR, bronze.getGuProperties().getRank());
        assertEquals(GuPath.METAL, iron.getPath());
        assertEquals(GuPath.METAL, bronze.getPath());
        assertTrue(ModItems.MORTAL_KILLING_MOVE_LITTLE_LIGHT_AMPLIFY.get() instanceof KillingMoveBookItem);
        assertEquals(Guzhenren.id("mortal_killing_move_little_light_amplify"),
                ModItems.MORTAL_KILLING_MOVE_LITTLE_LIGHT_AMPLIFY.getId());
        helper.succeed();
    }
}
