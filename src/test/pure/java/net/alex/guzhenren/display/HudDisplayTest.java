package net.alex.guzhenren.display;

import java.util.Arrays;
import java.util.List;
import net.alex.guzhenren.gameplay.aperture.Aperture;
import net.alex.guzhenren.gameplay.body.BodyData;
import net.alex.guzhenren.gameplay.body.ExtremePhysique;
import net.alex.guzhenren.gameplay.body.Physique;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.PlainTextContents;
import net.minecraft.network.chat.contents.TranslatableContents;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;

class HudDisplayTest {

    @Test
    void hudHeaderCombinesRealmTitleAndAptitude() {
        Component header = ModDisplayText.formatHudHeader(Aperture.createOpenedAt(80), BodyData.DEFAULT);

        assertEquals("guzhenren.display.realm_title", key(header));
        assertEquals(2, header.getSiblings().size());
        assertEquals("guzhenren.display.aptitude_line", key(header.getSiblings().get(1)));
    }

    @Test
    void gradeAAptitudeShowsItsBaseFraction() {
        Component line = ModDisplayText.formatHudAptitude(Aperture.createOpenedAt(80), BodyData.DEFAULT);

        assertEquals("guzhenren.display.aptitude_line", key(line));
        assertEquals(List.of("guzhenren.enum.aperture.talent.first", "guzhenren.display.base_round"),
                argumentKeys(line));
    }

    @Test
    void extremeAptitudeShowsTheConcreteBodyPhysique() {
        BodyData body = BodyData.DEFAULT.withPhysiques(java.util.Set.of(Physique.EXTREME))
                .withExtremePhysique(ExtremePhysique.GREAT_STRENGTH_TRUE_MARTIAL);

        Component line = ModDisplayText.formatHudAptitude(Aperture.createOpenedAt(100), body);

        assertEquals(List.of("guzhenren.enum.aperture.talent.ten_extremes",
                        "guzhenren.enum.body.extreme_physique.great_strength_true_martial"),
                argumentKeys(line));
    }

    @Test
    void zombieDoesNotChangeTheExtremeAptitudeLine() {
        BodyData body = BodyData.DEFAULT.withPhysiques(java.util.Set.of(Physique.EXTREME, Physique.ZOMBIE))
                .withExtremePhysique(ExtremePhysique.GREAT_STRENGTH_TRUE_MARTIAL);

        Component line = ModDisplayText.formatHudAptitude(Aperture.createOpenedAt(100), body);

        assertEquals(List.of("guzhenren.enum.aperture.talent.ten_extremes",
                        "guzhenren.enum.body.extreme_physique.great_strength_true_martial"),
                argumentKeys(line));
    }

    @Test
    void amountsBelowTenThousandAreWrittenInFull() {
        assertEquals("0", ModDisplayText.formatAmount(0L).getString());
        assertEquals("9999", ModDisplayText.formatAmount(9_999L).getString());
    }

    @Test
    void largeAmountsAreCutToOneDecimalOfTheirUnitRoundingDown() {
        assertAmount("guzhenren.display.amount.wan", "1", 10_000L);
        assertAmount("guzhenren.display.amount.wan", "356.2", 3_562_499L);
        assertAmount("guzhenren.display.amount.wan", "799.9", 7_999_999L);
        assertAmount("guzhenren.display.amount.wan", "800", 8_000_000L);
        assertAmount("guzhenren.display.amount.wan", "9999.9", 99_999_999L);
        assertAmount("guzhenren.display.amount.yi", "1", 100_000_000L);
        assertAmount("guzhenren.display.amount.yi", "1.2", 129_999_999L);
        assertAmount("guzhenren.display.amount.yi", "92233720368.5", Long.MAX_VALUE);
    }

    @Test
    void hudPoolJoinsTheCurrentAndMaximumAmounts() {
        Component pool = ModDisplayText.formatHudPool(180L, 3_562_499L);

        assertEquals("180", assertInstanceOf(PlainTextContents.class, pool.getContents()).text());
        assertEquals(2, pool.getSiblings().size());
        assertEquals("guzhenren.display.amount.wan", key(pool.getSiblings().get(1)));
    }

    private static void assertAmount(String key, String number, long value) {
        Component amount = ModDisplayText.formatAmount(value);

        assertEquals(key, key(amount));
        assertEquals(number, ((TranslatableContents) amount.getContents()).getArgs()[0]);
    }

    private static List<String> argumentKeys(Component component) {
        return Arrays.stream(((TranslatableContents) component.getContents()).getArgs())
                .filter(Component.class::isInstance)
                .map(Component.class::cast)
                .map(HudDisplayTest::key)
                .toList();
    }

    private static String key(Component component) {
        assertInstanceOf(TranslatableContents.class, component.getContents());
        return ((TranslatableContents) component.getContents()).getKey();
    }
}
