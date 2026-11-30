package net.alex.guzhenren;

import com.google.gson.JsonElement;
import com.google.gson.JsonParser;
import com.mojang.serialization.JsonOps;
import net.alex.guzhenren.gameplay.aperture.Aperture;
import net.alex.guzhenren.gameplay.aperture.Cultivation;
import net.alex.guzhenren.gameplay.aperture.Rank;
import net.alex.guzhenren.gameplay.aperture.Region;
import net.alex.guzhenren.gameplay.aperture.Stage;
import net.alex.guzhenren.registry.world.ModDimensions;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.Level;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

class RegionAuraTest {

    private static final Region SOUTH = Region.SOUTHERN_BORDER;
    private static final Region NORTH = Region.NORTHERN_PLAINS;
    private static final Region CENTRAL = Region.CENTRAL_CONTINENT;

    private static Aperture born(Region region, Rank rank, Stage stage) {
        return Aperture.createOpenedAt(80).bornIn(region).withRank(rank).withStage(stage).withFullEssence();
    }

    private static void assertRealm(Rank rank, Stage stage, Region aura, Aperture aperture) {
        assertEquals(rank, aperture.rank());
        assertEquals(stage, aperture.stage());
        assertEquals(aura, aperture.aura());
    }

    private static ResourceKey<Level> vanilla(String path) {
        return ResourceKey.create(Registries.DIMENSION, ResourceLocation.withDefaultNamespace(path));
    }

    @Test
    @DisplayName("a region keeps its own cultivation; one stage above the aura's region moves the aura there")
    void climbingBackInAForeignRegion() {
        Aperture north = born(SOUTH, Rank.FOUR, Stage.MIDDLE).moveTo(NORTH);
        assertRealm(Rank.THREE, Stage.MIDDLE, SOUTH, north);
        assertTrue(north.isSuppressed());

        north = north.withStage(Stage.UPPER);
        assertRealm(Rank.THREE, Stage.UPPER, SOUTH, north);
        assertRealm(Rank.FOUR, Stage.MIDDLE, SOUTH, north.moveTo(SOUTH));

        north = north.withRealm(Rank.FOUR, Stage.MIDDLE);
        assertRealm(Rank.FOUR, Stage.MIDDLE, SOUTH, north);
        assertFalse(north.isSuppressed());

        north = north.withStage(Stage.UPPER);
        assertRealm(Rank.FOUR, Stage.UPPER, NORTH, north);

        Aperture south = north.moveTo(SOUTH);
        assertRealm(Rank.FOUR, Stage.MIDDLE, NORTH, south);
        assertTrue(south.isSuppressed());
        assertRealm(Rank.THREE, Stage.UPPER, NORTH, north.moveTo(CENTRAL));
    }

    @Test
    @DisplayName("every other region sees the highest cultivation one rank down, same stage")
    void foreignRegionsDropOneRank() {
        Aperture north = born(NORTH, Rank.FIVE, Stage.MIDDLE);
        assertRealm(Rank.FOUR, Stage.MIDDLE, NORTH, north.moveTo(SOUTH));
        assertRealm(Rank.FOUR, Stage.MIDDLE, NORTH, north.moveTo(CENTRAL));
        assertRealm(Rank.FOUR, Stage.MIDDLE, NORTH, north.moveTo(SOUTH).moveTo(CENTRAL));
        assertRealm(Rank.FIVE, Stage.MIDDLE, NORTH, north.moveTo(SOUTH).moveTo(NORTH));
    }

    @Test
    @DisplayName("rank one is never lowered")
    void rankOneStays() {
        Aperture north = born(SOUTH, Rank.ONE, Stage.UPPER).moveTo(NORTH);
        assertRealm(Rank.ONE, Stage.UPPER, SOUTH, north);
        assertFalse(north.isSuppressed());
    }

    @Test
    @DisplayName("a stale local record below the floor gives way to the floor")
    void floorBeatsAStaleRecord() {
        Aperture north = born(SOUTH, Rank.FOUR, Stage.MIDDLE).moveTo(NORTH).withStage(Stage.UPPER);
        Aperture south = north.moveTo(SOUTH).withRank(Rank.FIVE).withStage(Stage.INITIAL);
        Aperture back = south.moveTo(NORTH);
        assertRealm(Rank.FOUR, Stage.INITIAL, SOUTH, back);
        assertEquals(0, back.nourishProgress());
    }

    @Test
    @DisplayName("a drop abroad never lands below the floor; at home it lands and the floor follows")
    void floorHoldsOnTheSpot() {
        Aperture north = born(SOUTH, Rank.FOUR, Stage.PEAK).moveTo(NORTH);
        assertRealm(Rank.THREE, Stage.PEAK, SOUTH, north.withStage(Stage.UPPER));
        assertRealm(Rank.THREE, Stage.PEAK, SOUTH, north.withRealm(Rank.ONE, Stage.INITIAL));

        Aperture south = north.moveTo(SOUTH).withStage(Stage.UPPER);
        assertRealm(Rank.FOUR, Stage.UPPER, SOUTH, south);
        assertRealm(Rank.THREE, Stage.UPPER, SOUTH, south.moveTo(CENTRAL));
        assertRealm(Rank.THREE, Stage.PEAK, SOUTH, south.moveTo(NORTH));
    }

    @Test
    @DisplayName("breaking through abroad into a tie with the aura's region keeps the aura")
    void breakthroughIntoATieKeepsTheAura() {
        Aperture north = born(SOUTH, Rank.FOUR, Stage.INITIAL).moveTo(NORTH).withStage(Stage.PEAK);
        assertRealm(Rank.FOUR, Stage.INITIAL, SOUTH, north.withRealm(Rank.FOUR, Stage.INITIAL));
        assertRealm(Rank.FOUR, Stage.MIDDLE, NORTH, north.withRealm(Rank.FOUR, Stage.MIDDLE));
    }

    @Test
    @DisplayName("nourish progress stays with the region it was earned in")
    void nourishProgressIsPerRegion() {
        Aperture south = born(SOUTH, Rank.FOUR, Stage.MIDDLE).withNourishProgress(40);
        Aperture north = south.moveTo(NORTH);
        assertEquals(0, north.nourishProgress());

        north = north.withNourishProgress(70);
        assertEquals(40, north.moveTo(SOUTH).nourishProgress());
        assertEquals(70, north.moveTo(SOUTH).moveTo(NORTH).nourishProgress());
    }

    @Test
    @DisplayName("both essence pools scale with the pool size across regions")
    void essenceScalesWithThePool() {
        Aperture south = born(SOUTH, Rank.FOUR, Stage.MIDDLE);
        long max = south.getMaxEssence();
        south = south.withCurrentEssence(max / 2).withDistilledEssence(max / 4);

        Aperture north = south.moveTo(NORTH);
        assertEquals(max / 10, north.getMaxEssence());
        assertEquals(max / 20, north.currentEssence());
        assertEquals(max / 40, north.distilledEssence());

        Aperture home = north.moveTo(SOUTH);
        assertEquals(max / 2, home.currentEssence());
        assertEquals(max / 4, home.distilledEssence());
    }

    @Test
    @DisplayName("a tie keeps the aura; losing the lead hands it to the highest region")
    void auraFollowsTheHighestRegion() {
        Aperture north = born(SOUTH, Rank.THREE, Stage.PEAK).moveTo(NORTH).withRank(Rank.THREE).withStage(Stage.PEAK);
        assertSame(SOUTH, north.aura());

        Aperture south = north.moveTo(SOUTH).withStage(Stage.MIDDLE);
        assertSame(NORTH, south.aura());
        assertRealm(Rank.THREE, Stage.MIDDLE, NORTH, south);
    }

    @Test
    @DisplayName("bornIn stamps a fresh aperture and drops every record")
    void bornInResets() {
        Aperture reborn = born(SOUTH, Rank.FOUR, Stage.MIDDLE).moveTo(NORTH).bornIn(CENTRAL);
        assertRealm(Rank.THREE, Stage.MIDDLE, CENTRAL, reborn);
        assertSame(CENTRAL, reborn.site());
        assertTrue(reborn.elsewhere().isEmpty());
        assertFalse(reborn.isSuppressed());
    }

    @Test
    @DisplayName("only the five regions map to a Region; everything else is null or the Central Continent")
    void regionOfDimension() {
        assertSame(CENTRAL, Region.of(vanilla("overworld")));
        assertSame(SOUTH, Region.of(ModDimensions.SOUTHERN_BORDER));
        assertSame(Region.WESTERN_DESERT, Region.of(ModDimensions.WESTERN_DESERT));
        assertSame(Region.EASTERN_SEA, Region.of(ModDimensions.EASTERN_SEA));
        assertSame(NORTH, Region.of(ModDimensions.NORTHERN_PLAINS));
        assertNull(Region.of(vanilla("the_nether")));
        assertNull(Region.of(ModDimensions.TREASURE_YELLOW_HEAVEN));
        assertNull(Region.of(ModDimensions.BLISSFUL_LAND_FOX_IMMORTAL));
        assertSame(CENTRAL, Region.ofOrCentral(vanilla("the_end")));
    }

    @Test
    @DisplayName("the save codec round-trips the regions and reads a save without them as the Central Continent")
    void saveCodec() {
        Aperture moved = born(SOUTH, Rank.FOUR, Stage.MIDDLE).withNourishProgress(40).moveTo(NORTH);
        JsonElement json = Aperture.CODEC.encodeStart(JsonOps.INSTANCE, moved).getOrThrow();
        assertEquals(moved, Aperture.CODEC.parse(JsonOps.INSTANCE, json).getOrThrow());
        assertEquals(new Cultivation(Rank.FOUR, Stage.MIDDLE, 40), moved.elsewhere().get(SOUTH));

        Aperture plain = Aperture.CODEC.parse(JsonOps.INSTANCE,
                JsonParser.parseString("{\"rank\":\"two\",\"stage\":\"middle\",\"base_essence\":80}")).getOrThrow();
        assertRealm(Rank.TWO, Stage.MIDDLE, CENTRAL, plain);
        assertSame(CENTRAL, plain.site());
        assertTrue(plain.elsewhere().isEmpty());
    }
}
