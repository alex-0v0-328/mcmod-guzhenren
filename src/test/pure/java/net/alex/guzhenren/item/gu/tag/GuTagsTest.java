package net.alex.guzhenren.item.gu.tag;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import net.alex.guzhenren.gameplay.path.GuPath;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import org.jetbrains.annotations.Nullable;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 蛊虫标签七列的位掩码、标签文件名与提示框标签行：每个取值独占一位、各列落在自己的位段、流派占低 6 位存序号加一；标签名
 * 与物品标签键一一对应（功能分 {@code type_}、{@code for_}、{@code func_} 三组）；{@code getTagNames} 对没有功能或频率的蛊
 * 省略该列；提示框「功能 · 对象 · 频率」行：只含 {@code func_*} 不显示，纯增益蛊从对象起，一次性显示「一次性」，没有频率
 * 的蛊省略频率段。
 */

class GuTagsTest {

    private static final String SEPARATOR = " · ";
    private static final String FUNCTION_KEY = "guzhenren.enum.gu.function.";
    private static final String TARGET_KEY = "guzhenren.enum.gu.target.";
    private static final String FREQUENCY_KEY = "guzhenren.enum.gu.frequency.";
    private static final String USE_KEY = "guzhenren.enum.gu.use.";

    private static GuTags moonlight() {
        return GuTags.of(GuPath.MOON, GuFunction.ATTACK, GuTarget.SINGLE, GuAmplify.VALUE, GuForm.INSTANT,
                GuUse.CONTINUOUS, GuFrequency.HIGH);
    }

    private static List<GuTag> allValues() {
        List<GuTag> all = new ArrayList<>();
        all.addAll(List.of(GuFunction.values()));
        all.addAll(List.of(GuTarget.values()));
        all.addAll(List.of(GuAmplify.values()));
        all.addAll(List.of(GuForm.values()));
        all.addAll(List.of(GuUse.values()));
        all.addAll(List.of(GuFrequency.values()));
        return all;
    }

    /** 把行拍平成「键或字面量」的串，不依赖任何语言表。 */
    private static String flatten(Component component) {
        String self = component.getContents() instanceof TranslatableContents translatable
                ? translatable.getKey() : component.plainCopy().getString();
        StringBuilder flat = new StringBuilder(self);
        for (Component sibling : component.getSiblings()) flat.append(flatten(sibling));
        return flat.toString();
    }

    private static @Nullable String line(GuTags tags) {
        return tags.formatLine() == null ? null : flatten(tags.formatLine());
    }

    //region the mask [掩码]
    @Test
    @DisplayName("every tag value owns one bit, no two share it, and none touches the six path bits")
    void everyValueOwnsOneBit() {
        long seen = GuTags.PATH_MASK;
        for (GuTag tag : allValues()) {
            long bit = tag.getBit();
            assertEquals(1, Long.bitCount(bit), tag.getTagName());
            assertEquals(0L, seen & bit, () -> tag.getTagName() + " shares a bit");
            seen |= bit;
        }
        assertEquals(6 + 17 + 5 + 4 + 5 + 2 + 3, Long.bitCount(seen));
    }

    @Test
    @DisplayName("each column lives in its own bit range: function, target, amplify, form, use, frequency")
    void columnsLiveInTheirRanges() {
        assertColumn(GuFunction.values(), GuTags.FUNCTION_SHIFT, GuTags.TARGET_SHIFT);
        assertColumn(GuTarget.values(), GuTags.TARGET_SHIFT, GuTags.AMPLIFY_SHIFT);
        assertColumn(GuAmplify.values(), GuTags.AMPLIFY_SHIFT, GuTags.FORM_SHIFT);
        assertColumn(GuForm.values(), GuTags.FORM_SHIFT, GuTags.USE_SHIFT);
        assertColumn(GuUse.values(), GuTags.USE_SHIFT, GuTags.FREQUENCY_SHIFT);
        assertColumn(GuFrequency.values(), GuTags.FREQUENCY_SHIFT, 64);
        assertEquals(6, GuTags.FUNCTION_SHIFT);
    }

    private static void assertColumn(GuTag[] values, int from, int to) {
        for (int i = 0; i < values.length; i++) {
            int position = Long.numberOfTrailingZeros(values[i].getBit());
            assertEquals(from + i, position, values[i].getTagName());
            assertTrue(position >= from && position < to, values[i].getTagName());
        }
    }

    @Test
    @DisplayName("a path is stored as its ordinal plus one in the low six bits, never zero")
    void pathsAreStoredAsOrdinalPlusOne() {
        Set<Long> seen = new HashSet<>();
        for (GuPath path : GuPath.values()) {
            long bits = GuTags.getPathBits(path);
            assertEquals(path.ordinal() + 1L, bits, path.name());
            assertTrue(bits > 0L && bits <= GuTags.PATH_MASK, path.name());
            assertTrue(seen.add(bits), path.name());
            assertEquals(bits, GuTags.of(path, null, GuTarget.SELF, GuAmplify.REFUSE, GuForm.INSTANT,
                    GuUse.CONTINUOUS, null).getMask() & GuTags.PATH_MASK);
        }
    }

    @Test
    @DisplayName("the mask is the path bits and every declared value's bit, and has() reads exactly those")
    void maskCombinesTheColumns() {
        GuTags tags = moonlight();
        long expected = GuTags.getPathBits(GuPath.MOON) | GuFunction.ATTACK.getBit() | GuTarget.SINGLE.getBit()
                | GuAmplify.VALUE.getBit() | GuForm.INSTANT.getBit() | GuUse.CONTINUOUS.getBit()
                | GuFrequency.HIGH.getBit();
        assertEquals(expected, tags.getMask());

        List<GuTag> carried = List.of(GuFunction.ATTACK, GuTarget.SINGLE, GuAmplify.VALUE, GuForm.INSTANT,
                GuUse.CONTINUOUS, GuFrequency.HIGH);
        for (GuTag tag : allValues()) assertEquals(carried.contains(tag), tags.has(tag), tag.getTagName());
    }

    @Test
    @DisplayName("a Gu without a function or a frequency sets neither bit")
    void absentColumnsSetNoBit() {
        GuTags tags = GuTags.of(GuPath.STRENGTH, null, GuTarget.AREA, GuAmplify.DURATION, GuForm.BUFF,
                GuUse.CONTINUOUS, null);
        assertNull(tags.getFunction());
        assertNull(tags.getFrequency());
        for (GuFunction function : GuFunction.values()) assertFalse(tags.has(function), function.name());
        for (GuFrequency frequency : GuFrequency.values()) assertFalse(tags.has(frequency), frequency.name());
        assertEquals(GuTags.getPathBits(GuPath.STRENGTH) | GuTarget.AREA.getBit() | GuAmplify.DURATION.getBit()
                | GuForm.BUFF.getBit() | GuUse.CONTINUOUS.getBit(), tags.getMask());
    }

    @Test
    @DisplayName("the columns read back what was declared")
    void columnsReadBack() {
        GuTags tags = moonlight();
        assertEquals(GuPath.MOON, tags.getPath());
        assertEquals(GuFunction.ATTACK, tags.getFunction());
        assertEquals(GuTarget.SINGLE, tags.getTarget());
        assertEquals(GuAmplify.VALUE, tags.getAmplify());
        assertEquals(GuForm.INSTANT, tags.getForm());
        assertEquals(GuUse.CONTINUOUS, tags.getUse());
        assertEquals(GuFrequency.HIGH, tags.getFrequency());
    }
    //endregion

    //region the tag files [标签文件]
    @Test
    @DisplayName("tag names are path_, type_/for_/func_, target_, amplify_, form_, use_ and freq_ plus the value")
    void tagNamesCarryTheirColumnPrefix() {
        assertEquals(List.of("type_attack", "type_defense", "type_heal", "type_movement", "type_world_change",
                "type_resource", "type_storage", "type_transform", "type_light", "type_amplify", "for_aperture",
                "for_mind", "func_lifespan", "func_relics", "func_hope", "func_second_aperture", "func_guts"),
                List.of(GuFunction.values()).stream().map(GuTag::getTagName).toList());
        assertEquals(List.of("target_self", "target_single", "target_area", "target_terrain", "target_gu"),
                List.of(GuTarget.values()).stream().map(GuTag::getTagName).toList());
        assertEquals(List.of("amplify_refuse", "amplify_duration", "amplify_value", "amplify_radius"),
                List.of(GuAmplify.values()).stream().map(GuTag::getTagName).toList());
        assertEquals(List.of("form_instant", "form_buff", "form_auto", "form_marks", "form_passive"),
                List.of(GuForm.values()).stream().map(GuTag::getTagName).toList());
        assertEquals(List.of("use_continuous", "use_once"),
                List.of(GuUse.values()).stream().map(GuTag::getTagName).toList());
        assertEquals(List.of("freq_high", "freq_mid", "freq_low"),
                List.of(GuFrequency.values()).stream().map(GuTag::getTagName).toList());
        assertEquals("path_moon", GuTags.getPathTagName(GuPath.MOON));
        assertEquals("path_ice_snow", GuTags.getPathTagName(GuPath.ICE_SNOW));
    }

    @Test
    @DisplayName("no two tag values, path tags included, share a tag name")
    void tagNamesAreUnique() {
        Set<String> names = new HashSet<>();
        for (GuPath path : GuPath.values()) assertTrue(names.add(GuTags.getPathTagName(path)), path.name());
        for (GuTag tag : allValues()) assertTrue(names.add(tag.getTagName()), tag.getTagName());
    }

    @Test
    @DisplayName("only the func_ group is hidden from the tooltip, type_ and for_ are shown")
    void onlyFuncFunctionsAreHidden() {
        Set<GuFunction> hidden = new HashSet<>();
        for (GuFunction function : GuFunction.values()) {
            if (!function.isShown()) hidden.add(function);
            assertEquals(function.getTagName().startsWith("func_"), !function.isShown(), function.name());
        }
        assertEquals(Set.of(GuFunction.LIFESPAN, GuFunction.RELICS, GuFunction.HOPE, GuFunction.SECOND_APERTURE,
                GuFunction.GUTS), hidden);
    }

    @Test
    @DisplayName("a Gu lists its path, function, target, amplify, form, use and frequency tags in that order")
    void tagNamesListEveryDeclaredColumn() {
        assertEquals(List.of("path_moon", "type_attack", "target_single", "amplify_value", "form_instant",
                "use_continuous", "freq_high"), moonlight().getTagNames());
    }

    @Test
    @DisplayName("a Gu without a function or a frequency lists no such tag")
    void tagNamesSkipAbsentColumns() {
        GuTags buff = GuTags.of(GuPath.STRENGTH, null, GuTarget.SELF, GuAmplify.DURATION, GuForm.BUFF,
                GuUse.CONTINUOUS, GuFrequency.MID);
        assertEquals(List.of("path_strength", "target_self", "amplify_duration", "form_buff", "use_continuous",
                "freq_mid"), buff.getTagNames());
        GuTags carving = GuTags.of(GuPath.METAL, GuFunction.DEFENSE, GuTarget.SELF, GuAmplify.REFUSE, GuForm.MARKS,
                GuUse.CONTINUOUS, null);
        assertEquals(List.of("path_metal", "type_defense", "target_self", "amplify_refuse", "form_marks",
                "use_continuous"), carving.getTagNames());
        GuTags bare = GuTags.of(GuPath.TIME, null, GuTarget.SELF, GuAmplify.DURATION, GuForm.BUFF, GuUse.ONCE, null);
        assertEquals(List.of("path_time", "target_self", "amplify_duration", "form_buff", "use_once"),
                bare.getTagNames());
    }

    @Test
    @DisplayName("tag keys are item tags in the mod's namespace, one per tag name, in the same order")
    void tagKeysFollowTheNames() {
        GuTags tags = moonlight();
        List<TagKey<Item>> keys = tags.getTagKeys();
        assertEquals(tags.getTagNames().size(), keys.size());
        for (int i = 0; i < keys.size(); i++) {
            assertEquals("guzhenren", keys.get(i).location().getNamespace());
            assertEquals(tags.getTagNames().get(i), keys.get(i).location().getPath());
            assertEquals(GuTags.createTagKey(tags.getTagNames().get(i)), keys.get(i));
        }
    }
    //endregion

    //region the tooltip line [提示框标签行]
    @Test
    @DisplayName("the line reads function, target, then frequency: attack, single, high")
    void theLineIsFunctionTargetFrequency() {
        assertEquals(FUNCTION_KEY + "attack" + SEPARATOR + TARGET_KEY + "single" + SEPARATOR + FREQUENCY_KEY + "high",
                line(moonlight()));
    }

    @Test
    @DisplayName("a pure buff has no function and its line starts at the target")
    void aPureBuffStartsAtTheTarget() {
        GuTags tags = GuTags.of(GuPath.STRENGTH, null, GuTarget.SELF, GuAmplify.DURATION, GuForm.BUFF,
                GuUse.CONTINUOUS, GuFrequency.MID);
        assertEquals(TARGET_KEY + "self" + SEPARATOR + FREQUENCY_KEY + "mid", line(tags));
    }

    @Test
    @DisplayName("a one-shot Gu shows the once word where the frequency would be")
    void aOneShotShowsOnce() {
        GuTags heal = GuTags.of(GuPath.WOOD, GuFunction.HEAL, GuTarget.SELF, GuAmplify.VALUE, GuForm.BUFF,
                GuUse.ONCE, null);
        assertEquals(FUNCTION_KEY + "heal" + SEPARATOR + TARGET_KEY + "self" + SEPARATOR + USE_KEY + "once",
                line(heal));
        GuTags watch = GuTags.of(GuPath.TIME, null, GuTarget.SELF, GuAmplify.DURATION, GuForm.BUFF, GuUse.ONCE, null);
        assertEquals(TARGET_KEY + "self" + SEPARATOR + USE_KEY + "once", line(watch));
        GuTags aperture = GuTags.of(GuPath.EARTH, GuFunction.APERTURE, GuTarget.SELF, GuAmplify.REFUSE,
                GuForm.INSTANT, GuUse.ONCE, null);
        assertEquals(FUNCTION_KEY + "aperture" + SEPARATOR + TARGET_KEY + "self" + SEPARATOR + USE_KEY + "once",
                line(aperture));
    }

    @Test
    @DisplayName("a Gu with no frequency leaves the frequency segment out")
    void noFrequencyOmitsTheSegment() {
        GuTags elder = GuTags.of(GuPath.SPACE, GuFunction.STORAGE, GuTarget.SELF, GuAmplify.REFUSE, GuForm.INSTANT,
                GuUse.CONTINUOUS, null);
        assertEquals(FUNCTION_KEY + "storage" + SEPARATOR + TARGET_KEY + "self", line(elder));
        GuTags terrain = GuTags.of(GuPath.TIME, GuFunction.WORLD_CHANGE, GuTarget.TERRAIN, GuAmplify.RADIUS,
                GuForm.INSTANT, GuUse.CONTINUOUS, null);
        assertEquals(FUNCTION_KEY + "world_change" + SEPARATOR + TARGET_KEY + "terrain", line(terrain));
        GuTags bare = GuTags.of(GuPath.MOON, null, GuTarget.SELF, GuAmplify.REFUSE, GuForm.INSTANT, GuUse.CONTINUOUS,
                null);
        assertEquals(TARGET_KEY + "self", line(bare));
    }

    @Test
    @DisplayName("a Gu whose only function is a func_ one shows no line at all")
    void aFuncOnlyGuShowsNoLine() {
        for (GuFunction function : GuFunction.values()) {
            GuTags tags = GuTags.of(GuPath.HEAVEN, function, GuTarget.SELF, GuAmplify.REFUSE, GuForm.INSTANT,
                    GuUse.ONCE, null);
            if (function.isShown()) assertNotNull(tags.formatLine(), function.name());
            else assertNull(tags.formatLine(), function.name());
        }
    }

    @Test
    @DisplayName("the line is built from translatable parts, so the language table writes the words")
    void theLineIsTranslatable() {
        Component line = moonlight().formatLine();
        assertNotNull(line);
        assertTrue(line.getContents() instanceof TranslatableContents);
        assertEquals(FUNCTION_KEY + "attack", ((TranslatableContents) line.getContents()).getKey());
        assertEquals(4, line.getSiblings().size());
    }
    //endregion
}
