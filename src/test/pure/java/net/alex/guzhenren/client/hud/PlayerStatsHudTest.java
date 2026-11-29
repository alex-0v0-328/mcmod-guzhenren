package net.alex.guzhenren.client.hud;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.assertEquals;

class PlayerStatsHudTest {

    private static final int TRACK = 117;

    @Test
    @DisplayName("a pool fills its fixed 117 px track by ratio, whatever the size of the numbers")
    void fillFollowsTheRatio() {
        assertEquals(117, PlayerStatsHud.fill(100L, 100L, TRACK));
        assertEquals(117, PlayerStatsHud.fill(8_000_000L, 8_000_000L, TRACK));
        assertEquals(59, PlayerStatsHud.fill(4_000_000L, 8_000_000L, TRACK));
        assertEquals(84, PlayerStatsHud.fill(180L, 250L, TRACK));
    }

    @Test
    @DisplayName("an empty or capless pool fills nothing and any remainder shows at least one column")
    void fillKeepsTheEnds() {
        assertEquals(0, PlayerStatsHud.fill(0L, 8_000_000L, TRACK));
        assertEquals(0, PlayerStatsHud.fill(5L, 0L, TRACK));
        assertEquals(1, PlayerStatsHud.fill(1L, 8_000_000L, TRACK));
        assertEquals(117, PlayerStatsHud.fill(9L, 8L, TRACK));
    }
}
