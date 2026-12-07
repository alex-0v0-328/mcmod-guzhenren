package net.alex.guzhenren.item.gu;

import java.util.ArrayList;
import java.util.List;
import net.alex.guzhenren.Guzhenren;
import net.alex.guzhenren.gametest.GameTestTooltips;
import net.alex.guzhenren.item.gu.engine.amplify.AmplifyEngine;
import net.alex.guzhenren.item.gu.engine.cast.ChannelFlow;
import net.alex.guzhenren.item.gu.row.GuRow;
import net.alex.guzhenren.item.gu.stack.AmplifyCharge;
import net.alex.guzhenren.item.gu.tag.GuTagLine;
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
import static net.alex.guzhenren.gametest.UnitAsserts.assertNotNull;
import static net.alex.guzhenren.gametest.UnitAsserts.assertTrue;

/**
 * 蛊虫提示框的标签行「下属形态 · 作用对象 · 养蛊」：按住 Shift 时每只凡蛊的提示框里恰有一行与自身标签推出的行相同，
 * 紧跟在常显行之后；没有作用对象的蛊（资源类）省略对象段，一次性蛊的养蛊段是「一次性」；旧「功能 · 对象 · 频率」
 * 的键与「类型」行都已不在。挂着功倍增幅的蛊多一行「「功倍蛊」 N 倍增幅余下 K 次」，没挂的没有。
 */

@GameTestHolder(Guzhenren.MOD_ID)
@PrefixGameTestTemplate(false)
public final class GuTagLineTooltipGameTests {

    private static final String TYPE = "guzhenren.enum.gu.type.";
    private static final String TARGET = "guzhenren.enum.gu.target.";
    private static final String RAISE = "guzhenren.enum.gu.raise.";
    private static final String AMPLIFY_CHARGE = "guzhenren.item.gu.amplify_charge";
    private static final String SEPARATOR = " · ";

    private GuTagLineTooltipGameTests() {}

    @GameTest(template = "empty9x9x9")
    public static void everyGuShowsTheLineItsTagsDerive(GameTestHelper helper) {
        for (var entry : ModItems.ITEMS.getEntries()) {
            if (!(entry.get() instanceof GuRow.Holder holder)) continue;

            assertEquals(List.of(flatten(GuTagLine.format(holder.getRow().getTags()))), tagLines(entry.get()),
                    entry.getId().toString());
        }
        helper.succeed();
    }

    @GameTest(template = "empty9x9x9")
    public static void theLineOpensTheShiftLines(GameTestHelper helper) {
        for (var entry : ModItems.ITEMS.getEntries()) {
            if (!(entry.get() instanceof GuRow.Holder holder)) continue;

            ItemStack stack = new ItemStack(entry.get());
            int shown = GameTestTooltips.lines(stack, TooltipFlag.NORMAL).size();
            assertEquals(flatten(GuTagLine.format(holder.getRow().getTags())), flatten(tooltip(stack).get(shown)),
                    entry.getId() + " has its tag line elsewhere");
        }
        helper.succeed();
    }

    @GameTest(template = "empty9x9x9")
    public static void aMoonBladeGuReadsMoonBladeSingleHigh(GameTestHelper helper) {
        String line = line(TYPE + "attack.moon_blade", TARGET + "single", RAISE + "daily.high");
        assertEquals(List.of(line), tagLines(ModItems.MOONLIGHT_GU_1.get()));
        assertEquals(List.of(line), tagLines(ModItems.BLOOD_MOON_GU_3.get()));
        helper.succeed();
    }

    @GameTest(template = "empty9x9x9")
    public static void aOneShotGuShowsSingleUseAsItsRaise(GameTestHelper helper) {
        assertEquals(List.of(line(TYPE + "restore.heal", TARGET + "self.body", RAISE + "single_use")),
                tagLines(ModItems.VITALITY_LEAF_GU_1.get()));
        assertEquals(List.of(line(TYPE + "stone_aperture", TARGET + "self.aperture", RAISE + "single_use")),
                tagLines(ModItems.STONE_APERTURE_GU_3.get()));
        assertEquals(List.of(line(TYPE + "effect.thought_gen", TARGET + "self.mind", RAISE + "single_use")),
                tagLines(ModItems.CASUAL_GU_1.get()));
        assertEquals(List.of(line(TYPE + "effect.time_accel", TARGET + "self.body", RAISE + "single_use")),
                tagLines(ModItems.SECOND_WATCH_GU_4.get()));
        assertEquals(List.of(line(TYPE + "guts", TARGET + "self.soul", RAISE + "single_use")),
                tagLines(ModItems.GUTS_GU_1.get()));
        helper.succeed();
    }

    @GameTest(template = "empty9x9x9")
    public static void aResourceGuLeavesTheTargetSegmentOut(GameTestHelper helper) {
        assertEquals(List.of(line(TYPE + "resource.storage", RAISE + "no_need")),
                tagLines(ModItems.PRIMEVAL_ELDER_GU_1.get()));
        assertEquals(List.of(line(TYPE + "resource.produce", RAISE + "no_need")),
                tagLines(ModItems.HEAVENLY_ESSENCE_TREASURE_LOTUS_GU_3.get()));
        assertEquals(List.of(line(TYPE + "resource.produce", RAISE + "no_need")),
                tagLines(ModItems.NINE_LEAF_VITALITY_GRASS_3.get()));
        helper.succeed();
    }

    @GameTest(template = "empty9x9x9")
    public static void otherRowsReadTheirOwnWords(GameTestHelper helper) {
        assertEquals(List.of(line(TYPE + "amplify", TARGET + "gu", RAISE + "daily.mid")),
                tagLines(ModItems.AMPLIFY_EFFECT_GU_2.get()));
        assertEquals(List.of(line(TYPE + "effect.temp_zombie", TARGET + "self.body", RAISE + "daily.low")),
                tagLines(ModItems.ROAMING_ZOMBIE_GU_2.get()));
        assertEquals(List.of(line(TYPE + "effect.charged_punch", TARGET + "self.body", RAISE + "daily.mid")),
                tagLines(ModItems.STORE_STRENGTH_GU_3.get()));
        assertEquals(List.of(line(TYPE + "restore.time_rewind", TARGET + "self", RAISE + "no_need.daily")),
                tagLines(ModItems.MAN_AS_BEFORE_GU_5.get()));
        assertEquals(List.of(line(TYPE + "restore.terrain", TARGET + "terrain", RAISE + "no_need.daily")),
                tagLines(ModItems.MOUNTAIN_AS_BEFORE_GU_5.get()));
        assertEquals(List.of(line(TYPE + "carving_marks.skin_enhancement", TARGET + "self.body", RAISE + "by_usage")),
                tagLines(ModItems.BRONZE_SKIN_GU_1.get()));
        assertEquals(List.of(line(TYPE + "effect.essence_refine", TARGET + "self.aperture", RAISE + "daily.mid")),
                tagLines(ModItems.LIQUOR_WORM_1.get()));
        helper.succeed();
    }

    @GameTest(template = "empty9x9x9")
    public static void theOldLinesAreGone(GameTestHelper helper) {
        for (var entry : ModItems.ITEMS.getEntries()) {
            if (!(entry.get() instanceof GuRow.Holder)) continue;

            for (Component component : tooltip(new ItemStack(entry.get()))) {
                String flat = flatten(component);
                assertFalse(flat.contains("gu_type"), entry.getId() + " still shows " + flat);
                assertFalse(flat.contains("guzhenren.enum.gu.function."), entry.getId() + " still shows " + flat);
                assertFalse(flat.contains("guzhenren.enum.gu.frequency."), entry.getId() + " still shows " + flat);
            }
        }
        helper.succeed();
    }

    @GameTest(template = "empty9x9x9")
    public static void anAmplifiedGuShowsItsFactorAndUsesLeft(GameTestHelper helper) {
        ItemStack blade = new ItemStack(ModItems.MOONLIGHT_GU_1.get());
        ChannelFlow.completeRefine(blade);
        assertTrue(amplifyLines(blade).isEmpty(), "an unamplified Gu shows an amplify line");
        assertTrue(AmplifyEngine.attach(new ItemStack(ModItems.AMPLIFY_EFFECT_GU_3.get()), blade),
                "the three-rank amplifier attached nothing to the moonlight Gu");
        assertEquals(List.of(List.<Object>of(3, 20)), amplifyLines(blade), "an attack charge on a high-daily Gu");

        ItemStack watch = new ItemStack(ModItems.SECOND_WATCH_GU_4.get());
        assertTrue(AmplifyEngine.attach(new ItemStack(ModItems.AMPLIFY_EFFECT_GU_5.get()), watch),
                "the five-rank amplifier attached nothing to the second watch Gu");
        assertEquals(List.of(List.<Object>of(5, 1)), amplifyLines(watch), "a duration charge lasts one use");
        AmplifyCharge charge = assertNotNull(AmplifyCharge.get(watch), () -> "the charge is not on the stack");
        assertEquals(5, charge.factor());
        helper.succeed();
    }

    private static String line(String... parts) { return String.join(SEPARATOR, parts); }

    /** 提示框里含养蛊键的行，即标签行；每只蛊恰一行。 */
    private static List<String> tagLines(Item item) {
        List<String> lines = new ArrayList<>();
        for (Component component : tooltip(new ItemStack(item))) {
            String flat = flatten(component);
            if (flat.contains(RAISE)) lines.add(flat);
        }
        return lines;
    }

    /** 提示框里功倍行的参数（倍数、余次），按行序。 */
    private static List<List<Object>> amplifyLines(ItemStack stack) {
        List<List<Object>> lines = new ArrayList<>();
        for (Component component : tooltip(stack)) {
            if (component.getContents() instanceof TranslatableContents translatable
                    && translatable.getKey().equals(AMPLIFY_CHARGE)) {
                lines.add(List.of(translatable.getArgs()));
            }
        }
        return lines;
    }

    private static List<Component> tooltip(ItemStack stack) { return GameTestTooltips.lines(stack, GameTestTooltips.SHIFT); }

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
