package net.alex.guzhenren.registry;

import java.util.List;
import net.alex.guzhenren.Guzhenren;
import net.alex.guzhenren.gameplay.aperture.Rank;
import net.alex.guzhenren.gameplay.path.GuPath;
import net.alex.guzhenren.item.gu.MortalGuItem;
import net.alex.guzhenren.registry.item.ModItems;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import static net.alex.guzhenren.gametest.UnitAsserts.assertEquals;
import static net.alex.guzhenren.gametest.UnitAsserts.assertTrue;

/**
 * 获批的物品注册 ID 改动（测试运行时解析）；物品归类与总数不在这里钉：内容常增删，{@code WikiItemsGameTests}
 * 已把每个注册物品对到文档分组，凡蛊由 {@code GuTagTableGameTests} 的蛊表逐只覆盖。
 * <ul>
 *   <li>蛊虫框架大改造获批的 ID 改动：四转铁皮蛊改精铁皮蛊 {@code essence_iron_skin_gu_4}、四转铜皮蛊改古铜皮蛊
 *       {@code ancient_bronze_skin_gu_4}；新 ID 已注册为原类别，旧 ID 不再注册（不兼容旧档）。</li>
 *   <li>蛊虫重建获批删除杀招[Killing Move]：杀招书新旧两个 ID 都不再注册。</li>
 * </ul>
 */

@GameTestHolder(Guzhenren.MOD_ID)
@PrefixGameTestTemplate(false)
public final class RegistrySnapshotGameTests {

    private RegistrySnapshotGameTests() {}

    @GameTest(template = "empty9x9x9")
    public static void theApprovedRenamesAreInTheRegistry(GameTestHelper helper) {
        for (String renamed : List.of("essence_iron_skin_gu_4", "ancient_bronze_skin_gu_4")) {
            assertTrue(BuiltInRegistries.ITEM.containsKey(Guzhenren.id(renamed)), () -> renamed + " is not registered");
        }
        for (String gone : List.of("iron_skin_gu_4", "bronze_skin_gu_4", "killing_move_mortal_little_light_amplify",
                "mortal_killing_move_little_light_amplify")) {
            assertTrue(!BuiltInRegistries.ITEM.containsKey(Guzhenren.id(gone)), () -> gone + " is still registered");
        }
        helper.succeed();
    }

    @GameTest(template = "empty9x9x9")
    public static void theRenamedItemsKeepTheirClassAndRank(GameTestHelper helper) {
        MortalGuItem iron = (MortalGuItem) ModItems.ESSENCE_IRON_SKIN_GU_4.get();
        MortalGuItem bronze = (MortalGuItem) ModItems.ANCIENT_BRONZE_SKIN_GU_4.get();
        assertEquals(Rank.FOUR, iron.getRow().getRank());
        assertEquals(Rank.FOUR, bronze.getRow().getRank());
        assertEquals(GuPath.METAL, iron.getPath());
        assertEquals(GuPath.METAL, bronze.getPath());
        helper.succeed();
    }
}
