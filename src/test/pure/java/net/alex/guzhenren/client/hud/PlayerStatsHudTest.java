package net.alex.guzhenren.client.hud;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.assertEquals;

class PlayerStatsHudTest {

    @Test
    @DisplayName("a pool fills its fixed 64 px track by ratio, whatever the size of the numbers")
    void fillFollowsTheRatio() {
        assertEquals(64, PlayerStatsHud.fill(100L, 100L));
        assertEquals(64, PlayerStatsHud.fill(8_000_000L, 8_000_000L));
        assertEquals(32, PlayerStatsHud.fill(4_000_000L, 8_000_000L));
        assertEquals(46, PlayerStatsHud.fill(180L, 250L));
    }

    @Test
    @DisplayName("an empty or capless pool fills nothing and any remainder shows at least one column")
    void fillKeepsTheEnds() {
        assertEquals(0, PlayerStatsHud.fill(0L, 8_000_000L));
        assertEquals(0, PlayerStatsHud.fill(5L, 0L));
        assertEquals(1, PlayerStatsHud.fill(1L, 8_000_000L));
        assertEquals(64, PlayerStatsHud.fill(9L, 8L));
    }
}
