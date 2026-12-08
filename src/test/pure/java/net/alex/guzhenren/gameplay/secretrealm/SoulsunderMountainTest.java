package net.alex.guzhenren.gameplay.secretrealm;

import net.alex.guzhenren.gameplay.aperture.Rank;
import net.alex.guzhenren.gameplay.path.GuPath;
import net.minecraft.core.BlockPos;
import net.minecraft.util.RandomSource;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SoulsunderMountainTest {

    @Test
    @DisplayName("Soulsunder Mountain is a rank-nine soul path realm")
    void rankAndPath() {
        assertEquals(Rank.NINE, SoulsunderMountain.INSTANCE.rank(), "rank");
        assertEquals(GuPath.SOUL, SoulsunderMountain.INSTANCE.path(), "path");
    }

    @Test
    @DisplayName("picked columns stay inside the radius")
    void pickedColumnsStayInsideTheRadius() {
        BlockPos center = new BlockPos(3, 70, -5);
        RandomSource random = RandomSource.create(12_345L);
        for (int radius = 1; radius <= 6; radius++) {
            for (int draw = 0; draw < 2_000; draw++) {
                BlockPos column = SoulsunderMountain.pickColumn(center, radius, random);
                if (column == null) continue;
                int dx = column.getX() - center.getX();
                int dz = column.getZ() - center.getZ();
                assertTrue(dx * dx + dz * dz <= radius * radius,
                        "radius " + radius + " picked (" + dx + ", " + dz + ") outside the disk");
            }
        }
    }
}
