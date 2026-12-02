package net.alex.guzhenren.registry.entity;

import net.alex.guzhenren.registry.world.ModDimensions;
import net.minecraft.world.level.Level;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SpawnRulesTest {

    @Test
    @DisplayName("wild Gu stay out of the Fox Immortal Blissful Land but spawn in the overworld and the four regions")
    void wildGuSkipOnlyTheBlissfulLand() {
        assertFalse(SpawnRules.spawnsWildGu(ModDimensions.BLISSFUL_LAND_FOX_IMMORTAL));
        assertTrue(SpawnRules.spawnsWildGu(Level.OVERWORLD));
        assertTrue(SpawnRules.spawnsWildGu(ModDimensions.SOUTHERN_BORDER));
        assertTrue(SpawnRules.spawnsWildGu(ModDimensions.WESTERN_DESERT));
        assertTrue(SpawnRules.spawnsWildGu(ModDimensions.EASTERN_SEA));
        assertTrue(SpawnRules.spawnsWildGu(ModDimensions.NORTHERN_PLAINS));
    }
}
