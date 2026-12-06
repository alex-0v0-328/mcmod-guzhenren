package net.alex.guzhenren.item.gu.tag;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * 形态标签的推导顺序：道痕蚀刻类 {@code marks} 压过被动心跳 {@code passive}，再压过自动催动 {@code auto}，再压过声明了时长
 * 的限时 {@code buff}，其余为瞬发 {@code instant}；四个条件的十六种组合各得其所。
 */

class GuFormTest {

    @Test
    @DisplayName("a Gu with none of the four traits is instant")
    void noTraitIsInstant() {
        assertEquals(GuForm.INSTANT, GuForm.derive(false, false, false, false));
    }

    @Test
    @DisplayName("a declared duration alone makes a timed buff")
    void aDurationIsABuff() {
        assertEquals(GuForm.BUFF, GuForm.derive(false, false, false, true));
    }

    @Test
    @DisplayName("an automatic Gu is auto even when it also declares a duration")
    void automaticBeatsDuration() {
        assertEquals(GuForm.AUTO, GuForm.derive(false, false, true, false));
        assertEquals(GuForm.AUTO, GuForm.derive(false, false, true, true));
    }

    @Test
    @DisplayName("a passive heartbeat Gu is passive over automatic and over a duration")
    void passiveBeatsAutomaticAndDuration() {
        assertEquals(GuForm.PASSIVE, GuForm.derive(false, true, false, false));
        assertEquals(GuForm.PASSIVE, GuForm.derive(false, true, true, false));
        assertEquals(GuForm.PASSIVE, GuForm.derive(false, true, false, true));
        assertEquals(GuForm.PASSIVE, GuForm.derive(false, true, true, true));
    }

    @Test
    @DisplayName("a carving Gu is marks over every other trait")
    void carvingBeatsEverything() {
        for (int rest = 0; rest < 8; rest++) {
            assertEquals(GuForm.MARKS, GuForm.derive(true, (rest & 4) != 0, (rest & 2) != 0, (rest & 1) != 0),
                    "carving with traits " + rest);
        }
    }

    @Test
    @DisplayName("the order marks, passive, auto, buff, instant holds across all sixteen combinations")
    void theOrderHoldsForEveryCombination() {
        for (int bits = 0; bits < 16; bits++) {
            boolean carving = (bits & 8) != 0;
            boolean passive = (bits & 4) != 0;
            boolean automatic = (bits & 2) != 0;
            boolean timed = (bits & 1) != 0;
            GuForm expected = carving ? GuForm.MARKS : passive ? GuForm.PASSIVE : automatic ? GuForm.AUTO
                    : timed ? GuForm.BUFF : GuForm.INSTANT;
            assertEquals(expected, GuForm.derive(carving, passive, automatic, timed), "combination " + bits);
        }
    }
}
