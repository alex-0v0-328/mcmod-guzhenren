package net.alex.guzhenren.item.gunext.tag;

import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import net.alex.guzhenren.gameplay.aperture.Rank;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 下属形态对设计表「分类」与「其他形态」两表逐项：33 个取值的标签路径、所属分类与翻译键；冷却逐项对 CD 列（一至五转的
 * 秒数，{@code N/A} 与其他形态为无冷却）；冷却公式的写法护栏。
 */

class GuTypeTest {

    private static final Rank[] MORTAL = Rank.getSettable();
    private static final double[] NONE = {0, 0, 0, 0, 0};
    private static final Map<String, double[]> TABLE_SECONDS = new LinkedHashMap<>();

    static {
        TABLE_SECONDS.put("type/attack/moon_blade", fixed(0.5));
        TABLE_SECONDS.put("type/defense/shield", ladder(30));
        TABLE_SECONDS.put("type/defense/skin_hardening", ladder(30));
        TABLE_SECONDS.put("type/movement/crash", ladder(15));
        TABLE_SECONDS.put("type/restore/heal", NONE);
        TABLE_SECONDS.put("type/restore/self_reliance", fixed(60));
        TABLE_SECONDS.put("type/restore/time_rewind", fixed(1));
        TABLE_SECONDS.put("type/restore/terrain", fixed(1));
        TABLE_SECONDS.put("type/effect/temp_beast_strength", ladder(15));
        TABLE_SECONDS.put("type/effect/temp_strength", ladder(15));
        TABLE_SECONDS.put("type/effect/crit_boost", ladder(15));
        TABLE_SECONDS.put("type/effect/hardship_strength", fixed(60));
        TABLE_SECONDS.put("type/effect/charged_punch", ladder(15));
        TABLE_SECONDS.put("type/effect/ranged_punch", ladder(15));
        TABLE_SECONDS.put("type/effect/time_accel", NONE);
        TABLE_SECONDS.put("type/effect/thought_gen", NONE);
        TABLE_SECONDS.put("type/effect/essence_refine", fixed(1));
        TABLE_SECONDS.put("type/effect/light", fixed(1));
        TABLE_SECONDS.put("type/effect/temp_zombie", fixed(1));
        TABLE_SECONDS.put("type/amplify", fixed(1));
        TABLE_SECONDS.put("type/carving_marks/beast_strength", NONE);
        TABLE_SECONDS.put("type/carving_marks/human_strength", NONE);
        TABLE_SECONDS.put("type/carving_marks/skin_enhancement", NONE);
        TABLE_SECONDS.put("type/carving_marks/tendon_enhancement", NONE);
        TABLE_SECONDS.put("type/carving_marks/bone_enhancement", NONE);
        TABLE_SECONDS.put("type/resource/storage", fixed(1));
        TABLE_SECONDS.put("type/resource/produce", fixed(1));
        TABLE_SECONDS.put("type/hope", NONE);
        TABLE_SECONDS.put("type/second_aperture", NONE);
        TABLE_SECONDS.put("type/lifespan", NONE);
        TABLE_SECONDS.put("type/relics", NONE);
        TABLE_SECONDS.put("type/guts", NONE);
        TABLE_SECONDS.put("type/stone_aperture", NONE);
    }

    private static double[] ladder(int perStep) {
        double[] seconds = new double[5];
        for (int i = 0; i < 5; i++) {
            int rank = i + 1;
            seconds[i] = perStep * (rank + 1);
        }
        return seconds;
    }

    private static double[] fixed(double seconds) {
        double[] each = new double[5];
        Arrays.fill(each, seconds);
        return each;
    }

    //region values and paths [取值与路径]
    @Test
    @DisplayName("the sub-forms are exactly the table's 33 type paths, in table order")
    void valuesMatchTheTable() {
        assertEquals(33, GuType.values().length);
        assertArrayEquals(TABLE_SECONDS.keySet().toArray(String[]::new),
                Arrays.stream(GuType.values()).map(GuType::getTagPath).toArray(String[]::new));
    }

    @Test
    @DisplayName("a category without sub-forms has one value sharing its path; the rest nest under the category")
    void subFormsNestUnderTheirCategory() {
        Set<GuType> bare = Arrays.stream(GuType.values()).filter(type -> type.getSubForm() == null)
                .collect(Collectors.toSet());
        assertEquals(Set.of(GuType.AMPLIFY, GuType.HOPE, GuType.SECOND_APERTURE, GuType.LIFESPAN, GuType.RELICS,
                GuType.GUTS, GuType.STONE_APERTURE), bare);
        for (GuType type : GuType.values()) {
            String categoryPath = type.getCategory().getTagPath();
            assertTrue(type.getTagPath().equals(categoryPath) == (type.getSubForm() == null), type.name());
            assertTrue(type.getTagPath().startsWith(categoryPath), type.name());
        }
        assertEquals("type/effect/temp_beast_strength", GuType.TEMPORARY_BEAST_STRENGTH.getTagPath());
        assertEquals("type/effect/time_accel", GuType.TIME_ACCELERATION.getTagPath());
        assertEquals("type/effect/thought_gen", GuType.THOUGHT_GENERATION.getTagPath());
        assertEquals("type/effect/temp_zombie", GuType.TEMPORARY_ZOMBIE.getTagPath());
        assertNull(GuType.HOPE.getSubForm());
    }

    @Test
    @DisplayName("the categories are the table's eight classes and six other forms under type/")
    void categoriesMatchTheTable() {
        assertArrayEquals(new String[] {"type/attack", "type/defense", "type/movement", "type/restore", "type/effect",
                        "type/amplify", "type/carving_marks", "type/resource", "type/hope", "type/second_aperture",
                        "type/lifespan", "type/relics", "type/guts", "type/stone_aperture"},
                Arrays.stream(GuCategory.values()).map(GuCategory::getTagPath).toArray(String[]::new));
    }

    @Test
    @DisplayName("translation keys follow the tag path with dots")
    void translationKeysFollowThePath() {
        assertEquals("guzhenren.enum.gu.type.attack.moon_blade", GuType.MOON_BLADE.getTranslationKey());
        assertEquals("guzhenren.enum.gu.type.amplify", GuType.AMPLIFY.getTranslationKey());
        assertEquals("guzhenren.enum.gu.type.carving_marks", GuCategory.CARVING_MARKS.getTranslationKey());
    }
    //endregion

    //region cooldowns [冷却]
    @Test
    @DisplayName("every sub-form's cooldown matches the table's CD column at ranks one to five")
    void cooldownsMatchTheTable() {
        for (GuType type : GuType.values()) {
            double[] seconds = TABLE_SECONDS.get(type.getTagPath());
            for (int i = 0; i < MORTAL.length; i++) {
                assertEquals(Math.round(seconds[i] * 20), type.getCooldown().getTicks(MORTAL[i]),
                        type + " at " + MORTAL[i]);
            }
        }
    }

    @Test
    @DisplayName("spot checks: the moon blade 0.5 s, a rank-three shield 120 s, a rank-five crash 90 s, N/A none")
    void cooldownSpotChecks() {
        assertEquals(10, GuType.MOON_BLADE.getCooldown().getTicks(Rank.ONE));
        assertEquals(2_400, GuType.SHIELD.getCooldown().getTicks(Rank.THREE));
        assertEquals(1_800, GuType.CRASH.getCooldown().getTicks(Rank.FIVE));
        assertEquals(1_200, GuType.SELF_RELIANCE.getCooldown().getTicks(Rank.TWO));
        assertTrue(GuType.HEAL.getCooldown().isNone());
        assertTrue(GuType.BONE_ENHANCEMENT.getCooldown().isNone());
    }

    @Test
    @DisplayName("a cooldown is fixed or a ladder, in whole ticks, and only for ranks one to five")
    void cooldownGuards() {
        assertThrows(IllegalArgumentException.class, () -> Cooldown.seconds(0.01));
        assertThrows(IllegalArgumentException.class, () -> Cooldown.seconds(0));
        assertThrows(IllegalArgumentException.class, () -> Cooldown.ladder(0));
        assertThrows(IllegalArgumentException.class, () -> new Cooldown(10, 15));
        assertThrows(IllegalArgumentException.class, () -> Cooldown.ladder(15).getTicks(Rank.NONE));
        assertThrows(IllegalArgumentException.class, () -> Cooldown.ladder(15).getTicks(Rank.SIX));
    }
    //endregion
}
