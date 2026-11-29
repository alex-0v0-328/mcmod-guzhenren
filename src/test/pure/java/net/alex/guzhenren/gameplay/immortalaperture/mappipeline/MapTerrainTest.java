package net.alex.guzhenren.gameplay.immortalaperture.mappipeline;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.assertEquals;

class MapTerrainTest {

    @Test
    @DisplayName("terrain ids are the wire bytes: unknown and void lead, other stays last")
    void wireOrder() {
        assertEquals(0, MapTerrain.UNKNOWN.id());
        assertEquals(1, MapTerrain.VOID.id());
        assertEquals(MapTerrain.values().length - 1, MapTerrain.OTHER.id());
        assertEquals(MapTerrain.GUTS_STONE, MapTerrain.byId(MapTerrain.GUTS_STONE.id()));
        assertEquals(MapTerrain.UNKNOWN, MapTerrain.byId(-1));
        assertEquals(MapTerrain.UNKNOWN, MapTerrain.byId(MapTerrain.values().length));
    }
}
