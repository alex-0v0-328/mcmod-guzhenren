package net.alex.guzhenren.item.gu;

import java.util.ArrayList;
import java.util.List;
import net.alex.guzhenren.Guzhenren;
import net.alex.guzhenren.gameplay.path.GuPath;
import net.alex.guzhenren.gameplay.path.strength.StrengthPathBranch;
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
import org.jetbrains.annotations.Nullable;
import static net.alex.guzhenren.gametest.UnitAsserts.assertEquals;
import static net.alex.guzhenren.gametest.UnitAsserts.assertFalse;
import static net.alex.guzhenren.gametest.UnitAsserts.assertNull;
import static net.alex.guzhenren.gametest.UnitAsserts.assertTrue;

/**
 * 蛊虫提示框的标签行「功能 · 对象 · 频率」：每只凡蛊的提示框里恰有一行与自身标签推出的行相同，没有标签行的蛊（只含
 * {@code func_*}）整行不出现；行紧跟在「x转 x道 蛊虫」下，力道有分支的蛊在分支行之后；纯增益蛊从对象起，一次性蛊在频率位
 * 显示「一次性」，没有频率的蛊省略频率段；旧「类型」行与键已不存在。
 */

@GameTestHolder(Guzhenren.MOD_ID)
@PrefixGameTestTemplate(false)
public final class GuTagLineTooltipGameTests {

    private static final String FUNCTION = "guzhenren.enum.gu.function.";
    private static final String TARGET = "guzhenren.enum.gu.target.";
    private static final String FREQUENCY = "guzhenren.enum.gu.frequency.";
    private static final String USE = "guzhenren.enum.gu.use.";
    private static final String SEPARATOR = " · ";

    private GuTagLineTooltipGameTests() {}

    @GameTest(template = "empty9x9x9")
    public static void everyGuShowsTheLineItsTagsDerive(GameTestHelper helper) {
        for (var entry : ModItems.ITEMS.getEntries()) {
            if (!(entry.get() instanceof MortalGuItem gu)) continue;

            List<String> lines = tagLines(gu);
            if (gu.getTags().formatLine() == null) {
                assertTrue(lines.isEmpty(), () -> entry.getId() + " shows a tag line " + lines);
            } else {
                assertEquals(List.of(flatten(gu.getTags().formatLine())), lines, entry.getId().toString());
            }
        }
        helper.succeed();
    }

    @GameTest(template = "empty9x9x9")
    public static void theLineSitsUnderTheKindLineAndTheStrengthBranch(GameTestHelper helper) {
        for (var entry : ModItems.ITEMS.getEntries()) {
            if (!(entry.get() instanceof MortalGuItem gu) || gu.getTags().formatLine() == null) continue;

            List<Component> tooltip = tooltip(gu);
            int branch = gu.getPath() == GuPath.STRENGTH
                    && gu.getGuProperties().getStrengthPathBranch() != StrengthPathBranch.NORMAL ? 1 : 0;
            assertEquals(flatten(gu.getTags().formatLine()), flatten(tooltip.get(1 + branch)),
                    entry.getId() + " has its tag line elsewhere");
        }
        helper.succeed();
    }

    @GameTest(template = "empty9x9x9")
    public static void anAttackGuReadsAttackSingleHigh(GameTestHelper helper) {
        assertEquals(List.of(line(FUNCTION + "attack", TARGET + "single", FREQUENCY + "high")),
                tagLines(ModItems.MOONLIGHT_GU_1.get()));
        assertEquals(List.of(line(FUNCTION + "attack", TARGET + "single", FREQUENCY + "high")),
                tagLines(ModItems.BLOOD_MOON_GU_3.get()));
        helper.succeed();
    }

    @GameTest(template = "empty9x9x9")
    public static void aPureBuffGuStartsAtTheTarget(GameTestHelper helper) {
        assertEquals(List.of(line(TARGET + "self", FREQUENCY + "mid")), tagLines(ModItems.FLOWER_BOAR_GU_1.get()));
        assertEquals(List.of(line(TARGET + "area", FREQUENCY + "mid")), tagLines(ModItems.STORE_STRENGTH_GU_3.get()));
        assertEquals(List.of(line(TARGET + "self", USE + "once")), tagLines(ModItems.SECOND_WATCH_GU_4.get()));
        helper.succeed();
    }

    @GameTest(template = "empty9x9x9")
    public static void aOneShotGuShowsOnceWhereTheFrequencyWouldBe(GameTestHelper helper) {
        assertEquals(List.of(line(FUNCTION + "heal", TARGET + "self", USE + "once")),
                tagLines(ModItems.VITALITY_LEAF_GU_1.get()));
        assertEquals(List.of(line(FUNCTION + "aperture", TARGET + "self", USE + "once")),
                tagLines(ModItems.STONE_APERTURE_GU_3.get()));
        assertEquals(List.of(line(FUNCTION + "mind", TARGET + "self", USE + "once")),
                tagLines(ModItems.CASUAL_GU_1.get()));
        assertEquals(List.of(line(FUNCTION + "mind", TARGET + "self", USE + "once")),
                tagLines(ModItems.MALICIOUS_THOUGHT_GU_2.get()));
        helper.succeed();
    }

    @GameTest(template = "empty9x9x9")
    public static void aGuWithNoFrequencyLeavesTheSegmentOut(GameTestHelper helper) {
        assertEquals(List.of(line(FUNCTION + "storage", TARGET + "self")),
                tagLines(ModItems.PRIMEVAL_ELDER_GU_1.get()));
        assertEquals(List.of(line(FUNCTION + "heal", TARGET + "self")), tagLines(ModItems.MAN_AS_BEFORE_GU_5.get()));
        assertEquals(List.of(line(FUNCTION + "world_change", TARGET + "terrain")),
                tagLines(ModItems.MOUNTAIN_AS_BEFORE_GU_5.get()));
        assertEquals(List.of(line(FUNCTION + "attack", TARGET + "self")), tagLines(ModItems.WHITE_BOAR_GU_1.get()));
        assertEquals(List.of(line(FUNCTION + "defense", TARGET + "self")), tagLines(ModItems.BRONZE_SKIN_GU_1.get()));
        assertEquals(List.of(line(FUNCTION + "resource", TARGET + "self")),
                tagLines(ModItems.HEAVENLY_ESSENCE_TREASURE_LOTUS_GU_3.get()));
        helper.succeed();
    }

    @GameTest(template = "empty9x9x9")
    public static void aGuWhoseOnlyFunctionIsFuncShowsNoLine(GameTestHelper helper) {
        for (Item item : List.of(ModItems.LIFESPAN_GU.get(), ModItems.TENS_LIFESPAN_GU.get(),
                ModItems.COPPER_RELICS_GU.get(), ModItems.CRYSTAL_RELICS_GU.get(), ModItems.HOPE_GU.get(),
                ModItems.SECOND_APERTURE_GU_1.get(), ModItems.SECOND_APERTURE_GU_5.get(), ModItems.GUTS_GU_1.get())) {
            assertNull(((MortalGuItem) item).getTags().formatLine());
            assertTrue(tagLines(item).isEmpty(), () -> item + " shows a tag line");
        }
        helper.succeed();
    }

    @GameTest(template = "empty9x9x9")
    public static void otherColumnsReadTheirOwnWords(GameTestHelper helper) {
        assertEquals(List.of(line(FUNCTION + "amplify", TARGET + "gu", FREQUENCY + "mid")),
                tagLines(ModItems.AMPLIFY_EFFECT_GU_2.get()));
        assertEquals(List.of(line(FUNCTION + "transform", TARGET + "self", FREQUENCY + "low")),
                tagLines(ModItems.ROAMING_ZOMBIE_GU_2.get()));
        assertEquals(List.of(line(FUNCTION + "light", TARGET + "self", FREQUENCY + "mid")),
                tagLines(ModItems.LITTLE_LIGHT_GU_1.get()));
        assertEquals(List.of(line(FUNCTION + "movement", TARGET + "self", FREQUENCY + "mid")),
                tagLines(ModItems.HORIZONTAL_CRASH_GU_3.get()));
        helper.succeed();
    }

    @GameTest(template = "empty9x9x9")
    public static void theOldTypeLineIsGone(GameTestHelper helper) {
        for (var entry : ModItems.ITEMS.getEntries()) {
            if (!(entry.get() instanceof MortalGuItem gu)) continue;

            for (Component component : tooltip(gu)) {
                String flat = flatten(component);
                assertFalse(flat.contains("gu_type"), entry.getId() + " still shows " + flat);
            }
        }
        helper.succeed();
    }

    private static String line(String... parts) { return String.join(SEPARATOR, parts); }

    /** 提示框里含「对象」键的行，即标签行；每只蛊至多一行。 */
    private static List<String> tagLines(Item item) {
        List<String> lines = new ArrayList<>();
        for (Component component : tooltip(item)) {
            String flat = flatten(component);
            if (flat.contains(TARGET)) lines.add(flat);
        }
        return lines;
    }

    private static List<Component> tooltip(Item item) {
        List<Component> tooltip = new ArrayList<>();
        item.appendHoverText(new ItemStack(item), Item.TooltipContext.EMPTY, tooltip, TooltipFlag.NORMAL);
        return tooltip;
    }

    /** 把行拍平成「键或字面量」的串，不依赖语言表是否已加载。 */
    private static String flatten(@Nullable Component component) {
        if (component == null) return "";

        String self = component.getContents() instanceof TranslatableContents translatable
                ? translatable.getKey() : component.plainCopy().getString();
        StringBuilder flat = new StringBuilder(self);
        for (Component sibling : component.getSiblings()) flat.append(flatten(sibling));
        return flat.toString();
    }
}
