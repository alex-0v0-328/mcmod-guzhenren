package net.alex.guzhenren;

import java.util.ArrayList;
import java.util.List;
import net.alex.guzhenren.registry.item.ModItems;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import static net.alex.guzhenren.gametest.UnitAsserts.assertEquals;
import static net.alex.guzhenren.gametest.UnitAsserts.assertFalse;

@GameTestHolder(Guzhenren.MOD_ID)
@PrefixGameTestTemplate(false)
public final class StrengthPathBranchTooltipGameTests {

    private StrengthPathBranchTooltipGameTests() {}

    @GameTest(template = "empty9x9x9")
    public static void beastStrengthPhantomBranchIsShown(GameTestHelper helper) {
        for (Item item : List.of(ModItems.WHITE_BOAR_GU_1.get(), ModItems.BLACK_BOAR_GU_1.get(),
                ModItems.FLOWER_BOAR_GU_1.get(), ModItems.BEAR_STRENGTH_GU_1.get(), ModItems.TIGER_STRENGTH_GU_2.get(),
                ModItems.STONE_TURTLE_STRENGTH_GU_3.get(), ModItems.GALLOPING_HORSE_STRENGTH_GU_3.get(),
                ModItems.GREEN_BULL_LABOR_GU_3.get(), ModItems.BRUTE_FORCE_LONGHORN_BEETLE_GU_1.get())) {
            assertBranch(item, "guzhenren.enum.strength.strength_path_branch.beast_strength_phantom");
        }
        helper.succeed();
    }

    @GameTest(template = "empty9x9x9")
    public static void humanJunStrengthBranchIsShown(GameTestHelper helper) {
        for (Item item : List.of(ModItems.JIN_STRENGTH_GU_1.get(), ModItems.TENS_JIN_STRENGTH_GU_2.get(),
                ModItems.JUN_STRENGTH_GU_3.get(), ModItems.TENS_JUN_STRENGTH_GU_4.get())) {
            assertBranch(item, "guzhenren.enum.strength.strength_path_branch.human_jun_strength");
        }
        helper.succeed();
    }

    @GameTest(template = "empty9x9x9")
    public static void normalStrengthPathBranchIsHidden(GameTestHelper helper) {
        assertFalse(hasStrengthPathBranch(ModItems.ALL_OUT_EFFORT_GU_3.get()));
        helper.succeed();
    }

    @GameTest(template = "empty9x9x9")
    public static void nonStrengthPathGuNeverShowStrengthPathBranch(GameTestHelper helper) {
        assertFalse(hasStrengthPathBranch(ModItems.SECOND_WATCH_GU_4.get()));
        helper.succeed();
    }

    private static final String BRANCH_LINE = "guzhenren.display.gu_branch";

    private static boolean hasStrengthPathBranch(Item item) { return !branches(item).isEmpty(); }

    /** 提示框第 2 行（蛊名不算，「x转 x道 凡蛊」之下）是「力道 • 分支名」，且全框只有这一行。 */
    private static void assertBranch(Item item, String key) {
        assertEquals(List.of("1 guzhenren.enum.path.path.strength " + key), branches(item), item.toString());
    }

    /** 各分支行的「行号 流派键 分支键」。 */
    private static List<String> branches(Item item) {
        List<Component> tooltip = new ArrayList<>();
        item.appendHoverText(new ItemStack(item), Item.TooltipContext.EMPTY, tooltip, TooltipFlag.NORMAL);
        List<String> branches = new ArrayList<>();
        for (int i = 0; i < tooltip.size(); i++) {
            if (!(tooltip.get(i).getContents() instanceof TranslatableContents line)
                    || !line.getKey().equals(BRANCH_LINE)) continue;

            StringBuilder entry = new StringBuilder(String.valueOf(i));
            for (Object arg : line.getArgs()) {
                entry.append(' ').append(((TranslatableContents) ((Component) arg).getContents()).getKey());
            }
            branches.add(entry.toString());
        }
        return branches;
    }
}
