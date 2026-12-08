package net.alex.guzhenren;

import java.util.List;
import net.alex.guzhenren.registry.world.ModDimensions;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ModDimensionsTest {

    @Test
    @DisplayName("the allow-list pins Treasure Yellow Heaven: fixed spawn in flight, rank 8 grotto-heaven")
    void anchoredDimensionsPinTreasureYellowHeaven() {
        assertEquals(6, ModDimensions.ANCHORED_DIMENSIONS.size());
        ModDimensions.AnchoredDimension entry =
                ModDimensions.ANCHORED_DIMENSIONS.get(ModDimensions.TREASURE_YELLOW_HEAVEN);
        assertNotNull(entry);
        assertEquals(new Vec3(0.5, 64.0, 0.5), entry.spawn());
        assertEquals(ModDimensions.Arrival.FLIGHT, entry.arrival());
        assertEquals(8, entry.rank());
    }

    @Test
    @DisplayName("the allow-list pins the four regions: on foot at the surface above their origin, no rank")
    void anchoredDimensionsPinTheRegions() {
        for (ResourceKey<Level> region : List.of(ModDimensions.SOUTHERN_BORDER, ModDimensions.WESTERN_DESERT,
                ModDimensions.EASTERN_SEA, ModDimensions.NORTHERN_PLAINS)) {
            ModDimensions.AnchoredDimension entry = ModDimensions.ANCHORED_DIMENSIONS.get(region);
            assertNotNull(entry, region.toString());
            assertEquals(0.5, entry.spawn().x);
            assertEquals(0.5, entry.spawn().z);
            assertEquals(ModDimensions.Arrival.SURFACE, entry.arrival());
            assertEquals(0, entry.rank());
            assertFalse(ModDimensions.isFlightGranted(region));
        }
    }

    @Test
    @DisplayName("rank 6-7 lands are enter blissful_land, rank 8 heavens enter grotto_heaven, the regions enter region")
    void anchoredDimensionsSplitByRank() {
        assertEquals("region", ModDimensions.Group.REGION.literal());
        assertEquals("blissful_land", ModDimensions.Group.BLISSFUL_LAND.literal());
        assertEquals("grotto_heaven", ModDimensions.Group.GROTTO_HEAVEN.literal());
        assertEquals(4, ModDimensions.anchored(ModDimensions.Group.REGION).count());
        assertEquals(1, ModDimensions.anchored(ModDimensions.Group.BLISSFUL_LAND).count());
        assertEquals(1, ModDimensions.anchored(ModDimensions.Group.GROTTO_HEAVEN).count());
        for (ResourceKey<Level> region : List.of(ModDimensions.SOUTHERN_BORDER, ModDimensions.WESTERN_DESERT,
                ModDimensions.EASTERN_SEA, ModDimensions.NORTHERN_PLAINS)) {
            assertOnlyIn(ModDimensions.Group.REGION, region);
        }
        assertOnlyIn(ModDimensions.Group.BLISSFUL_LAND, ModDimensions.BLISSFUL_LAND_FOX_IMMORTAL);
        assertOnlyIn(ModDimensions.Group.GROTTO_HEAVEN, ModDimensions.TREASURE_YELLOW_HEAVEN);
        for (ModDimensions.Group group : ModDimensions.Group.values()) {
            assertNull(ModDimensions.anchored(group, Level.OVERWORLD), group.toString());
        }
    }

    private static void assertOnlyIn(ModDimensions.Group expected, ResourceKey<Level> level) {
        for (ModDimensions.Group group : ModDimensions.Group.values()) {
            ModDimensions.AnchoredDimension entry = ModDimensions.anchored(group, level);
            if (group == expected) assertNotNull(entry, group + " " + level);
            else assertNull(entry, group + " " + level);
        }
    }

    @Test
    @DisplayName("only a flight dimension keeps the flight grant: Treasure Yellow Heaven, not the Southern Border")
    void onlyFlightDimensionsGrantFlight() {
        assertTrue(ModDimensions.isFlightGranted(ModDimensions.TREASURE_YELLOW_HEAVEN));
        assertFalse(ModDimensions.isFlightGranted(ModDimensions.SOUTHERN_BORDER));
        assertFalse(ModDimensions.isFlightGranted(Level.OVERWORLD));
    }

    @Test
    @DisplayName("every level key is Gu World's: that mod supplies the dimensions")
    void anchoredDimensionsBelongToTheWorldMod() {
        assertEquals("guworld:treasure_yellow_heaven",
                ModDimensions.TREASURE_YELLOW_HEAVEN.location().toString());
        assertEquals("guworld:southern_border", ModDimensions.SOUTHERN_BORDER.location().toString());
        assertEquals("guworld:western_desert", ModDimensions.WESTERN_DESERT.location().toString());
        assertEquals("guworld:eastern_sea", ModDimensions.EASTERN_SEA.location().toString());
        assertEquals("guworld:northern_plains", ModDimensions.NORTHERN_PLAINS.location().toString());
        assertEquals("guworld:blissful_land_fox_immortal",
                ModDimensions.BLISSFUL_LAND_FOX_IMMORTAL.location().toString());
    }

    @Test
    @DisplayName("the Fox Immortal Blissful Land lands on foot 160 blocks south of the mountain centre, rank 6")
    void anchoredDimensionsPinTheBlissfulLandFoxImmortal() {
        ModDimensions.AnchoredDimension entry =
                ModDimensions.ANCHORED_DIMENSIONS.get(ModDimensions.BLISSFUL_LAND_FOX_IMMORTAL);
        assertNotNull(entry);
        assertEquals(0.5, entry.spawn().x);
        assertEquals(160.5, entry.spawn().z);
        assertEquals(ModDimensions.Arrival.REALM, entry.arrival());
        assertEquals(6, entry.rank());
        assertEquals(5.0, entry.timeRate());
        assertEquals(5.0, ModDimensions.getTimeRate(ModDimensions.BLISSFUL_LAND_FOX_IMMORTAL));
        assertEquals(1.0, ModDimensions.getTimeRate(ModDimensions.SOUTHERN_BORDER));
        assertEquals(1.0, ModDimensions.getTimeRate(Level.OVERWORLD));
        assertFalse(ModDimensions.isFlightGranted(ModDimensions.BLISSFUL_LAND_FOX_IMMORTAL));
    }

    @Test
    @DisplayName("anyone inside Treasure Yellow Heaven or the Fox land may exit by themself; the regions stay admin-only")
    void selfExitDimensions() {
        assertTrue(ModDimensions.allowsSelfExit(ModDimensions.TREASURE_YELLOW_HEAVEN));
        assertTrue(ModDimensions.allowsSelfExit(ModDimensions.BLISSFUL_LAND_FOX_IMMORTAL));
        assertFalse(ModDimensions.allowsSelfExit(ModDimensions.SOUTHERN_BORDER));
        assertFalse(ModDimensions.allowsSelfExit(Level.OVERWORLD));
    }
}
