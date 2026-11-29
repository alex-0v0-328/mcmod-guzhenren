package net.alex.guzhenren.display;

import java.util.Arrays;
import java.util.List;
import net.alex.guzhenren.gameplay.aperture.Aperture;
import net.alex.guzhenren.gameplay.body.BodyData;
import net.alex.guzhenren.gameplay.body.ExtremePhysique;
import net.alex.guzhenren.gameplay.body.Physique;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;

class HudDisplayTest {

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
    void hudPoolWritesBothAmountsInFullWithThousandsSeparators() {
        assertEquals("0 / 100", ModDisplayText.formatHudPool(0L, 100L));
        assertEquals("1,655,000 / 2,000,000", ModDisplayText.formatHudPool(1_655_000L, 2_000_000L));
        assertEquals("7,999,999 / 8,000,000", ModDisplayText.formatHudPool(7_999_999L, 8_000_000L));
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
