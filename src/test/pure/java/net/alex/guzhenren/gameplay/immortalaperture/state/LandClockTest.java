package net.alex.guzhenren.gameplay.immortalaperture.state;

import net.alex.guzhenren.core.ModSavedData.StackIo;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.NotNull;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.assertEquals;

class LandClockTest {

    private static final StackIo NO_STACKS = new StackIo() {
        @Override
        public @NotNull Tag save(@NotNull ItemStack stack) { throw new UnsupportedOperationException(); }

        @Override
        public @NotNull ItemStack load(@NotNull CompoundTag tag) { throw new UnsupportedOperationException(); }
    };

    @Test
    @DisplayName("each pass moves the land one tick on, and the day too unless the daylight rule is off")
    void advancingMovesTicksAndDay() {
        int[] changes = {0};
        LandClock clock = new LandClock(() -> changes[0]++);

        clock.advance(true);
        clock.advance(true);
        clock.advance(false);

        assertEquals(3L, clock.ticks());
        assertEquals(2L, clock.getDayTime());
        assertEquals(3, changes[0]);
    }

    @Test
    @DisplayName("a written day time sticks and marks the save, the same value again does not")
    void writtenDayTimeSticks() {
        int[] changes = {0};
        LandClock clock = new LandClock(() -> changes[0]++);

        clock.setDayTime(24_000L);
        clock.setDayTime(24_000L);

        assertEquals(24_000L, clock.getDayTime());
        assertEquals(0L, clock.ticks());
        assertEquals(1, changes[0]);
    }

    @Test
    @DisplayName("the speed starts at one, never drops below it, and tells clients the day step only when sped up")
    void speedDrivesTheClientDayStep() {
        LandClock clock = new LandClock(() -> {});
        assertEquals(1, clock.speed());
        assertEquals(-1.0F, clock.getDayTimePerTick());

        clock.setSpeed(5);
        assertEquals(5.0F, clock.getDayTimePerTick());

        clock.setSpeed(0);
        assertEquals(1, clock.speed());
    }

    @Test
    @DisplayName("the clock survives a save and load, a save without it starts at zero")
    void savesAndLoads() {
        LandClock clock = new LandClock(() -> {});
        clock.setDayTime(18_000L);
        clock.advance(true);
        CompoundTag tag = new CompoundTag();
        clock.save(tag, LandClock.PART.key(), NO_STACKS);

        LandClock loaded = new LandClock(() -> {});
        loaded.load(tag, LandClock.PART.key(), NO_STACKS);
        LandClock fresh = new LandClock(() -> {});
        fresh.load(new CompoundTag(), LandClock.PART.key(), NO_STACKS);

        assertEquals(18_001L, loaded.getDayTime());
        assertEquals(1L, loaded.ticks());
        assertEquals(0L, fresh.getDayTime());
        assertEquals(0L, fresh.ticks());
    }
}
