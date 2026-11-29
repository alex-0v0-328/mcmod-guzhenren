package net.alex.guzhenren.client;

import net.alex.guzhenren.gameplay.aperture.Aperture;
import net.alex.guzhenren.gameplay.aperture.Rank;
import net.alex.guzhenren.gameplay.aperture.Stage;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

class ApertureSeaTest {

    @Test
    @DisplayName("refined essence takes the colours of the next minor stage within the same rank")
    void refinedTakesTheNextStage() {
        assertArrayEquals(ApertureSea.getColors(at(Rank.ONE, Stage.MIDDLE)),
                ApertureSea.getRefinedColors(at(Rank.ONE, Stage.INITIAL)));
        assertArrayEquals(ApertureSea.getColors(at(Rank.FIVE, Stage.PEAK)),
                ApertureSea.getRefinedColors(at(Rank.FIVE, Stage.UPPER)));
    }

    @Test
    @DisplayName("a peak aperture, which cannot distil, keeps its own colours and a rank past five has none")
    void peakKeepsItsOwnColours() {
        assertArrayEquals(ApertureSea.getColors(at(Rank.TWO, Stage.PEAK)),
                ApertureSea.getRefinedColors(at(Rank.TWO, Stage.PEAK)));
        assertNull(ApertureSea.getRefinedColors(at(Rank.SIX, Stage.INITIAL)));
    }

    @Test
    @DisplayName("only an aperture below the peak with a palette gets a refined glow ring")
    void ringOnlyBelowThePeak() {
        assertNotEquals(ApertureSea.NO_RING, ApertureSea.getRefinedRing(at(Rank.ONE, Stage.INITIAL)));
        assertNotEquals(ApertureSea.NO_RING, ApertureSea.getRefinedRing(at(Rank.FIVE, Stage.UPPER)));
        assertEquals(ApertureSea.NO_RING, ApertureSea.getRefinedRing(at(Rank.THREE, Stage.PEAK)));
        assertEquals(ApertureSea.NO_RING, ApertureSea.getRefinedRing(at(Rank.SIX, Stage.INITIAL)));
    }

    private static Aperture at(Rank rank, Stage stage) {
        return Aperture.createOpenedAt(76).withRank(rank).withStage(stage);
    }
}
