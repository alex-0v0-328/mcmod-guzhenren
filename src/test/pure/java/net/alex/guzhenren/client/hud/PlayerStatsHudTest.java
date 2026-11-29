package net.alex.guzhenren.client.hud;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.assertEquals;

class PlayerStatsHudTest {

    private static final int TRACK = PlayerStatsHud.BAR_WIDTH - 2;
    private static final int RING = 0xFFB8CAB9;
    private static final int SHOULDER = 0xFFDCE5DC;
    private static final int WHITE = 0xFFFFFFFF;

    @Test
    @DisplayName("a pool fills its fixed 128 px track by ratio, whatever the size of the numbers")
    void fillFollowsTheRatio() {
        assertEquals(128, PlayerStatsHud.fill(100L, 100L, TRACK));
        assertEquals(128, PlayerStatsHud.fill(8_000_000L, 8_000_000L, TRACK));
        assertEquals(64, PlayerStatsHud.fill(4_000_000L, 8_000_000L, TRACK));
        assertEquals(92, PlayerStatsHud.fill(180L, 250L, TRACK));
    }

    @Test
    @DisplayName("an empty or capless pool fills nothing and any remainder shows at least one column")
    void fillKeepsTheEnds() {
        assertEquals(0, PlayerStatsHud.fill(0L, 8_000_000L, TRACK));
        assertEquals(0, PlayerStatsHud.fill(5L, 0L, TRACK));
        assertEquals(1, PlayerStatsHud.fill(1L, 8_000_000L, TRACK));
        assertEquals(128, PlayerStatsHud.fill(9L, 8L, TRACK));
    }

    @Test
    @DisplayName("the refined glow sweeps white along x + y at twelve pixels a second with a half-white shoulder")
    void glowSweepsAlongTheDiagonal() {
        assertEquals(WHITE, PlayerStatsHud.getGlowColor(6, 0, 0.0, RING, SHOULDER));
        assertEquals(WHITE, PlayerStatsHud.getGlowColor(1, 2, 0.0, RING, SHOULDER));
        assertEquals(SHOULDER, PlayerStatsHud.getGlowColor(2, 0, 0.0, RING, SHOULDER));
        assertEquals(RING, PlayerStatsHud.getGlowColor(0, 0, 0.0, RING, SHOULDER));
        assertEquals(RING, PlayerStatsHud.getGlowColor(9, 9, 0.0, RING, SHOULDER));
        assertEquals(WHITE, PlayerStatsHud.getGlowColor(12, 0, 0.5, RING, SHOULDER));
        assertEquals(WHITE, PlayerStatsHud.getGlowColor(6, 0, 2.0, RING, SHOULDER));
    }
}
