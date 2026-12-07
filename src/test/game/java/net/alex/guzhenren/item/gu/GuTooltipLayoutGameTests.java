package net.alex.guzhenren.item.gu;

import java.util.List;
import net.alex.guzhenren.Guzhenren;
import net.alex.guzhenren.gametest.GameTestTooltips;
import net.alex.guzhenren.item.gu.engine.amplify.AmplifyEngine;
import net.alex.guzhenren.item.gu.engine.cast.ChannelFlow;
import net.alex.guzhenren.item.gu.row.GuRow;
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
import static net.alex.guzhenren.gametest.UnitAsserts.assertNotNull;
import static net.alex.guzhenren.gametest.UnitAsserts.assertTrue;

/**
 * 凡蛊提示框的版式（Alex 定，2026-12-07）：不按 Shift 时只有蛊名、「一转 力道 凡蛊」、有力道分支的「力道 • 分支名」、
 * 挂着增幅时「「功倍蛊」 N 倍增幅余下 K 次」与野生时「炼化进度 x/y」，四段示例逐字照 Alex 原文；按住 Shift 才追加
 * 标签行、饱食行与形态说明行（功倍蛊的倍数说明）。
 */

@GameTestHolder(Guzhenren.MOD_ID)
@PrefixGameTestTemplate(false)
public final class GuTooltipLayoutGameTests {

    private static final String TAG_LINE_RAISE = "guzhenren.enum.gu.raise.";
    private static final String SATIETY = "guzhenren.item.gu.satiety.";
    private static final String AMPLIFY_FACTOR = "guzhenren.item.gu.amplify_factor";

    private GuTooltipLayoutGameTests() {}

    @GameTest(template = "empty9x9x9")
    public static void theAmplifierReadsItsRankLineOnly(GameTestHelper helper) {
        assertEquals(List.of("二转功倍蛊", "二转 律道 凡蛊"), zhCn(refined(ModItems.AMPLIFY_EFFECT_GU_2.get())));
        helper.succeed();
    }

    @GameTest(template = "empty9x9x9")
    public static void theWhiteBoarReadsItsBranchUnderTheRankLine(GameTestHelper helper) {
        assertEquals(List.of("一转白豕蛊", "一转 力道 凡蛊", "力道 • 兽力虚影流"),
                zhCn(refined(ModItems.WHITE_BOAR_GU_1.get())));
        helper.succeed();
    }

    @GameTest(template = "empty9x9x9")
    public static void aWildWhiteBoarAddsItsRefineProgress(GameTestHelper helper) {
        ItemStack wild = new ItemStack(ModItems.WHITE_BOAR_GU_1.get());
        long cost = assertNotNull(GuRow.of(wild), () -> "the white boar has no row").getRefineEssence();
        assertEquals(List.of("野生·一转白豕蛊", "一转 力道 凡蛊", "力道 • 兽力虚影流", "炼化进度 0/" + cost), zhCn(wild));
        helper.succeed();
    }

    @GameTest(template = "empty9x9x9")
    public static void aChargedMoonlightReadsTheAmplifierLine(GameTestHelper helper) {
        ItemStack blade = refined(ModItems.MOONLIGHT_GU_1.get());
        assertTrue(AmplifyEngine.attach(new ItemStack(ModItems.AMPLIFY_EFFECT_GU_3.get()), blade),
                "the three-rank amplifier attached nothing to the moonlight Gu");
        assertEquals(List.of("一转月光蛊", "一转 月道 凡蛊", "「功倍蛊」 3 倍增幅余下 20 次"), zhCn(blade));
        helper.succeed();
    }

    @GameTest(template = "empty9x9x9")
    public static void shiftAppendsTheTagAndSatietyLines(GameTestHelper helper) {
        ItemStack boar = refined(ModItems.WHITE_BOAR_GU_1.get());
        List<String> normal = keys(boar, TooltipFlag.NORMAL);
        List<String> shift = keys(boar, GameTestTooltips.SHIFT);

        assertEquals(normal, shift.subList(0, normal.size()), "Shift reorders the always-shown lines");
        List<String> extra = shift.subList(normal.size(), shift.size());
        assertEquals(2, extra.size(), "Shift adds other than the tag and satiety lines: " + extra);
        assertTrue(extra.get(0).contains(TAG_LINE_RAISE), "the first Shift line is not the tag line: " + extra);
        assertTrue(extra.get(1).startsWith(SATIETY), "the second Shift line is not the satiety line: " + extra);
        helper.succeed();
    }

    @GameTest(template = "empty9x9x9")
    public static void shiftEndsTheAmplifierWithItsFactor(GameTestHelper helper) {
        List<String> shift = keys(refined(ModItems.AMPLIFY_EFFECT_GU_2.get()), GameTestTooltips.SHIFT);
        assertEquals(AMPLIFY_FACTOR, shift.getLast(), "the factor line is not last under Shift");
        assertTrue(keys(refined(ModItems.AMPLIFY_EFFECT_GU_2.get()), TooltipFlag.NORMAL).stream()
                .noneMatch(AMPLIFY_FACTOR::equals), "the factor line shows without Shift");
        helper.succeed();
    }

    @GameTest(template = "empty9x9x9")
    public static void noGuShowsATagLineWithoutShift(GameTestHelper helper) {
        for (var entry : ModItems.ITEMS.getEntries()) {
            if (!(entry.get() instanceof GuRow.Holder)) continue;

            for (String key : keys(refined(entry.get()), TooltipFlag.NORMAL)) {
                assertTrue(!key.contains(TAG_LINE_RAISE) && !key.startsWith(SATIETY),
                        entry.getId() + " shows " + key + " without Shift");
            }
        }
        helper.succeed();
    }

    private static ItemStack refined(Item item) {
        ItemStack stack = new ItemStack(item);
        ChannelFlow.completeRefine(stack);
        return stack;
    }

    private static List<String> zhCn(ItemStack stack) { return GameTestTooltips.zhCn(stack, TooltipFlag.NORMAL); }

    /** 每行的键串：本行的翻译键接各兄弟段的键（标签行由此带上养蛊键）。 */
    private static List<String> keys(ItemStack stack, TooltipFlag flag) {
        return GameTestTooltips.lines(stack, flag).stream().map(GuTooltipLayoutGameTests::flatten).toList();
    }

    private static String flatten(Component component) {
        StringBuilder flat = new StringBuilder(component.getContents() instanceof TranslatableContents translatable
                ? translatable.getKey() : component.plainCopy().getString());
        for (Component sibling : component.getSiblings()) flat.append(flatten(sibling));
        return flat.toString();
    }
}
